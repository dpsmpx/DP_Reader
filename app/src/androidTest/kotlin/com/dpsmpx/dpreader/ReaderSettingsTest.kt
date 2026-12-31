// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader

import android.app.AlertDialog
import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import android.view.MotionEvent
import android.view.View
import android.widget.CheckBox
import android.widget.RadioButton
import android.widget.Button
import android.widget.EditText
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Spinner
import android.widget.ToggleButton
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

    private fun waitForWord(scenario: ActivityScenario<MainActivity>, word: String) {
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

    @Test fun fittedWordRestoresSizeAndPreservesFocus() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val view = ReaderWordView(context)
            view.layoutParams = android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
            view.preferredSizeSp = 48
            view.letterSpacing = 0.06f
            view.typeface = context.resources.getFont(R.font.roboto_slab)
            val pad = 12
            view.setPadding(pad, pad, pad, pad)
            fun show(value: String, width: Int) {
                val player = com.dpsmpx.dpreader.rsvp.Playback(
                    com.dpsmpx.dpreader.text.WordIndex.build(value),
                    presentation = com.dpsmpx.dpreader.rsvp.Presentation(com.dpsmpx.dpreader.rsvp.ReadingMode.ORP)
                )
                view.display(player.frame)
                view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
                view.layout(0, 0, width, view.measuredHeight)
                assertEquals(value, view.text.toString())
                assertEquals(player.frame!!.focus, view.marker)
                assertEquals(value.length, view.layout.getLineEnd(view.lineCount - 1))
            }
            show("Я", 1000)
            val preferred = view.textSize
            val wide = (preferred * 5).toInt() + pad * 2
            view.focusColor = android.graphics.Color.MAGENTA
            show("перемещение", wide)
            val bitmap = android.graphics.Bitmap.createBitmap(view.width, view.height,
                android.graphics.Bitmap.Config.ARGB_8888)
            view.draw(android.graphics.Canvas(bitmap))
            val range = view.marker!!
            val x = view.paddingLeft + (view.layout.getPrimaryHorizontal(range.start) +
                view.layout.getPrimaryHorizontal(range.endExclusive)) / 2f
            val base = view.totalPaddingTop + view.layout.getLineBaseline(0)
            val column = x.toInt()
            assertTrue((base until bitmap.height).any {
                bitmap.getPixel(column, it) == android.graphics.Color.MAGENTA
            })
            assertFalse((0 until base).any {
                bitmap.getPixel(column, it) == android.graphics.Color.MAGENTA
            })
            bitmap.recycle()
            assertTrue(view.textSize < preferred)
            assertEquals(1, view.lineCount)
            assertTrue(view.layout.getLineWidth(0) <= wide - pad * 2)
            show("я́".repeat(300), wide)
            assertTrue(view.lineCount > 1)
            assertTrue(view.measuredHeight >= view.layout.height + 2 * pad)
            show("Я", wide)
            assertEquals(preferred, view.textSize, 0.01f)
        }
    }

    @Test fun adaptivePinStaysUnderLetterOnBothScreens() {
        val prefs = context.getSharedPreferences("MainActivity", Context.MODE_PRIVATE)
        val store = SessionStore(context)
        val previous = prefs.all
        val saved = store.read()
        val key = store.write("пакетов я пакетов", false)
        prefs.edit().putBoolean("introduced", true).putString("cursor_key", key)
            .putInt("cursor_index", 0).putString("reading_mode", "ADAPTIVE")
            .putBoolean("highlight", true).putBoolean("pin_guide", false)
            .putInt("font", 3).putInt("font_size", 34).putString("focus_color", "#FF00FF")
            .putInt("focus_x", 55).putInt("focus_y", 45).commit()
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                fun checkArrow(full: Boolean, letter: String): Int {
                    val deadline = SystemClock.elapsedRealtime() + 5000
                    var ready = false
                    while (!ready && SystemClock.elapsedRealtime() < deadline) {
                        scenario.onActivity {
                            val view = if (full) it.fullscreen!!.word else it.findViewById<ReaderWordView>(R.id.reader_word)
                            ready = view.hasWindowFocus() && view.isLaidOut && !view.isLayoutRequested &&
                                view.layout != null
                        }
                        if (!ready) SystemClock.sleep(30)
                    }
                    assertTrue(ready)
                    var arrowY = -1
                    scenario.onActivity {
                        val view = if (full) it.fullscreen!!.word else it.findViewById<ReaderWordView>(R.id.reader_word)
                        val range = view.marker!!
                        assertTrue(view.pinned)
                        assertEquals(letter, view.text.substring(range.start, range.endExclusive))
                        val image = android.graphics.Bitmap.createBitmap(view.width, view.height,
                            android.graphics.Bitmap.Config.ARGB_8888)
                        view.draw(android.graphics.Canvas(image))
                        val column = view.paddingLeft + (view.layout.width * 0.55f).toInt()
                        arrowY = (0 until image.height).firstOrNull { y ->
                            image.getPixel(column, y) == android.graphics.Color.MAGENTA
                        } ?: -1
                        image.recycle()
                        assertTrue("No guide at pinned X for $letter (full=$full)", arrowY >= 0)
                    }
                    return arrowY
                }
                waitForWord(scenario, "пакетов")
                scenario.onActivity {
                    val view = it.findViewById<ReaderWordView>(R.id.reader_word)
                    assertNotNull(view.marker)
                    assertFalse(view.pinned)
                    it.findViewById<Button>(R.id.reader_appearance).performClick()
                }
                scenario.onActivity {
                    val settings = it.settingsDialog!!
                    settings.findViewById<CheckBox>(R.id.look_pin).performClick()
                    assertTrue(settings.findViewById<ReaderWordView>(R.id.look_preview).pinned)
                    settings.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
                }
                scenario.recreate()
                waitForWord(scenario, "пакетов")
                val normalY = checkArrow(false, "к")
                scenario.onActivity { it.findViewById<Button>(R.id.reader_next).performClick() }
                assertEquals(normalY, checkArrow(false, "я"))
                scenario.onActivity { it.findViewById<Button>(R.id.reader_full).performClick() }
                val fullY = checkArrow(true, "я")
                scenario.onActivity { it.fullscreen!!.findViewById<Button>(R.id.full_next).performClick() }
                assertEquals(fullY, checkArrow(true, "к"))
            }
        } finally {
            restore(saved, previous)
        }
    }

    @Test fun readerLayoutAndEditor() {
        val prefs = context.getSharedPreferences("MainActivity", Context.MODE_PRIVATE)
        val store = SessionStore(context)
        val previous = prefs.all
        val saved = store.read()
        val key = store.write("Перед отправкой мы проверили содержимое всех этих пакетов ещё раз.", false)
        val theme = if (android.os.Build.VERSION.SDK_INT >= 30) 2 else 1
        prefs.edit().putBoolean("introduced", true).putString("cursor_key", key)
            .putInt("cursor_index", 7).putString("reading_mode", "ADAPTIVE").putInt("theme", theme)
            .putBoolean("highlight", true).putBoolean("pin_guide", true).putInt("font", 3)
            .putInt("wpm", 200).commit()
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                waitForWord(scenario, "пакетов")
                InstrumentationRegistry.getInstrumentation().waitForIdleSync()
                scenario.onActivity {
                    val decor = it.window.decorView
                    val image = android.graphics.Bitmap.createBitmap(decor.width, decor.height,
                        android.graphics.Bitmap.Config.ARGB_8888)
                    decor.draw(android.graphics.Canvas(image))
                    context.openFileOutput("reader-qa.png", Context.MODE_PRIVATE).use { output ->
                        assertTrue(image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, output))
                    }
                    image.recycle()
                    val source = it.findViewById<EditText>(R.id.reader_source)
                    val toggle = it.findViewById<Button>(R.id.reader_editor_toggle)
                    assertFalse(source.isShown)
                    toggle.performClick()
                    assertTrue(source.isShown)
                    source.setText("draft")
                    toggle.performClick()
                    assertFalse(source.isShown)
                    assertEquals("draft", source.text.toString())
                    it.findViewById<Button>(R.id.reader_jump).performClick()
                    assertTrue(it.settingsDialog!!.isShowing)
                    it.settingsDialog!!.dismiss()
                }
            }
        } finally {
            restore(saved, previous)
        }
    }

    @Test fun hiddenFieldPausesAndFullscreenUsesItsOwnDraw() {
        val prefs = context.getSharedPreferences("MainActivity", Context.MODE_PRIVATE)
        val store = SessionStore(context)
        val previous = prefs.all
        val saved = store.read()
        val key = store.write("first second third", false)
        prefs.edit().putBoolean("introduced", true).putString("cursor_key", key)
            .putInt("cursor_index", 0).putString("reading_mode", "CLASSIC").putInt("wpm", 1000).commit()
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                waitForWord(scenario, "first")
                scenario.onActivity {
                    it.findViewById<View>(R.id.reader_word).visibility = View.INVISIBLE
                    it.findViewById<Button>(R.id.reader_play).performClick()
                }
                val deadline = SystemClock.elapsedRealtime() + 10_000
                var paused = false
                while (!paused && SystemClock.elapsedRealtime() < deadline) {
                    SystemClock.sleep(100)
                    scenario.onActivity {
                        paused = it.findViewById<Button>(R.id.reader_play).text == it.getString(R.string.play)
                    }
                }
                assertTrue(paused)
                val complete = java.util.concurrent.CountDownLatch(3)
                val indices = mutableListOf<Int>()
                scenario.onActivity {
                    assertEquals("first", it.findViewById<TextView>(R.id.reader_word).text.toString())
                    it.findViewById<Button>(R.id.reader_full).performClick()
                    it.drawObserver = { index, _, _ -> indices.add(index); complete.countDown() }
                    it.fullscreen!!.findViewById<Button>(R.id.full_play).performClick()
                }
                assertTrue(complete.await(10, java.util.concurrent.TimeUnit.SECONDS))
                scenario.onActivity { it.drawObserver = null }
                assertEquals(listOf(0, 1, 2), indices)
            }
        } finally {
            restore(saved, previous)
        }
    }

    @Test fun drawIntervalsUnderLoad() {
        val prefs = context.getSharedPreferences("MainActivity", Context.MODE_PRIVATE)
        val store = SessionStore(context)
        val previous = prefs.all
        val saved = store.read()
        val count = 41
        val key = store.write("тест ".repeat(count), false)
        prefs.edit().putBoolean("introduced", true).putString("cursor_key", key)
            .putInt("cursor_index", 0).putString("reading_mode", "CLASSIC").putInt("wpm", 2000).commit()
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                waitForWord(scenario, "тест")
                val complete = java.util.concurrent.CountDownLatch(count)
                val indices = mutableListOf<Int>()
                val times = mutableListOf<Long>()
                val latency = mutableListOf<Long>()
                scenario.onActivity { activity ->
                    activity.drawObserver = { index, requested, drawn ->
                        indices.add(index)
                        times.add(drawn)
                        latency.add(drawn - requested)
                        complete.countDown()
                    }
                    activity.findViewById<Button>(R.id.reader_play).performClick()
                    // Hold the UI thread across multiple deadlines before the first draw.
                    SystemClock.sleep(120)
                }
                assertTrue(complete.await(30, java.util.concurrent.TimeUnit.SECONDS))
                scenario.onActivity { it.drawObserver = null }
                assertEquals((0 until count).toList(), indices)
                assertTrue(latency.first() >= 100_000_000L)
                val period = 30_000_000L
                val intervals = times.zipWithNext { a, b -> b - a }
                assertTrue(intervals.all { it > 0 })
                val jitter = intervals.map { kotlin.math.abs(it - period) }.sorted()
                val elapsed = times.last() - times.first()
                android.util.Log.i("DPReaderQA", "draw samples=${intervals.size} targetMs=30 " +
                    "firstDelayUs=${latency.first()/1000} drawDelayP95Us=${latency.sorted()[38]/1000} " +
                    "jitterP50Us=${jitter[19]/1000} jitterP95Us=${jitter[37]/1000} " +
                    "driftUs=${(elapsed - period * intervals.size)/1000} " +
                    "drawWpm=${60_000_000_000L * intervals.size / elapsed}")
            }
        } finally {
            restore(saved, previous)
        }
    }

    @Test fun appearancePreviewValidationThemeAndLargeDraft() {
        val prefs = context.getSharedPreferences("MainActivity", Context.MODE_PRIVATE)
        val store = SessionStore(context)
        val previous = prefs.all
        val saved = store.read()
        val key = store.write("first second third", false)
        val draft = "Я".repeat(32_001)
        prefs.edit().putBoolean("introduced", true).putString("cursor_key", key)
            .putInt("cursor_index", 1).putString("reading_mode", "ORP").putInt("theme", 0)
            .putBoolean("highlight", true).putInt("font", 1).putString("focus_color", "").commit()
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                waitForWord(scenario, "second")
                scenario.onActivity {
                    it.findViewById<EditText>(R.id.reader_source).setText(draft)
                    it.findViewById<Button>(R.id.reader_appearance).performClick()
                }
                scenario.onActivity {
                    val dialog = it.settingsDialog!!
                    val color = dialog.findViewById<EditText>(R.id.look_color)
                    color.setText("invalid")
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
                    assertNotNull(color.error)
                    assertTrue(dialog.isShowing)
                    color.setText("#0088FF")
                    dialog.findViewById<Spinner>(R.id.look_font).setSelection(2)
                    dialog.findViewById<Spinner>(R.id.look_theme).setSelection(3)
                    dialog.findViewById<Spinner>(R.id.look_swipe).setSelection(1)
                    dialog.findViewById<SeekBar>(R.id.look_spacing).progress = 8
                    dialog.findViewById<SeekBar>(R.id.look_x).progress = 85
                    dialog.findViewById<Button>(R.id.look_reset).performClick()
                    assertEquals(50, dialog.findViewById<SeekBar>(R.id.look_x).progress)
                    assertEquals(0.08f, dialog.findViewById<TextView>(R.id.look_preview).letterSpacing, 0.001f)
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
                }
                InstrumentationRegistry.getInstrumentation().waitForIdleSync()
                waitForWord(scenario, "second")
                scenario.onActivity {
                    val word = it.findViewById<TextView>(R.id.reader_word)
                    assertEquals(0.08f, word.letterSpacing, 0.001f)
                    assertEquals(2, prefs.getInt("font", -1))
                    assertTrue(word.paint.hasGlyph("Я"))
                    assertEquals(3, prefs.getInt("theme", -1))
                    assertEquals(1, prefs.getInt("swipe", -1))
                    assertEquals(android.graphics.Color.parseColor("#0088FF"), (word as ReaderWordView).focusColor)
                    assertNotNull(word.marker)
                    assertEquals(draft, it.findViewById<EditText>(R.id.reader_source).text.toString())
                    it.findViewById<Button>(R.id.reader_appearance).performClick()
                    val dialog = it.settingsDialog!!
                    dialog.findViewById<CheckBox>(R.id.look_focus).performClick()
                    assertFalse(dialog.findViewById<EditText>(R.id.look_color).isEnabled)
                    assertFalse(dialog.findViewById<CheckBox>(R.id.look_pin).isEnabled)
                    assertNull(dialog.findViewById<ReaderWordView>(R.id.look_preview).marker)
                    dialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
                }
                assertTrue(prefs.getBoolean("highlight", false))
                assertEquals(key, store.read()!!.key)
            }
        } finally {
            restore(saved, previous)
        }
    }

    @Test fun characterRestoreFocusAndFullscreen() {
        val prefs = context.getSharedPreferences("MainActivity", Context.MODE_PRIVATE)
        val store = SessionStore(context)
        val previous = prefs.all
        val saved = store.read()
        val key = store.write("а́бвг second", false)
        prefs.edit().putBoolean("introduced", true).putString("cursor_key", key)
            .putInt("cursor_index", 0).putInt("character_offset", 2)
            .putString("reading_mode", "CHARACTER").putBoolean("full_gestures", false).commit()
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                waitForWord(scenario, "б")
                scenario.recreate()
                waitForWord(scenario, "б")
                scenario.onActivity {
                    it.findViewById<Button>(R.id.reader_mode).performClick()
                    val dialog = it.settingsDialog!!
                    dialog.findViewById<RadioButton>(R.id.mode_orp).performClick()
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
                }
                waitForWord(scenario, "а́бвг")
                scenario.onActivity {
                    val reader = it.findViewById<ReaderWordView>(R.id.reader_word)
                    val text = reader.text
                    assertEquals(2, reader.marker!!.start)
                    it.findViewById<Button>(R.id.reader_full).performClick()
                    val full = it.fullscreen!!
                    val word = full.findViewById<TextView>(R.id.full_word)
                    assertEquals(text.toString(), word.text.toString())
                    assertFalse(word.isClickable)
                    assertFalse(word.performClick())
                    full.findViewById<CheckBox>(R.id.full_gestures).performClick()
                    val start = SystemClock.uptimeMillis()
                    fun touch(action: Int, x: Float) {
                        val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, x, 20f, 0)
                        try { word.dispatchTouchEvent(event) } finally { event.recycle() }
                    }
                    val distance = 80f * context.resources.displayMetrics.density
                    touch(MotionEvent.ACTION_DOWN, distance)
                    touch(MotionEvent.ACTION_UP, 0f)
                    assertEquals("second", word.text.toString())
                    touch(MotionEvent.ACTION_DOWN, 0f)
                    touch(MotionEvent.ACTION_UP, distance)
                    assertEquals(text.toString(), word.text.toString())
                    touch(MotionEvent.ACTION_DOWN, 10f)
                    touch(MotionEvent.ACTION_UP, 10f)
                    assertTrue(word.keepScreenOn)
                    full.findViewById<Button>(R.id.full_play).performClick()
                    assertFalse(word.keepScreenOn)
                    val move = full.findViewById<ToggleButton>(R.id.full_move)
                    move.performClick()
                    touch(MotionEvent.ACTION_DOWN, distance)
                    touch(MotionEvent.ACTION_MOVE, 0f)
                    touch(MotionEvent.ACTION_UP, 0f)
                    assertEquals(0, prefs.getInt("focus_x", -1))
                    assertEquals(text.toString(), word.text.toString())
                    move.performClick()
                    full.findViewById<Button>(R.id.full_exit).performClick()
                }
                scenario.onActivity {
                    assertNull(it.fullscreen)
                    assertEquals(it.getString(R.string.play), it.findViewById<Button>(R.id.reader_play).text.toString())
                }
            }
        } finally {
            restore(saved, previous)
        }
    }

    @Test fun modeSelectionPreviewAndRecreation() {
        val prefs = context.getSharedPreferences("MainActivity", Context.MODE_PRIVATE)
        val store = SessionStore(context)
        val previous = prefs.all
        val saved = store.read()
        val key = store.write("alpha beta gamma delta", false)
        prefs.edit().putBoolean("introduced", true).putString("cursor_key", key)
            .putInt("cursor_index", 1).putInt("wpm", 300).remove("reading_mode")
            .remove("pause_strength").remove("group_size").remove("context_preview").commit()
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                waitForWord(scenario, "beta")
                scenario.onActivity {
                    assertEquals(View.GONE, it.findViewById<TextView>(R.id.reader_context).visibility)
                    it.findViewById<Button>(R.id.reader_mode).performClick()
                    val dialog = it.settingsDialog!!
                    assertTrue(dialog.findViewById<RadioButton>(R.id.mode_adaptive).isChecked)
                    dialog.findViewById<SeekBar>(R.id.mode_strength).progress = 75
                    dialog.findViewById<RadioButton>(R.id.mode_chunk).performClick()
                    assertEquals(View.GONE, dialog.findViewById<SeekBar>(R.id.mode_strength).visibility)
                    val group = dialog.findViewById<SeekBar>(R.id.mode_group_size)
                    assertEquals(View.VISIBLE, group.visibility)
                    group.progress = 0
                    dialog.findViewById<CheckBox>(R.id.mode_context).performClick()
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
                }
                waitForWord(scenario, "beta gamma")
                scenario.onActivity {
                    val preview = it.findViewById<TextView>(R.id.reader_context)
                    assertEquals("alpha [beta gamma] delta", preview.text.toString())
                    val play = it.findViewById<Button>(R.id.reader_play)
                    val word = it.findViewById<TextView>(R.id.reader_word)
                    play.performClick()
                    assertTrue(word.keepScreenOn)
                    assertEquals(View.GONE, preview.visibility)
                    play.performClick()
                    assertFalse(word.keepScreenOn)
                    assertEquals(View.VISIBLE, preview.visibility)
                    assertEquals(1, prefs.getInt("cursor_index", -1))
                }
                scenario.recreate()
                waitForWord(scenario, "beta gamma")
                scenario.onActivity {
                    assertEquals(125, prefs.getInt("pause_strength", -1))
                    assertEquals("alpha [beta gamma] delta", it.findViewById<TextView>(R.id.reader_context).text.toString())
                    it.findViewById<Button>(R.id.reader_mode).performClick()
                    val dialog = it.settingsDialog!!
                    dialog.findViewById<RadioButton>(R.id.mode_classic).performClick()
                    dialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
                }
                scenario.onActivity {
                    assertEquals("beta gamma", it.findViewById<TextView>(R.id.reader_word).text.toString())
                    it.findViewById<Button>(R.id.reader_mode).performClick()
                    val dialog = it.settingsDialog!!
                    dialog.findViewById<RadioButton>(R.id.mode_classic).performClick()
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
                }
                waitForWord(scenario, "beta")
                assertEquals(1, prefs.getInt("cursor_index", -1))
                scenario.onActivity { it.findViewById<Button>(R.id.reader_play).performClick() }
                waitForWord(scenario, "delta")
                val deadline = SystemClock.elapsedRealtime() + 10_000
                var finished = false
                while (!finished && SystemClock.elapsedRealtime() < deadline) {
                    scenario.onActivity {
                        finished = !it.findViewById<TextView>(R.id.reader_word).keepScreenOn &&
                            it.findViewById<Button>(R.id.reader_play).text.toString() == it.getString(R.string.play)
                    }
                    if (!finished) SystemClock.sleep(50)
                }
                assertTrue("Playback did not finish", finished)
                scenario.onActivity {
                    assertNotEquals(it.getString(R.string.no_speed),
                        it.findViewById<TextView>(R.id.reader_measured).text.toString())
                }
            }
        } finally {
            restore(saved, previous)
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
                waitForWord(scenario, "alpha")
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
                waitForWord(scenario, "gamma")
                scenario.onActivity {
                    assertEquals(44, prefs.getInt("font_size", -1))
                    assertEquals(320, prefs.getInt("wpm", -1))
                    assertEquals(20, prefs.getInt("step", -1))
                    assertEquals(2, it.findViewById<SeekBar>(R.id.reader_position).progress)
                    assertEquals(it.getString(R.string.play), it.findViewById<Button>(R.id.reader_play).text.toString())
                }
            }
        } finally {
            restore(saved, previous)
        }
    }

    private fun restore(saved: SessionStore.Document?, previous: Map<String, *>) {
        if (saved != null) SessionStore(context).write(saved.text, saved.markdown)
        else android.util.AtomicFile(java.io.File(context.filesDir, "last-reader-v1")).delete()
        val edit = context.getSharedPreferences("MainActivity", Context.MODE_PRIVATE).edit()
        val keys = listOf("introduced", "cursor_key", "cursor_index", "wpm", "step", "font_size",
            "reading_mode", "pause_strength", "group_size", "context_preview", "character_offset", "full_gestures",
            "theme", "font", "spacing", "highlight", "pin_guide", "focus_color", "focus_x", "focus_y", "swipe")
        for (name in keys) {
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
