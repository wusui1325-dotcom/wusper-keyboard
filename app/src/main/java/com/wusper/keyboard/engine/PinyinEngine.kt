package com.wusper.keyboard.engine

import com.wusper.keyboard.data.UserDictStore

data class Candidate(
    val text: String,
    val consumedInputLen: Int,
    val pinyinKey: String,
    val score: Long,
    val isEnglish: Boolean = false,
)

class PinyinEngine(
    private val dict: PinyinDictionary,
    private val englishEngine: EnglishEngine? = null,
    private val userDict: UserDictStore? = null,
) {
    fun query(rawInput: String, fuzzyEnabled: Boolean = false, maxResults: Int = 48): List<Candidate> {
        val clean = rawInput.trim().lowercase()
        if (clean.isEmpty()) return emptyList()

        val tokens = PinyinSyllables.segment(clean)
        if (tokens.isEmpty()) return emptyList()

        val results = LinkedHashMap<String, Candidate>()
        fun addCandidate(c: Candidate) {
            val prev = results[c.text]
            if (prev == null || c.score > prev.score) {
                results[c.text] = c
            }
        }

        val fullSpaceKey = tokens.joinToString(" ") { it.text }
        val fullLen = clean.length

        // 1. User-learned phrases for full input
        userDict?.getUserWords(fullSpaceKey)?.forEach { (word, boost) ->
            addCandidate(Candidate(word, fullLen, fullSpaceKey, 10_000_000L + boost))
        }

        // 2. Exact full phrase match (including fuzzy expansion for <= 3 syllables)
        val exactPhrases = dict.getPhrases(fullSpaceKey, 24)
        for (e in exactPhrases) {
            val boost = userDict?.getBoost(fullSpaceKey, e.word) ?: 0
            addCandidate(Candidate(e.word, fullLen, fullSpaceKey, 5_000_000L + e.freq.toLong() + boost))
        }

        if (fuzzyEnabled && tokens.size in 2..3) {
            val fuzzyKeys = expandPhraseFuzzy(tokens.map { it.text })
            for (fk in fuzzyKeys) {
                if (fk == fullSpaceKey) continue
                for (e in dict.getPhrases(fk, 8)) {
                    addCandidate(Candidate(e.word, fullLen, fk, 4_200_000L + e.freq.toLong()))
                }
            }
        }

        // 3. Sentence / multi-syllable Viterbi DP builder when >= 2 syllables
        if (tokens.size >= 2) {
            val sentence = decodeSentence(tokens, fuzzyEnabled)
            if (sentence != null && sentence.isNotEmpty()) {
                addCandidate(Candidate(sentence, fullLen, fullSpaceKey, 4_800_000L))
            }
        }

        // 4. Jianpin (initial letters) match when input looks like initials (2-4 letters, no apostrophe)
        val lettersOnly = clean.replace("'", "")
        if (lettersOnly.length in 2..4 && lettersOnly.all { it in 'a'..'z' }) {
            for (e in dict.getJianpin(lettersOnly, 12)) {
                val boost = userDict?.getBoost(lettersOnly, e.word) ?: 0
                addCandidate(Candidate(e.word, fullLen, lettersOnly, 2_500_000L + e.freq.toLong() + boost))
            }
        }

        // 5. Prefix multi-syllable matches (e.g. first k tokens of a longer composing buffer)
        if (tokens.size >= 2) {
            for (prefixCount in (tokens.size - 1) downTo 2) {
                val subTokens = tokens.subList(0, prefixCount)
                val subKey = subTokens.joinToString(" ") { it.text }
                val consumed = subTokens.last().end
                for (e in dict.getPhrases(subKey, 6)) {
                    val boost = userDict?.getBoost(subKey, e.word) ?: 0
                    addCandidate(Candidate(e.word, consumed, subKey, 1_500_000L + prefixCount * 100_000L + e.freq.toLong() + boost))
                }
            }
        }

        // 6. Single-character matches for first syllable (or full input if 1 token)
        val firstTok = tokens.first()
        val firstKey = firstTok.text
        val firstConsumed = firstTok.end
        val firstSyllables = if (fuzzyEnabled && firstTok.isComplete) {
            PinyinSyllables.expandFuzzy(firstKey)
        } else {
            listOf(firstKey)
        }
        for ((idx, syl) in firstSyllables.withIndex()) {
            val entries = if (firstTok.isComplete) {
                dict.getChars(syl, if (tokens.size == 1) 40 else 18)
            } else {
                dict.getCharsByPrefix(syl, 20)
            }
            val penalty = if (idx == 0) 0L else 200_000L
            for (e in entries) {
                val boost = userDict?.getBoost(syl, e.word) ?: 0
                val base = if (tokens.size == 1) 3_000_000L else 500_000L
                addCandidate(Candidate(e.word, firstConsumed, syl, base + e.freq.toLong() + boost - penalty))
            }
        }

        // 7. Mixed English candidate (for quick English words like ok/app/wifi without switching mode)
        if (lettersOnly.length >= 2 && englishEngine != null) {
            val enMatches = englishEngine.suggest(lettersOnly, maxResults = 2)
            for (en in enMatches) {
                if (en.equals(lettersOnly, ignoreCase = true)) {
                    addCandidate(Candidate(en, fullLen, "en:$lettersOnly", 1_900_000L, isEnglish = true))
                }
            }
        }

        // Always keep raw letters as last fallback
        addCandidate(Candidate(lettersOnly, fullLen, "raw:$lettersOnly", 1L, isEnglish = true))

        return results.values.sortedByDescending { it.score }.take(maxResults)
    }

    private fun decodeSentence(tokens: List<PinyinSyllables.SegmentToken>, fuzzyEnabled: Boolean): String? {
        val n = tokens.size
        val dp = LongArray(n + 1) { Long.MIN_VALUE / 4 }
        val prev = IntArray(n + 1) { -1 }
        val chosen = arrayOfNulls<String>(n + 1)
        dp[0] = 0L

        for (i in 0 until n) {
            if (dp[i] <= Long.MIN_VALUE / 8) continue
            // Try phrases of length 4 down to 2
            val maxSpan = minOf(4, n - i)
            for (span in maxSpan downTo 2) {
                val key = tokens.subList(i, i + span).joinToString(" ") { it.text }
                val best = dict.getPhrases(key, 1).firstOrNull()
                if (best != null) {
                    val sc = dp[i] + span * 400_000L + best.freq.toLong().coerceAtMost(500_000L)
                    if (sc > dp[i + span]) {
                        dp[i + span] = sc
                        prev[i + span] = i
                        chosen[i + span] = best.word
                    }
                }
            }
            // Try single char
            val tok = tokens[i]
            val bestChar = if (tok.isComplete) {
                dict.getChars(tok.text, 1).firstOrNull()
                    ?: if (fuzzyEnabled) PinyinSyllables.expandFuzzy(tok.text).firstNotNullOfOrNull { dict.getChars(it, 1).firstOrNull() } else null
            } else {
                dict.getCharsByPrefix(tok.text, 1).firstOrNull()
            }
            if (bestChar != null) {
                val sc = dp[i] + 50_000L + (bestChar.freq.toLong() / 10L).coerceAtMost(100_000L)
                if (sc > dp[i + 1]) {
                    dp[i + 1] = sc
                    prev[i + 1] = i
                    chosen[i + 1] = bestChar.word
                }
            }
        }

        if (prev[n] < 0) return null
        val parts = ArrayList<String>()
        var cur = n
        while (cur > 0 && prev[cur] >= 0) {
            parts.add(chosen[cur] ?: return null)
            cur = prev[cur]
        }
        parts.reverse()
        return parts.joinToString("")
    }

    private fun expandPhraseFuzzy(syllables: List<String>): List<String> {
        var acc = listOf("")
        for (s in syllables) {
            val vars = PinyinSyllables.expandFuzzy(s).take(3)
            val next = ArrayList<String>(acc.size * vars.size)
            for (prefix in acc) {
                for (v in vars) {
                    next.add(if (prefix.isEmpty()) v else "$prefix $v")
                }
            }
            acc = next.take(12)
        }
        return acc
    }
}
