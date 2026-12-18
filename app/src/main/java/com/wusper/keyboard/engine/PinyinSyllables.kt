package com.wusper.keyboard.engine

object PinyinSyllables {
    val ALL: Set<String> = setOf(
        "a", "ai", "an", "ang", "ao",
        "ba", "bai", "ban", "bang", "bao", "bei", "ben", "beng", "bi", "bian", "biao", "bie", "bin", "bing", "bo", "bu",
        "ca", "cai", "can", "cang", "cao", "ce", "cen", "ceng", "cha", "chai", "chan", "chang", "chao", "che", "chen",
        "cheng", "chi", "chong", "chou", "chu", "chua", "chuai", "chuan", "chuang", "chui", "chun", "chuo", "ci", "cong", "cou", "cu", "cuan", "cui", "cun", "cuo",
        "da", "dai", "dan", "dang", "dao", "de", "dei", "den", "deng", "di", "dia", "dian", "diao", "die", "ding", "diu", "dong", "dou", "du", "duan", "dui", "dun", "duo",
        "e", "ei", "en", "eng", "er",
        "fa", "fan", "fang", "fei", "fen", "feng", "fiao", "fo", "fou", "fu",
        "ga", "gai", "gan", "gang", "gao", "ge", "gei", "gen", "geng", "gong", "gou", "gu", "gua", "guai", "guan", "guang", "gui", "gun", "guo",
        "ha", "hai", "han", "hang", "hao", "he", "hei", "hen", "heng", "hm", "hng", "hong", "hou", "hu", "hua", "huai", "huan", "huang", "hui", "hun", "huo",
        "ji", "jia", "jian", "jiang", "jiao", "jie", "jin", "jing", "jiong", "jiu", "ju", "juan", "jue", "jun",
        "ka", "kai", "kan", "kang", "kao", "ke", "kei", "ken", "keng", "kong", "kou", "ku", "kua", "kuai", "kuan", "kuang", "kui", "kun", "kuo",
        "la", "lai", "lan", "lang", "lao", "le", "lei", "leng", "li", "lia", "lian", "liang", "liao", "lie", "lin", "ling", "liu", "lo", "long", "lou", "lu", "luan", "lue", "lun", "luo", "lv", "lve",
        "m", "ma", "mai", "man", "mang", "mao", "me", "mei", "men", "meng", "mi", "mian", "miao", "mie", "min", "ming", "miu", "mo", "mou", "mu",
        "n", "na", "nai", "nan", "nang", "nao", "ne", "nei", "nen", "neng", "ng", "ni", "nian", "niang", "niao", "nie", "nin", "ning", "niu", "nong", "nou", "nu", "nuan", "nue", "nun", "nuo", "nv", "nve",
        "o", "ou",
        "pa", "pai", "pan", "pang", "pao", "pei", "pen", "peng", "pi", "pian", "piao", "pie", "pin", "ping", "po", "pou", "pu",
        "qi", "qia", "qian", "qiang", "qiao", "qie", "qin", "qing", "qiong", "qiu", "qu", "quan", "que", "qun",
        "ran", "rang", "rao", "re", "ren", "reng", "ri", "rong", "rou", "ru", "rua", "ruan", "rui", "run", "ruo",
        "sa", "sai", "san", "sang", "sao", "se", "sen", "seng", "sha", "shai", "shan", "shang", "shao", "she", "shei",
        "shen", "sheng", "shi", "shou", "shu", "shua", "shuai", "shuan", "shuang", "shui", "shun", "shuo", "si", "song", "sou", "su", "suan", "sui", "sun", "suo",
        "ta", "tai", "tan", "tang", "tao", "te", "tei", "teng", "ti", "tian", "tiao", "tie", "ting", "tong", "tou", "tu", "tuan", "tui", "tun", "tuo",
        "wa", "wai", "wan", "wang", "wei", "wen", "weng", "wo", "wu",
        "xi", "xia", "xian", "xiang", "xiao", "xie", "xin", "xing", "xiong", "xiu", "xu", "xuan", "xue", "xun",
        "ya", "yan", "yang", "yao", "ye", "yi", "yin", "ying", "yo", "yong", "you", "yu", "yuan", "yue", "yun",
        "za", "zai", "zan", "zang", "zao", "ze", "zei", "zen", "zeng", "zha", "zhai", "zhan", "zhang", "zhao", "zhe", "zhei",
        "zhen", "zheng", "zhi", "zhong", "zhou", "zhu", "zhua", "zhuai", "zhuan", "zhuang", "zhui", "zhun", "zhuo", "zi", "zong", "zou", "zu", "zuan", "zui", "zun", "zuo",
    )

