// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader

import android.app.Activity
import android.app.AlertDialog
import android.widget.Toast
import java.util.concurrent.Executor
import com.dpsmpx.dpreader.rsvp.Playback

internal class LibraryDialogs(
    private val activity: Activity,
    private val places: ReadingPlaces,
    private val worker: Executor,
    private val show: (AlertDialog) -> Unit
) {
    private fun list(title: Int, labels: List<String>, choose: (Int) -> Unit) =
        AlertDialog.Builder(activity).setTitle(title)
            .setItems(labels.toTypedArray()) { _, i -> choose(i) }
            .setNegativeButton(android.R.string.cancel, null)

    fun library(items: List<SessionStore.Entry>, current: String?, open: (String) -> Unit,
                remove: (String) -> Unit) {
        if (items.isEmpty()) {
            show(AlertDialog.Builder(activity).setTitle(R.string.library).setMessage(R.string.library_empty)
                .setPositiveButton(android.R.string.ok, null).create())
            return
        }
        fun label(item: SessionStore.Entry): String {
            val position = places.index(item.key) + 1
            val progress = if (item.words > 0) activity.getString(R.string.progress, position, item.words)
                else position.toString()
            val format = if (item.markdown) "MD" else "TXT"
            return (if (item.key == current) "✓ " else "") + item.title + "\n$format  ·  $progress"
        }
        val dialog = list(R.string.library, items.map(::label)) { open(items[it].key) }
        val others = items.filterNot { it.key == current }
        if (others.isNotEmpty()) dialog.setNeutralButton(R.string.library_remove) { _, _ ->
            show(list(R.string.library_remove, others.map(::label)) { i ->
                val item = others[i]
                show(AlertDialog.Builder(activity).setTitle(item.title).setMessage(R.string.library_confirm)
                    .setPositiveButton(R.string.library_remove) { _, _ -> remove(item.key) }
                    .setNegativeButton(android.R.string.cancel, null).create())
            }.create())
        }
        show(dialog.create())
    }

    fun bookmarks(key: String, player: Playback, jump: (Int) -> Unit) {
        val marks = places.bookmarks(key).filter { it < player.size }
        val index = player.index
        val builder = if (marks.isEmpty()) AlertDialog.Builder(activity).setTitle(R.string.bookmarks)
            .setMessage(R.string.bookmarks_empty).setNegativeButton(android.R.string.cancel, null)
        else list(R.string.bookmarks, marks.map { "${it + 1}  ·  ${player.excerpt(it)}" }) { jump(marks[it]) }
        val action = if (index in marks) R.string.bookmark_remove else R.string.bookmark_add
        show(builder.setPositiveButton(action) { _, _ ->
            val saving = AlertDialog.Builder(activity).setMessage(R.string.bookmark_saving)
                .setCancelable(false).create()
            show(saving)
            worker.execute {
                val result = runCatching { places.toggle(key, index) }
                activity.runOnUiThread {
                    if (activity.isDestroyed || !saving.isShowing) return@runOnUiThread
                    saving.dismiss()
                    if (result.isSuccess) bookmarks(key, player, jump)
                    else Toast.makeText(activity, R.string.library_error, Toast.LENGTH_LONG).show()
                }
            }
        }.create())
    }
}
