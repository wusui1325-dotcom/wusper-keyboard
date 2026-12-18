package com.wusper.keyboard.engine

import android.content.Context
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.util.zip.GZIPInputStream

class EnglishDictionary {
    private val prefixBuckets = HashMap<String, MutableList<DictEntry>>(2048)
    @Volatile
    var isLoaded: Boolean = false
        private set
    var wordCount: Int = 0
        private set

    fun loadFromAssets(context: Context) {
        if (isLoaded) return
        synchronized(this) {
            if (isLoaded) return
            context.assets.open("dict/english_words.tsv.gz").use { loadFromStream(GZIPInputStream(it)) }
            isLoaded = true
        }
    }

    fun loadFromStream(stream: InputStream) {
        synchronized(this) {
            prefixBuckets.clear()
            var count = 0
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8), 16384).use { br ->
                var line = br.readLine()
                while (line != null) {
                    val tab = line.indexOf('\t')
                    if (tab > 0) {
                        val word = line.substring(0, tab)
                        val freq = line.substring(tab + 1).toIntOrNull() ?: 1
                        val lower = word.lowercase()
                        val entry = DictEntry(word, freq)
                        val maxKey = minOf(3, lower.length)
                        for (k in 1..maxKey) {
                            val bucket = prefixBuckets.getOrPut(lower.substring(0, k)) { ArrayList(32) }
                            if (bucket.size < 2500) {
                                bucket.add(entry)
                            }
                        }
                        count++
                    }
                    line = br.readLine()
                }
            }
            for (list in prefixBuckets.values) {
                list.sortByDescending { it.freq }
            }
            wordCount = count
            isLoaded = true
        }
    }

    fun queryPrefix(prefix: String, limit: Int = 12): List<DictEntry> {
        val lower = prefix.lowercase()
        if (lower.isEmpty()) return emptyList()
        val key = lower.substring(0, minOf(3, lower.length))
        val bucket = prefixBuckets[key] ?: return emptyList()
        val out = ArrayList<DictEntry>(limit)
        for (e in bucket) {
            if (e.word.lowercase().startsWith(lower)) {
                out.add(e)
                if (out.size >= limit) break
            }
        }
        return out
    }
}
