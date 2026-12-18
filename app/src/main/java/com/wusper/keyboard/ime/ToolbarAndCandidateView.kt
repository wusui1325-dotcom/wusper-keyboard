package com.wusper.keyboard.ime

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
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

private class ToolbarIconView(
    context: Context,
    private val tool: ToolbarTool,
) : View(context) {
    var iconColor: Int = Color.BLACK
        set(value) {
            field = value
            invalidate()
        }
    var circleBgColor: Int = Color.TRANSPARENT
        set(value) {
            field = value
            invalidate()
        }
    var badgeText: String = "繁"
        set(value) {
            field = value
            invalidate()
        }

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }

    private fun dp(v: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val r = dp(9f)
        strokePaint.color = iconColor
        strokePaint.strokeWidth = dp(1.7f)
        fillPaint.color = iconColor

        if (circleBgColor != Color.TRANSPARENT) {
            fillPaint.color = circleBgColor
            canvas.drawCircle(cx, cy, dp(16f), fillPaint)
            fillPaint.color = iconColor
        }

        when (tool) {
            ToolbarTool.QUICK_MENU -> {
                // 4 rounded squares (exact match to screenshot top-left)
                val s = dp(5.5f)
                val g = dp(2.2f)
                val rad = dp(1.5f)
                canvas.drawRoundRect(cx - g - s, cy - g - s, cx - g, cy - g, rad, rad, fillPaint)
                canvas.drawRoundRect(cx + g, cy - g - s, cx + g + s, cy - g, rad, rad, fillPaint)
                canvas.drawRoundRect(cx - g - s, cy + g, cx - g, cy + g + s, rad, rad, fillPaint)
                canvas.drawRoundRect(cx + g, cy + g, cx + g + s, cy + g + s, rad, rad, fillPaint)
            }
            ToolbarTool.EMOJI -> {
                canvas.drawCircle(cx, cy, r, strokePaint)
                canvas.drawCircle(cx - r * 0.34f, cy - r * 0.2f, dp(1.2f), fillPaint)
                canvas.drawCircle(cx + r * 0.34f, cy - r * 0.2f, dp(1.2f), fillPaint)
                val arc = RectF(cx - r * 0.45f, cy - r * 0.25f, cx + r * 0.45f, cy + r * 0.5f)
                canvas.drawArc(arc, 20f, 140f, false, strokePaint)
            }
            ToolbarTool.SNIPPETS -> {
                // Clean lightning / quick phrase bolt
                val p = Path()
                p.moveTo(cx + dp(1f), cy - dp(8.5f))
                p.lineTo(cx - dp(5.5f), cy + dp(0.8f))
                p.lineTo(cx - dp(0.5f), cy + dp(0.8f))
                p.lineTo(cx - dp(1.5f), cy + dp(8.5f))
                p.lineTo(cx + dp(5.5f), cy - dp(1f))
                p.lineTo(cx + dp(0.5f), cy - dp(1f))
                p.close()
                canvas.drawPath(p, strokePaint)
            }
            ToolbarTool.CLIPBOARD -> {
                // Clipboard with top clip (exact match to screenshot)
                val board = RectF(cx - dp(6.5f), cy - dp(7f), cx + dp(6.5f), cy + dp(8.5f))
                canvas.drawRoundRect(board, dp(2f), dp(2f), strokePaint)
                val clip = RectF(cx - dp(3.2f), cy - dp(9f), cx + dp(3.2f), cy - dp(5.5f))
                canvas.drawRoundRect(clip, dp(1.2f), dp(1.2f), strokePaint)
                canvas.drawLine(cx - dp(3.5f), cy - dp(1f), cx + dp(3.5f), cy - dp(1f), strokePaint)
                canvas.drawLine(cx - dp(3.5f), cy + dp(3f), cx + dp(2f), cy + dp(3f), strokePaint)
            }
            ToolbarTool.BORDERLESS_TOGGLE -> {
                // Clean borderless/frame corners icon
                val d = dp(7.5f)
                val l = dp(3.5f)
                canvas.drawLine(cx - d, cy - d, cx - d + l, cy - d, strokePaint)
                canvas.drawLine(cx - d, cy - d, cx - d, cy - d + l, strokePaint)
                canvas.drawLine(cx + d, cy - d, cx + d - l, cy - d, strokePaint)
                canvas.drawLine(cx + d, cy - d, cx + d, cy - d + l, strokePaint)
                canvas.drawLine(cx - d, cy + d, cx - d + l, cy + d, strokePaint)
                canvas.drawLine(cx - d, cy + d, cx - d, cy + d - l, strokePaint)
                canvas.drawLine(cx + d, cy + d, cx + d - l, cy + d, strokePaint)
                canvas.drawLine(cx + d, cy + d, cx + d, cy + d - l, strokePaint)
            }
            ToolbarTool.LANG_TOGGLE -> {
                textPaint.color = iconColor
                textPaint.textSize = dp(13.5f)
                textPaint.isFakeBoldText = true
                val fm = textPaint.fontMetrics
                canvas.drawText(badgeText, cx, cy - (fm.ascent + fm.descent) / 2f, textPaint)
            }
            ToolbarTool.TEXT_EDIT -> {
                // < I > cursor edit icon (exact match to screenshot)
                canvas.drawLine(cx, cy - dp(7f), cx, cy + dp(7f), strokePaint)
                canvas.drawLine(cx - dp(2.2f), cy - dp(7f), cx + dp(2.2f), cy - dp(7f), strokePaint)
                canvas.drawLine(cx - dp(2.2f), cy + dp(7f), cx + dp(2.2f), cy + dp(7f), strokePaint)
                val pL = Path().apply {
                    moveTo(cx - dp(9f), cy)
                    lineTo(cx - dp(5f), cy - dp(3.5f))
                    lineTo(cx - dp(5f), cy + dp(3.5f))
                    close()
                }
                val pR = Path().apply {
                    moveTo(cx + dp(9f), cy)
                    lineTo(cx + dp(5f), cy - dp(3.5f))
                    lineTo(cx + dp(5f), cy + dp(3.5f))
                    close()
                }
                canvas.drawPath(pL, fillPaint)
                canvas.drawPath(pR, fillPaint)
            }
            ToolbarTool.VOICE -> {
                // Microphone icon inside subtle circle (exact match to screenshot top-right)
                val cap = RectF(cx - dp(3.2f), cy - dp(7.8f), cx + dp(3.2f), cy + dp(1f))
                canvas.drawRoundRect(cap, dp(3.2f), dp(3.2f), fillPaint)
                val arc = RectF(cx - dp(6f), cy - dp(4f), cx + dp(6f), cy + dp(4.5f))
                canvas.drawArc(arc, 0f, 180f, false, strokePaint)
                canvas.drawLine(cx, cy + dp(4.5f), cx, cy + dp(8f), strokePaint)
                canvas.drawLine(cx - dp(3.5f), cy + dp(8f), cx + dp(3.5f), cy + dp(8f), strokePaint)
            }
        }
    }
}

