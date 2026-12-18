package com.wusper.keyboard.engine

import android.content.Context
import com.wusper.keyboard.data.UserDictStore
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.util.zip.GZIPInputStream

class NextWordPredictor(private val userDict: UserDictStore? = null) {
    private val staticMap = HashMap<String, List<String>>(128)
    @Volatile
    var isLoaded: Boolean = false
        private set

    fun loadFromAssets(context: Context) {
        if (isLoaded) return
        synchronized(this) {
            if (isLoaded) return
            context.assets.open("dict/next_words.tsv.gz").use { loadFromStream(GZIPInputStream(it)) }
            isLoaded = true
        }
    }

    fun loadFromStream(stream: InputStream) {
        synchronized(this) {
            staticMap.clear()
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8), 4096).use { br ->
                var line = br.readLine()
                while (line != null) {
                    val tab = line.indexOf('\t')
                    if (tab > 0) {
                        val key = line.substring(0, tab)
                        val vals = line.substring(tab + 1).split(',').filter { it.isNotEmpty() }
                        if (vals.isNotEmpty()) staticMap[key] = vals
                    }
                    line = br.readLine()
                }
            }
            isLoaded = true
        }
    }

    fun predict(prevWord: String, maxResults: Int = 10): List<String> {
        val clean = prevWord.trim()
        if (clean.isEmpty()) return emptyList()
        val out = LinkedHashSet<String>()

        // 1. User-learned bigrams first
        userDict?.getBigramNext(clean)?.forEach { out.add(it) }
        if (clean.length > 1) {
            userDict?.getBigramNext(clean.takeLast(1))?.forEach { out.add(it) }
        }

        // 2. Built-in associations
        staticMap[clean]?.forEach { out.add(it) }
        if (clean.length > 1) {
            staticMap[clean.takeLast(1)]?.forEach { out.add(it) }
        }
        return out.take(maxResults)
    }
}
