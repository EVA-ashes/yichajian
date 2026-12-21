package com.yichajian.app

import com.atilika.kuromoji.ipadic.Tokenizer

data class TokenPart(val surface: String, val lookupKeys: List<String>)

/**
 * 日文分词。优先用 kuromoji（带词形还原），初始化失败就退回词典最长匹配。
 */
class Segmenter(private val dict: DictDb) {
    // 懒加载：kuromoji 词典有十几 MB，绝不能在主线程初始化
    private val tokenizer: Tokenizer? by lazy {
        try {
            Tokenizer()
        } catch (t: Throwable) {
            null
        }
    }

    val usingKuromoji: Boolean get() = tokenizer != null

    fun segment(line: String): List<TokenPart> {
        val tk = tokenizer ?: return greedy(line)
        return try {
            val out = ArrayList<TokenPart>()
            for (t in tk.tokenize(line)) {
                val surface: String = t.surface ?: continue
                if (surface.isBlank()) continue
                val keys = LinkedHashSet<String>()
                keys.add(surface)
                val base = t.baseForm
                if (!base.isNullOrBlank() && base != "*") keys.add(base)
                out.add(TokenPart(surface, keys.toList()))
            }
            out
        } catch (t: Throwable) {
            greedy(line)
        }
    }

    private fun greedy(line: String): List<TokenPart> {
        val out = ArrayList<TokenPart>()
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            if (ch.isWhitespace()) {
                i++
                continue
            }
            var matched = false
            val maxLen = minOf(12, line.length - i)
            for (len in maxLen downTo 1) {
                val s = line.substring(i, i + len)
                try {
                    if (dict.exists(s)) {
                        out.add(TokenPart(s, listOf(s)))
                        i += len
                        matched = true
                        break
                    }
                } catch (t: Throwable) {
                    // 忽略，按单字继续
                }
            }
            if (!matched) {
                out.add(TokenPart(ch.toString(), listOf(ch.toString())))
                i++
            }
        }
        return out
    }
}