    val PREFIXES: Set<String> = buildSet {
        for (s in ALL) {
            for (i in 1..s.length) {
                add(s.substring(0, i))
            }
        }
    }

    data class SegmentToken(
        val text: String,
        val start: Int,
        val end: Int,
        val isComplete: Boolean,
    )

    /**
     * Segments raw pinyin input (possibly containing explicit `'` separators) into syllables
     * using dynamic programming favoring fewer, longer valid syllables.
     */
    fun segment(rawInput: String): List<SegmentToken> {
        val clean = rawInput.lowercase()
        if (clean.isEmpty()) return emptyList()

        val result = mutableListOf<SegmentToken>()
        var idx = 0
        while (idx < clean.length) {
            if (clean[idx] == '\'') {
                idx++
                continue
            }
            var endBlock = idx
            while (endBlock < clean.length && clean[endBlock] != '\'') {
                endBlock++
            }
            val block = clean.substring(idx, endBlock)
            result.addAll(segmentBlock(block, idx))
            idx = endBlock
        }
        return result
    }

    private fun segmentBlock(block: String, baseOffset: Int): List<SegmentToken> {
        val n = block.length
        if (n == 0) return emptyList()

        // dp[i] = best score to cover block[0 until i] (higher is better)
        val dp = IntArray(n + 1) { Int.MIN_VALUE / 2 }
        val prev = IntArray(n + 1) { -1 }
        val comp = BooleanArray(n + 1)
        dp[0] = 0

        for (i in 0 until n) {
            if (dp[i] <= Int.MIN_VALUE / 4) continue
            val maxLen = minOf(6, n - i)
            var matchedAny = false
            for (len in maxLen downTo 1) {
                val sub = block.substring(i, i + len)
                if (sub in ALL) {
                    matchedAny = true
                    // Prefer longer complete syllables, penalize splitting into single letters
                    val score = dp[i] + len * 12 - 5
                    if (score > dp[i + len]) {
                        dp[i + len] = score
                        prev[i + len] = i
                        comp[i + len] = true
                    }
                } else if (i + len == n && sub in PREFIXES) {
                    // Partial syllable at the very end of input
                    val score = dp[i] + len * 6 - 10
                    if (score > dp[i + len]) {
                        dp[i + len] = score
                        prev[i + len] = i
                        comp[i + len] = false
                    }
                }
            }
            if (!matchedAny) {
                // Allow single-letter initial (Jianpin) or unknown char fallback
                val score = dp[i] - 18
                if (score > dp[i + 1]) {
                    dp[i + 1] = score
                    prev[i + 1] = i
                    comp[i + 1] = false
                }
            }
        }

        val tokens = ArrayList<SegmentToken>()
        var cur = n
        while (cur > 0 && prev[cur] >= 0) {
            val p = prev[cur]
            tokens.add(SegmentToken(block.substring(p, cur), baseOffset + p, baseOffset + cur, comp[cur]))
            cur = p
        }
        tokens.reverse()
        return tokens
    }

    fun formatDisplay(tokens: List<SegmentToken>): String =
        tokens.joinToString("'") { it.text }

    fun expandFuzzy(syllable: String): List<String> {
        val out = LinkedHashSet<String>()
        out.add(syllable)

        fun addVariants(s: String) {
            out.add(s)
            // Initial pairs
            when {
                s.startsWith("zh") -> out.add("z" + s.substring(2))
                s.startsWith("z") -> out.add("zh" + s.substring(1))
                s.startsWith("ch") -> out.add("c" + s.substring(2))
                s.startsWith("c") -> out.add("ch" + s.substring(1))
                s.startsWith("sh") -> out.add("s" + s.substring(2))
                s.startsWith("s") -> out.add("sh" + s.substring(1))
                s.startsWith("n") -> out.add("l" + s.substring(1))
                s.startsWith("l") -> out.add("n" + s.substring(1))
                s.startsWith("f") -> out.add("h" + s.substring(1))
                s.startsWith("h") -> out.add("f" + s.substring(1))
            }
        }

        addVariants(syllable)
        val snapshot = out.toList()
        for (v in snapshot) {
            when {
                v.endsWith("ang") -> out.add(v.dropLast(1))
                v.endsWith("an") -> out.add(v + "g")
                v.endsWith("eng") -> out.add(v.dropLast(1))
                v.endsWith("en") -> out.add(v + "g")
                v.endsWith("ing") -> out.add(v.dropLast(1))
                v.endsWith("in") -> out.add(v + "g")
            }
        }
        return out.filter { it in ALL }
    }
}
