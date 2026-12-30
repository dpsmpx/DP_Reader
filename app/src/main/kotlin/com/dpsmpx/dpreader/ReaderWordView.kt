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
    private var anchor: SourceRange? = null
    private val accent = TypedValue().also {
        context.theme.resolveAttribute(android.R.attr.colorAccent, it, true)
    }.data

    init { gravity = Gravity.CENTER }

    fun display(frame: ReadingFrame?) {
        val focus = frame?.focus
        anchor = focus
        text = if (frame == null || focus == null) frame?.displayText.orEmpty()
        else SpannableString(frame.displayText).apply {
            setSpan(ForegroundColorSpan(accent), focus.start, focus.endExclusive, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    override fun performClick(): Boolean = isClickable && super.performClick()

    override fun onDraw(canvas: Canvas) {
        val focus = anchor
        val line = layout
        if (focus == null || line == null || line.lineCount != 1 || focus.endExclusive > line.text.length) {
            super.onDraw(canvas)
            return
        }
        // Layout coordinates include centering and glyph shaping. Keep both edges visible.
        val center = (line.getPrimaryHorizontal(focus.start) + line.getPrimaryHorizontal(focus.endExclusive)) / 2f
        val left = -line.getLineLeft(0)
        val right = line.width - line.getLineRight(0)
        val shift = if (left <= right) (line.width / 2f - center).coerceIn(left, right) else 0f
        val saved = canvas.save()
        canvas.translate(shift, 0f)
        super.onDraw(canvas)
        canvas.restoreToCount(saved)
    }
}
