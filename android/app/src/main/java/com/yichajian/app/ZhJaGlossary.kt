package com.yichajian.app

import android.content.Context
import org.json.JSONArray

/** 中文网络用语 → 日语对应表达。离线 JSON 表 + 最长匹配扫词。 */
class ZhJaGlossary(private val context: Context) {
    data class Hit(val term: String, val ja: String, val note: String, val tags: List<String>)

    private val entries: Map<String, Hit> by lazy { load() }
    private val maxLen: Int by lazy { entries.keys.maxOfOrNull { it.length } ?: 0 }

    private fun load(): Map<String, Hit> {
        val map = HashMap<String, Hit>()
        try {
            val text = context.assets.open("zhja_glossary.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            val entriesArr = org.json.JSONObject(text).getJSONArray("entries")
            for (i in 0 until entriesArr.length()) {
                val o = entriesArr.getJSONObject(i)
                val term = o.optString("term").trim()
                if (term.isEmpty()) continue
                val tagsArr = o.optJSONArray("tags")
                val tags = if (tagsArr == null) emptyList() else (0 until tagsArr.length()).map { tagsArr.optString(it) }
                map[term] = Hit(term, o.optString("ja"), o.optString("note"), tags)
            }
        } catch (t: Throwable) {
            // 表损坏时不崩，只是没有俗语命中
        }
        return map
    }

    fun findHits(text: String): List<Hit> {
        if (entries.isEmpty() || text.isEmpty()) return emptyList()
        val out = ArrayList<Hit>()
        var i = 0
        while (i < text.length) {
            var matched = false
            val maxL = minOf(maxLen, text.length - i)
            for (l in maxL downTo 1) {
                val sub = text.substring(i, i + l)
                val hit = entries[sub]
                if (hit != null) {
                    out.add(hit); i += l; matched = true; break
                }
            }
            if (!matched) i++
        }
        return out
    }
}
