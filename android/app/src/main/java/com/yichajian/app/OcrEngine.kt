package com.yichajian.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

/** 一行 OCR 结果：原文 + 在传入 bitmap 坐标系里的包围框。 */
data class OcrLine(val text: String, val box: Rect?)

/**
 * 离线 OCR：日文 / 中文两种 bundled 模型（随 APK 打包，不联网、不需要 Play 服务）。
 * 传进来的 Bitmap 已经做好缩放和方向纠正，box 坐标直接和预览图对齐。
 */
class OcrEngine(private val context: Context) {
    private val jaRecognizer: TextRecognizer by lazy {
        TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
    }
    private val zhRecognizer: TextRecognizer by lazy {
        TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
    }

    suspend fun recognize(bitmap: Bitmap, chinese: Boolean = false): List<OcrLine> = suspendCancellableCoroutine { cont ->
        val recognizer = if (chinese) zhRecognizer else jaRecognizer
        val image = try {
            InputImage.fromBitmap(bitmap, 0)
        } catch (t: Throwable) {
            cont.resumeWithException(t)
            return@suspendCancellableCoroutine
        }
        recognizer.process(image)
            .addOnSuccessListener { result ->
                val lines = ArrayList<OcrLine>()
                for (block in result.textBlocks) {
                    for (line in block.lines) {
                        val text = line.text.trim()
                        if (text.isNotEmpty()) lines.add(OcrLine(text, line.boundingBox))
                    }
                }
                if (lines.isEmpty() && result.text.isNotBlank()) lines.add(OcrLine(result.text.trim(), null))
                cont.resume(lines)
            }
            .addOnFailureListener { e -> cont.resumeWithException(e) }
    }
}
