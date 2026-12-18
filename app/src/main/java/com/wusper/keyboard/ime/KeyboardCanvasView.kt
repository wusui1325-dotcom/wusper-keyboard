package com.wusper.keyboard.ime

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View

data class KeyboardPalette(
    val background: Int,
    val keyNormalBg: Int,
    val keyModifierBg: Int,
    val keyPressedBg: Int,
    val keySpaceBg: Int,
    val keyEnterBg: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val textSpace: Int,
    val textEnter: Int,
    val popupBg: Int,
    val popupBorder: Int,
    val activeAccent: Int,
) {
    companion object {
        val LIGHT = KeyboardPalette(
            background = Color.parseColor("#EEF2F6"),
            keyNormalBg = Color.parseColor("#FFFFFF"),
            keyModifierBg = Color.parseColor("#E0E5EC"),
            keyPressedBg = Color.parseColor("#DCE3EC"),
            keySpaceBg = Color.parseColor("#FFFFFF"),
            keyEnterBg = Color.parseColor("#145AE0"),
            textPrimary = Color.parseColor("#1B1E23"),
            textSecondary = Color.parseColor("#5C6370"),
            textSpace = Color.parseColor("#3B4048"),
            textEnter = Color.parseColor("#FFFFFF"),
            popupBg = Color.parseColor("#FFFFFF"),
            popupBorder = Color.parseColor("#D5DCE6"),
            activeAccent = Color.parseColor("#145AE0"),
        )

        val DARK = KeyboardPalette(
            background = Color.parseColor("#191C20"),
            keyNormalBg = Color.parseColor("#2A2E35"),
            keyModifierBg = Color.parseColor("#23272D"),
            keyPressedBg = Color.parseColor("#363B44"),
            keySpaceBg = Color.parseColor("#2E333B"),
            keyEnterBg = Color.parseColor("#2D6AE0"),
            textPrimary = Color.parseColor("#ECEDF0"),
            textSecondary = Color.parseColor("#9BA2AE"),
            textSpace = Color.parseColor("#C2C7D0"),
            textEnter = Color.parseColor("#FFFFFF"),
            popupBg = Color.parseColor("#323740"),
            popupBorder = Color.parseColor("#454C57"),
            activeAccent = Color.parseColor("#4C8BF5"),
        )
    }
}

class KeyboardCanvasView(context: Context) : View(context) {

    interface Listener {
        fun onKeyAction(action: KeyAction)
        fun onSecondarySymbol(symbol: String)
        fun onSpacebarCursorMove(deltaSteps: Int)
        fun onBackspaceSwipeDelete()
        fun onGlobeLongPress()
    }

    var listener: Listener? = null
    var palette: KeyboardPalette = KeyboardPalette.LIGHT
        set(value) {
            field = value
            invalidate()
        }

    var borderless: Boolean = true
        set(value) {
            field = value
            invalidate()
        }

    var splitMode: Boolean = false
        set(value) {
            field = value
            computeRects()
            invalidate()
        }

    var enterIconMode: EnterIconMode = EnterIconMode.RETURN
        set(value) {
            field = value
            invalidate()
        }

    var showSecondaryHint: Boolean = true
        set(value) {
            field = value
            invalidate()
        }

    var swipeUpSymbolEnabled: Boolean = true
    var longPressSymbolEnabled: Boolean = true
    var spacebarCursorEnabled: Boolean = true
    var backspaceSwipeDeleteEnabled: Boolean = true
    var hapticEnabled: Boolean = true
    var keyPopupEnabled: Boolean = true

    var horizontalPaddingDp: Int = 8
        set(value) {
            field = value
            computeRects()
            invalidate()
        }

    var heightScale: Float = 1.0f
        set(value) {
            field = value
            requestLayout()
        }

    var shiftState: ShiftState = ShiftState.OFF
        set(value) {
            field = value
            invalidate()
        }

