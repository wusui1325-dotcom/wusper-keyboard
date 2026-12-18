package com.wusper.keyboard.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class ClipItem(
    val id: Long,
    val text: String,
    val pinned: Boolean = false,
    val timestamp: Long = System.currentTimeMillis(),
)

class ClipboardStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "wusper_clipboard_store",
        Context.MODE_PRIVATE,
    )
    private val items = mutableListOf<ClipItem>()

    init {
        load()
    }

    @Synchronized
    fun getAll(): List<ClipItem> = items.sortedWith(
        compareByDescending<ClipItem> { it.pinned }.thenByDescending { it.timestamp },
    )

    @Synchronized
    fun addClip(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || text.length > 4000) return
        val existingIdx = items.indexOfFirst { it.text == text }
        if (existingIdx >= 0) {
            val old = items.removeAt(existingIdx)
            items.add(0, old.copy(timestamp = System.currentTimeMillis()))
        } else {
            items.add(
                0,
                ClipItem(
                    id = System.nanoTime(),
                    text = text,
                    pinned = false,
                    timestamp = System.currentTimeMillis(),
                ),
            )
            trimUnpinned()
        }
        save()
    }

    @Synchronized
    fun togglePin(id: Long) {
        val idx = items.indexOfFirst { it.id == id }
        if (idx >= 0) {
            val cur = items[idx]
            items[idx] = cur.copy(pinned = !cur.pinned)
            save()
        }
    }

    @Synchronized
    fun delete(id: Long) {
        items.removeAll { it.id == id }
        save()
    }

    @Synchronized
    fun clearUnpinned() {
        items.removeAll { !it.pinned }
        save()
    }

    private fun trimUnpinned() {
        val unpinned = items.filter { !it.pinned }
        if (unpinned.size > MAX_UNPINNED) {
            val toDrop = unpinned.sortedBy { it.timestamp }.take(unpinned.size - MAX_UNPINNED).map { it.id }.toSet()
            items.removeAll { it.id in toDrop }
        }
    }

    private fun load() {
        val raw = prefs.getString("items_json", null) ?: return
        try {
            val arr = JSONArray(raw)
            items.clear()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                items.add(
                    ClipItem(
                        id = obj.optLong("id", System.nanoTime() + i),
                        text = obj.optString("text", ""),
                        pinned = obj.optBoolean("pinned", false),
                        timestamp = obj.optLong("ts", 0L),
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
            obj.put("text", item.text)
            obj.put("pinned", item.pinned)
            obj.put("ts", item.timestamp)
            arr.put(obj)
        }
        prefs.edit().putString("items_json", arr.toString()).apply()
    }

    companion object {
        private const val MAX_UNPINNED = 40
    }
}
