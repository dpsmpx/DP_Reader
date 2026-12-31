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
    var pinned = false
    var focusColor: Int? = null
    private var targetX = 50
    private var targetY = 50

    fun position(x: Int, y: Int) {
        if (pinned && x != targetX) {
            fitWidth = -1
            requestLayout()
        }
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
    private val metrics = Paint.FontMetricsInt()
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
                val range = marker
                var scale = available / desired
                // Leave room on both sides of the pinned letter before applying the 16 sp floor.
                if (pinned && range != null && desired > 0 && range.endExclusive <= value.length) {
                    val rtl = android.text.TextDirectionHeuristics.FIRSTSTRONG_LTR.isRtl(value, 0, value.length)
                    val a = probe.getRunAdvance(value, 0, value.length, 0, value.length, rtl, range.start)
                    val b = probe.getRunAdvance(value, 0, value.length, 0, value.length, rtl, range.endExclusive)
                    val advance = (a + b) / 2f
                    val left = if (rtl) desired - advance else advance
                    val target = available * targetX / 100f
                    if (left > 0) scale = minOf(scale, target / left)
                    if (desired > left) scale = minOf(scale, (available - target) / (desired - left))
                }
                if (scale >= 1f) preferred else (preferred * scale * 0.97f).coerceIn(floor, preferred)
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

    private fun markerCenter(line: Layout, range: SourceRange, row: Int): Float {
        val start = line.getPrimaryHorizontal(range.start)
        val end = when {
            line.getLineForOffset(range.endExclusive) == row -> line.getPrimaryHorizontal(range.endExclusive)
            line.isRtlCharAt(range.start) -> line.getLineLeft(row)
            else -> line.getLineRight(row)
        }
        return (start + end) / 2f
    }

    private fun drawMarker(canvas: Canvas, cx: Float, top: Float) {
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
        var dy = available * (targetY - 50) / 100f
        val range = marker?.takeIf { it.endExclusive <= line.text.length }
        val row = range?.let { line.getLineForOffset(it.start) } ?: 0
        val anchor = range?.let { markerCenter(line, it, row) }
        val top = totalPaddingTop + line.getLineBaseline(row) + paint.descent() + unit
        val fixed = pinned && anchor != null && line.lineCount == 1
        if (fixed) {
            // Use the preferred font as the vertical reference, even if this word shrank.
            probe.set(paint)
            probe.textSize = pixels(preferredSizeSp)
            probe.getFontMetricsInt(metrics)
            val free = (height - paddingTop - paddingBottom - (metrics.bottom - metrics.top)).coerceAtLeast(0)
            val target = paddingTop + free * targetY / 100f - metrics.top + probe.descent() + unit
            val minShift = (paddingTop - totalPaddingTop).toFloat()
            dy = (target - top).coerceIn(minShift, minShift + available)
        }
        var dx = 0f
        if (line.lineCount == 1) {
            val left = line.getLineLeft(0)
            val right = line.getLineRight(0)
            val center = if (fixed) anchor else (left + right) / 2f
            if (-left <= line.width - right) {
                dx = (line.width * targetX / 100f - center).coerceIn(-left, line.width - right)
            }
        }
        val saved = canvas.save()
        canvas.translate(dx, dy)
        super.onDraw(canvas)
        if (anchor != null) drawMarker(canvas, compoundPaddingLeft + anchor, top)
        canvas.restoreToCount(saved)
        val done = afterDraw
        afterDraw = null
        done?.invoke()
    }
}
