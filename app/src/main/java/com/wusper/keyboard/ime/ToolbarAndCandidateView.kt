package com.wusper.keyboard.ime

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import com.wusper.keyboard.engine.Candidate

enum class ToolbarTool {
    QUICK_MENU,
    EMOJI,
    SNIPPETS,
    CLIPBOARD,
    BORDERLESS_TOGGLE,
    LANG_TOGGLE,
    TEXT_EDIT,
    VOICE,
}

class ToolbarAndCandidateView(context: Context) : LinearLayout(context) {

    interface Listener {
        fun onToolbarTool(tool: ToolbarTool)
        fun onCandidateClick(candidate: Candidate)
        fun onEnglishSuggestionClick(word: String)
        fun onExpandCandidates()
        fun onUndoSwipeDelete()
        fun onDismissUndo()
    }

    var listener: Listener? = null
    private var palette: KeyboardPalette = KeyboardPalette.LIGHT

    private val toolbarRow = LinearLayout(context)
    private val candidateWrapper = LinearLayout(context)
    private val pinyinPreview = TextView(context)
    private val candidateScroll = HorizontalScrollView(context)
    private val candidateRow = LinearLayout(context)
    private val expandBtn = TextView(context)
    private val undoRow = LinearLayout(context)
    private val undoLabel = TextView(context)
    private val undoBtn = TextView(context)
    private val langBtnView: TextView

    private val toolButtons = mutableListOf<TextView>()
    private val dividers = mutableListOf<View>()

    private fun dp(v: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics).toInt()

    init {
        orientation = VERTICAL
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)

        // 1. Idle toolbar row (matches tablet screenshot: menu | emoji, snippets, clipboard, borderless, lang, text-edit | voice)
        toolbarRow.orientation = HORIZONTAL
        toolbarRow.gravity = Gravity.CENTER_VERTICAL
        toolbarRow.setPadding(dp(10f), dp(4f), dp(10f), dp(4f))

        fun addToolBtn(symbol: String, tool: ToolbarTool, weight: Float = 1f, isCircleBg: Boolean = false): TextView {
            val tv = TextView(context).apply {
                text = symbol
                textSize = 18f
                gravity = Gravity.CENTER
                setPadding(dp(6f), dp(6f), dp(6f), dp(6f))
                setOnClickListener { listener?.onToolbarTool(tool) }
                tag = isCircleBg
            }
            val lp = LayoutParams(if (weight > 0f) 0 else dp(44f), dp(38f), weight)
            toolbarRow.addView(tv, lp)
            toolButtons.add(tv)
            return tv
        }

        fun addDivider() {
            val v = View(context)
            val lp = LayoutParams(dp(1f), dp(22f)).apply {
                marginStart = dp(4f)
                marginEnd = dp(4f)
            }
            toolbarRow.addView(v, lp)
            dividers.add(v)
        }

        addToolBtn("⊞", ToolbarTool.QUICK_MENU, weight = 0f)
        addDivider()
        addToolBtn("☺", ToolbarTool.EMOJI)
        addToolBtn("⚡", ToolbarTool.SNIPPETS)
        addToolBtn("❐", ToolbarTool.CLIPBOARD)
        addToolBtn("▭", ToolbarTool.BORDERLESS_TOGGLE)
        langBtnView = addToolBtn("繁", ToolbarTool.LANG_TOGGLE)
        addToolBtn("⇿", ToolbarTool.TEXT_EDIT)
        addDivider()
        addToolBtn("◉", ToolbarTool.VOICE, weight = 0f, isCircleBg = true)

        addView(toolbarRow, LayoutParams(LayoutParams.MATCH_PARENT, dp(46f)))

        // 2. Composing & Candidate row
        candidateWrapper.orientation = VERTICAL
        candidateWrapper.visibility = View.GONE
        candidateWrapper.setPadding(dp(12f), dp(2f), dp(8f), dp(2f))

