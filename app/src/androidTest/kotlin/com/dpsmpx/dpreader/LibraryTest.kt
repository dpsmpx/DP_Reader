// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader

import android.app.AlertDialog
import android.content.Context
import android.os.SystemClock
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LibraryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun upgradeDeduplicateAndRejectCorruptDocument() {
        val root = File(context.cacheDir, "library-${System.nanoTime()}")
        root.mkdirs()
        try {
            val text = "# Привет\nДва слова"
            File(root, "last-reader-v1").writeBytes(byteArrayOf(1) + text.toByteArray())
            val store = SessionStore(root)
            val old = store.read()!!
            assertTrue(old.markdown)
            store.migrate(old, 3)
            assertEquals(old, SessionStore(root).read())
            assertEquals(old.key, store.write(text, true, "different.md", 3))
            assertEquals("Привет", store.entries().single().title)
            val second = store.write(text, false, "example.txt", 3)
            assertNotEquals(old.key, second)
            assertEquals(2, store.entries().size)
            assertEquals(3, store.entries().first { it.key == second }.words)
            assertEquals(old, store.open(old.key))
            assertTrue(runCatching { store.removeInactive(second) }.isFailure)
            assertTrue(runCatching { store.open("../last-reader-v1") }.isFailure)
            File(root, "library-v1/${old.key}").appendText("changed")
            assertTrue(runCatching { store.open(old.key) }.isFailure)
            assertEquals(second, store.read()!!.key)
            store.removeInactive(old.key)
            assertEquals(second, store.entries().single().key)
        } finally {
            root.deleteRecursively()
        }
    }

    private fun await(scenario: ActivityScenario<MainActivity>, check: (MainActivity) -> Boolean) {
        val end = SystemClock.elapsedRealtime() + 30_000
        while (SystemClock.elapsedRealtime() < end) {
            var ready = false
            scenario.onActivity { ready = check(it) }
            if (ready) return
            SystemClock.sleep(40)
        }
        fail("Library action timed out")
    }

    private fun restorePrefs(prefs: android.content.SharedPreferences, previous: Map<String, *>) {
        val edit = prefs.edit()
        for (name in listOf("introduced", "reading_mode", "cursor_key", "cursor_index", "character_offset")) {
            when (val value = previous[name]) {
                is String -> edit.putString(name, value)
                is Int -> edit.putInt(name, value)
                is Boolean -> edit.putBoolean(name, value)
                null -> edit.remove(name)
            }
        }
        edit.commit()
    }

    @Test fun renameAndRemoveOnlyDocument() {
        val root = File(context.cacheDir, "single-${System.nanoTime()}")
        root.mkdirs()
        try {
            val store = SessionStore(root)
            val text = "Заголовок\n" + "Пример чтения ".repeat(12000)
            val id = store.write(text, true, "source.md", 24001)
            assertTrue(runCatching { store.rename(id, " \t ") }.isFailure)
            store.rename(id, "   Новая глава  ")
            assertEquals(SessionStore.Entry(id, "Новая глава", true, 24001), store.entries().single())
            assertEquals(text, SessionStore(root).read()!!.text)
            assertEquals(id, store.write(text, true, "source.md", 24001))
            assertEquals("Новая глава", store.entries().single().title)
            store.remove(id, currentConfirmed = true)
            assertNull(SessionStore(root).read())
            assertTrue(store.entries().isEmpty())
            val next = store.write("another text", false)
            assertEquals(next, store.read()!!.key)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test fun searchRenameAndRemoveOpenCopy() {
        val store = SessionStore(context)
        val before = store.read()
        val prefs = context.getSharedPreferences("MainActivity", Context.MODE_PRIVATE)
        val previous = prefs.all
        val places = ReadingPlaces(context)
        val id = store.write("берег волна закат", false, "Морской берег", 3)
        store.rename(id, "Морской берег")
        places.clear(id)
        places.toggle(id, 1)
        prefs.edit().putBoolean("introduced", true).putString("reading_mode", "ADAPTIVE")
            .putString("cursor_key", id).putInt("cursor_index", 1).commit()
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                fun listReady() = await(scenario) {
                    it.settingsDialog?.findViewById<EditText>(R.id.library_query) != null
                }
                fun options(query: String, choice: Int) {
                    listReady()
                    scenario.onActivity {
                        val dialog = it.settingsDialog!!
                        val field = dialog.findViewById<EditText>(R.id.library_query)
                        field.setText("нет-совпадений-qa")
                        assertEquals(0, dialog.listView.count)
                        assertTrue(dialog.findViewById<TextView>(R.id.library_no_matches).isShown)
                        field.setText(query)
                        assertEquals(1, dialog.listView.count)
                    }
                    await(scenario) {
                        val list = it.settingsDialog?.listView
                        list != null && !list.isLayoutRequested && list.childCount == 1
                    }
                    scenario.onActivity {
                        val list = it.settingsDialog!!.listView
                        if (choice == 1) {
                            val decor = it.settingsDialog!!.window!!.decorView
                            val bitmap = android.graphics.Bitmap.createBitmap(decor.width, decor.height,
                                android.graphics.Bitmap.Config.ARGB_8888)
                            decor.draw(android.graphics.Canvas(bitmap))
                            context.openFileOutput("library-qa.png", Context.MODE_PRIVATE).use { output ->
                                assertTrue(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, output))
                            }
                            bitmap.recycle()
                        }
                        list.getChildAt(0).findViewById<Button>(R.id.library_options).performClick()
                        it.settingsDialog!!.listView.performItemClick(null, choice, choice.toLong())
                    }
                }
                await(scenario) { it.findViewById<TextView>(R.id.reader_word).text.toString() == "волна" }
                scenario.onActivity {
                    it.findViewById<EditText>(R.id.reader_source).setText("новый черновик")
                    it.findViewById<Button>(R.id.reader_library).performClick()
                }
                options("  мОрСкОЙ ", 0)
                scenario.onActivity {
                    val dialog = it.settingsDialog!!
                    val field = dialog.findViewById<EditText>(R.id.library_title)
                    field.setText("   ")
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
                    assertNotNull(field.error)
                    field.setText("Берег моря")
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
                }
                listReady()
                assertEquals(1, places.index(id))
                assertEquals(listOf(1), places.bookmarks(id))
                assertEquals(id, store.read()!!.key)
                options("МОРЯ", 1)
                scenario.onActivity { it.settingsDialog!!.getButton(AlertDialog.BUTTON_POSITIVE).performClick() }
                await(scenario) {
                    it.findViewById<Button>(R.id.reader_load).isEnabled &&
                        !it.findViewById<Button>(R.id.reader_bookmarks).isEnabled
                }
                scenario.onActivity {
                    assertEquals("новый черновик", it.findViewById<EditText>(R.id.reader_source).text.toString())
                }
                assertNull(store.read())
                assertFalse(store.entries().any { it.key == id })
                assertTrue(places.bookmarks(id).isEmpty())
                assertEquals(0, places.index(id))
            }
        } finally {
            if (before != null) store.write(before.text, before.markdown)
            else android.util.AtomicFile(File(context.filesDir, "last-reader-v1")).delete()
            places.clear(id)
            restorePrefs(prefs, previous)
        }
    }

    @Test fun switchDocumentsRestoreBookmarkAndProtectEditor() {
        val store = SessionStore(context)
        val before = store.read()
        val prefs = context.getSharedPreferences("MainActivity", Context.MODE_PRIVATE)
        val previous = prefs.all
        val places = ReadingPlaces(context)
        val first = store.write("ocean shore garden", false, "Ocean.txt", 3)
        val second = SessionStore.key("planet sky".toByteArray(), false)
        places.clear(first)
        places.clear(second)
        prefs.edit().putBoolean("introduced", true).putString("reading_mode", "ADAPTIVE")
            .putString("cursor_key", first).putInt("cursor_index", 0).commit()
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                fun waitWord(word: String) = await(scenario) {
                    it.findViewById<Button>(R.id.reader_load).isEnabled &&
                        it.findViewById<TextView>(R.id.reader_word).text.toString() == word
                }
                fun chooseFirst() {
                    scenario.onActivity { it.findViewById<Button>(R.id.reader_library).performClick() }
                    await(scenario) { (it.settingsDialog?.listView?.count ?: 0) >= 2 }
                    scenario.onActivity {
                        val list = it.settingsDialog!!.listView
                        val row = (0 until list.count).first { i -> list.getItemAtPosition(i).toString().contains("Ocean.txt") }
                        list.performItemClick(null, row, list.getItemIdAtPosition(row))
                    }
                }
                waitWord("ocean")
                scenario.onActivity {
                    it.findViewById<Button>(R.id.reader_next).performClick()
                    it.findViewById<Button>(R.id.reader_bookmarks).performClick()
                    it.settingsDialog!!.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
                }
                await(scenario) { it.settingsDialog?.listView?.count == 1 }
                scenario.onActivity {
                    it.settingsDialog!!.dismiss()
                    it.findViewById<Button>(R.id.reader_next).performClick()
                    it.findViewById<EditText>(R.id.reader_source).setText("planet sky")
                    it.findViewById<Button>(R.id.reader_load).performClick()
                }
                waitWord("planet")
                assertEquals(listOf(1), places.bookmarks(first))
                assertTrue(places.bookmarks(second).isEmpty())
                scenario.onActivity {
                    it.findViewById<Button>(R.id.reader_next).performClick()
                    it.findViewById<EditText>(R.id.reader_source).setText("draft")
                }
                chooseFirst()
                scenario.onActivity {
                    it.settingsDialog!!.getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
                    assertEquals("draft", it.findViewById<EditText>(R.id.reader_source).text.toString())
                }
                waitWord("sky")
                chooseFirst()
                scenario.onActivity { it.settingsDialog!!.getButton(AlertDialog.BUTTON_POSITIVE).performClick() }
                waitWord("garden")
                assertEquals(1, places.index(second))
                scenario.onActivity {
                    it.findViewById<Button>(R.id.reader_bookmarks).performClick()
                    val list = it.settingsDialog!!.listView
                    assertTrue(list.getItemAtPosition(0).toString().contains("shore"))
                    list.performItemClick(null, 0, 0L)
                }
                waitWord("shore")
                scenario.recreate()
                waitWord("shore")
                scenario.onActivity {
                    it.findViewById<Button>(R.id.reader_bookmarks).performClick()
                    it.settingsDialog!!.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
                }
                await(scenario) { places.bookmarks(first).isEmpty() }
            }
        } finally {
            if (before != null) store.write(before.text, before.markdown)
            else android.util.AtomicFile(File(context.filesDir, "last-reader-v1")).delete()
            places.clear(first)
            places.clear(second)
            restorePrefs(prefs, previous)
        }
    }
}
