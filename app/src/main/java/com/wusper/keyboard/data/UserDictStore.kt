package com.wusper.keyboard.data

import android.content.Context
import java.io.File
import java.util.concurrent.ConcurrentHashMap

class UserDictStore(context: Context) {
    private val file = File(context.applicationContext.filesDir, "user_dict_v1.tsv")
    // key: normalized pinyin (or "en:<lower>") -> map of word -> count
    private val counts = ConcurrentHashMap<String, ConcurrentHashMap<String, Int>>()

    init {
        load()
    }

    fun recordSelection(key: String, word: String) {
        val cleanKey = key.trim().lowercase()
        val cleanWord = word.trim()
        if (cleanKey.isEmpty() || cleanWord.isEmpty()) return
        val map = counts.computeIfAbsent(cleanKey) { ConcurrentHashMap() }
        val next = (map[cleanWord] ?: 0) + 1
        map[cleanWord] = next
        saveAsync()
    }

    fun getBoost(key: String, word: String): Int {
        val count = counts[key.trim().lowercase()]?.get(word) ?: return 0
        return (count * 250_000).coerceAtMost(5_000_000)
    }

    fun getUserWords(key: String): List<Pair<String, Int>> {
        val map = counts[key.trim().lowercase()] ?: return emptyList()
        return map.entries.map { it.key to (it.value * 250_000).coerceAtMost(5_000_000) }
            .sortedByDescending { it.second }
    }

    fun clearAll() {
        counts.clear()
        runCatching { if (file.exists()) file.delete() }
    }

    fun entryCount(): Int = counts.values.sumOf { it.size }

    private fun load() {
        if (!file.exists()) return
        runCatching {
            file.forEachLine(Charsets.UTF_8) { line ->
                val parts = line.split('	')
                if (parts.size >= 3) {
                    val k = parts[0]
                    val w = parts[1]
                    val c = parts[2].toIntOrNull() ?: 1
                    counts.computeIfAbsent(k) { ConcurrentHashMap() }[w] = c
                }
            }
        }
    }

    @Synchronized
    private fun saveAsync() {
        runCatching {
            val sb = StringBuilder()
            for ((k, m) in counts) {
                for ((w, c) in m) {
                    sb.append(k).append('	').append(w).append('	').append(c).append('
')
                }
            }
            file.writeText(sb.toString(), Charsets.UTF_8)
        }
    }
}
