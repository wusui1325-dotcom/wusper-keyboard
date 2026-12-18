package com.wusper.keyboard.data

import android.content.Context
import android.content.SharedPreferences

enum class ThemeMode(val key: String, val label: String) {
    SYSTEM("system", "跟隨系統"),
    LIGHT("light", "淺色"),
    DARK("dark", "深色");

    companion object {
        fun fromKey(k: String?): ThemeMode = entries.firstOrNull { it.key == k } ?: SYSTEM
    }
}

class KeyboardPrefs(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var borderlessMode: Boolean
        get() = prefs.getBoolean("borderless_mode", true)
        set(v) = prefs.edit().putBoolean("borderless_mode", v).apply()

    var splitMode: Boolean
        get() = prefs.getBoolean("split_mode", false)
        set(v) = prefs.edit().putBoolean("split_mode", v).apply()

    var simplifiedOutput: Boolean
        get() = prefs.getBoolean("simplified_output", false)
        set(v) = prefs.edit().putBoolean("simplified_output", v).apply()

    var nextWordPrediction: Boolean
        get() = prefs.getBoolean("next_word_prediction", true)
        set(v) = prefs.edit().putBoolean("next_word_prediction", v).apply()

    var themeMode: ThemeMode
        get() = ThemeMode.fromKey(prefs.getString("theme_mode", ThemeMode.SYSTEM.key))
        set(v) = prefs.edit().putString("theme_mode", v.key).apply()

    var keyboardHeightScale: Float
        get() = prefs.getFloat("height_scale", 1.0f).coerceIn(0.80f, 1.25f)
        set(v) = prefs.edit().putFloat("height_scale", v.coerceIn(0.80f, 1.25f)).apply()

    var horizontalPaddingDp: Int
        get() = prefs.getInt("horiz_padding_dp", 8).coerceIn(0, 48)
        set(v) = prefs.edit().putInt("horiz_padding_dp", v.coerceIn(0, 48)).apply()

    var swipeUpSymbol: Boolean
        get() = prefs.getBoolean("swipe_up_symbol", true)
        set(v) = prefs.edit().putBoolean("swipe_up_symbol", v).apply()

    var longPressSymbol: Boolean
        get() = prefs.getBoolean("long_press_symbol", true)
        set(v) = prefs.edit().putBoolean("long_press_symbol", v).apply()

    var spacebarCursorControl: Boolean
        get() = prefs.getBoolean("spacebar_cursor", true)
        set(v) = prefs.edit().putBoolean("spacebar_cursor", v).apply()

    var backspaceSwipeDelete: Boolean
        get() = prefs.getBoolean("backspace_swipe_delete", true)
        set(v) = prefs.edit().putBoolean("backspace_swipe_delete", v).apply()

    var fuzzyPinyin: Boolean
        get() = prefs.getBoolean("fuzzy_pinyin", false)
        set(v) = prefs.edit().putBoolean("fuzzy_pinyin", v).apply()

    var autoPairBrackets: Boolean
        get() = prefs.getBoolean("auto_pair_brackets", true)
        set(v) = prefs.edit().putBoolean("auto_pair_brackets", v).apply()

    var autoCapEnglish: Boolean
        get() = prefs.getBoolean("auto_cap_english", true)
        set(v) = prefs.edit().putBoolean("auto_cap_english", v).apply()

    var doubleSpacePeriod: Boolean
        get() = prefs.getBoolean("double_space_period", true)
        set(v) = prefs.edit().putBoolean("double_space_period", v).apply()

    var hapticFeedback: Boolean
        get() = prefs.getBoolean("haptic_feedback", true)
        set(v) = prefs.edit().putBoolean("haptic_feedback", v).apply()

    var keyPopupPreview: Boolean
        get() = prefs.getBoolean("key_popup_preview", true)
        set(v) = prefs.edit().putBoolean("key_popup_preview", v).apply()

    var showSecondaryHint: Boolean
        get() = prefs.getBoolean("show_secondary_hint", true)
        set(v) = prefs.edit().putBoolean("show_secondary_hint", v).apply()

    var userDictionaryLearning: Boolean
        get() = prefs.getBoolean("user_dict_learning", true)
        set(v) = prefs.edit().putBoolean("user_dict_learning", v).apply()

    var lastModeEnglish: Boolean
        get() = prefs.getBoolean("last_mode_english", false)
        set(v) = prefs.edit().putBoolean("last_mode_english", v).apply()

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    companion object {
        const val PREFS_NAME = "wusper_keyboard_prefs"
    }
}