    private var rows: List<List<KeySpec>> = emptyList()
    private val keyRects = ArrayList<Pair<KeySpec, RectF>>(64)
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }
    private val secondaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.RIGHT
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    }
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val iconFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val popupBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }

    private val handler = Handler(Looper.getMainLooper())

    private data class PointerSession(
        val pointerId: Int,
        val key: KeySpec,
        val rect: RectF,
        val downX: Float,
        val downY: Float,
        var lastSlideX: Float,
        var consumedGesture: Boolean = false,
        var showingSecondaryPreview: Boolean = false,
        var repeatRunnable: Runnable? = null,
        var longPressRunnable: Runnable? = null,
    )

    private val activePointers = HashMap<Int, PointerSession>()

    private fun dp(v: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics)

    fun setLayoutRows(newRows: List<List<KeySpec>>) {
        rows = newRows
        computeRects()
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val screenMinDp = resources.configuration.smallestScreenWidthDp
        val baseRowDp = if (screenMinDp >= 600) 56f else 48f
        val totalHeight = (dp(baseRowDp * 5f + 18f) * heightScale).toInt()
        setMeasuredDimension(w, totalHeight)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        computeRects()
    }

    private fun computeRects() {
        keyRects.clear()
        if (width <= 0 || height <= 0 || rows.isEmpty()) return

        val padH = dp(horizontalPaddingDp.toFloat())
        val padTop = dp(6f)
        val padBottom = dp(8f)
        val rowGap = dp(7f)
        val colGap = dp(6f)

        val availW = (width - padH * 2).coerceAtLeast(1f)
        val availH = (height - padTop - padBottom).coerceAtLeast(1f)
        val rowCount = rows.size
        val rowH = (availH - rowGap * (rowCount - 1)) / rowCount

        val useSplit = splitMode && width >= dp(520f)
        val splitGap = if (useSplit) (availW * 0.14f).coerceIn(dp(64f), dp(160f)) else 0f

        for (rIdx in rows.indices) {
            val row = rows[rIdx]
            val top = padTop + rIdx * (rowH + rowGap)

            if (!useSplit) {
                val totalWeight = row.sumOf { it.weight.toDouble() }.toFloat().coerceAtLeast(1f)
                val totalGaps = colGap * (row.size - 1)
                val unitW = (availW - totalGaps) / totalWeight
                var left = padH
                for (k in row) {
                    val kw = unitW * k.weight
                    keyRects.add(k to RectF(left, top, left + kw, top + rowH))
                    left += kw + colGap
                }
            } else {
                // Split tablet keyboard: insert ergonomic thumb gap in center
                val splitAfterIdx = when (rIdx) {
                    0 -> 6 // after '5'
                    1 -> 6 // after 't'
                    2 -> 6 // after 'g'
                    3 -> 6 // after 'b'
                    else -> -1
                }
                if (splitAfterIdx in 1 until row.size) {
                    val totalWeight = row.sumOf { it.weight.toDouble() }.toFloat().coerceAtLeast(1f)
                    val totalGaps = colGap * (row.size - 2) + splitGap
                    val unitW = (availW - totalGaps) / totalWeight
                    var left = padH
                    for ((kIdx, k) in row.withIndex()) {
                        val kw = unitW * k.weight
                        keyRects.add(k to RectF(left, top, left + kw, top + rowH))
                        left += kw + if (kIdx == splitAfterIdx - 1) splitGap else colGap
                    }
                } else {
                    // Bottom row in split mode: split the Spacebar into Left Space + gap + Right Space
                    val expanded = ArrayList<KeySpec>(row.size + 1)
                    var splitIdx = -1
                    for (k in row) {
                        if (k.style == KeyStyle.SPACE) {
                            expanded.add(k.copy(weight = k.weight * 0.5f))
                            splitIdx = expanded.size
                            expanded.add(k.copy(weight = k.weight * 0.5f))
                        } else {
                            expanded.add(k)
                        }
                    }
                    val totalWeight = expanded.sumOf { it.weight.toDouble() }.toFloat().coerceAtLeast(1f)
                    val totalGaps = colGap * (expanded.size - 2) + splitGap
                    val unitW = (availW - totalGaps) / totalWeight
                    var left = padH
                    for ((kIdx, k) in expanded.withIndex()) {
                        val kw = unitW * k.weight
                        keyRects.add(k to RectF(left, top, left + kw, top + rowH))
                        left += kw + if (kIdx == splitIdx - 1) splitGap else colGap
                    }
                }
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(palette.background)

        val pressedRects = activePointers.values.map { it.rect }.toSet()
        val cornerRadius = dp(10f)
        val pillRadius = dp(24f)

        for ((key, rect) in keyRects) {
            val isPressed = rect in pressedRects
            drawKeyBackground(canvas, key, rect, isPressed, cornerRadius, pillRadius)
            drawKeyContent(canvas, key, rect)
        }

        if (keyPopupEnabled) {
            for (session in activePointers.values) {
                if (session.key.style == KeyStyle.NORMAL && !session.consumedGesture) {
                    val previewText = if (session.showingSecondaryPreview && session.key.secondary != null) {
                        session.key.secondary
                    } else {
                        session.key.label
                    }
                    if (previewText.isNotEmpty()) {
                        drawKeyPopup(canvas, session.rect, previewText)
                    }
                }
            }
        }
    }

    private fun drawKeyBackground(
        canvas: Canvas,
        key: KeySpec,
        rect: RectF,
        isPressed: Boolean,
        cornerRadius: Float,
        pillRadius: Float,
    ) {
        when (key.style) {
            KeyStyle.SPACE -> {
                bgPaint.color = if (isPressed) palette.keyPressedBg else palette.keySpaceBg
                val r = RectF(rect.left, rect.top + dp(3f), rect.right, rect.bottom - dp(3f))
                canvas.drawRoundRect(r, pillRadius, pillRadius, bgPaint)
            }
            KeyStyle.ENTER -> {
                bgPaint.color = palette.keyEnterBg
                val insetH = if (borderless) rect.width() * 0.16f else 0f
                val insetV = if (borderless) dp(4f) else 0f
                val r = RectF(rect.left + insetH, rect.top + insetV, rect.right - insetH, rect.bottom - insetV)
                val rad = if (borderless) r.height() / 2f else pillRadius
                canvas.drawRoundRect(r, rad, rad, bgPaint)
                if (isPressed) {
                    bgPaint.color = Color.argb(40, 255, 255, 255)
                    canvas.drawRoundRect(r, rad, rad, bgPaint)
                }
            }
            KeyStyle.NORMAL -> {
                if (!borderless || isPressed) {
                    bgPaint.color = if (isPressed) palette.keyPressedBg else palette.keyNormalBg
                    canvas.drawRoundRect(rect, cornerRadius, cornerRadius, bgPaint)
                }
            }
            KeyStyle.MODIFIER -> {
                val isShiftActive = (key.action == KeyAction.Shift && shiftState == ShiftState.ONCE) ||
                    (key.action == KeyAction.CapsLock && shiftState == ShiftState.CAPS_LOCK)
                if (!borderless || isPressed || isShiftActive) {
                    bgPaint.color = when {
                        isPressed -> palette.keyPressedBg
                        isShiftActive -> Color.argb(38, Color.red(palette.activeAccent), Color.green(palette.activeAccent), Color.blue(palette.activeAccent))
                        else -> palette.keyModifierBg
                    }
                    canvas.drawRoundRect(rect, cornerRadius, cornerRadius, bgPaint)
                }
            }
        }
    }

    private fun drawKeyContent(canvas: Canvas, key: KeySpec, rect: RectF) {
        val cx = rect.centerX()
        val cy = rect.centerY()

        val secHint = key.secondary
        if (showSecondaryHint && !secHint.isNullOrEmpty() && key.style == KeyStyle.NORMAL) {
            secondaryPaint.color = palette.textSecondary
            secondaryPaint.textSize = (rect.height() * 0.24f).coerceIn(dp(10f), dp(14f))
            val sx = rect.right - dp(6f)
            val sy = rect.top + secondaryPaint.textSize + dp(4f)
            canvas.drawText(secHint, sx, sy, secondaryPaint)
        }

        if (key.iconType != KeyIcon.NONE) {
            val iconColor = when {
                key.style == KeyStyle.ENTER -> palette.textEnter
                key.action == KeyAction.CapsLock && shiftState == ShiftState.CAPS_LOCK -> palette.activeAccent
                key.action == KeyAction.Shift && shiftState != ShiftState.OFF -> palette.activeAccent
                else -> palette.textPrimary
            }
            drawKeyIcon(canvas, key.iconType, cx, cy, (rect.height() * 0.38f).coerceAtMost(dp(22f)), iconColor)
            return
        }

        if (key.label.isNotEmpty()) {
            textPaint.color = when (key.style) {
                KeyStyle.SPACE -> palette.textSpace
                KeyStyle.ENTER -> palette.textEnter
                else -> palette.textPrimary
            }
            val sizeFactor = when {
                key.style == KeyStyle.SPACE -> 0.30f
                key.label.length >= 3 -> 0.30f
                else -> 0.43f
            }
            textPaint.textSize = (rect.height() * sizeFactor).coerceIn(dp(13f), dp(25f))
            val fm = textPaint.fontMetrics
            val baseline = cy - (fm.ascent + fm.descent) / 2f
            canvas.drawText(key.label, cx, baseline, textPaint)
        }
    }

    private fun drawKeyIcon(canvas: Canvas, icon: KeyIcon, cx: Float, cy: Float, size: Float, color: Int) {
        iconPaint.color = color
        iconPaint.strokeWidth = dp(1.8f)
        iconFillPaint.color = color
        val half = size * 0.5f

        when (icon) {
            KeyIcon.BACKSPACE -> {
                val p = Path()
                p.moveTo(cx - half * 1.1f, cy)
                p.lineTo(cx - half * 0.45f, cy - half * 0.65f)
                p.lineTo(cx + half * 1.05f, cy - half * 0.65f)
                p.lineTo(cx + half * 1.05f, cy + half * 0.65f)
                p.lineTo(cx - half * 0.45f, cy + half * 0.65f)
                p.close()
                canvas.drawPath(p, iconPaint)
                val xOff = half * 0.28f
                val xCx = cx + half * 0.25f
                canvas.drawLine(xCx - xOff, cy - xOff, xCx + xOff, cy + xOff, iconPaint)
                canvas.drawLine(xCx + xOff, cy - xOff, xCx - xOff, cy + xOff, iconPaint)
            }
            KeyIcon.TAB -> {
                canvas.drawLine(cx - half * 0.9f, cy, cx + half * 0.45f, cy, iconPaint)
                canvas.drawLine(cx + half * 0.05f, cy - half * 0.42f, cx + half * 0.45f, cy, iconPaint)
                canvas.drawLine(cx + half * 0.05f, cy + half * 0.42f, cx + half * 0.45f, cy, iconPaint)
                canvas.drawLine(cx + half * 0.85f, cy - half * 0.52f, cx + half * 0.85f, cy + half * 0.52f, iconPaint)
            }
            KeyIcon.CAPS_LOCK -> {
                val p = Path()
                p.moveTo(cx - half * 0.52f, cy + half * 0.1f)
                p.lineTo(cx, cy - half * 0.52f)
                p.lineTo(cx + half * 0.52f, cy + half * 0.1f)
                canvas.drawPath(p, iconPaint)
                canvas.drawLine(cx - half * 0.52f, cy + half * 0.52f, cx + half * 0.52f, cy + half * 0.52f, iconPaint)
            }
            KeyIcon.SHIFT -> {
                val p = Path()
                p.moveTo(cx, cy - half * 0.78f)
                p.lineTo(cx + half * 0.78f, cy + half * 0.05f)
                p.lineTo(cx + half * 0.34f, cy + half * 0.05f)
                p.lineTo(cx + half * 0.34f, cy + half * 0.72f)
                p.lineTo(cx - half * 0.34f, cy + half * 0.72f)
                p.lineTo(cx - half * 0.34f, cy + half * 0.05f)
                p.lineTo(cx - half * 0.78f, cy + half * 0.05f)
                p.close()
                if (shiftState == ShiftState.CAPS_LOCK) {
                    canvas.drawPath(p, iconFillPaint)
                } else {
                    canvas.drawPath(p, iconPaint)
                }
            }
            KeyIcon.ENTER -> drawEnterActionIcon(canvas, cx, cy, half)
            KeyIcon.EMOJI -> {
                val r = half * 0.85f
                canvas.drawCircle(cx, cy, r, iconPaint)
                canvas.drawCircle(cx - r * 0.34f, cy - r * 0.22f, dp(1.3f), iconFillPaint)
                canvas.drawCircle(cx + r * 0.34f, cy - r * 0.22f, dp(1.3f), iconFillPaint)
                val smile = RectF(cx - r * 0.45f, cy - r * 0.25f, cx + r * 0.45f, cy + r * 0.52f)
                canvas.drawArc(smile, 20f, 140f, false, iconPaint)
            }
            KeyIcon.GLOBE -> {
                val r = half * 0.85f
                canvas.drawCircle(cx, cy, r, iconPaint)
                canvas.drawLine(cx - r, cy, cx + r, cy, iconPaint)
                canvas.drawLine(cx, cy - r, cx, cy + r, iconPaint)
                val oval = RectF(cx - r * 0.48f, cy - r, cx + r * 0.48f, cy + r)
                canvas.drawOval(oval, iconPaint)
            }
            KeyIcon.ARROW_LEFT -> {
                val p = Path()
                p.moveTo(cx - half * 0.35f, cy)
                p.lineTo(cx + half * 0.35f, cy - half * 0.48f)
                p.lineTo(cx + half * 0.35f, cy + half * 0.48f)
                p.close()
                canvas.drawPath(p, iconFillPaint)
            }
            KeyIcon.ARROW_RIGHT -> {
                val p = Path()
                p.moveTo(cx + half * 0.35f, cy)
                p.lineTo(cx - half * 0.35f, cy - half * 0.48f)
                p.lineTo(cx - half * 0.35f, cy + half * 0.48f)
                p.close()
                canvas.drawPath(p, iconFillPaint)
            }
            KeyIcon.NONE -> Unit
        }
    }

    private fun drawEnterActionIcon(canvas: Canvas, cx: Float, cy: Float, half: Float) {
        when (enterIconMode) {
            EnterIconMode.SEARCH -> {
                val r = half * 0.52f
                canvas.drawCircle(cx - half * 0.16f, cy - half * 0.16f, r, iconPaint)
                canvas.drawLine(cx + half * 0.22f, cy + half * 0.22f, cx + half * 0.72f, cy + half * 0.72f, iconPaint)
            }
            EnterIconMode.SEND -> {
                val p = Path()
                p.moveTo(cx - half * 0.72f, cy - half * 0.56f)
                p.lineTo(cx + half * 0.82f, cy)
                p.lineTo(cx - half * 0.72f, cy + half * 0.56f)
                p.lineTo(cx - half * 0.38f, cy)
                p.close()
                canvas.drawPath(p, iconFillPaint)
            }
            EnterIconMode.GO -> {
                canvas.drawLine(cx - half * 0.72f, cy, cx + half * 0.72f, cy, iconPaint)
                canvas.drawLine(cx + half * 0.22f, cy - half * 0.48f, cx + half * 0.72f, cy, iconPaint)
                canvas.drawLine(cx + half * 0.22f, cy + half * 0.48f, cx + half * 0.72f, cy, iconPaint)
            }
            EnterIconMode.NEXT -> {
                canvas.drawLine(cx - half * 0.75f, cy, cx + half * 0.38f, cy, iconPaint)
                canvas.drawLine(cx - half * 0.05f, cy - half * 0.42f, cx + half * 0.38f, cy, iconPaint)
                canvas.drawLine(cx - half * 0.05f, cy + half * 0.42f, cx + half * 0.38f, cy, iconPaint)
                canvas.drawLine(cx + half * 0.72f, cy - half * 0.52f, cx + half * 0.72f, cy + half * 0.52f, iconPaint)
            }
            EnterIconMode.DONE -> {
                val p = Path()
                p.moveTo(cx - half * 0.68f, cy + half * 0.02f)
                p.lineTo(cx - half * 0.16f, cy + half * 0.54f)
                p.lineTo(cx + half * 0.74f, cy - half * 0.48f)
                canvas.drawPath(p, iconPaint)
            }
            EnterIconMode.RETURN -> {
                val p = Path()
                p.moveTo(cx + half * 0.78f, cy - half * 0.48f)
                p.lineTo(cx + half * 0.78f, cy + half * 0.16f)
                p.lineTo(cx - half * 0.72f, cy + half * 0.16f)
                canvas.drawPath(p, iconPaint)
                canvas.drawLine(cx - half * 0.32f, cy - half * 0.24f, cx - half * 0.72f, cy + half * 0.16f, iconPaint)
                canvas.drawLine(cx - half * 0.32f, cy + half * 0.56f, cx - half * 0.72f, cy + half * 0.16f, iconPaint)
            }
        }
    }

    private fun drawKeyPopup(canvas: Canvas, keyRect: RectF, text: String) {
        val popW = keyRect.width().coerceAtLeast(dp(44f))
        val popH = dp(48f)
        val cx = keyRect.centerX().coerceIn(popW / 2f + dp(4f), width - popW / 2f - dp(4f))
        val top = (keyRect.top - popH - dp(6f)).coerceAtLeast(dp(2f))
        val popRect = RectF(cx - popW / 2f, top, cx + popW / 2f, top + popH)

        bgPaint.color = palette.popupBg
        canvas.drawRoundRect(popRect, dp(10f), dp(10f), bgPaint)
        popupBorderPaint.color = palette.popupBorder
        popupBorderPaint.strokeWidth = dp(1f)
        canvas.drawRoundRect(popRect, dp(10f), dp(10f), popupBorderPaint)

        textPaint.color = palette.textPrimary
        textPaint.textSize = dp(22f)
        val fm = textPaint.fontMetrics
        val baseline = popRect.centerY() - (fm.ascent + fm.descent) / 2f
        canvas.drawText(text, popRect.centerX(), baseline, textPaint)
    }

    private fun findKeyAt(x: Float, y: Float): Pair<KeySpec, RectF>? {
        for (pair in keyRects) {
            if (pair.second.contains(x, y)) return pair
        }
        var best: Pair<KeySpec, RectF>? = null
        var bestDist = Float.MAX_VALUE
        for (pair in keyRects) {
            val dx = pair.second.centerX() - x
            val dy = pair.second.centerY() - y
            val d = dx * dx + dy * dy
            if (d < bestDist) {
                bestDist = d
                best = pair
            }
        }
        return best
    }

    private fun fireHaptic() {
        if (hapticEnabled) {
            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
    }

    private fun cancelSessionRunnables(s: PointerSession) {
        s.repeatRunnable?.let { handler.removeCallbacks(it) }
        s.longPressRunnable?.let { handler.removeCallbacks(it) }
        s.repeatRunnable = null
        s.longPressRunnable = null
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val actionMasked = event.actionMasked
        val idx = event.actionIndex
        val pointerId = event.getPointerId(idx)

        when (actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val x = event.getX(idx)
                val y = event.getY(idx)
                val hit = findKeyAt(x, y) ?: return true
                val session = PointerSession(
                    pointerId = pointerId,
                    key = hit.first,
                    rect = hit.second,
                    downX = x,
                    downY = y,
                    lastSlideX = x,
                )
                activePointers[pointerId] = session
                fireHaptic()

                if (hit.first.action == KeyAction.Backspace ||
                    hit.first.action == KeyAction.ArrowLeft ||
                    hit.first.action == KeyAction.ArrowRight
                ) {
                    val rep = object : Runnable {
                        override fun run() {
                            val cur = activePointers[pointerId] ?: return
                            cur.consumedGesture = true
                            listener?.onKeyAction(cur.key.action)
                            handler.postDelayed(this, 65L)
                        }
                    }
                    session.repeatRunnable = rep
                    handler.postDelayed(rep, 420L)
                } else if (hit.first.action == KeyAction.SwitchLang) {
                    val lp = Runnable {
                        val cur = activePointers[pointerId] ?: return@Runnable
                        if (!cur.consumedGesture) {
                            cur.consumedGesture = true
                            fireHaptic()
                            listener?.onGlobeLongPress()
                        }
                    }
                    session.longPressRunnable = lp
                    handler.postDelayed(lp, 450L)
                } else if (longPressSymbolEnabled) {
                    val sec = hit.first.secondary
                    if (!sec.isNullOrEmpty()) {
                        val lp = Runnable {
                            val cur = activePointers[pointerId] ?: return@Runnable
                            if (!cur.consumedGesture) {
                                cur.consumedGesture = true
                                fireHaptic()
                                listener?.onSecondarySymbol(sec)
                                invalidate()
                            }
                        }
                        session.longPressRunnable = lp
                        handler.postDelayed(lp, 380L)
                    }
                }

                invalidate()
            }

            MotionEvent.ACTION_MOVE -> {
                val swipeUpThreshold = dp(26f)
                val spaceStepPx = dp(15f)
                val bsSwipeThreshold = dp(38f)

                for (pIdx in 0 until event.pointerCount) {
                    val pid = event.getPointerId(pIdx)
                    val session = activePointers[pid] ?: continue
                    val curX = event.getX(pIdx)
                    val curY = event.getY(pIdx)

                    if (session.key.action == KeyAction.Space && spacebarCursorEnabled) {
                        val dx = curX - session.lastSlideX
                        if (kotlin.math.abs(dx) >= spaceStepPx) {
                            val steps = (dx / spaceStepPx).toInt()
                            if (steps != 0) {
                                session.consumedGesture = true
                                session.lastSlideX += steps * spaceStepPx
                                listener?.onSpacebarCursorMove(steps)
                            }
                        }
                        continue
                    }

                    if (session.key.action == KeyAction.Backspace && backspaceSwipeDeleteEnabled && !session.consumedGesture) {
                        if (session.downX - curX >= bsSwipeThreshold) {
                            session.consumedGesture = true
                            cancelSessionRunnables(session)
                            fireHaptic()
                            listener?.onBackspaceSwipeDelete()
                        }
                        continue
                    }

                    if (swipeUpSymbolEnabled && !session.key.secondary.isNullOrEmpty() && !session.consumedGesture) {
                        val isUp = (session.downY - curY) >= swipeUpThreshold
                        if (isUp != session.showingSecondaryPreview) {
                            session.showingSecondaryPreview = isUp
                            invalidate()
                        }
                    }
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val session = activePointers.remove(pointerId)
                if (session != null) {
                    cancelSessionRunnables(session)
                    if (!session.consumedGesture) {
                        val sec = session.key.secondary
                        if (session.showingSecondaryPreview && !sec.isNullOrEmpty()) {
                            listener?.onSecondarySymbol(sec)
                        } else {
                            listener?.onKeyAction(session.key.action)
                        }
                    }
                }
                invalidate()
            }

            MotionEvent.ACTION_CANCEL -> {
                for (s in activePointers.values) {
                    cancelSessionRunnables(s)
                }
                activePointers.clear()
                invalidate()
            }
        }
        return true
    }
}
