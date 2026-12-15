package com.dpsmpx.dpreader

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SessionStoreTest {
    @Test fun privateDocumentRoundTrip() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = SessionStore(context)
        val before = store.read()
        try {
            val text = "Привет, мир!\n\nMarkdown **text**."
            val key = store.write(text, true)
            val actual = store.read()!!
            assertEquals(text, actual.text)
            assertTrue(actual.markdown)
            assertEquals(key, actual.key)
            assertNotEquals(key, SessionStore.key(text.toByteArray(), false))
        } finally {
            if (before != null) store.write(before.text, before.markdown)
            else android.util.AtomicFile(java.io.File(context.filesDir, "last-reader-v1")).delete()
        }
    }
}
