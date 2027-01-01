// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Process
import android.os.SystemClock
import android.util.Log
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
private fun prefs() = context.getSharedPreferences("MainActivity", Context.MODE_PRIVATE)
private fun word(activity: MainActivity) = activity.findViewById<TextView>(R.id.reader_word).text.toString()
private fun ready(activity: MainActivity) = activity.findViewById<Button>(R.id.reader_load).isEnabled
private fun await(scenario: ActivityScenario<MainActivity>, condition: (MainActivity) -> Boolean) {
    val deadline = SystemClock.elapsedRealtime() + 30_000
    while (SystemClock.elapsedRealtime() < deadline) {
        var done = false
        scenario.onActivity { done = condition(it) }
        if (done) return
        SystemClock.sleep(50)
    }
    fail("Reader did not reach expected state")
}

@RunWith(AndroidJUnit4::class)
class ImportDeviceTest {
    @Suppress("DEPRECATION")
    @Test fun safResultFailureAndCancellationPreserveAcceptedDocument() {
        val store = SessionStore(context)
        val before = store.read()
        val p = prefs()
        val intro = p.getBoolean("introduced", false)
        val oldKey = p.getString("cursor_key", null)
        val oldIndex = p.getInt("cursor_index", 0)
        val key = store.write("old document", false)
        p.edit().putBoolean("introduced", true).putString("cursor_key", key).putInt("cursor_index", 0).commit()
        fun result(name: String) = Intent().setData(Uri.parse("content://com.dpsmpx.dpreader.qa.documents/$name"))
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                await(scenario) { ready(it) && word(it) == "old" }
                scenario.onActivity { it.onActivityResult(42, Activity.RESULT_CANCELED, null) }
                assertEquals(key, store.read()!!.key)
                for ((name, status) in listOf("invalid.txt" to R.string.error, "missing.txt" to R.string.error,
                    "mislabelled.html" to R.string.unsupported_file, "unsupported.html" to R.string.unsupported_file)) {
                    scenario.onActivity { it.onActivityResult(42, Activity.RESULT_OK, result(name)) }
                    await(scenario) { ready(it) && it.findViewById<TextView>(R.id.reader_status).text.toString() == it.getString(status) }
                    assertEquals(key, store.read()!!.key)
                    scenario.onActivity { assertEquals("old", word(it)) }
                }
                scenario.onActivity {
                    it.findViewById<EditText>(R.id.reader_source).setText("unsaved")
                    it.onActivityResult(42, Activity.RESULT_OK, result("valid.txt"))
                    it.settingsDialog!!.getButton(android.app.AlertDialog.BUTTON_NEGATIVE).performClick()
                }
                await(scenario) { it.settingsDialog == null }
                scenario.onActivity {
                    assertEquals("unsaved", it.findViewById<EditText>(R.id.reader_source).text.toString())
                    assertEquals("old", word(it))
                    it.onActivityResult(42, Activity.RESULT_OK, result("valid.txt"))
                    it.settingsDialog!!.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick()
                }
                await(scenario) { ready(it) && word(it) == "Привет" }
                assertFalse(store.read()!!.markdown)
                assertEquals("Привет мир", store.read()!!.text)
                scenario.onActivity { it.onActivityResult(42, Activity.RESULT_OK, result("valid.md")) }
                await(scenario) { ready(it) && word(it) == "Imported" }
                assertTrue(store.read()!!.markdown)
                assertEquals("# Imported\n**document**.", store.read()!!.text)
            }
        } finally {
            if (before != null) store.write(before.text, before.markdown)
            else android.util.AtomicFile(java.io.File(context.filesDir, "last-reader-v1")).delete()
            p.edit().putBoolean("introduced", intro).putString("cursor_key", oldKey).putInt("cursor_index", oldIndex).commit()
        }
    }
}

/** Run these separately with adb force-stop between phases on fresh QA installs. */
@RunWith(AndroidJUnit4::class)
class ProcessRecoveryTest {
    private val marker get() = context.getSharedPreferences("qa-recovery", Context.MODE_PRIVATE)
    private fun phase(name: String) = assumeTrue(InstrumentationRegistry.getArguments().getString("recoveryPhase") == name)
    @Test fun seed() {
        phase("seed")
        prefs().edit().putBoolean("introduced", true).commit()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            await(scenario) { ready(it) }
            scenario.onActivity {
                it.findViewById<EditText>(R.id.reader_source).setText("recovery second third")
                it.findViewById<Button>(R.id.reader_load).performClick()
            }
            await(scenario) { ready(it) && word(it) == "recovery" }
            scenario.onActivity {
                it.findViewById<Button>(R.id.reader_next).performClick()
                assertEquals("second", word(it))
            }
        }
        assertEquals(1, prefs().getInt("cursor_index", -1))
        val key = SessionStore(context).read()!!.key
        val places = ReadingPlaces(context)
        if (1 !in places.bookmarks(key)) places.toggle(key, 1)
        assertEquals(1, places.index(key))
        assertTrue(marker.edit().putInt("pid", Process.myPid()).commit())
        Log.i("DPReaderQA", "recovery-seed-ok pid=" + Process.myPid())
    }
    @Test fun verify() {
        phase("verify")
        val oldPid = marker.getInt("pid", -1)
        assertTrue(oldPid > 0)
        assertNotEquals(oldPid, Process.myPid())
        val store = SessionStore(context)
        val key = store.read()!!.key
        assertTrue(store.entries().any { it.key == key && it.words == 3 })
        assertTrue(1 in ReadingPlaces(context).bookmarks(key))
        assertEquals(1, ReadingPlaces(context).index(key))
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            await(scenario) { ready(it) && word(it) == "second" }
            scenario.onActivity {
                assertEquals(it.getString(R.string.play), it.findViewById<Button>(R.id.reader_play).text.toString())
                assertEquals("recovery second third", it.findViewById<EditText>(R.id.reader_source).text.toString())
            }
        }
        Log.i("DPReaderQA", "recovery-verify-ok pid=" + Process.myPid())
    }
}