        pinyinPreview.textSize = 12f
        pinyinPreview.setPadding(dp(4f), dp(1f), dp(4f), 0)
        pinyinPreview.visibility = View.GONE
        candidateWrapper.addView(pinyinPreview, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        val candBar = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        candidateScroll.isHorizontalScrollBarEnabled = false
        candidateRow.orientation = HORIZONTAL
        candidateRow.gravity = Gravity.CENTER_VERTICAL
        candidateScroll.addView(candidateRow, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
        candBar.addView(candidateScroll, LayoutParams(0, dp(40f), 1f))

        expandBtn.text = "⌄"
        expandBtn.textSize = 20f
        expandBtn.gravity = Gravity.CENTER
        expandBtn.setOnClickListener { listener?.onExpandCandidates() }
        candBar.addView(expandBtn, LayoutParams(dp(40f), dp(40f)))

        candidateWrapper.addView(candBar, LayoutParams(LayoutParams.MATCH_PARENT, dp(40f)))
        addView(candidateWrapper, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        // 3. Undo row (after backspace swipe-delete)
        undoRow.orientation = HORIZONTAL
        undoRow.gravity = Gravity.CENTER_VERTICAL
        undoRow.visibility = View.GONE
        undoRow.setPadding(dp(14f), dp(4f), dp(14f), dp(4f))

        undoLabel.text = "已刪除詞語"
        undoLabel.textSize = 13f
        undoRow.addView(undoLabel, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))

        undoBtn.text = "復原"
        undoBtn.textSize = 14f
        undoBtn.setPadding(dp(14f), dp(6f), dp(14f), dp(6f))
        undoBtn.setOnClickListener { listener?.onUndoSwipeDelete() }
        undoRow.addView(undoBtn, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))

        val dismissBtn = TextView(context).apply {
            text = "✕"
            textSize = 15f
            setPadding(dp(12f), dp(6f), dp(6f), dp(6f))
            setOnClickListener { listener?.onDismissUndo() }
        }
        undoRow.addView(dismissBtn, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        toolButtons.add(dismissBtn)

        addView(undoRow, LayoutParams(LayoutParams.MATCH_PARENT, dp(46f)))

        applyPalette(KeyboardPalette.LIGHT)
    }

    fun applyPalette(p: KeyboardPalette) {
        palette = p
        setBackgroundColor(p.background)
        val dividerColor = Color.argb(40, Color.red(p.textPrimary), Color.green(p.textPrimary), Color.blue(p.textPrimary))
        for (d in dividers) d.setBackgroundColor(dividerColor)
        for (btn in toolButtons) {
            btn.setTextColor(p.textPrimary)
            if (btn.tag == true) {
                btn.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(p.keySpaceBg)
                }
            } else {
                btn.background = null
            }
        }
        pinyinPreview.setTextColor(p.activeAccent)
        expandBtn.setTextColor(p.textSecondary)
        undoLabel.setTextColor(p.textSecondary)
        undoBtn.setTextColor(p.textEnter)
        undoBtn.background = GradientDrawable().apply {
            cornerRadius = dp(16f).toFloat()
            setColor(p.activeAccent)
        }
    }

    fun updateLanguageIndicator(isEnglish: Boolean) {
        langBtnView.text = if (isEnglish) "EN" else "繁"
    }

    fun showIdleToolbar() {
        toolbarRow.visibility = View.VISIBLE
        candidateWrapper.visibility = View.GONE
        undoRow.visibility = View.GONE
    }

    fun showUndoBanner(deletedPreview: String) {
        val short = if (deletedPreview.length > 10) deletedPreview.take(10) + "…" else deletedPreview
        undoLabel.text = "已刪除「$short」"
        toolbarRow.visibility = View.GONE
        candidateWrapper.visibility = View.GONE
        undoRow.visibility = View.VISIBLE
    }

    fun showPinyinCandidates(displayPinyin: String, candidates: List<Candidate>) {
        if (displayPinyin.isEmpty() || candidates.isEmpty()) {
            showIdleToolbar()
            return
        }
        toolbarRow.visibility = View.GONE
        undoRow.visibility = View.GONE
        candidateWrapper.visibility = View.VISIBLE

        pinyinPreview.visibility = View.VISIBLE
        pinyinPreview.text = displayPinyin
        expandBtn.visibility = if (candidates.size > 6) View.VISIBLE else View.GONE

        candidateRow.removeAllViews()
        candidateScroll.scrollTo(0, 0)

        for ((index, cand) in candidates.take(24).withIndex()) {
            val tv = TextView(context).apply {
                text = cand.text
                textSize = 18f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                gravity = Gravity.CENTER
                setPadding(dp(14f), dp(6f), dp(14f), dp(6f))
                setTextColor(if (index == 0) palette.activeAccent else palette.textPrimary)
                setOnClickListener { listener?.onCandidateClick(cand) }
            }
            if (index == 0) {
                tv.background = GradientDrawable().apply {
                    cornerRadius = dp(14f).toFloat()
                    setColor(Color.argb(24, Color.red(palette.activeAccent), Color.green(palette.activeAccent), Color.blue(palette.activeAccent)))
                }
            }
            val lp = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT).apply {
                marginEnd = dp(4f)
            }
            candidateRow.addView(tv, lp)
        }
    }

    fun showEnglishSuggestions(words: List<String>) {
        if (words.isEmpty()) {
            showIdleToolbar()
            return
        }
        toolbarRow.visibility = View.GONE
        undoRow.visibility = View.GONE
        candidateWrapper.visibility = View.VISIBLE
        pinyinPreview.visibility = View.GONE
        expandBtn.visibility = View.GONE

        candidateRow.removeAllViews()
        candidateScroll.scrollTo(0, 0)

        for ((index, word) in words.take(8).withIndex()) {
            val tv = TextView(context).apply {
                text = word
                textSize = 16f
                maxLines = 1
                gravity = Gravity.CENTER
                setPadding(dp(16f), dp(6f), dp(16f), dp(6f))
                setTextColor(if (index == 0) palette.activeAccent else palette.textPrimary)
                setOnClickListener { listener?.onEnglishSuggestionClick(word) }
            }
            val lp = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT).apply {
                marginEnd = dp(6f)
            }
            candidateRow.addView(tv, lp)
        }
    }
}
