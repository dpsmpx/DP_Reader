// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader

import android.content.Context
import android.graphics.Canvas
import android.text.Layout
import android.text.TextPaint
import android.graphics.Paint
import android.graphics.Path
import android.util.TypedValue
import android.view.Gravity
import android.widget.TextView
import com.dpsmpx.dpreader.model.ReadingFrame
import com.dpsmpx.dpreader.model.SourceRange

internal class ReaderWordView(context: Context) : TextView(context) {
    var highlight = true
    var focusColor: Int? = null
    private var targetX = 50
    private var targetY = 50

    fun position(x: Int, y: Int) {
        targetX = x.coerceIn(0, 100)
        targetY = y.coerceIn(0, 100)
        invalidate()
    }

    var marker: SourceRange? = null
        private set
    private val markerPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val arrow = Path()
    private val unit = resources.displayMetrics.density
    private val reserve = kotlin.math.ceil(12 * unit).toInt()
    private val accent = TypedValue().also {
        context.theme.resolveAttribute(android.R.attr.colorAccent, it, true)
    }.data

    private val probe = TextPaint()
    private var fitWidth = -1
    var preferredSizeSp = 34
        set(value) {
            field = value
            fitWidth = -1
            requestLayout()
        }
    var afterDraw: (() -> Unit)? = null

    init {
        gravity = Gravity.CENTER
        hyphenationFrequency = Layout.HYPHENATION_FREQUENCY_NONE
    }

    private fun pixels(sp: Int) = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_SP, sp.toFloat(), resources.displayMetrics
    )

    // Measure the shaped run at the preferred size, never at the previous frame's fitted size.
    private fun fit(value: CharSequence, widthPx: Int) {
        fitWidth = widthPx
        val available = widthPx - compoundPaddingLeft - compoundPaddingRight
        val preferred = pixels(preferredSizeSp)
        val floor = minOf(preferred, pixels(16))
        val size = when {
            available <= 0 || value.isEmpty() -> preferred
            value.length > 512 -> floor
            else -> {
                probe.set(paint)
                probe.textSize = preferred
                val desired = Layout.getDesiredWidth(value, probe)
                if (desired <= available) preferred
                else (preferred * (available - 1) * 0.97f / desired).coerceIn(floor, preferred)
            }
        }
        if (textSize != size) setTextSize(TypedValue.COMPLEX_UNIT_PX, size)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val widthPx = MeasureSpec.getSize(widthMeasureSpec)
        if (widthPx != fitWidth) fit(text, widthPx)
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    fun display(frame: ReadingFrame?) {
        val next = frame?.focus?.takeIf { highlight }
        if ((marker == null) != (next == null)) {
            val extra = if (next != null) reserve else -reserve
            setPadding(paddingLeft, paddingTop, paddingRight, paddingBottom + extra)
            setLineSpacing(if (next == null) 0f else reserve.toFloat(), 1f)
        }
        marker = next
        val value = frame?.displayText.orEmpty()
        fit(value, width)
        text = value
        invalidate()
    }

    private fun drawMarker(canvas: Canvas, line: Layout, range: SourceRange) {
        if (range.endExclusive > line.text.length) return
        val row = line.getLineForOffset(range.start)
        val start = line.getPrimaryHorizontal(range.start)
        val end = when {
            line.getLineForOffset(range.endExclusive) == row -> line.getPrimaryHorizontal(range.endExclusive)
            line.isRtlCharAt(range.start) -> line.getLineLeft(row)
            else -> line.getLineRight(row)
        }
        val cx = compoundPaddingLeft + (start + end) / 2f
        val top = totalPaddingTop + line.getLineBaseline(row) + paint.descent() + unit
        markerPaint.color = focusColor ?: accent
        arrow.rewind()
        arrow.moveTo(cx, top)
        arrow.lineTo(cx - 5 * unit, top + 6 * unit)
        arrow.lineTo(cx + 5 * unit, top + 6 * unit)
        arrow.close()
        canvas.drawPath(arrow, markerPaint)
    }

    override fun performClick(): Boolean = isClickable && super.performClick()

    override fun onDraw(canvas: Canvas) {
        val line = layout
        if (line == null || line.lineCount == 0) {
            super.onDraw(canvas)
            return
        }
        // Keep the entire layout inside the padded field, even at the slider extremes.
        val available = (height - paddingTop - paddingBottom - line.height).coerceAtLeast(0)
        val dy = available * (targetY - 50) / 100f
        var dx = 0f
        if (line.lineCount == 1) {
            val left = line.getLineLeft(0)
            val right = line.getLineRight(0)
            val center = (left + right) / 2f
            if (-left <= line.width - right) {
                dx = (line.width * targetX / 100f - center).coerceIn(-left, line.width - right)
            }
        }
        val saved = canvas.save()
        canvas.translate(dx, dy)
        super.onDraw(canvas)
        marker?.let { drawMarker(canvas, line, it) }
        canvas.restoreToCount(saved)
        val done = afterDraw
        afterDraw = null
        done?.invoke()
    }
}
