package com.yichajian.app

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import java.io.File
import java.nio.LongBuffer
import java.text.Normalizer

/**
 * 中文 → 日语 整句离线翻译：社区版 OPUS-MT (zh-ja) 的 int8 ONNX。
 * 分词用我们自己用 SentencePiece 模型导出的 unigram 词表 + Viterbi（纯 Kotlin）。
 * 模型只在选中「中 → 日」并翻译时懒加载。
 */
class ZhJaTranslator(private val context: Context) {
    private val env: OrtEnvironment = OrtEnvironment.getEnvironment()
    private var encoder: OrtSession? = null
    private var decoder: OrtSession? = null
    private var pieces: Array<String> = emptyArray()
    private var scores: FloatArray = FloatArray(0)
    private val pieceIds = HashMap<String, Int>()
    private var maxPieceLen = 0
    private var ready = false
    private var lastError: String? = null

    val loadError: String? get() = lastError

    @Synchronized
    private fun ensureReady() {
        if (ready) return
        val dir = File(context.filesDir, "zhja")
        if (!dir.exists()) dir.mkdirs()
        for (name in listOf("encoder_model_int8.onnx", "decoder_model_int8.onnx", "spm_zh.json")) {
            val target = File(dir, name)
            if (!target.exists() || target.length() == 0L) {
                val tmp = File(dir, "$name.tmp")
                context.assets.open("zhja/$name").use { inp ->
                    tmp.outputStream().buffered(1 shl 16).use { out -> inp.copyTo(out) }
                }
                if (!tmp.renameTo(target)) {
                    tmp.delete()
                    throw IllegalStateException("无法释放模型文件：$name")
                }
            }
        }
        val arr = org.json.JSONObject(File(dir, "spm_zh.json").readText(Charsets.UTF_8)).getJSONArray("pieces")
        val n = arr.length()
        pieces = Array(n) { "" }
        scores = FloatArray(n)
        for (i in 0 until n) {
            val pair = arr.getJSONArray(i)
            val p = pair.getString(0)
            pieces[i] = p
            scores[i] = pair.getDouble(1).toFloat()
            pieceIds[p] = i
            if (p.length > maxPieceLen) maxPieceLen = p.length
        }
        val opts = OrtSession.SessionOptions()
        opts.setIntraOpNumThreads(Runtime.getRuntime().availableProcessors().coerceIn(2, 4))
        opts.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
        encoder = env.createSession(File(dir, "encoder_model_int8.onnx").absolutePath, opts)
        decoder = env.createSession(File(dir, "decoder_model_int8.onnx").absolutePath, opts)
        ready = true
    }

    private fun encode(text: String): LongArray {
        val norm = Normalizer.normalize(text, Normalizer.Form.NFKC).trim()
        val t = "▁" + norm.replace(' ', '▁')
        val l = t.length
        val dp = FloatArray(l + 1) { -1e30f }
        val prev = IntArray(l + 1)
        val pidAt = IntArray(l + 1)
        dp[0] = 0f
        for (i in 1..l) {
            var best = -1e30f
            for (len in 1..minOf(maxPieceLen, i)) {
                val pid = pieceIds[t.substring(i - len, i)] ?: continue
                val cand = dp[i - len] + scores[pid]
                if (cand > best) { best = cand; prev[i] = i - len; pidAt[i] = pid }
            }
            if (best < -1e29f && dp[i - 1] > -1e29f) {
                best = dp[i - 1] - 20f; prev[i] = i - 1; pidAt[i] = 1
            }
            dp[i] = best
        }
        val ids = ArrayList<Int>()
        var i = l
        while (i > 0) { ids.add(pidAt[i]); i = prev[i] }
        ids.reverse()
        val maxIn = 120
        val use = if (ids.size > maxIn) ids.subList(0, maxIn) else ids
        val out = LongArray(use.size + 1)
        for (j in use.indices) out[j] = use[j].toLong()
        out[use.size] = 0L // eos
        return out
    }

    @Synchronized
    fun translate(text: String): String {
        ensureReady()
        val ids = encode(text)
        val n = ids.size
        val encT = OnnxTensor.createTensor(env, LongBuffer.wrap(ids), longArrayOf(1, n.toLong()))
        val maskArr = LongArray(n) { 1L }
        val maskT = OnnxTensor.createTensor(env, LongBuffer.wrap(maskArr), longArrayOf(1, n.toLong()))
        val encResult = encoder!!.run(mapOf("input_ids" to encT, "attention_mask" to maskT))
        val hidden = encResult.get(0).value as Array<Array<FloatArray>>
        val hTensor = OnnxTensor.createTensor(env, hidden)
        encResult.close()
        encT.close()
        val output = ArrayList<Int>()
        var decIds = longArrayOf(65000L)
        try {
            for (step in 0 until 80) {
                val dT = OnnxTensor.createTensor(env, LongBuffer.wrap(decIds), longArrayOf(1, decIds.size.toLong()))
                val res = decoder!!.run(mapOf(
                    "input_ids" to dT,
                    "encoder_attention_mask" to maskT,
                    "encoder_hidden_states" to hTensor,
                ))
                val logits = res.get(0).value as Array<Array<FloatArray>>
                val last = logits[0][decIds.size - 1]
                var bestIdx = 0
                var bestVal = last[0]
                for (k in 1 until last.size) if (last[k] > bestVal) { bestVal = last[k]; bestIdx = k }
                dT.close()
                res.close()
                if (bestIdx == 0) break
                output.add(bestIdx)
                decIds = decIds + bestIdx.toLong()
            }
        } finally {
            hTensor.close()
            maskT.close()
        }
        val sb = StringBuilder()
        for (id in output) if (id in 1 until pieces.size) sb.append(pieces[id])
        return sb.toString().replace('▁', ' ').trim()
    }
}
