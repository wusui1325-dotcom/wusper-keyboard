package com.wusper.keyboard.ime

enum class KeyStyle {
    NORMAL,
    MODIFIER,
    SPACE,
    ENTER,
}

enum class EnterIconMode {
    RETURN,
    SEARCH,
    SEND,
    GO,
    NEXT,
    DONE,
}

sealed interface KeyAction {
    data class CharInput(val text: String) : KeyAction
    data object Backspace : KeyAction
    data object Tab : KeyAction
    data object CapsLock : KeyAction
    data object Shift : KeyAction
    data object Enter : KeyAction
    data object Space : KeyAction
    data object SwitchSymbols1 : KeyAction
    data object SwitchSymbols2 : KeyAction
    data object SwitchLetters : KeyAction
    data object Emoji : KeyAction
    data object SwitchLang : KeyAction
    data object ArrowLeft : KeyAction
    data object ArrowRight : KeyAction
}

data class KeySpec(
    val label: String,
    val action: KeyAction,
    val secondary: String? = null,
    val weight: Float = 1.0f,
    val style: KeyStyle = KeyStyle.NORMAL,
    val iconType: KeyIcon = KeyIcon.NONE,
)

enum class KeyIcon {
    NONE,
    BACKSPACE,
    TAB,
    CAPS_LOCK,
    SHIFT,
    ENTER,
    EMOJI,
    GLOBE,
    ARROW_LEFT,
    ARROW_RIGHT,
}

enum class KeyboardLayer {
    PINYIN,
    ENGLISH,
    SYMBOLS_1,
    SYMBOLS_2,
}

enum class ShiftState {
    OFF,
    ONCE,
    CAPS_LOCK,
}
