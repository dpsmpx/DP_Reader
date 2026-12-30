// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader

import android.app.Activity
import android.app.AlertDialog
import android.content.SharedPreferences
import android.view.View
import android.widget.*
import com.dpsmpx.dpreader.rsvp.Presentation
import com.dpsmpx.dpreader.rsvp.ReadingMode

internal data class ModeSettings(val presentation: Presentation, val preview: Boolean) {
    companion object {
        fun read(prefs: SharedPreferences): ModeSettings {
            val mode = ReadingMode.entries.firstOrNull { it.name == prefs.getString("reading_mode", null) }
                ?: ReadingMode.ADAPTIVE
            return ModeSettings(
                Presentation(mode, prefs.getInt("pause_strength", 100).coerceIn(50, 150),
                    prefs.getInt("group_size", 3).coerceIn(2, 5)),
                prefs.getBoolean("context_preview", false)
            )
        }
    }

    fun save(prefs: SharedPreferences) {
        prefs.edit().putString("reading_mode", presentation.mode.name)
            .putInt("pause_strength", presentation.strength)
            .putInt("group_size", presentation.groupSize)
            .putBoolean("context_preview", preview).apply()
    }

    val title get() = when (presentation.mode) {
        ReadingMode.CHARACTER -> R.string.mode_character
        ReadingMode.ORP -> R.string.mode_orp
        ReadingMode.CLASSIC -> R.string.mode_classic
        ReadingMode.ADAPTIVE -> R.string.mode_adaptive
        ReadingMode.CHUNK -> R.string.mode_chunk
    }

    fun dialog(activity: Activity, applySettings: (ModeSettings) -> Unit): AlertDialog = with(activity) {
        val padding = (20 * resources.displayMetrics.density).toInt()
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padding, 0, padding, padding)
        }
        val choices = RadioGroup(this)
        fun choice(viewId: Int, title: Int, mode: ReadingMode) {
            choices.addView(RadioButton(activity).apply { id = viewId; setText(title) })
            if (mode == presentation.mode) choices.check(viewId)
        }
        choice(R.id.mode_classic, R.string.mode_classic, ReadingMode.CLASSIC)
        choice(R.id.mode_adaptive, R.string.mode_adaptive, ReadingMode.ADAPTIVE)
        choice(R.id.mode_chunk, R.string.mode_chunk, ReadingMode.CHUNK)
        choice(R.id.mode_character, R.string.mode_character, ReadingMode.CHARACTER)
        choice(R.id.mode_orp, R.string.mode_orp, ReadingMode.ORP)
        panel.addView(choices)
        val explanation = TextView(this).apply { textSize = 16f }
        panel.addView(explanation)

        fun slider(viewId: Int, label: Int, minimum: Int, maxValue: Int, value: Int): Pair<TextView, SeekBar> {
            val caption = TextView(activity).apply {
                textSize = 16f
                setPadding(0, padding, 0, 0)
                labelFor = viewId
            }
            panel.addView(caption)
            val bar = SeekBar(activity).apply {
                id = viewId
                max = maxValue - minimum
                progress = value - minimum
            }
            fun update() {
                caption.text = getString(label, minimum + bar.progress)
                bar.contentDescription = caption.text
            }
            update()
            bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onStartTrackingTouch(bar: SeekBar) {}
                override fun onStopTrackingTouch(bar: SeekBar) {}
                override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) = update()
            })
            panel.addView(bar)
            return caption to bar
        }
        val (strengthLabel, strength) = slider(R.id.mode_strength, R.string.mode_strength, 50, 150, presentation.strength)
        val (groupLabel, group) = slider(R.id.mode_group_size, R.string.mode_group_size, 2, 5, presentation.groupSize)
        fun selected() = when (choices.checkedRadioButtonId) {
            R.id.mode_character -> ReadingMode.CHARACTER
            R.id.mode_orp -> ReadingMode.ORP
            R.id.mode_classic -> ReadingMode.CLASSIC
            R.id.mode_chunk -> ReadingMode.CHUNK
            else -> ReadingMode.ADAPTIVE
        }
        fun refresh() {
            explanation.setText(when (selected()) {
                ReadingMode.CHARACTER -> R.string.character_description
                ReadingMode.ORP -> R.string.orp_description
                ReadingMode.CLASSIC -> R.string.classic_description
                ReadingMode.ADAPTIVE -> R.string.adaptive_description
                ReadingMode.CHUNK -> R.string.chunk_description
            })
            strength.visibility = if (selected() == ReadingMode.ADAPTIVE) View.VISIBLE else View.GONE
            strengthLabel.visibility = strength.visibility
            group.visibility = if (selected() == ReadingMode.CHUNK) View.VISIBLE else View.GONE
            groupLabel.visibility = group.visibility
        }
        choices.setOnCheckedChangeListener { _, _ -> refresh() }
        refresh()
        val contextPreview = CheckBox(this).apply {
            id = R.id.mode_context
            setText(R.string.mode_context)
            isChecked = preview
            setPadding(0, padding, 0, 0)
        }
        panel.addView(contextPreview)
        AlertDialog.Builder(this).setTitle(R.string.mode_settings)
            .setView(ScrollView(this).apply { addView(panel) })
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                applySettings(ModeSettings(
                    Presentation(selected(), 50 + strength.progress, 2 + group.progress), contextPreview.isChecked
                ))
            }.create()
    }
}
