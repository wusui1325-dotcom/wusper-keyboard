package com.wusper.keyboard.ime

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.Configuration
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.LinearLayout
import com.wusper.keyboard.data.ClipboardStore
import com.wusper.keyboard.data.KeyboardPrefs
import com.wusper.keyboard.data.SnippetStore
import com.wusper.keyboard.data.ThemeMode
import com.wusper.keyboard.data.UserDictStore
import com.wusper.keyboard.engine.Candidate
import com.wusper.keyboard.engine.EnglishDictionary
import com.wusper.keyboard.engine.EnglishEngine
import com.wusper.keyboard.engine.NextWordPredictor
import com.wusper.keyboard.engine.PinyinDictionary
import com.wusper.keyboard.engine.PinyinEngine
import com.wusper.keyboard.engine.PinyinSyllables
import com.wusper.keyboard.engine.TradSimpConverter
import com.wusper.keyboard.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class WusperImeService : InputMethodService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var prefs: KeyboardPrefs
    private lateinit var clipboardStore: ClipboardStore
    private lateinit var snippetStore: SnippetStore
    private lateinit var userDictStore: UserDictStore

    private val pinyinDict = PinyinDictionary()
    private val englishDict = EnglishDictionary()
    private val tradSimpConverter = TradSimpConverter()
    private lateinit var nextWordPredictor: NextWordPredictor
    private lateinit var englishEngine: EnglishEngine
    private lateinit var pinyinEngine: PinyinEngine

    private var rootLayout: LinearLayout? = null
    private var toolbarView: ToolbarAndCandidateView? = null
    private var keyboardView: KeyboardCanvasView? = null
    private var overlayHost: OverlayPanelHost? = null

    private var currentLayer: KeyboardLayer = KeyboardLayer.PINYIN
    private var isPinyinBase: Boolean = true
    private var shiftState: ShiftState = ShiftState.OFF
    private var activeOverlay: OverlayPanelType = OverlayPanelType.NONE
    private var selectModeActive: Boolean = false

    private val composingBuffer = StringBuilder()
    private var currentCandidates: List<Candidate> = emptyList()
    private var lastCommittedChinese: String? = null
    private var lastDeletedWord: String? = null
    private var lastSpaceTimeMs: Long = 0L

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return@OnPrimaryClipChangedListener
        val clip = cm.primaryClip ?: return@OnPrimaryClipChangedListener
        if (clip.itemCount > 0) {
            val text = clip.getItemAt(0).coerceToText(this)?.toString()
            if (!text.isNullOrBlank()) {
                clipboardStore.addClip(text)
            }
        }
    }

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        applyPrefsToViews()
    }

    override fun onCreate() {
        super.onCreate()
        prefs = KeyboardPrefs(this)
        clipboardStore = ClipboardStore(this)
        snippetStore = SnippetStore(this)
        userDictStore = UserDictStore(this)
        nextWordPredictor = NextWordPredictor(userDictStore)
        englishEngine = EnglishEngine(englishDict, userDictStore)
        pinyinEngine = PinyinEngine(pinyinDict, englishEngine, userDictStore)

        isPinyinBase = !prefs.lastModeEnglish
        currentLayer = if (isPinyinBase) KeyboardLayer.PINYIN else KeyboardLayer.ENGLISH

        prefs.registerListener(prefsListener)
        runCatching {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.addPrimaryClipChangedListener(clipListener)
        }

        serviceScope.launch(Dispatchers.IO) {
            runCatching { pinyinDict.loadFromAssets(applicationContext) }
            runCatching { englishDict.loadFromAssets(applicationContext) }
            runCatching { tradSimpConverter.loadFromAssets(applicationContext) }
            runCatching { nextWordPredictor.loadFromAssets(applicationContext) }
            withContext(Dispatchers.Main) {
                if (composingBuffer.isNotEmpty()) {
                    refreshCandidates()
                }
            }
        }
    }

    override fun onDestroy() {
        prefs.unregisterListener(prefsListener)
        runCatching {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.removePrimaryClipChangedListener(clipListener)
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onCreateInputView(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }

        val toolbar = ToolbarAndCandidateView(this).apply {
            listener = object : ToolbarAndCandidateView.Listener {
                override fun onToolbarTool(tool: ToolbarTool) = handleToolbarTool(tool)
                override fun onCandidateClick(candidate: Candidate) = commitPinyinCandidate(candidate)
                override fun onEnglishSuggestionClick(word: String) = commitEnglishSuggestion(word)
                override fun onNextWordClick(word: String) = commitNextWordPrediction(word)
                override fun onExpandCandidates() = toggleOverlay(OverlayPanelType.EXPANDED_CANDIDATES)
                override fun onUndoSwipeDelete() {
                    val text = lastDeletedWord
                    if (!text.isNullOrEmpty()) {
                        currentInputConnection?.commitText(text, 1)
                        lastDeletedWord = null
                    }
                    toolbarView?.showIdleToolbar()
                }

                override fun onDismissUndo() {
                    lastDeletedWord = null
                    toolbarView?.showIdleToolbar()
                }
            }
        }

        val kbd = KeyboardCanvasView(this).apply {
            listener = object : KeyboardCanvasView.Listener {
                override fun onKeyAction(action: KeyAction) = handleKeyAction(action)
                override fun onSecondarySymbol(symbol: String) = handleDirectSymbol(symbol)
                override fun onSpacebarCursorMove(deltaSteps: Int) = moveCursorBy(deltaSteps)
                override fun onBackspaceSwipeDelete() = handleBackspaceSwipeDelete()
                override fun onGlobeLongPress() {
                    val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                    imm?.showInputMethodPicker()
                }
            }
        }

        val overlay = OverlayPanelHost(this, prefs, clipboardStore, snippetStore).apply {
            listener = object : OverlayPanelHost.Listener {
                override fun onClosePanel() = closeOverlay()
                override fun onInsertText(text: String) = commitRawText(text)
                override fun onCandidatePick(candidate: Candidate) {
                    commitPinyinCandidate(candidate)
                    if (composingBuffer.isEmpty()) closeOverlay()
                }

                override fun onTextEditCommand(cmd: OverlayPanelHost.TextEditCmd) = handleTextEditCommand(cmd)
                override fun onPrefsChanged() = applyPrefsToViews()
                override fun onOpenFullSettings() {
                    closeOverlay()
                    val intent = Intent(this@WusperImeService, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    startActivity(intent)
                }
            }
        }

        root.addView(toolbar)
        root.addView(kbd)
        root.addView(overlay)

        rootLayout = root
        toolbarView = toolbar
        keyboardView = kbd
        overlayHost = overlay

        applyPrefsToViews()
        refreshKeyboardLayout()
        return root
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        clearComposing()
        lastCommittedChinese = null
        closeOverlay()
        applyPrefsToViews()

        keyboardView?.enterIconMode = resolveEnterIcon(info)

        if (!isPinyinBase && prefs.autoCapEnglish) {
            updateAutoCap()
        } else if (shiftState == ShiftState.ONCE) {
            shiftState = ShiftState.OFF
        }
        refreshKeyboardLayout()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        clearComposing()
        lastCommittedChinese = null
        closeOverlay()
        super.onFinishInputView(finishingInput)
    }

    private fun resolveEnterIcon(info: EditorInfo?): EnterIconMode {
        val action = info?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
        return when (action) {
            EditorInfo.IME_ACTION_SEARCH -> EnterIconMode.SEARCH
            EditorInfo.IME_ACTION_SEND -> EnterIconMode.SEND
            EditorInfo.IME_ACTION_GO -> EnterIconMode.GO
            EditorInfo.IME_ACTION_NEXT -> EnterIconMode.NEXT
            EditorInfo.IME_ACTION_DONE -> EnterIconMode.DONE
            else -> EnterIconMode.RETURN
        }
    }

    private fun resolvePalette(): KeyboardPalette {
        val night = when (prefs.themeMode) {
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
            ThemeMode.SYSTEM -> (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        }
        return if (night) KeyboardPalette.DARK else KeyboardPalette.LIGHT
    }

    private fun applyPrefsToViews() {
        val p = resolvePalette()
        rootLayout?.setBackgroundColor(p.background)
        toolbarView?.applyPalette(p)
        toolbarView?.updateLanguageIndicator(!isPinyinBase, prefs.simplifiedOutput)
        overlayHost?.applyPalette(p)
        keyboardView?.apply {
            palette = p
            borderless = prefs.borderlessMode
            splitMode = prefs.splitMode
            showSecondaryHint = prefs.showSecondaryHint
            swipeUpSymbolEnabled = prefs.swipeUpSymbol
            longPressSymbolEnabled = prefs.longPressSymbol
            spacebarCursorEnabled = prefs.spacebarCursorControl
            backspaceSwipeDeleteEnabled = prefs.backspaceSwipeDelete
            hapticEnabled = prefs.hapticFeedback
            keyPopupEnabled = prefs.keyPopupPreview
            horizontalPaddingDp = prefs.horizontalPaddingDp
            heightScale = prefs.keyboardHeightScale
        }
    }

    private fun refreshKeyboardLayout() {
        val kbd = keyboardView ?: return
        kbd.shiftState = shiftState
        kbd.setLayoutRows(TabletLayouts.buildRows(currentLayer, shiftState, isPinyinBase))
        toolbarView?.updateLanguageIndicator(!isPinyinBase, prefs.simplifiedOutput)
    }

    private fun handleToolbarTool(tool: ToolbarTool) {
        when (tool) {
            ToolbarTool.QUICK_MENU -> toggleOverlay(OverlayPanelType.QUICK_MENU)
            ToolbarTool.EMOJI -> toggleOverlay(OverlayPanelType.EMOJI)
            ToolbarTool.SNIPPETS -> toggleOverlay(OverlayPanelType.SNIPPETS)
            ToolbarTool.CLIPBOARD -> toggleOverlay(OverlayPanelType.CLIPBOARD)
            ToolbarTool.TEXT_EDIT -> toggleOverlay(OverlayPanelType.TEXT_EDIT)
            ToolbarTool.BORDERLESS_TOGGLE -> {
                prefs.borderlessMode = !prefs.borderlessMode
                applyPrefsToViews()
            }
            ToolbarTool.LANG_TOGGLE -> switchLanguage()
            ToolbarTool.VOICE -> triggerVoiceIme()
        }
    }

    private fun triggerVoiceIme() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val switched = switchToNextInputMethod(false)
            if (!switched) {
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.showInputMethodPicker()
            }
        } else {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showInputMethodPicker()
        }
    }

    private fun toggleOverlay(type: OverlayPanelType) {
        if (activeOverlay == type) {
            closeOverlay()
            return
        }
        activeOverlay = type
        val kbd = keyboardView ?: return
        val h = kbd.height.takeIf { it > 0 } ?: 560
        kbd.visibility = View.GONE
        overlayHost?.showPanel(type, h, currentCandidates)
    }

    private fun closeOverlay() {
        activeOverlay = OverlayPanelType.NONE
        selectModeActive = false
        overlayHost?.visibility = View.GONE
        keyboardView?.visibility = View.VISIBLE
    }

    private fun switchLanguage() {
        commitComposingRaw()
        lastCommittedChinese = null
        isPinyinBase = !isPinyinBase
        prefs.lastModeEnglish = !isPinyinBase
        currentLayer = if (isPinyinBase) KeyboardLayer.PINYIN else KeyboardLayer.ENGLISH
        shiftState = ShiftState.OFF
        if (!isPinyinBase && prefs.autoCapEnglish) updateAutoCap()
        refreshKeyboardLayout()
    }

    private fun handleKeyAction(action: KeyAction) {
        lastDeletedWord = null
        when (action) {
            is KeyAction.CharInput -> handleCharInput(action.text)
            KeyAction.Backspace -> handleBackspace()
            KeyAction.Tab -> {
                commitComposingRaw()
                currentInputConnection?.commitText("\t", 1)
            }
            KeyAction.CapsLock -> {
                shiftState = if (shiftState == ShiftState.CAPS_LOCK) ShiftState.OFF else ShiftState.CAPS_LOCK
                refreshKeyboardLayout()
            }
            KeyAction.Shift -> {
                shiftState = when (shiftState) {
                    ShiftState.OFF -> ShiftState.ONCE
                    ShiftState.ONCE -> ShiftState.CAPS_LOCK
                    ShiftState.CAPS_LOCK -> ShiftState.OFF
                }
                refreshKeyboardLayout()
            }
            KeyAction.Enter -> handleEnter()
            KeyAction.Space -> handleSpace()
            KeyAction.SwitchSymbols1 -> {
                commitComposingRaw()
                currentLayer = KeyboardLayer.SYMBOLS_1
                refreshKeyboardLayout()
            }
            KeyAction.SwitchSymbols2 -> {
                currentLayer = KeyboardLayer.SYMBOLS_2
                refreshKeyboardLayout()
            }
            KeyAction.SwitchLetters -> {
                currentLayer = if (isPinyinBase) KeyboardLayer.PINYIN else KeyboardLayer.ENGLISH
                refreshKeyboardLayout()
            }
            KeyAction.Emoji -> toggleOverlay(OverlayPanelType.EMOJI)
            KeyAction.SwitchLang -> switchLanguage()
            KeyAction.ArrowLeft -> sendKeyDownUp(KeyEvent.KEYCODE_DPAD_LEFT)
            KeyAction.ArrowRight -> sendKeyDownUp(KeyEvent.KEYCODE_DPAD_RIGHT)
        }
    }

    private fun handleCharInput(text: String) {
        val ic = currentInputConnection ?: return

        if (currentLayer == KeyboardLayer.PINYIN) {
            val isLowerAscii = text.length == 1 && text[0] in 'a'..'z'
            val isUpperAscii = text.length == 1 && text[0] in 'A'..'Z'
            val isSeparator = text == "'" && composingBuffer.isNotEmpty()

            if (isLowerAscii || isSeparator) {
                composingBuffer.append(text)
                refreshCandidates()
                return
            }
            if (isUpperAscii) {
                if (composingBuffer.isNotEmpty()) commitTopCandidateOrRaw()
                ic.commitText(text, 1)
                lastCommittedChinese = null
                toolbarView?.showIdleToolbar()
                if (shiftState == ShiftState.ONCE) {
                    shiftState = ShiftState.OFF
                    refreshKeyboardLayout()
                }
                return
            }
            if (composingBuffer.isNotEmpty()) {
                commitTopCandidateOrRaw()
            }
            lastCommittedChinese = null
            toolbarView?.showIdleToolbar()
            commitTextWithAutoPair(text)
            return
        }

        if (currentLayer == KeyboardLayer.ENGLISH) {
            val isLetter = text.length == 1 && (text[0] in 'a'..'z' || text[0] in 'A'..'Z')
            if (isLetter) {
                composingBuffer.append(text)
                ic.setComposingText(composingBuffer.toString(), 1)
                refreshEnglishSuggestions()
                if (shiftState == ShiftState.ONCE) {
                    shiftState = ShiftState.OFF
                    refreshKeyboardLayout()
                }
                return
            } else {
                if (composingBuffer.isNotEmpty()) {
                    ic.finishComposingText()
                    composingBuffer.clear()
                    toolbarView?.showIdleToolbar()
                }
                commitTextWithAutoPair(text)
                if (prefs.autoCapEnglish && text in setOf(".", "!", "?")) {
                    shiftState = ShiftState.ONCE
                    refreshKeyboardLayout()
                }
                return
            }
        }

        lastCommittedChinese = null
        toolbarView?.showIdleToolbar()
        commitTextWithAutoPair(text)
    }

    private fun handleDirectSymbol(symbol: String) {
        if (composingBuffer.isNotEmpty()) {
            if (isPinyinBase) commitTopCandidateOrRaw() else commitComposingRaw()
        }
        lastCommittedChinese = null
        toolbarView?.showIdleToolbar()
        commitTextWithAutoPair(symbol)
    }

    private fun commitTextWithAutoPair(text: String) {
        val ic = currentInputConnection ?: return
        if (prefs.autoPairBrackets) {
            val pair = when (text) {
                "(" -> "()"
                "[" -> "[]"
                "{" -> "{}"
                "「" -> "「」"
                "『" -> "『』"
                "《" -> "《》"
                "（" -> "（）"
                else -> null
            }
            if (pair != null) {
                ic.commitText(pair, 1)
                sendKeyDownUp(KeyEvent.KEYCODE_DPAD_LEFT)
                return
            }
        }
        ic.commitText(text, 1)
    }

    private fun handleSpace() {
        val ic = currentInputConnection ?: return
        if (currentLayer == KeyboardLayer.PINYIN && composingBuffer.isNotEmpty()) {
            commitTopCandidateOrRaw()
            return
        }
        if (currentLayer == KeyboardLayer.ENGLISH && composingBuffer.isNotEmpty()) {
            ic.finishComposingText()
            composingBuffer.clear()
            toolbarView?.showIdleToolbar()
        }
        lastCommittedChinese = null

        val now = System.currentTimeMillis()
        if (!isPinyinBase && prefs.doubleSpacePeriod && (now - lastSpaceTimeMs) < 360L) {
            val before = ic.getTextBeforeCursor(2, 0)?.toString() ?: ""
            if (before.endsWith(" ") && before.length == 2 && before[0].isLetterOrDigit()) {
                ic.deleteSurroundingText(1, 0)
                ic.commitText(". ", 1)
                lastSpaceTimeMs = 0L
                if (prefs.autoCapEnglish) {
                    shiftState = ShiftState.ONCE
                    refreshKeyboardLayout()
                }
                return
            }
        }
        lastSpaceTimeMs = now
        ic.commitText(" ", 1)
    }

    private fun handleEnter() {
        val ic = currentInputConnection ?: return
        if (composingBuffer.isNotEmpty()) {
            commitComposingRaw()
            return
        }
        lastCommittedChinese = null
        toolbarView?.showIdleToolbar()
        val imeAction = currentInputEditorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
        if (imeAction in setOf(
                EditorInfo.IME_ACTION_GO,
                EditorInfo.IME_ACTION_SEARCH,
                EditorInfo.IME_ACTION_SEND,
                EditorInfo.IME_ACTION_NEXT,
                EditorInfo.IME_ACTION_DONE,
            )
        ) {
            ic.performEditorAction(imeAction)
        } else {
            ic.commitText("\n", 1)
        }
    }

    private fun handleBackspace() {
        val ic = currentInputConnection ?: return
        lastCommittedChinese = null
        if (composingBuffer.isNotEmpty()) {
            composingBuffer.deleteCharAt(composingBuffer.length - 1)
            if (composingBuffer.isEmpty()) {
                ic.setComposingText("", 1)
                currentCandidates = emptyList()
                toolbarView?.showIdleToolbar()
            } else if (currentLayer == KeyboardLayer.PINYIN) {
                refreshCandidates()
            } else {
                ic.setComposingText(composingBuffer.toString(), 1)
                refreshEnglishSuggestions()
            }
            return
        }
        toolbarView?.showIdleToolbar()
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            ic.deleteSurroundingText(1, 0)
        }
    }

    private fun handleBackspaceSwipeDelete() {
        val ic = currentInputConnection ?: return
        lastCommittedChinese = null
        if (composingBuffer.isNotEmpty()) {
            lastDeletedWord = composingBuffer.toString()
            clearComposing()
            toolbarView?.showUndoBanner(lastDeletedWord ?: "")
            return
        }
        val before = ic.getTextBeforeCursor(40, 0)?.toString() ?: return
        if (before.isEmpty()) return

        var delLen = 0
        var idx = before.length - 1
        while (idx >= 0 && before[idx].isWhitespace()) {
            delLen++
            idx--
        }
        if (idx >= 0) {
            val isAsciiWord = before[idx].code < 128 && (before[idx].isLetterOrDigit() || before[idx] == '_')
            if (isAsciiWord) {
                while (idx >= 0 && before[idx].code < 128 && (before[idx].isLetterOrDigit() || before[idx] == '_')) {
                    delLen++
                    idx--
                }
            } else {
                var cjkCount = 0
                while (idx >= 0 && !before[idx].isWhitespace() && cjkCount < 4) {
                    delLen++
                    cjkCount++
                    idx--
                }
            }
        }
        if (delLen > 0) {
            val deleted = before.substring(before.length - delLen)
            ic.deleteSurroundingText(delLen, 0)
            lastDeletedWord = deleted
            toolbarView?.showUndoBanner(deleted)
        }
    }

    private fun formatOutputText(text: String): String =
        if (prefs.simplifiedOutput) tradSimpConverter.toSimplified(text) else text

    private fun refreshCandidates() {
        val raw = composingBuffer.toString()
        if (raw.isEmpty()) {
            currentCandidates = emptyList()
            currentInputConnection?.setComposingText("", 1)
            toolbarView?.showIdleToolbar()
            return
        }
        val tokens = PinyinSyllables.segment(raw)
        val display = PinyinSyllables.formatDisplay(tokens)
        currentInputConnection?.setComposingText(display, 1)

        val rawCandidates = pinyinEngine.query(raw, fuzzyEnabled = prefs.fuzzyPinyin)
        val finalCandidates = if (prefs.simplifiedOutput) {
            rawCandidates.map { c -> if (c.isEnglish) c else c.copy(text = tradSimpConverter.toSimplified(c.text)) }
        } else {
            rawCandidates
        }
        currentCandidates = finalCandidates
        toolbarView?.showPinyinCandidates(display, finalCandidates)
    }

    private fun refreshEnglishSuggestions() {
        val raw = composingBuffer.toString()
        if (raw.isEmpty()) {
            toolbarView?.showIdleToolbar()
            return
        }
        val list = englishEngine.suggest(raw, maxResults = 8)
        toolbarView?.showEnglishSuggestions(list)
    }

    private fun commitPinyinCandidate(candidate: Candidate) {
        val ic = currentInputConnection ?: return
        ic.commitText(candidate.text, 1)
        if (prefs.userDictionaryLearning && !candidate.isEnglish) {
            userDictStore.recordSelection(candidate.pinyinKey, candidate.text)
            lastCommittedChinese?.let { prev ->
                userDictStore.recordBigram(prev, candidate.text)
            }
        }
        if (!candidate.isEnglish) {
            lastCommittedChinese = candidate.text
        } else {
            lastCommittedChinese = null
        }

        val consumed = candidate.consumedInputLen.coerceAtMost(composingBuffer.length)
        composingBuffer.delete(0, consumed)
        while (composingBuffer.isNotEmpty() && composingBuffer[0] == '\'') {
            composingBuffer.deleteCharAt(0)
        }
        if (composingBuffer.isEmpty()) {
            currentCandidates = emptyList()
            showContextualPredictionsIfEnabled(candidate.text)
        } else {
            refreshCandidates()
        }
    }

    private fun commitNextWordPrediction(word: String) {
        val ic = currentInputConnection ?: return
        val outText = formatOutputText(word)
        ic.commitText(outText, 1)
        if (prefs.userDictionaryLearning) {
            lastCommittedChinese?.let { prev ->
                userDictStore.recordBigram(prev, outText)
            }
        }
        lastCommittedChinese = outText
        showContextualPredictionsIfEnabled(outText)
    }

    private fun showContextualPredictionsIfEnabled(triggerWord: String) {
        if (!prefs.nextWordPrediction || !isPinyinBase) {
            toolbarView?.showIdleToolbar()
            return
        }
        val preds = nextWordPredictor.predict(triggerWord).map { formatOutputText(it) }
        if (preds.isNotEmpty()) {
            toolbarView?.showNextWordPredictions(preds)
        } else {
            toolbarView?.showIdleToolbar()
        }
    }

    private fun commitEnglishSuggestion(word: String) {
        val ic = currentInputConnection ?: return
        ic.commitText("$word ", 1)
        if (prefs.userDictionaryLearning) {
            userDictStore.recordSelection("en:${word.lowercase()}", word)
        }
        composingBuffer.clear()
        toolbarView?.showIdleToolbar()
    }

    private fun commitTopCandidateOrRaw() {
        val top = currentCandidates.firstOrNull()
        if (top != null) {
            commitPinyinCandidate(top)
        } else {
            commitComposingRaw()
        }
    }

    private fun commitComposingRaw() {
        if (composingBuffer.isEmpty()) return
        val raw = composingBuffer.toString()
        currentInputConnection?.commitText(raw, 1)
        composingBuffer.clear()
        currentCandidates = emptyList()
        toolbarView?.showIdleToolbar()
    }

    private fun commitRawText(text: String) {
        commitComposingRaw()
        currentInputConnection?.commitText(text, 1)
    }

    private fun clearComposing() {
        composingBuffer.clear()
        currentCandidates = emptyList()
        currentInputConnection?.finishComposingText()
        toolbarView?.showIdleToolbar()
    }

    private fun updateAutoCap() {
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(4, 0)?.toString() ?: ""
        val needCap = before.isEmpty() || before.endsWith(". ") || before.endsWith("! ") || before.endsWith("? ") || before.endsWith("\n")
        if (needCap && shiftState == ShiftState.OFF) {
            shiftState = ShiftState.ONCE
        }
    }

    private fun moveCursorBy(deltaSteps: Int) {
        if (composingBuffer.isNotEmpty()) return
        val keyCode = if (deltaSteps > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
        repeat(kotlin.math.abs(deltaSteps).coerceAtMost(8)) {
            sendKeyDownUp(keyCode)
        }
    }

    private fun handleTextEditCommand(cmd: OverlayPanelHost.TextEditCmd) {
        val ic = currentInputConnection ?: return
        val meta = if (selectModeActive) KeyEvent.META_SHIFT_ON else 0
        when (cmd) {
            OverlayPanelHost.TextEditCmd.LEFT -> sendKeyWithMeta(KeyEvent.KEYCODE_DPAD_LEFT, meta)
            OverlayPanelHost.TextEditCmd.RIGHT -> sendKeyWithMeta(KeyEvent.KEYCODE_DPAD_RIGHT, meta)
            OverlayPanelHost.TextEditCmd.UP -> sendKeyWithMeta(KeyEvent.KEYCODE_DPAD_UP, meta)
            OverlayPanelHost.TextEditCmd.DOWN -> sendKeyWithMeta(KeyEvent.KEYCODE_DPAD_DOWN, meta)
            OverlayPanelHost.TextEditCmd.HOME -> sendKeyWithMeta(KeyEvent.KEYCODE_MOVE_HOME, meta)
            OverlayPanelHost.TextEditCmd.END -> sendKeyWithMeta(KeyEvent.KEYCODE_MOVE_END, meta)
            OverlayPanelHost.TextEditCmd.TOGGLE_SELECT -> selectModeActive = !selectModeActive
            OverlayPanelHost.TextEditCmd.SELECT_ALL -> ic.performContextMenuAction(android.R.id.selectAll)
            OverlayPanelHost.TextEditCmd.COPY -> ic.performContextMenuAction(android.R.id.copy)
            OverlayPanelHost.TextEditCmd.CUT -> ic.performContextMenuAction(android.R.id.cut)
            OverlayPanelHost.TextEditCmd.PASTE -> ic.performContextMenuAction(android.R.id.paste)
            OverlayPanelHost.TextEditCmd.UNDO -> sendKeyWithMeta(KeyEvent.KEYCODE_Z, KeyEvent.META_CTRL_ON)
            OverlayPanelHost.TextEditCmd.REDO -> sendKeyWithMeta(KeyEvent.KEYCODE_Z, KeyEvent.META_CTRL_ON or KeyEvent.META_SHIFT_ON)
        }
    }

    private fun sendKeyDownUp(keyCode: Int) = sendKeyWithMeta(keyCode, 0)

    private fun sendKeyWithMeta(keyCode: Int, metaState: Int) {
        val ic = currentInputConnection ?: return
        val now = System.currentTimeMillis()
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0, metaState))
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0, metaState))
    }
}
