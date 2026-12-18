package com.wusper.keyboard.ime

object TabletLayouts {

    private fun ch(label: String, secondary: String? = null, weight: Float = 1.0f): KeySpec =
        KeySpec(label = label, action = KeyAction.CharInput(label), secondary = secondary, weight = weight)

    fun buildRows(layer: KeyboardLayer, shift: ShiftState, isPinyinBase: Boolean): List<List<KeySpec>> {
        return when (layer) {
            KeyboardLayer.PINYIN -> letterRows(isPinyin = true, upper = shift != ShiftState.OFF)
            KeyboardLayer.ENGLISH -> letterRows(isPinyin = false, upper = shift != ShiftState.OFF)
            KeyboardLayer.SYMBOLS_1 -> symbols1Rows(isPinyin = isPinyinBase)
            KeyboardLayer.SYMBOLS_2 -> symbols2Rows(isPinyin = isPinyinBase)
        }
    }

    private fun letterRows(isPinyin: Boolean, upper: Boolean): List<List<KeySpec>> {
        fun k(c: String, sec: String): KeySpec {
            val shown = if (upper && !isPinyin) c.uppercase() else if (upper) c.uppercase() else c
            return ch(shown, sec)
        }

        val row1 = listOf(
            ch("`", "~", 1.0f),
            ch("1", "!", 1.0f),
            ch("2", "@", 1.0f),
            ch("3", "#", 1.0f),
            ch("4", "$", 1.0f),
            ch("5", "%", 1.0f),
            ch("6", "^", 1.0f),
            ch("7", "&", 1.0f),
            ch("8", "*", 1.0f),
            ch("9", "(", 1.0f),
            ch("0", ")", 1.0f),
            KeySpec("", KeyAction.Backspace, weight = 1.38f, style = KeyStyle.MODIFIER, iconType = KeyIcon.BACKSPACE),
        )

        val row2 = listOf(
            KeySpec("", KeyAction.Tab, weight = 1.32f, style = KeyStyle.MODIFIER, iconType = KeyIcon.TAB),
            k("q", "%"),
            k("w", "\\"),
            k("e", "|"),
            k("r", "="),
            k("t", "["),
            k("y", "]"),
            k("u", "<"),
            k("i", ">"),
            k("o", "{"),
            k("p", "}"),
            if (isPinyin) ch("、", "°", 1.06f) else ch("/", "°", 1.06f),
        )

        val row3 = listOf(
            KeySpec("", KeyAction.CapsLock, weight = 1.56f, style = KeyStyle.MODIFIER, iconType = KeyIcon.CAPS_LOCK),
            k("a", "@"),
            k("s", "#"),
            k("d", "$"),
            k("f", "_"),
            k("g", "&"),
            k("h", "-"),
            k("j", "+"),
            k("k", "("),
            k("l", ")"),
            KeySpec("", KeyAction.Enter, weight = 2.22f, style = KeyStyle.ENTER, iconType = KeyIcon.ENTER),
        )

        val row4 = listOf(
            KeySpec("", KeyAction.Shift, weight = 2.16f, style = KeyStyle.MODIFIER, iconType = KeyIcon.SHIFT),
            k("z", "`"),
            k("x", "\""),
            k("c", "'"),
            k("v", ":"),
            k("b", ";"),
            k("n", "!"),
            k("m", "?"),
            if (isPinyin) ch("，", "《") else ch(",", "<"),
            if (isPinyin) ch("。", "》") else ch(".", ">"),
            ch("'", "：", 1.06f),
        )

        val spaceLabel = if (isPinyin) "拼音" else "English"
        val row5 = listOf(
            KeySpec("?123", KeyAction.SwitchSymbols1, weight = 1.15f, style = KeyStyle.MODIFIER),
            KeySpec("", KeyAction.Emoji, weight = 1.0f, style = KeyStyle.MODIFIER, iconType = KeyIcon.EMOJI),
            KeySpec("", KeyAction.SwitchLang, weight = 1.0f, style = KeyStyle.MODIFIER, iconType = KeyIcon.GLOBE),
            KeySpec(spaceLabel, KeyAction.Space, weight = 7.20f, style = KeyStyle.SPACE),
            KeySpec("", KeyAction.ArrowLeft, weight = 1.0f, style = KeyStyle.MODIFIER, iconType = KeyIcon.ARROW_LEFT),
            KeySpec("", KeyAction.ArrowRight, weight = 1.0f, style = KeyStyle.MODIFIER, iconType = KeyIcon.ARROW_RIGHT),
            KeySpec("?123", KeyAction.SwitchSymbols1, weight = 1.15f, style = KeyStyle.MODIFIER),
        )

        return listOf(row1, row2, row3, row4, row5)
    }