@RunWith(AndroidJUnit4::class)
class ShareDeviceTest {
    private fun send(mime: String = "text/plain") = Intent(Intent.ACTION_SEND)
        .setClass(context, MainActivity::class.java).setType(mime).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    private fun uri(name: String) = Uri.parse("content://com.dpsmpx.dpreader.qa.documents/$name")

    @Test fun acceptsOnlySingleTextOrContentStream() {
        val invalid = SharedInput.Invalid
        assertEquals(invalid, SharedInput.parse(send().putExtra(Intent.EXTRA_TEXT, "  ")))
        assertEquals(invalid, SharedInput.parse(send("text/html").putExtra(Intent.EXTRA_TEXT, "text")))
        assertEquals(invalid, SharedInput.parse(send().putExtra(Intent.EXTRA_STREAM, Uri.parse("file:///tmp/x.txt"))))
        assertEquals(invalid, SharedInput.parse(send().putExtra(Intent.EXTRA_STREAM, "malformed")))
        val clip = android.content.ClipData.newRawUri("test", uri("valid.txt"))
        assertEquals(SharedInput.File(uri("valid.txt"), "text/plain"),
            SharedInput.parse(send().apply { clipData = clip }))
        clip.addItem(android.content.ClipData.Item(uri("valid.md")))
        assertEquals(invalid, SharedInput.parse(send().apply { clipData = clip }))
        assertEquals(SharedInput.Text("# Header", true),
            SharedInput.parse(send("text/markdown").putExtra(Intent.EXTRA_TEXT, "# Header")))
        assertEquals(SharedInput.Text("https://example.org", false),
            SharedInput.parse(send().apply { clipData = android.content.ClipData.newPlainText("", "https://example.org") }))
    }

    @Test fun confirmOnceOnColdLaunchThenProtectDraftOnNewShare() {
        val store = SessionStore(context)
        val before = store.read()
        val p = prefs()
        val intro = p.getBoolean("introduced", false)
        p.edit().putBoolean("introduced", true).commit()
        val old = store.write("Original book", false)
        try {
            val first = send().putExtra(Intent.EXTRA_TEXT, "Переданный текст")
            ActivityScenario.launch<MainActivity>(first).use { scenario ->
                fun choose(button: Int) {
                    await(scenario) { it.settingsDialog?.isShowing == true }
                    scenario.onActivity { it.settingsDialog!!.getButton(button).performClick() }
                    await(scenario) { it.settingsDialog == null && ready(it) }
                }
                await(scenario) { it.settingsDialog?.isShowing == true }
                assertEquals(old, store.read()!!.key)
                scenario.recreate()
                choose(android.app.AlertDialog.BUTTON_POSITIVE)
                assertEquals("Переданный текст", store.read()!!.text)
                scenario.recreate()
                await(scenario) { ready(it) && word(it) == "Переданный" }
                scenario.onActivity {
                    assertNull(it.settingsDialog)
                    it.findViewById<EditText>(R.id.reader_source).setText("draft")
                }
                fun file(name: String) = send("text/markdown").putExtra(Intent.EXTRA_STREAM, uri(name))
                    .putExtra(Intent.EXTRA_TEXT, "caption")
                context.startActivity(file("valid.md"))
                choose(android.app.AlertDialog.BUTTON_NEGATIVE)
                scenario.onActivity { assertEquals("draft", it.findViewById<EditText>(R.id.reader_source).text.toString()) }
                context.startActivity(file("missing.txt"))
                choose(android.app.AlertDialog.BUTTON_POSITIVE)
                assertEquals("Переданный текст", store.read()!!.text)
                scenario.onActivity { assertEquals("draft", it.findViewById<EditText>(R.id.reader_source).text.toString()) }
                context.startActivity(file("valid.md"))
                choose(android.app.AlertDialog.BUTTON_POSITIVE)
                assertTrue(store.read()!!.markdown)
                assertEquals("# Imported\n**document**.", store.read()!!.text)
            }
        } finally {
            if (before != null) store.write(before.text, before.markdown)
            else android.util.AtomicFile(java.io.File(context.filesDir, "last-reader-v1")).delete()
            p.edit().putBoolean("introduced", intro).commit()
        }
    }
}
