package com.wusper.keyboard.engine

import android.content.Context
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.util.zip.GZIPInputStream

class TradSimpConverter {
    private val map = HashMap<Char, Char>(4096)
    @Volatile
    var isLoaded: Boolean = false
        private set

    fun loadFromAssets(context: Context) {
        if (isLoaded) return
        synchronized(this) {
            if (isLoaded) return
            context.assets.open("dict/t2s.tsv.gz").use { loadFromStream(GZIPInputStream(it)) }
            isLoaded = true
        }
    }

    fun loadFromStream(stream: InputStream) {
        synchronized(this) {
            map.clear()
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8), 8192).use { br ->
                var line = br.readLine()
                while (line != null) {
                    val tab = line.indexOf('\t')
                    if (tab == 1 && line.length >= 3) {
                        map[line[0]] = line[2]
                    }
                    line = br.readLine()
                }
            }
            isLoaded = true
        }
    }

    fun toSimplified(text: String): String {
        if (map.isEmpty() || text.isEmpty()) return text
        val sb = StringBuilder(text.length)
        for (ch in text) {
            sb.append(map[ch] ?: ch)
        }
        return sb.toString()
    }
}
