package com.wusper.keyboard.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class SnippetItem(
    val id: Long,
    val label: String,
    val content: String,
)

class SnippetStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "wusper_snippets_store",
        Context.MODE_PRIVATE,
    )
    private val items = mutableListOf<SnippetItem>()

    init {
        load()
    }

    @Synchronized
    fun getAll(): List<SnippetItem> = items.toList()

    @Synchronized
    fun add(label: String, content: String) {
        val cleanContent = content.trim()
        if (cleanContent.isEmpty()) return
        val cleanLabel = label.trim().ifEmpty { cleanContent.take(12) }
        items.add(0, SnippetItem(System.nanoTime(), cleanLabel, cleanContent))
        save()
    }

    @Synchronized
    fun delete(id: Long) {
        items.removeAll { it.id == id }
        save()
    }

    private fun load() {
        val raw = prefs.getString("snippets_json", null)
        if (raw == null) {
            items.clear()
            items.add(SnippetItem(1L, "打招呼", "你好，請問有什麼可以幫你？"))
            items.add(SnippetItem(2L, "收到", "好的，收到，謝謝！"))
            items.add(SnippetItem(3L, "稍候", "稍等一下，我馬上回覆你。"))
            save()
            return
        }
        try {
            val arr = JSONArray(raw)
            items.clear()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                items.add(
                    SnippetItem(
                        id = obj.optLong("id", i.toLong()),
                        label = obj.optString("label", ""),
                        content = obj.optString("content", ""),
                    ),
                )
            }
        } catch (_: Exception) {
        }
    }

    private fun save() {
        val arr = JSONArray()
        for (item in items) {
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("label", item.label)
            obj.put("content", item.content)
            arr.put(obj)
        }
        prefs.edit().putString("snippets_json", arr.toString()).apply()
    }
}
