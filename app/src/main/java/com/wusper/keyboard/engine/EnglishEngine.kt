package com.wusper.keyboard.engine

import com.wusper.keyboard.data.UserDictStore

class EnglishEngine(
    private val dict: EnglishDictionary,
    private val userDict: UserDictStore? = null,
) {
    fun suggest(rawWord: String, maxResults: Int = 8): List<String> {
        val trimmed = rawWord.trim()
        if (trimmed.isEmpty()) return emptyList()
        val lower = trimmed.lowercase()

        val allUpper = trimmed.length >= 2 && trimmed.all { !it.isLetter() || it.isUpperCase() }
        val firstUpper = trimmed.first().isUpperCase()

        fun applyCase(w: String): String = when {
            allUpper -> w.uppercase()
            firstUpper -> w.replaceFirstChar { it.uppercaseChar() }
            else -> w
        }

        val matches = dict.queryPrefix(lower, maxResults * 2)
        val out = LinkedHashSet<String>()

        // Exact user-typed word first if it exists in dict, else still keep it as option #1
        val exactInDict = matches.firstOrNull { it.word.equals(lower, ignoreCase = true) }
        if (exactInDict != null) {
            out.add(applyCase(exactInDict.word))
        } else {
            out.add(trimmed)
        }

        // User-learned words
        userDict?.getUserWords("en:$lower")?.forEach { (w, _) ->
            out.add(applyCase(w))
        }

        for (m in matches) {
            out.add(applyCase(m.word))
            if (out.size >= maxResults) break
        }
        return out.toList()
    }
}
