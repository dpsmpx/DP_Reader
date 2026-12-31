// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

internal class ReaderStyle(private val context: Context) {
    fun dp(value: Int) = (value * context.resources.displayMetrics.density + 0.5f).toInt()
    private fun color(attr: Int) = TypedValue().also { context.theme.resolveAttribute(attr, it, true) }.data
    val background = color(android.R.attr.colorBackground)
    private val light = Color.red(background) > 160
    val accent = color(android.R.attr.colorAccent)
    val ink = Color.parseColor(if (light) "#282923" else "#F3F1E8")
    val muted = Color.parseColor(if (light) "#65665F" else "#B5B6B1")
    val surface = Color.parseColor(when {
        light -> "#FFFFFF"
        background == Color.BLACK -> "#101010"
        else -> "#2B2D31"
    })
    private val soft = Color.parseColor(if (light) "#EAE9E2" else "#37393E")
    private val gold = Color.parseColor("#F3C54C")
    val mono: Typeface = Typeface.create("monospace", Typeface.NORMAL)
    val medium: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    fun shape(fill: Int, radius: Int = 16) = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(radius).toFloat()
    }

    fun style(button: Button, primary: Boolean = false, quiet: Boolean = false) = button.apply {
        val fg = if (primary) Color.parseColor("#24231F") else if (quiet) muted else ink
        val fill = if (primary) gold else if (quiet) Color.TRANSPARENT else soft
        isAllCaps = false
        stateListAnimator = null
        elevation = 0f
        minWidth = 0
        minimumWidth = 0
        minHeight = dp(48)
        minimumHeight = dp(48)
        textSize = if (primary) 16f else 14f
        typeface = medium
        letterSpacing = 0f
        gravity = Gravity.CENTER
        setPadding(dp(8), dp(8), dp(8), dp(8))
        backgroundTintList = null
        background = RippleDrawable(ColorStateList.valueOf(0x337F7F7F), shape(fill), shape(Color.WHITE))
        setTextColor(ColorStateList(arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()),
            intArrayOf((fg and 0xffffff) or 0x66000000, fg)))
    }

    fun row(vararg views: TextView) = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        views.forEachIndexed { index, view ->
            addView(view, LinearLayout.LayoutParams(0, -2, 1f).apply {
                if (index > 0) marginStart = dp(8)
            })
        }
    }
}