    private fun symbols1Rows(isPinyin: Boolean): List<List<KeySpec>> {
        val row1 = listOf(
            ch("~"), ch("1"), ch("2"), ch("3"), ch("4"), ch("5"), ch("6"), ch("7"), ch("8"), ch("9"), ch("0"),
            KeySpec("", KeyAction.Backspace, weight = 1.38f, style = KeyStyle.MODIFIER, iconType = KeyIcon.BACKSPACE),
        )
        val row2 = listOf(
            KeySpec("", KeyAction.Tab, weight = 1.32f, style = KeyStyle.MODIFIER, iconType = KeyIcon.TAB),
            ch("@"), ch("#"), ch("$"), ch("%"), ch("&"), ch("-"), ch("+"), ch("("), ch(")"), ch("/"), ch("\\", null, 1.06f),
        )
        val row3 = listOf(
            KeySpec("=\\<", KeyAction.SwitchSymbols2, weight = 1.56f, style = KeyStyle.MODIFIER),
            ch("*"), ch("\""), ch("'"), ch(":"), ch(";"), ch("!"), ch("?"), ch("_"), ch("="),
            KeySpec("", KeyAction.Enter, weight = 2.22f, style = KeyStyle.ENTER, iconType = KeyIcon.ENTER),
        )
        val row4 = if (isPinyin) {
            listOf(
                KeySpec("=\\<", KeyAction.SwitchSymbols2, weight = 2.16f, style = KeyStyle.MODIFIER),
                ch("「"), ch("」"), ch("『"), ch("』"), ch("《"), ch("》"), ch("（"), ch("）"), ch("，"), ch("。"), ch("……", null, 1.06f),
            )
        } else {
            listOf(
                KeySpec("=\\<", KeyAction.SwitchSymbols2, weight = 2.16f, style = KeyStyle.MODIFIER),
                ch("["), ch("]"), ch("{"), ch("}"), ch("<"), ch(">"), ch("^"), ch("|"), ch(","), ch("."), ch("...", null, 1.06f),
            )
        }
        val row5 = listOf(
            KeySpec("ABC", KeyAction.SwitchLetters, weight = 1.15f, style = KeyStyle.MODIFIER),
            KeySpec("", KeyAction.Emoji, weight = 1.0f, style = KeyStyle.MODIFIER, iconType = KeyIcon.EMOJI),
            KeySpec("", KeyAction.SwitchLang, weight = 1.0f, style = KeyStyle.MODIFIER, iconType = KeyIcon.GLOBE),
            KeySpec(if (isPinyin) "拼音" else "English", KeyAction.Space, weight = 7.20f, style = KeyStyle.SPACE),
            KeySpec("", KeyAction.ArrowLeft, weight = 1.0f, style = KeyStyle.MODIFIER, iconType = KeyIcon.ARROW_LEFT),
            KeySpec("", KeyAction.ArrowRight, weight = 1.0f, style = KeyStyle.MODIFIER, iconType = KeyIcon.ARROW_RIGHT),
            KeySpec("ABC", KeyAction.SwitchLetters, weight = 1.15f, style = KeyStyle.MODIFIER),
        )
        return listOf(row1, row2, row3, row4, row5)
    }

    private fun symbols2Rows(isPinyin: Boolean): List<List<KeySpec>> {
        val row1 = listOf(
            ch("`"), ch("①"), ch("②"), ch("③"), ch("④"), ch("⑤"), ch("⑥"), ch("⑦"), ch("⑧"), ch("⑨"), ch("⑩"),
            KeySpec("", KeyAction.Backspace, weight = 1.38f, style = KeyStyle.MODIFIER, iconType = KeyIcon.BACKSPACE),
        )
        val row2 = listOf(
            KeySpec("", KeyAction.Tab, weight = 1.32f, style = KeyStyle.MODIFIER, iconType = KeyIcon.TAB),
            ch("£"), ch("€"), ch("¥"), ch("¢"), ch("©"), ch("®"), ch("™"), ch("°"), ch("•"), ch("§"), ch("¶", null, 1.06f),
        )
        val row3 = listOf(
            KeySpec("?123", KeyAction.SwitchSymbols1, weight = 1.56f, style = KeyStyle.MODIFIER),
            ch("±"), ch("×"), ch("÷"), ch("≈"), ch("≠"), ch("≤"), ch("≥"), ch("√"), ch("∞"),
            KeySpec("", KeyAction.Enter, weight = 2.22f, style = KeyStyle.ENTER, iconType = KeyIcon.ENTER),
        )
        val row4 = listOf(
            KeySpec("?123", KeyAction.SwitchSymbols1, weight = 2.16f, style = KeyStyle.MODIFIER),
            ch("←"), ch("↑"), ch("↓"), ch("→"), ch("—"), ch("～"), ch("·"), ch("★"), ch("✓"), ch("✗"), ch("※", null, 1.06f),
        )
        val row5 = listOf(
            KeySpec("ABC", KeyAction.SwitchLetters, weight = 1.15f, style = KeyStyle.MODIFIER),
            KeySpec("", KeyAction.Emoji, weight = 1.0f, style = KeyStyle.MODIFIER, iconType = KeyIcon.EMOJI),
            KeySpec("", KeyAction.SwitchLang, weight = 1.0f, style = KeyStyle.MODIFIER, iconType = KeyIcon.GLOBE),
            KeySpec(if (isPinyin) "拼音" else "English", KeyAction.Space, weight = 7.20f, style = KeyStyle.SPACE),
            KeySpec("", KeyAction.ArrowLeft, weight = 1.0f, style = KeyStyle.MODIFIER, iconType = KeyIcon.ARROW_LEFT),
            KeySpec("", KeyAction.ArrowRight, weight = 1.0f, style = KeyStyle.MODIFIER, iconType = KeyIcon.ARROW_RIGHT),
            KeySpec("ABC", KeyAction.SwitchLetters, weight = 1.15f, style = KeyStyle.MODIFIER),
        )
        return listOf(row1, row2, row3, row4, row5)
    }
}
