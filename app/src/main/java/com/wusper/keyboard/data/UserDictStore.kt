package com.wusper.keyboard.data

import android.content.Context
import java.io.File
import java.util.concurrent.ConcurrentHashMap

class UserDictStore(context: Context) {
    private val file = File(context.applicationContext.filesDir, "user_dict_v1.tsv")
    private val bigramFile = File(context.applicationContext.filesDir, "user_bigrams_v1.tsv")

    private val counts = ConcurrentHashMap<String, ConcurrentHashMap<String, Int>>()
    private val bigrams = ConcurrentHashMap<String, ConcurrentHashMap<String, Int>>()

    init {
        load()
    }

    fun recordSelection(key: String, word: String) {
        val cleanKey = key.trim().lowercase()
        val cleanWord = word.trim()
        if (cleanKey.isEmpty() || cleanWord.isEmpty()) return
        val map = counts.computeIfAbsent(cleanKey) { ConcurrentHashMap() }
        map[cleanWord] = (map[cleanWord] ?: 0) + 1
        saveDict()
    }

    fun recordBigram(prevWord: String, nextWord: String) {
        val p = prevWord.trim()
        val n = nextWord.trim()
        if (p.isEmpty() || n.isEmpty() || p.length > 8 || n.length > 8) return
        val map = bigrams.computeIfAbsent(p) { ConcurrentHashMap() }
        map[n] = (map[n] ?: 0) + 1
        saveBigrams()
    }

    fun getBigramNext(prevWord: String, limit: Int = 6): List<String> {
        val map = bigrams[prevWord.trim()] ?: return emptyList()
        return map.entries.sortedByDescending { it.value }.take(limit).map { it.key }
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
        bigrams.clear()
        runCatching { if (file.exists()) file.delete() }
        runCatching { if (bigramFile.exists()) bigramFile.delete() }
    }

    fun entryCount(): Int = counts.values.sumOf { it.size } + bigrams.values.sumOf { it.size }

    private fun load() {
        if (file.exists()) {
            runCatching {
                file.forEachLine(Charsets.UTF_8) { line ->
                    val parts = line.split('\t')
                    if (parts.size >= 3) {
                        val c = parts[2].toIntOrNull() ?: 1
                        counts.computeIfAbsent(parts[0]) { ConcurrentHashMap() }[parts[1]] = c
                    }
                }
            }
        }
        if (bigramFile.exists()) {
            runCatching {
                bigramFile.forEachLine(Charsets.UTF_8) { line ->
                    val parts = line.split('\t')
                    if (parts.size >= 3) {
                        val c = parts[2].toIntOrNull() ?: 1
                        bigrams.computeIfAbsent(parts[0]) { ConcurrentHashMap() }[parts[1]] = c
                    }
                }
            }
        }
    }

    @Synchronized
    private fun saveDict() {
        runCatching {
            val sb = StringBuilder()
            for ((k, m) in counts) {
                for ((w, c) in m) {
                    sb.append(k).append('\t').append(w).append('\t').append(c).append('\n')
                }
            }
            file.writeText(sb.toString(), Charsets.UTF_8)
        }
    }

    @Synchronized
    private fun saveBigrams() {
        runCatching {
            val sb = StringBuilder()
            for ((k, m) in bigrams) {
                for ((w, c) in m) {
                    sb.append(k).append('\t').append(w).append('\t').append(c).append('\n')
                }
            }
            bigramFile.writeText(sb.toString(), Charsets.UTF_8)
        }
    }
}
