package com.yichajian.app

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import org.json.JSONArray
import java.io.File

data class Sense(
    val gloss: List<String>,
    val note: String = "",
    val tags: List<String> = emptyList(),
)

data class DictEntry(
    val id: Long,
    val kanji: String,
    val kana: String,
    val senses: List<Sense>,
    val source: String,
) {
    val display: String
        get() = kanji.split('|').firstOrNull { it.isNotBlank() }
            ?: kana.split('|').firstOrNull { it.isNotBlank() }.orEmpty()

    val primaryReading: String
        get() = kana.split('|').firstOrNull { it.isNotBlank() }.orEmpty()
}

/**
 * 离线词典。assets/dict.db 首次启动时拷到 filesDir，之后只读打开、完全离线。
 */
class DictDb(private val context: Context) {
    private var db: SQLiteDatabase? = null

    @Synchronized
    fun ensureReady(): SQLiteDatabase {
        db?.let { if (it.isOpen) return it }
        val target = File(context.filesDir, "dict.db")
        if (!target.exists() || target.length() == 0L) {
            val tmp = File(context.filesDir, "dict.db.tmp")
            context.assets.open("dict.db").use { input ->
                tmp.outputStream().buffered(1 shl 16).use { out -> input.copyTo(out) }
            }
            if (!tmp.renameTo(target)) {
                tmp.delete()
                throw IllegalStateException("无法写入离线词库")
            }
        }
        val opened = SQLiteDatabase.openDatabase(target.path, null, SQLiteDatabase.OPEN_READONLY)
        db = opened
        return opened
    }

    /** 按写法查词：自定义俚语优先，其次常用词，再按词频。 */
    fun lookup(text: String, limit: Int = 3): List<DictEntry> {
        val d = ensureReady()
        val found = ArrayList<DictEntry>()
        d.rawQuery(
            "SELECT e.id, e.kanji, e.kana, e.senses, e.source FROM forms f " +
                "JOIN entries e ON e.id = f.entry_id WHERE f.text = ? " +
                "ORDER BY CASE WHEN e.source = 'slang' THEN 0 ELSE 1 END, " +
                "e.common DESC, COALESCE(e.rank, 2147483647) LIMIT ?",
            arrayOf(text, limit.toString()),
        ).use { c ->
            while (c.moveToNext()) {
                val senses = ArrayList<Sense>()
                val arr = JSONArray(c.getString(3))
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val gl = o.optJSONArray("gloss") ?: JSONArray()
                    val glosses = (0 until gl.length()).map { gl.optString(it) }.filter { it.isNotBlank() }
                    val tagsArr = o.optJSONArray("tags")
                    val tags = if (tagsArr == null) emptyList() else (0 until tagsArr.length()).map { tagsArr.optString(it) }
                    senses.add(Sense(glosses, o.optString("note", ""), tags))
                }
                found.add(DictEntry(c.getLong(0), c.getString(1), c.getString(2), senses, c.getString(4)))
            }
        }
        return found
    }

    fun exists(text: String): Boolean {
        val d = ensureReady()
        d.rawQuery("SELECT 1 FROM forms WHERE text = ? LIMIT 1", arrayOf(text)).use {
            return it.moveToFirst()
        }
    }
}
