// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader

import android.app.Activity
import android.app.AlertDialog
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.*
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
                remove: (String) -> Unit, rename: (String, String) -> Unit) {
        if (items.isEmpty()) {
            show(AlertDialog.Builder(activity).setTitle(R.string.library).setMessage(R.string.library_empty)
                .setPositiveButton(android.R.string.ok, null).create())
            return
        }
        val ui = ReaderStyle(activity)
        val query = EditText(activity).apply {
            id = R.id.library_query
            hint = activity.getString(R.string.library_query)
            setSingleLine()
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_DONE
        }
        val empty = TextView(activity).apply {
            id = R.id.library_no_matches
            setText(R.string.library_no_matches)
            visibility = View.GONE
        }
        val heading = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ui.dp(20), ui.dp(16), ui.dp(20), ui.dp(8))
            addView(TextView(activity).apply {
                setText(R.string.library)
                typeface = ui.medium
                textSize = 21f
            })
            addView(query)
            addView(empty)
        }

        fun label(item: SessionStore.Entry): String {
            val position = places.index(item.key) + 1
            val progress = if (item.words > 0) activity.getString(R.string.progress, position, item.words)
                else position.toString()
            val format = if (item.markdown) "MD" else "TXT"
            return (if (item.key == current) "✓ " else "") + item.title + "\n$format  ·  $progress"
        }
        fun options(item: SessionStore.Entry) {
            val confirm = if (item.key == current) R.string.library_confirm_current else R.string.library_confirm
            show(AlertDialog.Builder(activity).setTitle(item.title)
                .setItems(arrayOf(activity.getString(R.string.library_rename),
                    activity.getString(R.string.library_remove))) { _, choice ->
                    if (choice == 0) editTitle(item, rename)
                    else show(AlertDialog.Builder(activity).setTitle(item.title).setMessage(confirm)
                        .setPositiveButton(R.string.library_remove) { _, _ -> remove(item.key) }
                        .setNegativeButton(android.R.string.cancel, null).create())
                }
                .setNegativeButton(android.R.string.cancel, null).create())
        }

        var visible = items
        val adapter = object : BaseAdapter() {
            override fun getCount() = visible.size
            override fun getItem(position: Int) = label(visible[position])
            override fun getItemId(position: Int) = position.toLong()
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val row = convertView as? LinearLayout ?: LinearLayout(activity).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(ui.dp(22), ui.dp(6), ui.dp(10), ui.dp(6))
                    addView(TextView(activity).apply {
                        textSize = 16f
                        setTextColor(ui.ink)
                        maxLines = 4
                        ellipsize = android.text.TextUtils.TruncateAt.END
                    }, LinearLayout.LayoutParams(0, -2, 1f))
                    addView(ui.style(Button(activity), quiet = true).apply {
                        id = R.id.library_options
                        text = "⋮"
                        textSize = 22f
                        isFocusable = false
                    }, LinearLayout.LayoutParams(ui.dp(48), -2))
                }
                val item = visible[position]
                (row.getChildAt(0) as TextView).text = label(item)
                row.getChildAt(1).apply {
                    contentDescription = activity.getString(R.string.library_options, item.title)
                    setOnClickListener { options(item) }
                }
                return row
            }
        }
        query.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                val term = s.toString().trim()
                visible = if (term.isEmpty()) items else items.filter { it.title.contains(term, ignoreCase = true) }
                empty.visibility = if (visible.isEmpty()) View.VISIBLE else View.GONE
                adapter.notifyDataSetChanged()
            }
        })
        val dialog = AlertDialog.Builder(activity).setCustomTitle(heading)
            .setAdapter(adapter) { _, i -> open(visible[i].key) }
            .setNegativeButton(android.R.string.cancel, null).create()
        show(dialog)
        dialog.window?.clearFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM)
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN)
        dialog.listView.setOnItemLongClickListener { _, _, i, _ -> options(visible[i]); true }
    }

    private fun editTitle(item: SessionStore.Entry, save: (String, String) -> Unit) {
        val field = EditText(activity).apply {
            id = R.id.library_title
            hint = activity.getString(R.string.library_title)
            setSingleLine()
            filters = arrayOf(android.text.InputFilter.LengthFilter(100))
            setText(item.title)
            selectAll()
        }
        val pad = ReaderStyle(activity).dp(20)
        val panel = FrameLayout(activity).apply {
            setPadding(pad, pad, pad, 0)
            addView(field)
        }
        val dialog = AlertDialog.Builder(activity).setTitle(R.string.library_rename).setView(panel)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.library_save, null).create()
        show(dialog)
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val name = SessionStore.title(field.text.toString())
            if (name.isBlank()) field.error = activity.getString(R.string.library_invalid_title)
            else {
                dialog.dismiss()
                save(item.key, name)
            }
        }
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
