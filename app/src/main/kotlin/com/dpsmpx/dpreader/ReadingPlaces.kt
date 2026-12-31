// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader

import android.content.Context

/** Only numeric positions and document IDs are stored here. */
internal class ReadingPlaces(context: Context) {
    private val prefs = context.getSharedPreferences("reading-places-v1", Context.MODE_PRIVATE)

    fun index(key: String) = prefs.getInt("word_$key", 0)
    fun offset(key: String) = prefs.getInt("offset_$key", 0)
    fun save(key: String, index: Int, offset: Int) {
        prefs.edit().putInt("word_$key", index).putInt("offset_$key", offset).apply()
    }

    fun bookmarks(key: String) = prefs.getStringSet("marks_$key", emptySet()).orEmpty()
        .mapNotNull { it.toIntOrNull() }.filter { it >= 0 }.sorted()

    /** Run on the worker. Acknowledge a manual change only once it is durable. */
    fun toggle(key: String, index: Int) {
        val marks = bookmarks(key).map { it.toString() }.toMutableSet()
        if (!marks.add(index.toString())) marks.remove(index.toString())
        check(prefs.edit().putStringSet("marks_$key", marks).commit())
    }

    fun clear(key: String): Boolean {
        return prefs.edit().remove("word_$key").remove("offset_$key").remove("marks_$key").commit()
    }
}
