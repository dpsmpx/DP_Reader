// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader

import android.content.Context
import android.graphics.Canvas
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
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

    private var anchor: SourceRange? = null
    private val accent = TypedValue().also {
        context.theme.resolveAttribute(android.R.attr.colorAccent, it, true)
    }.data

    init { gravity = Gravity.CENTER }

    fun display(frame: ReadingFrame?) {
        val focus = frame?.focus
        anchor = focus
        text = if (frame == null || focus == null || !highlight) frame?.displayText.orEmpty()
        else SpannableString(frame.displayText).apply {
            setSpan(ForegroundColorSpan(focusColor ?: accent), focus.start, focus.endExclusive, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    override fun performClick(): Boolean = isClickable && super.performClick()

    override fun onDraw(canvas: Canvas) {
        val focus = anchor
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
            val center = if (focus != null && focus.endExclusive <= line.text.length)
                (line.getPrimaryHorizontal(focus.start) + line.getPrimaryHorizontal(focus.endExclusive)) / 2f
            else (left + right) / 2f
            if (-left <= line.width - right) {
                dx = (line.width * targetX / 100f - center).coerceIn(-left, line.width - right)
            }
        }
        val saved = canvas.save()
        canvas.translate(dx, dy)
        super.onDraw(canvas)
        canvas.restoreToCount(saved)
    }
}
