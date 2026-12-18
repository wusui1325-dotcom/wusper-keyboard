package com.wusper.keyboard.ime

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.wusper.keyboard.data.ClipItem
import com.wusper.keyboard.data.ClipboardStore
import com.wusper.keyboard.data.KeyboardPrefs
import com.wusper.keyboard.data.SnippetStore
import com.wusper.keyboard.data.ThemeMode
import com.wusper.keyboard.engine.Candidate

enum class OverlayPanelType {
    NONE,
    EMOJI,
    CLIPBOARD,
    SNIPPETS,
    TEXT_EDIT,
    QUICK_MENU,
    EXPANDED_CANDIDATES,
}

class OverlayPanelHost(
    context: Context,
    private val prefs: KeyboardPrefs,
    private val clipboardStore: ClipboardStore,
    private val snippetStore: SnippetStore,
) : LinearLayout(context) {

    interface Listener {
        fun onClosePanel()
        fun onInsertText(text: String)
        fun onCandidatePick(candidate: Candidate)
        fun onTextEditCommand(cmd: TextEditCmd)
        fun onPrefsChanged()
        fun onOpenFullSettings()
    }

    enum class TextEditCmd {
        LEFT, RIGHT, UP, DOWN, HOME, END,
        TOGGLE_SELECT, SELECT_ALL, COPY, CUT, PASTE, UNDO, REDO
    }

    var listener: Listener? = null
    private var palette: KeyboardPalette = KeyboardPalette.LIGHT
    private var selectModeActive = false
    private var emojiCategoryIndex = 0

    private val headerRow = LinearLayout(context)
    private val headerTitle = TextView(context)
    private val headerExtraAction = TextView(context)
    private val closeBtn = TextView(context)
    private val bodyContainer = ScrollView(context)

    private fun dp(v: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics).toInt()

    init {
        orientation = VERTICAL
        visibility = View.GONE

        headerRow.orientation = HORIZONTAL
        headerRow.gravity = Gravity.CENTER_VERTICAL
        headerRow.setPadding(dp(14f), dp(6f), dp(12f), dp(6f))

        headerTitle.textSize = 14f
        headerRow.addView(headerTitle, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))

        headerExtraAction.textSize = 13f
        headerExtraAction.setPadding(dp(10f), dp(4f), dp(10f), dp(4f))
        headerExtraAction.visibility = View.GONE
        headerRow.addView(headerExtraAction, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))

        closeBtn.text = "返回鍵盤"
        closeBtn.textSize = 13f
        closeBtn.setPadding(dp(12f), dp(5f), dp(12f), dp(5f))
        closeBtn.setOnClickListener { listener?.onClosePanel() }
        headerRow.addView(closeBtn, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))

        addView(headerRow, LayoutParams(LayoutParams.MATCH_PARENT, dp(42f)))
        addView(bodyContainer, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
    }

    fun applyPalette(p: KeyboardPalette) {
        palette = p
        setBackgroundColor(p.background)
        headerTitle.setTextColor(p.textPrimary)
        headerExtraAction.setTextColor(p.activeAccent)
        closeBtn.setTextColor(p.textPrimary)
        closeBtn.background = roundedBg(p.keyModifierBg, 14f)
    }

    private fun roundedBg(color: Int, radiusDp: Float): GradientDrawable = GradientDrawable().apply {
        cornerRadius = dp(radiusDp).toFloat()
        setColor(color)
    }

    fun showPanel(type: OverlayPanelType, targetHeightPx: Int, candidates: List<Candidate> = emptyList()) {
        if (type == OverlayPanelType.NONE) {
            visibility = View.GONE
            return
        }
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, targetHeightPx)
        visibility = View.VISIBLE
        bodyContainer.removeAllViews()
        headerExtraAction.visibility = View.GONE

        when (type) {
            OverlayPanelType.EMOJI -> buildEmojiPanel()
            OverlayPanelType.CLIPBOARD -> buildClipboardPanel()
            OverlayPanelType.SNIPPETS -> buildSnippetsPanel()
            OverlayPanelType.TEXT_EDIT -> buildTextEditPanel()
            OverlayPanelType.QUICK_MENU -> buildQuickMenuPanel()
            OverlayPanelType.EXPANDED_CANDIDATES -> buildExpandedCandidatesPanel(candidates)
            OverlayPanelType.NONE -> Unit
        }
    }

    private fun buildEmojiPanel() {
        headerTitle.text = "表情符號"
        val categories = listOf(
            "表情" to listOf("😀","😃","😄","😁","😆","😅","🤣","😂","🙂","😉","😊","😇","🥰","😍","🤩","😘","😋","😜","🤪","🤗","🤔","🤫","😐","😑","😶","😏","😒","🙄","😬","😌","😔","😪","😴","😷","🤒","😎","🤓","😕","😟","😮","😯","😲","😳","🥺","😭","😤","😠","😡","🤯","🥳"),
            "手勢" to listOf("👍","👎","👌","✌️","🤞","🤟","🤘","🤙","👈","👉","👆","👇","☝️","✋","🤚","🖐️","🖖","👋","👏","🙌","👐","🤲","🤝","🙏","✍️","💪","🫶","❤️","🧡","💛","💚","💙","💜","🖤","🤍","💯","💢","💥","💫","💦"),
            "日常" to listOf("☀️","🌤️","⛅","🌧️","⛈️","❄️","🌈","🔥","✨","⭐","🌟","🎉","🎊","🎁","🎂","☕","🍵","🧋","🍜","🍣","🍕","🍔","🍰","🍺","🚀","✈️","🚇","🚌","📱","💻","⌨️","📷","🎵","🎮","📚","📝","📌","🔒","✅","❌"),
        )

        val root = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dp(10f), dp(4f), dp(10f), dp(10f))
        }

        val tabs = LinearLayout(context).apply { orientation = HORIZONTAL }
        for ((idx, pair) in categories.withIndex()) {
            val tab = TextView(context).apply {
                text = pair.first
                textSize = 13f
                gravity = Gravity.CENTER
                setPadding(dp(12f), dp(6f), dp(12f), dp(6f))
                setTextColor(if (idx == emojiCategoryIndex) palette.textEnter else palette.textPrimary)
                background = roundedBg(if (idx == emojiCategoryIndex) palette.activeAccent else palette.keyModifierBg, 14f)
                setOnClickListener {
                    emojiCategoryIndex = idx
                    buildEmojiPanel()
                }
            }
            tabs.addView(tab, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(8f) })
        }
        root.addView(tabs, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(8f) })

        val grid = GridLayout(context).apply { columnCount = 10 }
        for (emoji in categories[emojiCategoryIndex].second) {
            val tv = TextView(context).apply {
                text = emoji
                textSize = 24f
                gravity = Gravity.CENTER
                setPadding(dp(4f), dp(8f), dp(4f), dp(8f))
                setOnClickListener { listener?.onInsertText(emoji) }
            }
            val glp = GridLayout.LayoutParams().apply {
                width = 0
                height = GridLayout.LayoutParams.WRAP_CONTENT
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
            }
            grid.addView(tv, glp)
        }
        root.addView(grid, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        bodyContainer.removeAllViews()
        bodyContainer.addView(root)
    }

    private fun buildClipboardPanel() {
        headerTitle.text = "剪貼簿"
        headerExtraAction.visibility = View.VISIBLE
        headerExtraAction.text = "清除未置頂"
        headerExtraAction.setOnClickListener {
            clipboardStore.clearUnpinned()
            buildClipboardPanel()
        }

        val root = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dp(12f), dp(4f), dp(12f), dp(12f))
        }

        val items = clipboardStore.getAll()
        if (items.isEmpty()) {
            val empty = TextView(context).apply {
                text = "尚無複製紀錄"
                textSize = 14f
                gravity = Gravity.CENTER
                setTextColor(palette.textSecondary)
                setPadding(0, dp(40f), 0, dp(40f))
            }
            root.addView(empty)
        } else {
            for (item in items) {
                root.addView(buildClipRow(item))
            }
        }
        bodyContainer.removeAllViews()
        bodyContainer.addView(root)
    }

    private fun buildClipRow(item: ClipItem): View {
        val row = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundedBg(palette.keyNormalBg, 10f)
            setPadding(dp(12f), dp(10f), dp(8f), dp(10f))
        }
        val tv = TextView(context).apply {
            text = item.text
            textSize = 14f
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setTextColor(palette.textPrimary)
            setOnClickListener { listener?.onInsertText(item.text) }
        }
        row.addView(tv, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))

        val pinBtn = TextView(context).apply {
            text = if (item.pinned) "★" else "☆"
            textSize = 17f
            setTextColor(if (item.pinned) palette.activeAccent else palette.textSecondary)
            setPadding(dp(10f), dp(4f), dp(10f), dp(4f))
            setOnClickListener {
                clipboardStore.togglePin(item.id)
                buildClipboardPanel()
            }
        }
        row.addView(pinBtn)

        val delBtn = TextView(context).apply {
            text = "✕"
            textSize = 14f
            setTextColor(palette.textSecondary)
            setPadding(dp(8f), dp(4f), dp(8f), dp(4f))
            setOnClickListener {
                clipboardStore.delete(item.id)
                buildClipboardPanel()
            }
        }
        row.addView(delBtn)

        return LinearLayout(context).apply {
            orientation = VERTICAL
            addView(row, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6f) })
        }
    }

    private fun buildSnippetsPanel() {
        headerTitle.text = "常用語"
        val latestClip = clipboardStore.getAll().firstOrNull()?.text
        if (!latestClip.isNullOrBlank()) {
            headerExtraAction.visibility = View.VISIBLE
            headerExtraAction.text = "+ 存最新剪貼"
            headerExtraAction.setOnClickListener {
                snippetStore.add(latestClip.take(10), latestClip)
                buildSnippetsPanel()
            }
        }

        val root = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dp(12f), dp(4f), dp(12f), dp(12f))
        }
        val items = snippetStore.getAll()
        for (s in items) {
            val row = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = roundedBg(palette.keyNormalBg, 10f)
                setPadding(dp(12f), dp(10f), dp(8f), dp(10f))
            }
            val textCol = LinearLayout(context).apply {
                orientation = VERTICAL
                setOnClickListener { listener?.onInsertText(s.content) }
            }
            val title = TextView(context).apply {
                text = s.label
                textSize = 13f
                setTextColor(palette.activeAccent)
            }
            val body = TextView(context).apply {
                text = s.content
                textSize = 14f
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                setTextColor(palette.textPrimary)
            }
            textCol.addView(title)
            textCol.addView(body)
            row.addView(textCol, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))

            val del = TextView(context).apply {
                text = "✕"
                textSize = 14f
                setTextColor(palette.textSecondary)
                setPadding(dp(10f), dp(6f), dp(8f), dp(6f))
                setOnClickListener {
                    snippetStore.delete(s.id)
                    buildSnippetsPanel()
                }
            }
            row.addView(del)
            root.addView(row, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(6f) })
        }
        bodyContainer.removeAllViews()
        bodyContainer.addView(root)
    }

    private fun buildTextEditPanel() {
        headerTitle.text = "文字編輯"
        val root = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dp(16f), dp(8f), dp(16f), dp(12f))
        }

        fun makeBtn(label: String, active: Boolean = false, onClick: () -> Unit): TextView =
            TextView(context).apply {
                text = label
                textSize = 15f
                gravity = Gravity.CENTER
                setTextColor(if (active) palette.textEnter else palette.textPrimary)
                background = roundedBg(if (active) palette.activeAccent else palette.keyNormalBg, 10f)
                setOnClickListener { onClick() }
            }

        val grid = GridLayout(context).apply {
            columnCount = 4
        }

        val buttons = listOf(
            Triple("全選", false, TextEditCmd.SELECT_ALL),
            Triple("↑", false, TextEditCmd.UP),
            Triple("行首", false, TextEditCmd.HOME),
            Triple("複製", false, TextEditCmd.COPY),

            Triple("←", false, TextEditCmd.LEFT),
            Triple(if (selectModeActive) "選取中" else "選取", selectModeActive, TextEditCmd.TOGGLE_SELECT),
            Triple("→", false, TextEditCmd.RIGHT),
            Triple("剪下", false, TextEditCmd.CUT),

            Triple("復原", false, TextEditCmd.UNDO),
            Triple("↓", false, TextEditCmd.DOWN),
            Triple("行尾", false, TextEditCmd.END),
            Triple("貼上", false, TextEditCmd.PASTE),
        )

        for ((label, active, cmd) in buttons) {
            val b = makeBtn(label, active) {
                if (cmd == TextEditCmd.TOGGLE_SELECT) {
                    selectModeActive = !selectModeActive
                    listener?.onTextEditCommand(cmd)
                    buildTextEditPanel()
                } else {
                    listener?.onTextEditCommand(cmd)
                }
            }
            val glp = GridLayout.LayoutParams().apply {
                width = 0
                height = dp(52f)
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(4f), dp(4f), dp(4f), dp(4f))
            }
            grid.addView(b, glp)
        }
        root.addView(grid, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        bodyContainer.removeAllViews()
        bodyContainer.addView(root)
    }

    private fun buildQuickMenuPanel() {
        headerTitle.text = "快捷設定"
        headerExtraAction.visibility = View.VISIBLE
        headerExtraAction.text = "完整設定 ↗"
        headerExtraAction.setOnClickListener { listener?.onOpenFullSettings() }

        val root = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dp(14f), dp(6f), dp(14f), dp(12f))
        }

        val grid = GridLayout(context).apply { columnCount = 3 }

        fun addTile(title: String, active: Boolean, onClick: () -> Unit) {
            val tv = TextView(context).apply {
                text = title
                textSize = 14f
                gravity = Gravity.CENTER
                setTextColor(if (active) palette.textEnter else palette.textPrimary)
                background = roundedBg(if (active) palette.activeAccent else palette.keyNormalBg, 10f)
                setOnClickListener {
                    onClick()
                    listener?.onPrefsChanged()
                    buildQuickMenuPanel()
                }
            }
            val glp = GridLayout.LayoutParams().apply {
                width = 0
                height = dp(52f)
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(4f), dp(4f), dp(4f), dp(4f))
            }
            grid.addView(tv, glp)
        }

        addTile(if (prefs.borderlessMode) "無框模式：開" else "無框模式：關", prefs.borderlessMode) {
            prefs.borderlessMode = !prefs.borderlessMode
        }
        addTile("主題：${prefs.themeMode.label}", prefs.themeMode != ThemeMode.SYSTEM) {
            val all = ThemeMode.entries
            prefs.themeMode = all[(all.indexOf(prefs.themeMode) + 1) % all.size]
        }
        addTile(if (prefs.swipeUpSymbol) "上滑符號：開" else "上滑符號：關", prefs.swipeUpSymbol) {
            prefs.swipeUpSymbol = !prefs.swipeUpSymbol
        }
        addTile(if (prefs.fuzzyPinyin) "模糊音：開" else "模糊音：關", prefs.fuzzyPinyin) {
            prefs.fuzzyPinyin = !prefs.fuzzyPinyin
        }
        addTile(if (prefs.autoPairBrackets) "自動配對：開" else "自動配對：關", prefs.autoPairBrackets) {
            prefs.autoPairBrackets = !prefs.autoPairBrackets
        }
        addTile(if (prefs.splitMode) "分體鍵盤：開" else "分體鍵盤：關", prefs.splitMode) {
            prefs.splitMode = !prefs.splitMode
        }
        addTile(if (prefs.simplifiedOutput) "輸出：簡體" else "輸出：繁體", prefs.simplifiedOutput) {
            prefs.simplifiedOutput = !prefs.simplifiedOutput
        }
        addTile(if (prefs.hapticFeedback) "按鍵震動：開" else "按鍵震動：關", prefs.hapticFeedback) {
            prefs.hapticFeedback = !prefs.hapticFeedback
        }

        root.addView(grid, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        bodyContainer.removeAllViews()
        bodyContainer.addView(root)
    }

    private fun buildExpandedCandidatesPanel(candidates: List<Candidate>) {
        headerTitle.text = "更多候選詞"
        val grid = GridLayout(context).apply {
            columnCount = 6
            setPadding(dp(10f), dp(4f), dp(10f), dp(12f))
        }
        for (cand in candidates) {
            val tv = TextView(context).apply {
                text = cand.text
                textSize = 18f
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setTextColor(palette.textPrimary)
                background = roundedBg(palette.keyNormalBg, 8f)
                setPadding(dp(4f), dp(10f), dp(4f), dp(10f))
                setOnClickListener { listener?.onCandidatePick(cand) }
            }
            val glp = GridLayout.LayoutParams().apply {
                width = 0
                height = GridLayout.LayoutParams.WRAP_CONTENT
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(3f), dp(3f), dp(3f), dp(3f))
            }
            grid.addView(tv, glp)
        }
        bodyContainer.removeAllViews()
        bodyContainer.addView(grid)
    }
}
