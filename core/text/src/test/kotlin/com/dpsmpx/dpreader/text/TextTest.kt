package com.dpsmpx.dpreader.text

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.nio.charset.CharacterCodingException

class TextTest {
    @Test fun unicodeAndOffsets() {
        val source = "Привет, мир! Cafe\u0301, по-русски 3.14."
        val words = Tokenizer.words(source).toList()
        assertEquals(listOf("Привет,", "мир!", "Cafe\u0301,", "по-русски", "3.14."), words.map { it.text })
        words.forEach { assertEquals(it.text, source.substring(it.source.start, it.source.endExclusive)) }
        assertTrue(words[1].sentenceEnd)
    }
    @Test fun paragraphsAndEmpty() {
        assertTrue(Tokenizer.words("Один.\n\nДва.").first().paragraphEnd)
        assertFalse(Tokenizer.words("   \n").iterator().hasNext())
    }
    @Test fun markdownKeepsOffsets() {
        val source = "# Заголовок\n- **Слово** [ссылка](https://example.org)\n~~~kt\nval x = 1\n~~~\nКонец."
        val words = Tokenizer.words(source, true).toList()
        assertEquals(listOf("Заголовок", "Слово", "ссылка", "Конец."), words.map { it.text })
        words.forEach { assertEquals(it.text, source.substring(it.source.start, it.source.endExclusive)) }
    }
    @Test fun utf8BomAndLimit() {
        val bytes = byteArrayOf(0xef.toByte(), 0xbb.toByte(), 0xbf.toByte()) + "Привет".toByteArray()
        assertEquals("Привет", TextInput.readUtf8(ByteArrayInputStream(bytes)))
        assertThrows(IllegalArgumentException::class.java) {
            TextInput.readUtf8(ByteArrayInputStream(bytes), 2)
        }
        assertThrows(CharacterCodingException::class.java) {
            TextInput.readUtf8(ByteArrayInputStream(byteArrayOf(0xc3.toByte(), 0x28)))
        }
    }
    @Test fun lazyMillionWords() {
        val source = "слово ".repeat(1_000_000)
        assertEquals(1_000_000, Tokenizer.words(source).count())
    }
}