class ToolbarAndCandidateView(context: Context) : LinearLayout(context) {

    interface Listener {
        fun onToolbarTool(tool: ToolbarTool)
        fun onCandidateClick(candidate: Candidate)
        fun onEnglishSuggestionClick(word: String)
        fun onNextWordClick(word: String)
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

    private val iconViews = mutableListOf<ToolbarIconView>()
    private lateinit var langIconView: ToolbarIconView
    private lateinit var voiceIconView: ToolbarIconView
    private val dividers = mutableListOf<View>()
    private val dismissBtn: TextView

    private fun dp(v: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics).toInt()

    init {
        orientation = VERTICAL
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)

        toolbarRow.orientation = HORIZONTAL
        toolbarRow.gravity = Gravity.CENTER_VERTICAL
        toolbarRow.setPadding(dp(10f), dp(4f), dp(10f), dp(4f))

        fun addTool(tool: ToolbarTool, weight: Float = 1f): ToolbarIconView {
            val v = ToolbarIconView(context, tool).apply {
                setOnClickListener { listener?.onToolbarTool(tool) }
            }
            val lp = LayoutParams(if (weight > 0f) 0 else dp(44f), dp(38f), weight)
            toolbarRow.addView(v, lp)
            iconViews.add(v)
            return v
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

        addTool(ToolbarTool.QUICK_MENU, weight = 0f)
        addDivider()
        addTool(ToolbarTool.EMOJI)
        addTool(ToolbarTool.SNIPPETS)
        addTool(ToolbarTool.CLIPBOARD)
        addTool(ToolbarTool.BORDERLESS_TOGGLE)
        langIconView = addTool(ToolbarTool.LANG_TOGGLE)
        addTool(ToolbarTool.TEXT_EDIT)
        addDivider()
        voiceIconView = addTool(ToolbarTool.VOICE, weight = 0f)

        addView(toolbarRow, LayoutParams(LayoutParams.MATCH_PARENT, dp(46f)))

        // Candidate & prediction row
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

        // Undo row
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

        dismissBtn = TextView(context).apply {
            text = "✕"
            textSize = 15f
            setPadding(dp(12f), dp(6f), dp(6f), dp(6f))
            setOnClickListener { listener?.onDismissUndo() }
        }
        undoRow.addView(dismissBtn, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        addView(undoRow, LayoutParams(LayoutParams.MATCH_PARENT, dp(46f)))

        applyPalette(KeyboardPalette.LIGHT)
    }

    fun applyPalette(p: KeyboardPalette) {
        palette = p
        setBackgroundColor(p.background)
        val dividerColor = Color.argb(40, Color.red(p.textPrimary), Color.green(p.textPrimary), Color.blue(p.textPrimary))
        for (d in dividers) d.setBackgroundColor(dividerColor)
        for (iv in iconViews) {
            iv.iconColor = p.textPrimary
            iv.circleBgColor = if (iv === voiceIconView) p.keySpaceBg else Color.TRANSPARENT
        }
        dismissBtn.setTextColor(p.textPrimary)
        pinyinPreview.setTextColor(p.activeAccent)
        expandBtn.setTextColor(p.textSecondary)
        undoLabel.setTextColor(p.textSecondary)
        undoBtn.setTextColor(p.textEnter)
        undoBtn.background = GradientDrawable().apply {
            cornerRadius = dp(16f).toFloat()
            setColor(p.activeAccent)
        }
    }

    fun updateLanguageIndicator(isEnglish: Boolean, simplified: Boolean = false) {
        langIconView.badgeText = when {
            isEnglish -> "EN"
            simplified -> "簡"
            else -> "繁"
        }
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
            candidateRow.addView(tv, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT).apply { marginEnd = dp(4f) })
        }
    }

    fun showNextWordPredictions(words: List<String>) {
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

        // Subtle back-to-toolbar button on the left
        val backBtn = TextView(context).apply {
            text = "⊞"
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(dp(10f), dp(6f), dp(12f), dp(6f))
            setTextColor(palette.textSecondary)
            setOnClickListener { showIdleToolbar() }
        }
        candidateRow.addView(backBtn, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))

        for (w in words.take(10)) {
            val tv = TextView(context).apply {
                text = w
                textSize = 17f
                maxLines = 1
                gravity = Gravity.CENTER
                setPadding(dp(14f), dp(6f), dp(14f), dp(6f))
                setTextColor(palette.textPrimary)
                setOnClickListener { listener?.onNextWordClick(w) }
            }
            candidateRow.addView(tv, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT).apply { marginEnd = dp(4f) })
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
            candidateRow.addView(tv, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT).apply { marginEnd = dp(6f) })
        }
    }
}
