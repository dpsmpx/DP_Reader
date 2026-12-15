// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader

import android.os.SystemClock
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

@RunWith(AndroidJUnit4::class)
class ReaderFlowTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun await(scenario: ActivityScenario<MainActivity>, condition: (MainActivity) -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 30_000
        while (SystemClock.elapsedRealtime() < deadline) {
            var done = false
            scenario.onActivity { done = condition(it) }
            if (done) return
            SystemClock.sleep(50)
        }
        fail("Reader did not reach expected state in 30 seconds")
    }
    private fun ready(activity: MainActivity) =
        activity.findViewById<Button>(R.id.reader_load).isEnabled

    private fun word(activity: MainActivity) = activity.findViewById<TextView>(R.id.reader_word).text.toString()

    @Test fun cursorDraftFailureAndCompetingLoads() {
        val store = SessionStore(context)
        val before = store.read()
        val prefs = context.getSharedPreferences("MainActivity", android.content.Context.MODE_PRIVATE)
        val previousIntro = prefs.getBoolean("introduced", false)
        val previousKey = prefs.getString("cursor_key", null)
        val previousIndex = prefs.getInt("cursor_index", 0)
        val key = store.write("alpha beta gamma", false)
        prefs.edit().putBoolean("introduced", true).putString("cursor_key", key).putInt("cursor_index", 0).commit()
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                await(scenario) { ready(it) && word(it) == "alpha" }
                scenario.onActivity {
                    assertEquals(2, it.findViewById<SeekBar>(R.id.reader_position).max)
                    it.findViewById<Button>(R.id.reader_next).performClick()
                    assertEquals("beta", word(it))
                    it.findViewById<EditText>(R.id.reader_source).setText("unsaved draft")
                }
                scenario.recreate()
                await(scenario) { ready(it) && word(it) == "beta" }
                scenario.onActivity {
                    assertEquals("unsaved draft", it.findViewById<EditText>(R.id.reader_source).text.toString())
                    assertEquals(it.getString(R.string.play), it.findViewById<Button>(R.id.reader_play).text.toString())
                    it.findViewById<EditText>(R.id.reader_source).setText("!!!")
                    it.findViewById<Button>(R.id.reader_load).performClick()
                }
                await(scenario) { ready(it) && it.findViewById<TextView>(R.id.reader_status).text.toString() == it.getString(R.string.error) }
                assertEquals(key, store.read()!!.key)
                scenario.onActivity {
                    assertEquals("beta", word(it))
                    val editor = it.findViewById<EditText>(R.id.reader_source)
                    val load = it.findViewById<Button>(R.id.reader_load)
                    editor.setText("first accepted")
                    load.performClick()
                    assertFalse(load.isEnabled)
                    assertFalse(editor.isEnabled)
                    // Programmatic stale event: even direct performClick must not start another load.
                    editor.setText("second rejected")
                    load.performClick()
                }
                await(scenario) { ready(it) && word(it) == "first" }
                assertEquals("first accepted", store.read()!!.text)
            }
            ActivityScenario.launch(MainActivity::class.java).use { second ->
                await(second) { ready(it) && word(it) == "first" }
            }
        } finally {
            if (before != null) store.write(before.text, before.markdown)
            else android.util.AtomicFile(java.io.File(context.filesDir, "last-reader-v1")).delete()
            prefs.edit().putBoolean("introduced", previousIntro).putString("cursor_key", previousKey)
                .putInt("cursor_index", previousIndex).commit()
        }
    }
}
