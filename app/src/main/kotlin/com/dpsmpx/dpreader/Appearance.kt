// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader

import android.app.Activity
import android.app.AlertDialog
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.*
import com.dpsmpx.dpreader.rsvp.Presentation
import com.dpsmpx.dpreader.rsvp.ReadingMode
import com.dpsmpx.dpreader.rsvp.Playback
import com.dpsmpx.dpreader.text.WordIndex

internal data class Appearance(
    val themeIndex: Int, val font: Int, val size: Int, val spacing: Int,
    val highlight: Boolean, val color: String, val x: Int, val y: Int, val swipe: Int,
    val pinned: Boolean
) {
    val style get() = when (themeIndex) {
        1 -> R.style.ReaderLight
        2 -> R.style.ReaderDark
        3 -> R.style.ReaderBlack
        else -> R.style.AppTheme
    }

    companion object {
        private val hex = Regex("#?[0-9a-fA-F]{6}")
        fun read(p: SharedPreferences) = Appearance(
            p.getInt("theme", 0).coerceIn(0, 3), p.getInt("font", 0).coerceIn(0, 3),
            p.getInt("font_size", 34).coerceIn(18, 60), p.getInt("spacing", 0).coerceIn(0, 20),
            p.getBoolean("highlight", true), p.getString("focus_color", null)?.takeIf(hex::matches).orEmpty(),
            p.getInt("focus_x", 50).coerceIn(0, 100), p.getInt("focus_y", 50).coerceIn(0, 100),
            p.getInt("swipe", 0).coerceIn(0, 4), p.getBoolean("pin_guide", false)
        )
    }

    fun save(p: SharedPreferences) {
        p.edit().putInt("theme", themeIndex).putInt("font", font).putInt("font_size", size)
            .putInt("spacing", spacing).putBoolean("highlight", highlight).putString("focus_color", color)
            .putInt("focus_x", x).putInt("focus_y", y).putInt("swipe", swipe)
            .putBoolean("pin_guide", pinned).apply()
    }

    fun applyTo(view: ReaderWordView) {
        view.preferredSizeSp = size
        view.typeface = when (font) {
            1 -> view.resources.getFont(R.font.roboto)
            2 -> view.resources.getFont(R.font.roboto_slab)
            3 -> Typeface.MONOSPACE
            else -> Typeface.DEFAULT
        }
        view.letterSpacing = spacing / 100f
        view.highlight = highlight
        view.pinned = pinned
        view.focusColor = if (hex.matches(color)) Color.parseColor("#" + color.removePrefix("#")) else null
        view.position(x, y)
    }

    fun dialog(activity: Activity, commit: (Appearance) -> Unit): AlertDialog = with(activity) {
        val pad = (16 * resources.displayMetrics.density).toInt()
        val panel = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, 0, pad, pad)
        }
        val example = Playback(WordIndex.build(getString(R.string.preview_word)),
            presentation = Presentation(ReadingMode.ADAPTIVE)).frame
        val preview = ReaderWordView(activity).apply { id = R.id.look_preview }
        var update: () -> Unit = {}
        fun spinner(key: Int, label: Int, options: Int, selected: Int): Spinner {
            panel.addView(TextView(activity).apply { setText(label); labelFor = key })
            return Spinner(activity).apply {
                id = key
                adapter = ArrayAdapter.createFromResource(activity, options, android.R.layout.simple_spinner_item)
                    .apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
                setSelection(selected)
                onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                    override fun onItemSelected(parent: AdapterView<*>, item: View?, pos: Int, row: Long) = update()
                    override fun onNothingSelected(parent: AdapterView<*>) {}
                }
                panel.addView(this)
            }
        }
        fun slider(key: Int, label: Int, limit: Int, initial: Int, offset: Int = 0): SeekBar {
            val caption = TextView(activity).apply { labelFor = key; text = getString(label, initial) }
            panel.addView(caption)
            return SeekBar(activity).apply {
                id = key
                max = limit
                progress = initial - offset
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onStartTrackingTouch(bar: SeekBar) {}
                    override fun onStopTrackingTouch(bar: SeekBar) {}
                    override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) {
                        caption.text = getString(label, value + offset)
                        update()
                    }
                })
                panel.addView(this)
            }
        }
        val themeChoice = spinner(R.id.look_theme, R.string.look_theme, R.array.theme_options, themeIndex)
        val face = spinner(R.id.look_font, R.string.look_font, R.array.font_options, font)
        val scale = slider(R.id.reader_font_slider, R.string.font_value, 42, size, 18)
        val gap = slider(R.id.look_spacing, R.string.look_spacing, 20, spacing)
        val mark = CheckBox(activity).apply {
            id = R.id.look_focus
            setText(R.string.look_focus)
            isChecked = highlight
            panel.addView(this)
        }
        val pin = CheckBox(activity).apply {
            id = R.id.look_pin
            setText(R.string.look_pin)
            isChecked = pinned
            panel.addView(this)
        }
        val field = EditText(activity).apply {
            id = R.id.look_color
            hint = getString(R.string.look_color)
            setSingleLine()
            setText(color)
            panel.addView(this)
        }
        val horizontal = slider(R.id.look_x, R.string.look_x, 100, x)
        val vertical = slider(R.id.look_y, R.string.look_y, 100, y)
        panel.addView(Button(activity).apply {
            id = R.id.look_reset
            setText(R.string.look_reset)
            setOnClickListener { horizontal.progress = 50; vertical.progress = 50 }
        })
        val action = spinner(R.id.look_swipe, R.string.look_swipe, R.array.swipe_options, swipe)
        fun selected() = Appearance(themeChoice.selectedItemPosition, face.selectedItemPosition,
            scale.progress + 18, gap.progress, mark.isChecked, field.text.toString().trim(),
            horizontal.progress, vertical.progress, action.selectedItemPosition, pin.isChecked)
        update = {
            val look = selected()
            val themed = android.view.ContextThemeWrapper(activity, look.style)
            val colors = themed.obtainStyledAttributes(R.styleable.ReaderPreview)
            preview.setBackgroundColor(colors.getColor(R.styleable.ReaderPreview_android_colorBackground, Color.BLACK))
            preview.setTextColor(colors.getColor(R.styleable.ReaderPreview_android_textColorPrimary, Color.WHITE))
            look.applyTo(preview)
            if (preview.focusColor == null) preview.focusColor = colors.getColor(R.styleable.ReaderPreview_android_colorAccent, Color.CYAN)
            colors.recycle()
            pin.isEnabled = mark.isChecked
            field.isEnabled = mark.isChecked
            preview.display(example)
        }
        pin.setOnCheckedChangeListener { _, _ -> update() }
        mark.setOnCheckedChangeListener { _, _ -> update() }
        field.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) = update()
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })
        update()
        val content = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            addView(preview, LinearLayout.LayoutParams(-1, minOf(pad * 8, resources.displayMetrics.heightPixels / 5)))
            addView(ScrollView(activity).apply { addView(panel) }, LinearLayout.LayoutParams(-1, -2, 1f))
        }
        val dialog = AlertDialog.Builder(activity).setTitle(R.string.appearance).setView(content)
            .setNegativeButton(android.R.string.cancel, null).setPositiveButton(android.R.string.ok, null).create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val look = selected()
                if (look.highlight && look.color.isNotEmpty() && !hex.matches(look.color)) {
                    field.error = getString(R.string.look_error)
                    field.requestFocus()
                } else {
                    dialog.dismiss()
                    commit(if (look.highlight) look else look.copy(color = color))
                }
            }
        }
        dialog
    }
}
