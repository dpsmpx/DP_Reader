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
    @Test fun commonAbbreviations() {
        val words = Tokenizer.words("Dr. Smith visited г. Сочи.").toList()
        assertFalse(words[0].sentenceEnd)
        assertFalse(words[3].sentenceEnd)
        assertTrue(words.last().sentenceEnd)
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
    @Test fun compactIndexMatchesTokenizer() {
        val source = "# Заголовок\n\n**Слово** и [ссылка](https://example.org)."
        val index = WordIndex.build(source, true)
        assertEquals(Tokenizer.words(source, true).toList(), index.toList())
        assertThrows(IndexOutOfBoundsException::class.java) { index[-1] }
        assertThrows(IllegalArgumentException::class.java) { WordIndex.build("a b", maxWords = 1) }
        assertEquals(0, WordIndex.build("").size)
    }
    @Test fun indexedMillionWords() {
        val source = "слово ".repeat(1_000_000)
        val index = WordIndex.build(source)
        assertEquals(1_000_000, index.size)
        assertEquals("слово", index[999_999].text)
        assertEquals(5_999_994, index[999_999].source.start)
        assertEquals("слово", index[500_000].text)
    }
    @Test fun emojiClustersAndOffsets() {
        val samples = listOf("е\u0301", "👩🏽‍💻", "🇷🇺", "1️⃣", "☺️")
        val source = samples.joinToString("")
        assertEquals(samples, Graphemes.ranges(source).map { source.substring(it.start, it.endExclusive) }.toList())
        val spaced = "Привет 👩🏽‍💻 🇷🇺 1️⃣ ☺️!"
        val words = Tokenizer.words(spaced).toList()
        assertEquals(listOf("Привет", "👩🏽‍💻", "🇷🇺", "1️⃣", "☺️!"), words.map { it.text })
        words.forEach { assertEquals(it.text, spaced.substring(it.source.start, it.source.endExclusive)) }
    }
    @Test fun longHyphenChainDoesNotOverflow() {
        val source = "а-".repeat(50_000) + "б."
        assertEquals(source, Tokenizer.words(source).single().text)
    }
    @Test fun initialsAndQuotedAbbreviations() {
        val words = Tokenizer.words("А. С. Пушкин встретил «Dr.» Smith.").toList()
        assertFalse(words[0].sentenceEnd)
        assertFalse(words[1].sentenceEnd)
        assertFalse(words[4].sentenceEnd)
        assertTrue(words.last().sentenceEnd)
    }
    @Test fun interruptedReadCancels() {
        Thread.currentThread().interrupt()
        try {
            assertThrows(java.util.concurrent.CancellationException::class.java) {
                TextInput.readUtf8(ByteArrayInputStream("text".toByteArray()))
            }
        } finally {
            Thread.interrupted()
        }
    }
    @Test fun pairedFlagsAndAdjacentEmoji() {
        val sample = "🇷🇺🇬🇧👩🏽‍💻👨‍👩‍👧‍👦"
        val expected = listOf("🇷🇺", "🇬🇧", "👩🏽‍💻", "👨‍👩‍👧‍👦")
        assertEquals(expected, Graphemes.ranges(sample).map { sample.substring(it.start, it.endExclusive) }.toList())
        assertEquals(expected, WordIndex.build(sample).map { it.text })
    }
    @Test fun paragraphAndPunctuationScanner() {
        val source = "Dr. Smith, 3.14!\r\n \t\r\nСледующий."
        val words = WordIndex.build(source)
        assertEquals(listOf("Dr.", "Smith,", "3.14!", "Следующий."), words.map { it.text })
        assertFalse(words.first().sentenceEnd)
        assertTrue(words[2].sentenceEnd)
        assertTrue(words[2].paragraphEnd)
    }
    @Test fun lazyMillionWords() {
        val source = "слово ".repeat(1_000_000)
        assertEquals(1_000_000, Tokenizer.words(source).count())
    }
}
