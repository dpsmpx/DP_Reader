// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader

import android.app.Activity
import android.app.Dialog
import android.os.Build
import android.view.*
import android.widget.*
import com.dpsmpx.dpreader.rsvp.Playback
import kotlin.math.abs

internal class FullscreenReader(
    activity: Activity,
    fontSize: Int,
    toggle: () -> Unit,
    seek: (Int) -> Unit
) : Dialog(activity, R.style.AppTheme) {
    private val word = ReaderWordView(context)
    private val progress = TextView(context)
    private val controls = LinearLayout(context)
    private fun button(label: Int, action: () -> Unit) = Button(context).apply {
        setText(label)
        setOnClickListener { action() }
        controls.addView(this, LinearLayout.LayoutParams(0, -2, 1f))
    }
    private val previous = button(R.string.previous) { seek(-1) }
    private val play = button(R.string.play, toggle)
    private val next = button(R.string.next) { seek(1) }

    init {
        val prefs = activity.getPreferences(Activity.MODE_PRIVATE)
        val panel = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            gravity = Gravity.CENTER_HORIZONTAL
        }
        val gestures = CheckBox(context).apply {
            id = R.id.full_gestures
            setText(R.string.full_gestures)
            isChecked = prefs.getBoolean("full_gestures", false)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("full_gestures", checked).apply()
            }
        }
        val top = LinearLayout(context)
        top.addView(gestures, LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(Button(context).apply {
            id = R.id.full_exit
            setText(R.string.full_exit)
            setOnClickListener { dismiss() }
        })
        panel.addView(top)
        word.id = R.id.full_word
        word.textSize = fontSize.toFloat()
        word.setOnClickListener { toggle() }
        word.isClickable = gestures.isChecked
        gestures.setOnClickListener { word.isClickable = gestures.isChecked }
        val threshold = 48 * context.resources.displayMetrics.density
        var x = 0f
        var y = 0f
        var tracking = false
        word.setOnTouchListener { view, event ->
            if (!gestures.isChecked) return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> { tracking = true; x = event.x; y = event.y }
                MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> tracking = false
                MotionEvent.ACTION_UP -> if (tracking) {
                    tracking = false
                    val dx = event.x - x
                    val dy = event.y - y
                    if (abs(dx) >= threshold && abs(dx) > abs(dy)) seek(if (dx < 0) 1 else -1)
                    else if (abs(dx) < threshold / 3 && abs(dy) < threshold / 3) view.performClick()
                }
            }
            true
        }
        panel.addView(word, LinearLayout.LayoutParams(-1, 0, 1f))
        progress.gravity = Gravity.CENTER
        panel.addView(progress)
        play.id = R.id.full_play
        panel.addView(controls)
        setContentView(panel)
        window!!.setLayout(-1, -1)
    }

    @Suppress("DEPRECATION")
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) return
        val w = window ?: return
        if (Build.VERSION.SDK_INT >= 30) {
            w.insetsController?.apply {
                systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(WindowInsets.Type.systemBars())
            }
        } else {
            w.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
        }
    }

    fun display(player: Playback, position: CharSequence) {
        word.display(player.frame)
        progress.text = position
        word.keepScreenOn = player.state == Playback.State.PLAYING
        play.setText(if (word.keepScreenOn) R.string.pause else R.string.play)
        previous.isEnabled = player.index > 0
        next.isEnabled = player.index + 1 < player.size
    }
}
