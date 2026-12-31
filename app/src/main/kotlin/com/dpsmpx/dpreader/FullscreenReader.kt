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
    look: Appearance,
    toggle: () -> Unit,
    seek: (Int) -> Unit,
    swipe: (Int) -> Unit,
    reposition: (Int, Int) -> Unit
) : Dialog(activity, look.style) {
    private val ui = ReaderStyle(context)
    val word = ReaderWordView(context)
    private val viewport = ScrollView(context).apply {
        isFillViewport = true
        addView(word, FrameLayout.LayoutParams(-1, -2))
    }
    private var playing = false
    private var positionLabel: CharSequence = ""
    private val progress = TextView(context)
    private val move = ToggleButton(context)
    private val controls = LinearLayout(context)
    private fun button(label: Int, action: () -> Unit) = Button(context).apply {
        ui.style(this, primary = label == R.string.play)
        setText(label)
        setOnClickListener { action() }
        controls.addView(this, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(ui.dp(4), 0, ui.dp(4), 0) })
    }
    private val previous = button(R.string.previous) { seek(-1) }
    private val play = button(R.string.play, toggle)
    private val next = button(R.string.next) { seek(1) }

    init {
        val prefs = activity.getPreferences(Activity.MODE_PRIVATE)
        val panel = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = Build.VERSION.SDK_INT < 30
            setBackgroundColor(ui.background)
            setPadding(ui.dp(8), ui.dp(8), ui.dp(8), ui.dp(16))
            gravity = Gravity.CENTER_HORIZONTAL
        }
        val gestures = CheckBox(context).apply {
            id = R.id.full_gestures
            setText(R.string.full_gestures_label)
            isChecked = prefs.getBoolean("full_gestures", false)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("full_gestures", checked).apply()
            }
        }
        val top = LinearLayout(context)
        top.addView(gestures, LinearLayout.LayoutParams(0, -2, 1f))
        move.id = R.id.full_move
        move.textOn = context.getString(R.string.full_move)
        move.textOff = move.textOn
        move.text = move.textOn
        top.addView(move)
        top.addView(Button(context).apply {
            ui.style(this, quiet = true)
            id = R.id.full_exit
            setText(R.string.full_exit)
            setOnClickListener { dismiss() }
        })
        panel.addView(top)
        word.id = R.id.full_word
        look.applyTo(word)
        word.setOnClickListener { toggle() }
        word.isClickable = gestures.isChecked
        gestures.setOnClickListener { word.isClickable = gestures.isChecked && !move.isChecked }
        var savedX = look.x
        var savedY = look.y
        var tracking = false
        move.setOnCheckedChangeListener { _, active ->
            tracking = false
            word.position(savedX, savedY)
            if (active && playing) toggle()
            word.isClickable = !active && gestures.isChecked
            gestures.isEnabled = !active
            progress.text = if (active) context.getString(R.string.move_hint) else positionLabel
        }
        val threshold = 48 * context.resources.displayMetrics.density
        var x = 0f
        var y = 0f
        word.setOnTouchListener { view, event ->
            if (move.isChecked) {
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> { tracking = true; x = event.x; y = event.y }
                    MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_CANCEL -> {
                        tracking = false
                        word.position(savedX, savedY)
                    }
                    MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> if (tracking) {
                        val px = (100 * event.x / view.width.coerceAtLeast(1)).toInt().coerceIn(0, 100)
                        val py = (100 * event.y / view.height.coerceAtLeast(1)).toInt().coerceIn(0, 100)
                        word.position(px, py)
                        if (event.actionMasked == MotionEvent.ACTION_UP) {
                            tracking = false
                            savedX = px
                            savedY = py
                            reposition(px, py)
                        }
                    }
                }
                return@setOnTouchListener true
            }
            if (!gestures.isChecked) return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> { tracking = true; x = event.x; y = event.y }
                MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> tracking = false
                MotionEvent.ACTION_UP -> if (tracking) {
                    tracking = false
                    val dx = event.x - x
                    val dy = event.y - y
                    if (abs(dx) >= threshold && abs(dx) > abs(dy)) swipe(if (dx < 0) 1 else -1)
                    else if (abs(dx) < threshold / 3 && abs(dy) < threshold / 3) view.performClick()
                }
            }
            true
        }
        panel.addView(viewport, LinearLayout.LayoutParams(-1, 0, 1f))
        progress.gravity = Gravity.CENTER
        progress.setTextColor(ui.muted)
        progress.setPadding(0, ui.dp(12), 0, ui.dp(16))
        panel.addView(progress)
        play.id = R.id.full_play
        next.id = R.id.full_next
        panel.addView(controls)
        if (Build.VERSION.SDK_INT >= 30) {
            // Transient system bars overlay the reader. Only permanent cutouts change its bounds.
            window!!.setDecorFitsSystemWindows(false)
            panel.setOnApplyWindowInsetsListener { view, insets ->
                val safe = insets.getInsetsIgnoringVisibility(WindowInsets.Type.displayCutout())
                view.setPadding(ui.dp(8) + safe.left, ui.dp(8) + safe.top,
                    ui.dp(8) + safe.right, ui.dp(16) + safe.bottom)
                insets
            }
        }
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
        if (word.text.toString() != player.frame?.displayText) viewport.scrollTo(0, 0)
        word.display(player.frame)
        playing = player.state == Playback.State.PLAYING
        if (playing) move.isChecked = false
        positionLabel = position
        if (!move.isChecked) progress.text = position
        word.keepScreenOn = playing
        play.setText(if (word.keepScreenOn) R.string.pause else R.string.play)
        previous.isEnabled = player.index > 0
        next.isEnabled = player.index + 1 < player.size
    }
}
