// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File
import java.io.FileNotFoundException

/** Synthetic files for device QA, debug source set only; never exported. */
class QaDocumentProvider : ContentProvider() {
    override fun onCreate() = true
    override fun getType(uri: Uri): String = when (uri.lastPathSegment) {
        "valid.md" -> "text/markdown"
        "unsupported.html" -> "text/html"
        else -> "text/plain"
    }
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
        selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        return MatrixCursor(arrayOf(OpenableColumns.DISPLAY_NAME)).apply { addRow(arrayOf(uri.lastPathSegment)) }
    }
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r") throw FileNotFoundException("Read only")
        val bytes = when (uri.lastPathSegment) {
            "valid.md" -> "# Imported\n**document**.".toByteArray()
            "valid.txt" -> "\uFEFFПривет мир".toByteArray()
            "invalid.txt" -> byteArrayOf(0xC3.toByte(), 0x28)
            "unsupported.html", "mislabelled.html" -> "<html>unsupported</html>".toByteArray()
            else -> throw FileNotFoundException("Fixture unavailable")
        }
        val file = File.createTempFile("qa-document-", ".tmp", context!!.cacheDir)
        try {
            file.writeBytes(bytes)
            return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        } finally { file.delete() }
    }
    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException()
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = throw UnsupportedOperationException()
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = throw UnsupportedOperationException()
}
