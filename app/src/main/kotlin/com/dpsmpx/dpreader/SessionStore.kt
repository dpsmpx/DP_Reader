// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader

import android.content.Context
import android.util.AtomicFile
import com.dpsmpx.dpreader.text.TextInput
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.CancellationException

/** Private content-addressed documents. All file operations run on the reader worker. */
class SessionStore internal constructor(root: File) {
    constructor(context: Context) : this(context.filesDir)

    private val current = AtomicFile(File(root, "last-reader-v1"))
    private val directory = File(root, "library-v1")
    data class Document(val text: String, val markdown: Boolean, val key: String)
    data class Entry(val key: String, val title: String, val markdown: Boolean, val words: Int)

    companion object {
        private val lock = Any()
        private val validKey = Regex("[0-9a-f]{64}")
        private const val POINTER = 2
        private const val EMPTY = 3

        fun title(value: String): String = value.replace(Regex("[\\p{Cc}\\p{Cf}]"), " ").trim()
            .take(100).dropLastWhile { it.isHighSurrogate() }

        fun key(bytes: ByteArray, markdown: Boolean): String {
            val md = MessageDigest.getInstance("SHA-256")
            md.update(if (markdown) 1.toByte() else 0.toByte())
            return md.digest(bytes).joinToString("") { "%02x".format(it.toInt() and 255) }
        }
    }

    private fun document(key: String): AtomicFile {
        require(validKey.matches(key))
        return AtomicFile(File(directory, key))
    }

    private fun AtomicFile.replace(write: (DataOutputStream) -> Unit) {
        if (Thread.currentThread().isInterrupted) throw CancellationException()
        val out = startWrite()
        try {
            write(DataOutputStream(out))
            if (Thread.currentThread().isInterrupted) throw CancellationException()
            finishWrite(out)
        } catch (e: Exception) {
            failWrite(out)
            throw e
        }
    }

    private fun select(key: String) {
        current.replace { it.writeByte(POINTER); it.writeUTF(key) }
        document(key).baseFile.setLastModified(System.currentTimeMillis())
    }

    fun write(text: String, markdown: Boolean, name: String = "", words: Int = 0): String {
        val bytes = text.toByteArray(Charsets.UTF_8)
        require(bytes.size <= TextInput.MAX_BYTES)
        val key = key(bytes, markdown)
        synchronized(lock) {
            val item = document(key)
            val title = title(name.ifBlank { text.take(512).trimStart().removePrefix("#") }
                .substringBefore('\n')).ifBlank { key.take(8) }
            // Re-importing the same bytes keeps the original title and cursor.
            val previous = try { header(item.baseFile) } catch (_: IOException) { null }
            item.replace {
                it.writeBoolean(markdown)
                it.writeInt(if (words > 0) words else previous?.words ?: 0)
                it.writeUTF(previous?.title ?: title)
                it.write(bytes)
            }
            select(key)
        }
        return key
    }

    private fun header(file: File): Entry = DataInputStream(AtomicFile(file).openRead()).use {
        val markdown = it.readBoolean()
        val count = it.readInt()
        Entry(file.name, it.readUTF(), markdown, count)
    }

    fun entries(): List<Entry> = synchronized(lock) {
        directory.listFiles().orEmpty().filter { validKey.matches(it.name) }
            .sortedByDescending { it.lastModified() }
            .map { file ->
                if (Thread.currentThread().isInterrupted) throw CancellationException()
                try { header(file) } catch (_: IOException) {
                    Entry(file.name, file.name.take(8), false, 0)
                }
            }
    }

    fun open(id: String): Document = synchronized(lock) {
        DataInputStream(document(id).openRead()).use {
            val markdown = it.readBoolean()
            it.readInt()
            it.readUTF()
            val text = TextInput.readUtf8(it)
            if (key(text.toByteArray(Charsets.UTF_8), markdown) != id) throw IOException("Document mismatch")
            Document(text, markdown, id)
        }
    }

    /** Called only after open() and successful indexing, so a failed load keeps the previous session. */
    fun activate(id: String) = synchronized(lock) {
        check(document(id).baseFile.isFile)
        select(id)
    }

    /** Copy the original bytes through the atomic replacement without decoding a second book. */
    fun rename(id: String, value: String) = synchronized(lock) {
        val name = title(value)
        require(name.isNotEmpty())
        val item = document(id)
        val modified = item.baseFile.lastModified()
        DataInputStream(item.openRead()).use { input ->
            val mode = input.readUnsignedByte()
            require(mode in 0..1)
            val words = input.readInt()
            input.readUTF()
            item.replace { out ->
                out.writeByte(mode)
                out.writeInt(words)
                out.writeUTF(name)
                input.copyTo(out)
            }
        }
        item.baseFile.setLastModified(modified)
        check(header(item.baseFile).title == name)
    }

    fun removeInactive(id: String) = remove(id, false)

    fun remove(id: String, currentConfirmed: Boolean) = synchronized(lock) {
        val item = document(id)
        val active = if (!current.baseFile.exists() && !File(current.baseFile.path + ".bak").exists()) false
        else DataInputStream(current.openRead()).use {
            it.readUnsignedByte() == POINTER && it.readUTF() == id
        }
        check(!active || currentConfirmed)
        // Clear the pointer first: interruption must not leave a dangling session.
        if (active) current.replace { it.writeByte(EMPTY) }
        item.delete()
        if (item.baseFile.exists()) {
            if (active) select(id)
            throw IOException("Could not remove document")
        }
    }

    fun read(): Document? = synchronized(lock) {
        if (!current.baseFile.exists() && !File(current.baseFile.path + ".bak").exists()) return@synchronized null
        DataInputStream(current.openRead()).use {
            when (val mode = it.read()) {
                EMPTY -> null
                POINTER -> open(it.readUTF())
                0, 1 -> {
                    // dev.5 stored the actual text here. Migrate after successful indexing.
                    val text = TextInput.readUtf8(it)
                    Document(text, mode == 1, key(text.toByteArray(Charsets.UTF_8), mode == 1))
                }
                else -> throw IOException("Unknown document format")
            }
        }
    }

    fun migrate(saved: Document, words: Int) = synchronized(lock) {
        val legacy = current.openRead().use { it.read() in 0..1 }
        if (legacy) write(saved.text, saved.markdown, words = words)
    }
}
