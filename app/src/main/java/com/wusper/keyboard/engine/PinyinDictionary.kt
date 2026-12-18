package com.wusper.keyboard.engine

import android.content.Context
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.util.zip.GZIPInputStream

data class DictEntry(
    val word: String,
    val freq: Int,
)

class PinyinDictionary {
    private val charMap = HashMap<String, MutableList<DictEntry>>(512)
    private val phraseMap = HashMap<String, MutableList<DictEntry>>(32768)
    private val jianpinMap = HashMap<String, MutableList<DictEntry>>(8192)
    @Volatile
    var isLoaded: Boolean = false
        private set

    var charEntryCount: Int = 0
        private set
    var phraseEntryCount: Int = 0
        private set

    fun loadFromAssets(context: Context) {
        if (isLoaded) return
        synchronized(this) {
            if (isLoaded) return
            context.assets.open("dict/pinyin_chars.tsv.gz").use { loadCharsStream(GZIPInputStream(it)) }
            context.assets.open("dict/pinyin_phrases.tsv.gz").use { loadPhrasesStream(GZIPInputStream(it)) }
            finalizeIndices()
            isLoaded = true
        }
    }

    fun loadFromStreams(charsStream: InputStream, phrasesStream: InputStream) {
        synchronized(this) {
            charMap.clear()
            phraseMap.clear()
            jianpinMap.clear()
            loadCharsStream(charsStream)
            loadPhrasesStream(phrasesStream)
            finalizeIndices()
            isLoaded = true
        }
    }

    private fun loadCharsStream(stream: InputStream) {
        var count = 0
        BufferedReader(InputStreamReader(stream, Charsets.UTF_8), 16384).use { br ->
            var line = br.readLine()
            while (line != null) {
                val tab1 = line.indexOf('\t')
                if (tab1 > 0) {
                    val tab2 = line.indexOf('\t', tab1 + 1)
                    val py = line.substring(0, tab1)
                    val word = if (tab2 > 0) line.substring(tab1 + 1, tab2) else line.substring(tab1 + 1)
                    val freq = if (tab2 > 0) line.substring(tab2 + 1).toIntOrNull() ?: 1 else 1
                    charMap.getOrPut(py) { ArrayList(16) }.add(DictEntry(word, freq))
                    count++
                }
                line = br.readLine()
            }
        }
        charEntryCount = count
    }

    private fun loadPhrasesStream(stream: InputStream) {
        var count = 0
        BufferedReader(InputStreamReader(stream, Charsets.UTF_8), 32768).use { br ->
            var line = br.readLine()
            while (line != null) {
                val tab1 = line.indexOf('\t')
                if (tab1 > 0) {
                    val tab2 = line.indexOf('\t', tab1 + 1)
                    val py = line.substring(0, tab1)
                    val word = if (tab2 > 0) line.substring(tab1 + 1, tab2) else line.substring(tab1 + 1)
                    val freq = if (tab2 > 0) line.substring(tab2 + 1).toIntOrNull() ?: 1 else 1
                    val entry = DictEntry(word, freq)
                    phraseMap.getOrPut(py) { ArrayList(4) }.add(entry)

                    // Build Jianpin (initial letters) index for 2-4 char high-frequency phrases
                    if (word.length in 2..4 && freq >= 500) {
                        val initials = buildInitials(py)
                        if (initials.length in 2..4) {
                            val list = jianpinMap.getOrPut(initials) { ArrayList(6) }
                            if (list.size < 16) {
                                list.add(entry)
                            }
                        }
                    }
                    count++
                }
                line = br.readLine()
            }
        }
        phraseEntryCount = count
    }

    private fun buildInitials(spacePinyin: String): String {
        val sb = StringBuilder(4)
        var takeNext = true
        for (ch in spacePinyin) {
            if (ch == ' ') {
                takeNext = true
            } else if (takeNext) {
                sb.append(ch)
                takeNext = false
            }
        }
        return sb.toString()
    }

    private fun finalizeIndices() {
        for (list in charMap.values) list.sortByDescending { it.freq }
        for (list in phraseMap.values) list.sortByDescending { it.freq }
        for (list in jianpinMap.values) list.sortByDescending { it.freq }
    }

    fun getChars(syllable: String, limit: Int = 40): List<DictEntry> =
        charMap[syllable]?.take(limit) ?: emptyList()

    fun getCharsByPrefix(prefix: String, limit: Int = 20): List<DictEntry> {
        val exact = charMap[prefix]
        if (exact != null && exact.isNotEmpty()) return exact.take(limit)
        val merged = ArrayList<DictEntry>(limit * 2)
        for ((k, v) in charMap) {
            if (k.startsWith(prefix)) {
                merged.addAll(v.take(4))
            }
        }
        merged.sortByDescending { it.freq }
        return merged.take(limit)
    }

    fun getPhrases(spacePinyin: String, limit: Int = 24): List<DictEntry> =
        phraseMap[spacePinyin]?.take(limit) ?: emptyList()

    fun getJianpin(initials: String, limit: Int = 16): List<DictEntry> =
        jianpinMap[initials]?.take(limit) ?: emptyList()
}
