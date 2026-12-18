package com.wusper.keyboard

import com.wusper.keyboard.engine.EnglishDictionary
import com.wusper.keyboard.engine.EnglishEngine
import com.wusper.keyboard.engine.NextWordPredictor
import com.wusper.keyboard.engine.PinyinDictionary
import com.wusper.keyboard.engine.PinyinEngine
import com.wusper.keyboard.engine.PinyinSyllables
import com.wusper.keyboard.engine.TradSimpConverter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream

class PinyinEngineTest {

    private lateinit var pinyinDict: PinyinDictionary
    private lateinit var englishDict: EnglishDictionary
    private lateinit var pinyinEngine: PinyinEngine
    private lateinit var englishEngine: EnglishEngine

    @Before
    fun setup() {
        val charsData = """
            ni	你	500000
            hao	好	500000
            xiang	香	300000
            gang	港	300000
            xi	西	250000
            an	安	250000
            xian	先	280000
            zhi	知	300000
            zi	字	280000
            dao	道	300000
            zhong	中	400000
            wen	文	350000
        """.trimIndent()

        val phrasesData = """
            ni hao	你好	900000
            xiang gang	香港	800000
            xi an	西安	700000
            zhong wen	中文	750000
            zhi dao	知道	650000
        """.trimIndent()

        val enData = """
            hello	500000
            help	400000
            world	450000
            keyboard	200000
        """.trimIndent()

        pinyinDict = PinyinDictionary()
        pinyinDict.loadFromStreams(
            ByteArrayInputStream(charsData.toByteArray()),
            ByteArrayInputStream(phrasesData.toByteArray()),
        )
        englishDict = EnglishDictionary()
        englishDict.loadFromStream(ByteArrayInputStream(enData.toByteArray()))
        englishEngine = EnglishEngine(englishDict)
        pinyinEngine = PinyinEngine(pinyinDict, englishEngine)
    }

    @Test
    fun testSegmentationBasicAndApostrophe() {
        val seg1 = PinyinSyllables.segment("nihao")
        assertEquals(listOf("ni", "hao"), seg1.map { it.text })

        val seg2 = PinyinSyllables.segment("xi'an")
        assertEquals(listOf("xi", "an"), seg2.map { it.text })

        val seg3 = PinyinSyllables.segment("xianggang")
        assertEquals(listOf("xiang", "gang"), seg3.map { it.text })
    }

    @Test
    fun testPhraseAndSentenceDecoding() {
        val cands = pinyinEngine.query("nihao")
        assertTrue(cands.isNotEmpty())
        assertEquals("你好", cands.first().text)

        val xian = pinyinEngine.query("xi'an")
        assertEquals("西安", xian.first().text)

        val sentence = pinyinEngine.query("nihaoxianggang")
        assertTrue(sentence.any { it.text == "你好香港" })
    }

    @Test
    fun testJianpinAbbreviation() {
        val cands = pinyinEngine.query("nh")
        assertTrue(cands.any { it.text == "你好" })
    }

    @Test
    fun testFuzzyPinyin() {
        val cands = pinyinEngine.query("zidao", fuzzyEnabled = true)
        assertTrue(cands.any { it.text == "知道" })
    }

    @Test
    fun testEnglishSuggestions() {
        val words = englishEngine.suggest("hel")
        assertTrue(words.contains("hello"))
        assertTrue(words.contains("help"))

        val cap = englishEngine.suggest("Hel")
        assertTrue(cap.contains("Hello"))
    }

    @Test
    fun testTradSimpAndNextWordPredictor() {
        val conv = TradSimpConverter()
        conv.loadFromStream(ByteArrayInputStream("繁\t繁\n體\t体\n鍵\t键\n盤\t盘\n".toByteArray()))
        assertEquals("繁体键盘", conv.toSimplified("繁體鍵盤"))

        val pred = NextWordPredictor()
        pred.loadFromStream(ByteArrayInputStream("你好\t嗎,請問,謝謝\n".toByteArray()))
        val nexts = pred.predict("你好")
        assertEquals(listOf("嗎", "請問", "謝謝"), nexts)
    }
}
