// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader.text

import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

object TextInput {
    const val MAX_BYTES = 32 * 1024 * 1024
    /** Bounded UTF-8 input; reject malformed bytes instead of silently corrupting text. */
    fun readUtf8(input: InputStream, maxBytes: Int = MAX_BYTES): String {
        require(maxBytes in 1..MAX_BYTES)
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            if (Thread.currentThread().isInterrupted) throw java.util.concurrent.CancellationException()
            val n = input.read(buffer)
            if (n < 0) break
            if (n == 0) {
                val b = input.read()
                if (b < 0) break
                require(out.size() < maxBytes) { "Text exceeds byte limit" }
                out.write(b)
            } else {
                require(n <= maxBytes - out.size()) { "Text exceeds byte limit" }
                out.write(buffer, 0, n)
            }
        }
        val bytes = out.toByteArray()
        val offset = if (bytes.size >= 3 && bytes[0] == 0xef.toByte() &&
            bytes[1] == 0xbb.toByte() && bytes[2] == 0xbf.toByte()) 3 else 0
        return Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes, offset, bytes.size - offset)).toString()
    }
}
