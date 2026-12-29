// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader

import android.app.AlertDialog
import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.EditText
import android.widget.SeekBar
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class ReaderSettingsTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun localizedReaderResources() {
        for ((language, label) in listOf("ru" to "Читать", "en" to "Play")) {
            val configuration = Configuration(context.resources.configuration)
            configuration.setLocale(Locale.forLanguageTag(language))
            val local = context.createConfigurationContext(configuration)
            assertEquals(label, local.getString(R.string.play))
            assertTrue(local.getString(R.string.speed, 150).contains("150"))
            assertTrue(local.getString(R.string.font_value, 34).contains("34"))
        }
    }

    @Test fun accessibleSeekSpeedValidationAndAppearanceSurviveRecreation() {
        val prefs = context.getSharedPreferences("MainActivity", Context.MODE_PRIVATE)
        val store = SessionStore(context)
        val saved = store.read()
        val previous = prefs.all
        val key = store.write("alpha beta gamma delta", false)
        prefs.edit().putBoolean("introduced", true).putString("cursor_key", key)
            .putInt("cursor_index", 0).putInt("wpm", 150).putInt("step", 5).putInt("font_size", 34).commit()
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                fun waitForWord(word: String) {
                    val deadline = SystemClock.elapsedRealtime() + 30_000
                    while (SystemClock.elapsedRealtime() < deadline) {
                        var ready = false
                        scenario.onActivity {
                            ready = it.findViewById<Button>(R.id.reader_load).isEnabled &&
                                it.findViewById<TextView>(R.id.reader_word).text.toString() == word
                        }
                        if (ready) return
                        SystemClock.sleep(50)
                    }
                    fail("Timed out waiting for $word")
                }
                waitForWord("alpha")
                scenario.onActivity {
                    val bar = it.findViewById<SeekBar>(R.id.reader_position)
                    val args = Bundle().apply {
                        putFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE, 2f)
                    }
                    assertTrue(bar.performAccessibilityAction(
                        AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.id, args))
                    assertEquals("gamma", it.findViewById<TextView>(R.id.reader_word).text.toString())
                    it.findViewById<Button>(R.id.reader_speed_settings).performClick()
                }
                scenario.onActivity {
                    val dialog = it.settingsDialog!!
                    val rate = dialog.findViewById<EditText>(R.id.reader_rate)
                    val step = dialog.findViewById<EditText>(R.id.reader_increment)
                    val ok = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    rate.setText("29")
                    ok.performClick()
                    assertNotNull(rate.error)
                    rate.setText("300")
                    step.setText("201")
                    ok.performClick()
                    assertNotNull(step.error)
                    assertEquals(150, prefs.getInt("wpm", -1))
                    step.setText("20")
                    ok.performClick()
                    assertEquals(300, prefs.getInt("wpm", -1))
                    it.findViewById<Button>(R.id.reader_faster).performClick()
                    assertEquals(320, prefs.getInt("wpm", -1))
                    it.findViewById<Button>(R.id.reader_appearance).performClick()
                }
                scenario.onActivity {
                    val dialog = it.settingsDialog!!
                    dialog.findViewById<SeekBar>(R.id.reader_font_slider).progress = 26
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
                }
                scenario.recreate()
                waitForWord("gamma")
                scenario.onActivity {
                    assertEquals(44, prefs.getInt("font_size", -1))
                    assertEquals(320, prefs.getInt("wpm", -1))
                    assertEquals(20, prefs.getInt("step", -1))
                    assertEquals(2, it.findViewById<SeekBar>(R.id.reader_position).progress)
                    assertEquals(it.getString(R.string.play), it.findViewById<Button>(R.id.reader_play).text.toString())
                }
            }
        } finally {
            if (saved != null) store.write(saved.text, saved.markdown)
            else android.util.AtomicFile(java.io.File(context.filesDir, "last-reader-v1")).delete()
            val edit = prefs.edit()
            for (name in listOf("introduced", "cursor_key", "cursor_index", "wpm", "step", "font_size")) {
                when (val value = previous[name]) {
                    is Int -> edit.putInt(name, value)
                    is String -> edit.putString(name, value)
                    is Boolean -> edit.putBoolean(name, value)
                    null -> edit.remove(name)
                }
            }
            edit.commit()
        }
    }
}
