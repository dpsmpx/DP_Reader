// SPDX-License-Identifier: GPL-3.0-only
package com.dpsmpx.dpreader

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.*
import com.dpsmpx.dpreader.model.ReadingSpeed
import com.dpsmpx.dpreader.rsvp.Playback
import com.dpsmpx.dpreader.text.TextInput
import com.dpsmpx.dpreader.text.WordIndex
import java.util.concurrent.Future
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private var generation = 0
    private var resumed = false
    private var loading = false
    private var pending: Future<*>? = null
    private var step = ReadingSpeed.DEFAULT_STEP
    private lateinit var modes: ModeSettings
    private lateinit var modeButton: Button
    private lateinit var measured: TextView
    private lateinit var previewContext: TextView
    private lateinit var slower: Button
    private lateinit var faster: Button
    private var sessionPlayer: Playback? = null
    private var demoPlayer: Playback? = null
    private val player get() = demoPlayer ?: sessionPlayer
    private lateinit var exitDemo: Button
    private lateinit var sessions: SessionStore
    private var documentKey: String? = null
    private var savedKey: String? = null
    private var deletingCurrent = false
    private var pendingFile: android.net.Uri? = null
    private val places by lazy { ReadingPlaces(this) }
    private val libraryUi by lazy { LibraryDialogs(this, places, worker, ::showSettings) }
    private var editorBase = ""
    private var editorMarkdown = false
    private data class Input(val text: String, val markdown: Boolean, val replaceEditor: Boolean,
                             val name: String = "", val saved: SessionStore.Document? = null)
    private var lastCheckpoint = 0L
    private var largeDocument = false
    private lateinit var appearance: Appearance
    private var dragging = false
    internal var introDialog: AlertDialog? = null
        private set
    internal var settingsDialog: AlertDialog? = null
        private set
    private data class Draft(val text: String, val markdown: Boolean)
    private data class Retained(val draft: Draft?, val share: SharedInput?)
    private var sharePrompt: AlertDialog? = null
    private var pendingShare: SharedInput? = null
    private var restoredDraft: String? = null
    private var restoredMarkdown = false
    private lateinit var loadButton: Button
    private lateinit var openButton: Button
    private lateinit var helpButton: Button
    private lateinit var position: SeekBar
    private var wpm = ReadingSpeed.DEFAULT
    private lateinit var scroll: ScrollView
    private lateinit var source: EditText
    private lateinit var markdown: CheckBox
    private lateinit var word: ReaderWordView
    private lateinit var fullButton: Button
    internal var fullscreen: FullscreenReader? = null
        private set
    private lateinit var speed: TextView
    private lateinit var progress: TextView
    private lateinit var play: Button
    private lateinit var previous: Button
    private lateinit var next: Button
    private lateinit var status: TextView
    private val drawTimeout = Runnable { pause() }
    private var awaitingDraw: ReaderWordView? = null
    internal var drawObserver: ((Int, Long, Long) -> Unit)? = null
    private val tick = Runnable {
        if (resumed) {
            if (player?.tick(now()) == true) {
                checkpoint(false)
                if (player?.state == Playback.State.PLAYING) renderFrame() else render()
                schedule()
            } else {
                // Handler uses millisecond uptime. An early wakeup is not a new presentation.
                player?.nextDelay(now())?.let { postTick(it, 1L) }
            }
        }
    }
    private fun now() = SystemClock.elapsedRealtimeNanos()
    private fun dp(value: Int) = (value * resources.displayMetrics.density + 0.5f).toInt()
    override fun onCreate(savedInstanceState: Bundle?) {
        appearance = Appearance.read(getPreferences(MODE_PRIVATE))
        setTheme(appearance.style)
        super.onCreate(savedInstanceState)
        sessions = SessionStore(this)
        val prefs = getPreferences(MODE_PRIVATE)
        modes = ModeSettings.read(prefs)
        wpm = ReadingSpeed.clamp(prefs.getInt("wpm", ReadingSpeed.DEFAULT))
        step = prefs.getInt("step", ReadingSpeed.DEFAULT_STEP).coerceIn(1, 200)
        val state = lastNonConfigurationInstance as? Retained
        val retained = state?.draft
        pendingShare = state?.share
        if (savedInstanceState == null && intent.action == Intent.ACTION_SEND &&
            intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0) {
            pendingShare = SharedInput.parse(intent)
        }
        restoredDraft = retained?.text ?: savedInstanceState?.getString("draft")
        restoredMarkdown = retained?.markdown ?: savedInstanceState?.getBoolean("draft_md") ?: false
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(12), dp(16), dp(12)) }
        scroll = ScrollView(this).apply { isFillViewport = true; addView(root) }
        scroll.setOnApplyWindowInsetsListener { v, insets ->
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            } else {
                v.setPadding(insets.systemWindowInsetLeft, insets.systemWindowInsetTop, insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
            }
            insets
        }
        setContentView(scroll)
        scroll.requestApplyInsets()
        val ui = ReaderStyle(this)
        scroll.setBackgroundColor(ui.background)
        root.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
            val inset = maxOf(dp(16), (v.width - dp(560)) / 2)
            if (v.paddingLeft != inset) v.setPadding(inset, dp(12), inset, dp(24))
        }
        fun label(res: Int, size: Float = 14f) = TextView(this).apply {
            setText(res); textSize = size; setTextColor(ui.muted)
        }
        fun button(res: Int, primary: Boolean = false, quiet: Boolean = false, action: () -> Unit) =
            ui.style(Button(this), primary, quiet).apply {
                setText(res)
                setOnClickListener { action() }
            }
        fun section(view: View, gap: Int = 12) {
            root.addView(view, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(gap) })
        }
        val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        header.addView(label(R.string.app_name, 23f).apply {
            setTextColor(ui.ink)
            typeface = ui.medium
            letterSpacing = -0.035f
            compoundDrawablePadding = dp(10)
            setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_mark, 0, 0, 0)
            if (android.os.Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
        }, LinearLayout.LayoutParams(0, -2, 1f))
        fun headerIcon(key: Int, label: Int, icon: Int, action: () -> Unit) {
            header.addView(button(label, quiet = true, action = action).apply {
                id = key
                contentDescription = text
                tooltipText = text
                text = null
                setPadding(dp(13), 0, dp(13), 0)
                setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0)
            }, LinearLayout.LayoutParams(dp(48), -2))
        }
        headerIcon(R.id.reader_library, R.string.library, R.drawable.ic_library) { library() }
        headerIcon(R.id.reader_bookmarks, R.string.bookmarks, R.drawable.ic_bookmark) {
            pause()
            val key = savedKey ?: return@headerIcon
            val current = sessionPlayer ?: return@headerIcon
            libraryUi.bookmarks(key, current) { seekTo(it); scroll.scrollTo(0, 0) }
        }
        header.addView(button(R.string.type_sample, quiet = true) { appearanceSettings() }.apply {
            id = R.id.reader_appearance
            textSize = 19f
            contentDescription = getString(R.string.appearance)
            tooltipText = contentDescription
        }, LinearLayout.LayoutParams(dp(52), -2))
        root.addView(header)
        status = label(R.string.ready).apply {
            id = R.id.reader_status
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            gravity = Gravity.CENTER
        }
        root.addView(status)
        exitDemo = button(R.string.exit_demo) { leaveDemo() }.apply { id = R.id.reader_exit_demo }
        root.addView(exitDemo)
        val stage = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ui.shape(ui.surface, 24)
            setPadding(dp(8), dp(6), dp(8), dp(4))
        }
        section(stage)
        modeButton = button(R.string.mode_settings, quiet = true) { modeSettings() }.apply {
            id = R.id.reader_mode
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.ic_arrow, 0)
            compoundDrawablePadding = dp(6)
        }
        fullButton = button(R.string.reader_full, quiet = true) { openFullscreen() }.apply {
            id = R.id.reader_full
            contentDescription = text
            tooltipText = text
            text = null
            setPadding(dp(14), 0, dp(14), 0)
            setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_expand, 0, 0, 0)
        }
        stage.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(modeButton, LinearLayout.LayoutParams(-2, -2).apply {
                modeButton.maxWidth = dp(210)
            })
            addView(Space(context), LinearLayout.LayoutParams(0, 1, 1f))
            addView(fullButton, LinearLayout.LayoutParams(dp(48), -2))
        })
        word = ReaderWordView(this).apply {
            id = R.id.reader_word
            appearance.applyTo(this)
            setTextColor(ui.ink)
            minHeight = dp(if (resources.configuration.screenHeightDp < 540) 96 else 164)
            setPadding(dp(8), dp(12), dp(8), dp(12))
        }
        stage.addView(word, LinearLayout.LayoutParams(-1, -2))
        previewContext = label(R.string.ready).apply {
            id = R.id.reader_context
            gravity = Gravity.CENTER
            setPadding(dp(10), 0, dp(10), dp(14))
        }
        stage.addView(previewContext)
        progress = label(R.string.ready, 13f).apply {
            id = R.id.reader_progress
            typeface = ui.mono
        }
        measured = label(R.string.no_speed, 13f).apply {
            id = R.id.reader_measured
            gravity = Gravity.END
        }
        stage.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), 0, dp(12), 0)
            addView(progress, LinearLayout.LayoutParams(0, -2, 1f))
            addView(measured, LinearLayout.LayoutParams(0, -2, 1.45f))
        })
        position = SeekBar(this).apply {
            id = R.id.reader_position
            contentDescription = getString(R.string.seek_position)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onStartTrackingTouch(bar: SeekBar) { dragging = true; pause() }
                override fun onStopTrackingTouch(bar: SeekBar) {
                    dragging = false
                    seekTo(bar.progress)
                }
                override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) {
                    if (fromUser && !dragging) seekTo(value)
                    else if (fromUser) this@MainActivity.progress.text =
                        getString(R.string.progress, value + 1, player?.size ?: 0)
                }
            })
        }
        position.minimumHeight = dp(48)
        stage.addView(position)
        play = button(R.string.play, primary = true) { toggle() }.apply { id = R.id.reader_play }
        previous = button(R.string.previous) { seek(-1) }.apply { id = R.id.reader_previous }
        next = button(R.string.next) { seek(1) }.apply { id = R.id.reader_next }
        section(ui.row(previous, play, next))
        slower = button(R.string.slower, quiet = true) { changeSpeed(-step) }.apply { id = R.id.reader_slower }
        faster = button(R.string.faster, quiet = true) { changeSpeed(step) }.apply { id = R.id.reader_faster }
        speed = button(R.string.speed_settings, quiet = true) { speedSettings() }.apply {
            id = R.id.reader_speed_settings
            typeface = ui.mono
            textSize = 15f
            setTextColor(ui.accent)
            tooltipText = getString(R.string.speed_settings)
        }
        section(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = ui.shape(ui.surface)
            addView(slower, LinearLayout.LayoutParams(dp(64), -2))
            addView(speed, LinearLayout.LayoutParams(0, -2, 1f))
            addView(faster, LinearLayout.LayoutParams(dp(64), -2))
        }, 10)
        val jump = button(R.string.jump_to, quiet = true) {
            pause()
            val choices = arrayOf(R.string.previous_sentence, R.string.next_sentence,
                R.string.previous_paragraph, R.string.next_paragraph)
            showSettings(AlertDialog.Builder(this).setTitle(R.string.jump_to)
                .setItems(choices.map { getString(it) }.toTypedArray()) { _, index ->
                    boundary(if (index < 2) Playback.Boundary.SENTENCE else Playback.Boundary.PARAGRAPH,
                        index % 2 == 1)
                }.create())
        }.apply {
            id = R.id.reader_jump
            setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_jump, 0, 0, 0)
        }
        val editor = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ui.shape(ui.surface, 20)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            visibility = if (restoredDraft != null && savedInstanceState?.getBoolean("editor_open") == true)
                View.VISIBLE else View.GONE
        }
        val edit = button(if (editor.visibility == View.VISIBLE) R.string.editor_close else R.string.editor_open,
            quiet = true) {
            pause()
            val open = editor.visibility != View.VISIBLE
            editor.visibility = if (open) View.VISIBLE else View.GONE
            findViewById<Button>(R.id.reader_editor_toggle).setText(if (open) R.string.editor_close else R.string.editor_open)
            if (open) editor.post { scroll.smoothScrollTo(0, editor.top - dp(68)) }
            else {
                source.clearFocus()
                getSystemService(android.view.inputmethod.InputMethodManager::class.java)
                    ?.hideSoftInputFromWindow(source.windowToken, 0)
            }
        }.apply {
            id = R.id.reader_editor_toggle
            setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_page, 0, 0, 0)
        }
        section(ui.row(edit, jump), 8)
        section(editor, 4)
        source = EditText(this).apply {
            id = R.id.reader_source
            isSaveEnabled = false
            hint = getString(R.string.source_hint)
            minLines = 3
            maxLines = 6
            gravity = Gravity.TOP or Gravity.START
            textSize = 16f
            setText(getString(R.string.demo))
        }
        editor.addView(source)
        markdown = CheckBox(this).apply { setText(R.string.markdown) }
        editor.addView(markdown)
        loadButton = button(R.string.load_text, primary = true) { loadEditor() }.apply { id = R.id.reader_load }
        openButton = button(R.string.open_file) { openFile() }
        editor.addView(ui.row(loadButton, openButton))
        helpButton = button(R.string.help, quiet = true) { introduction() }.apply { id = R.id.reader_help }
        section(ui.row(helpButton, button(R.string.about, quiet = true) { pause(); AboutDialog.show(this) }), 8)
        render()
        restoreSession()

    }
    private fun maybeIntroduction() {
        if (resumed && !loading && pendingShare == null && settingsDialog == null && !getPreferences(MODE_PRIVATE).getBoolean("introduced", false)) introduction()
    }
    private fun introduction() {
        if (loading || introDialog != null || demoPlayer != null) return
        pause()
        fun seen() { getPreferences(MODE_PRIVATE).edit().putBoolean("introduced", true).apply() }
        introDialog = AlertDialog.Builder(this).setTitle(R.string.intro_title).setMessage(R.string.intro_body)
            .setPositiveButton(R.string.start_demo) { _, _ ->
                seen()
                // Keep the accepted document, checkpoint and editor untouched.
                demoPlayer = Playback(WordIndex.build(getString(R.string.demo)), wpm, modes.presentation)
                render()
                scroll.scrollTo(0, 0)
            }
            .setNegativeButton(R.string.skip_intro) { _, _ -> seen() }
            .setOnCancelListener { seen() }.setOnDismissListener { introDialog = null }.show()
    }
    private fun leaveDemo() {
        pause()
        demoPlayer = null
        render()
    }
    private fun hasDraft() = editorMarkdown != markdown.isChecked || !editorBase.contentEquals(source.text)

    private fun library(remove: String? = null, rename: Pair<String, String>? = null) {
        if (loading || demoPlayer != null) return
        pause()
        val removingCurrent = remove != null && remove == savedKey
        val changing = remove != null || rename != null
        deletingCurrent = removingCurrent
        val dialog = AlertDialog.Builder(this).setTitle(R.string.library).setMessage(R.string.loading)
            .setCancelable(!changing).create()
        showSettings(dialog)
        worker.execute {
            var cleared = true
            val result = runCatching {
                if (remove != null) {
                    sessions.remove(remove, removingCurrent)
                    cleared = places.clear(remove)
                }
                if (rename != null) sessions.rename(rename.first, rename.second)
                if (removingCurrent) emptyList() else sessions.entries()
            }
            handler.post {
                deletingCurrent = false
                if (isDestroyed || !dialog.isShowing || settingsDialog !== dialog) return@post
                dialog.dismiss()
                result.onSuccess { entries ->
                    if (!cleared) Toast.makeText(this, R.string.library_error, Toast.LENGTH_LONG).show()
                    if (removingCurrent) {
                        if (!hasDraft()) {
                            source.setText(R.string.demo)
                            markdown.isChecked = false
                        }
                        sessionPlayer = null
                        documentKey = null
                        savedKey = null
                        getPreferences(MODE_PRIVATE).edit().remove("cursor_key").remove("cursor_index")
                            .remove("character_offset").apply()
                        scroll.scrollTo(0, 0)
                        restoreSession()
                    } else {
                        libraryUi.library(entries, savedKey, ::openSaved,
                            { key -> library(remove = key) },
                            { key, title -> library(rename = key to title) })
                    }
                }.onFailure { Toast.makeText(this, R.string.library_error, Toast.LENGTH_LONG).show() }
            }
        }
    }

    private fun confirmReplacement(open: () -> Unit) {
        if (!hasDraft()) open()
        else showSettings(AlertDialog.Builder(this).setMessage(R.string.discard_draft)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.library_open) { _, _ -> open() }.create())
    }

    private fun openSaved(id: String) {
        if (id == savedKey) {
            scroll.scrollTo(0, 0)
            return
        }
        fun open() = loadAsync {
            val doc = sessions.open(id)
            Input(doc.text, doc.markdown, true, saved = doc)
        }
        confirmReplacement(::open)
    }

    public override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action != Intent.ACTION_SEND) return
        pause()
        pendingShare = SharedInput.parse(intent)
        sharePrompt?.dismiss()
        introDialog?.dismiss()
        fullscreen?.dismiss()
        if (demoPlayer != null) leaveDemo()
        offerShare()
    }

    private fun offerShare() {
        val share = pendingShare ?: return
        if (loading || !resumed || settingsDialog != null || isDestroyed) return
        if (share == SharedInput.Invalid) {
            pendingShare = null
            status.setText(R.string.share_error)
            scroll.scrollTo(0, 0)
            return
        }
        val title = if (share is SharedInput.File) R.string.share_file else R.string.share_text
        val message = buildList {
            if (share is SharedInput.Text) add(SessionStore.title(share.body.take(160)))
            if (hasDraft()) add(getString(R.string.discard_draft))
        }.joinToString("\n\n")
        fun consume(): Boolean {
            if (pendingShare !== share) return false
            pendingShare = null
            return true
        }
        showSettings(AlertDialog.Builder(this).setTitle(title)
            .apply { if (message.isNotBlank()) setMessage(message) }
            .setOnCancelListener { consume() }
            .setNegativeButton(android.R.string.cancel) { _, _ -> consume() }
            .setPositiveButton(R.string.library_open) { _, _ ->
                if (consume()) when (share) {
                    is SharedInput.File -> importFile(share.uri, share.mime)
                    is SharedInput.Text -> loadAsync { Input(share.body, share.markdown, true) }
                    SharedInput.Invalid -> Unit
                }
            }.create().also { sharePrompt = it })
    }

    private fun openFile() {
        pause()
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("text/plain", "text/markdown", "text/x-markdown", "application/octet-stream"))
        }, 42)
    }
    @Deprecated("Legacy activity result used to avoid an extra framework dependency in bootstrap")
    // Public to allow instrumentation to inject synthetic SAF results through the same callback.
    public override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != 42 || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        // A picker can return while the recreated activity is still restoring its editor.
        if (loading) pendingFile = uri else confirmReplacement { importFile(uri) }
    }

    private fun importFile(uri: android.net.Uri, sharedMime: String? = null) {
        loadAsync {
            require(uri.scheme == "content") { "Unsupported URI scheme" }
            val name = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }.orEmpty()
            val isMd = ImportFormat.isMarkdown(name, contentResolver.getType(uri) ?: sharedMime)
            val text = contentResolver.openInputStream(uri)?.use { TextInput.readUtf8(it) } ?: error("No stream")
            if ('\u0000' in text) throw ImportFormat.Unsupported()
            Input(text, isMd, true, name)
        }
    }
    private fun loadEditor() {
        val text = source.text.toString()
        if (text.isBlank()) { status.setText(if (largeDocument) R.string.large_loaded else R.string.empty); render(); scroll.scrollTo(0, 0); return }
        val md = markdown.isChecked
        loadAsync { Input(text, md, false) }
    }
    private fun restoreSession() {
        val demo = getString(R.string.demo)
        loadAsync(restore = true) {
            val saved = sessions.read()
            if (saved == null) Input(demo, false, false) else Input(saved.text, saved.markdown, true, saved = saved)
        }
    }
    private fun loadAsync(restore: Boolean = false, input: () -> Input) {
        if (loading || demoPlayer != null) return
        pause()
        val request = ++generation
        loading = true
        status.setText(R.string.loading)
        render()
        pending?.cancel(true)
        pending = worker.submit {
            val result = runCatching {
                val (raw, md, imported, name, saved) = input()
                val text = raw.removePrefix("\uFEFF")
                val tokens = WordIndex.build(text, md)
                require(tokens.isNotEmpty()) { "No readable words" }
                val key = when {
                    saved != null -> {
                        if (restore) sessions.migrate(saved, tokens.size) else sessions.activate(saved.key)
                        saved.key
                    }
                    restore -> SessionStore.key(text.toByteArray(Charsets.UTF_8), md)
                    else -> sessions.write(text, md, name, tokens.size)
                }
                Triple(text, md, tokens) to Triple(imported, key, saved != null)
            }
            handler.post {
                if (isDestroyed || request != generation) return@post
                loading = false
                result.onSuccess { (payload, metadata) ->
                    val (imported, key, fromLibrary) = metadata
                    val (text, md, tokens) = payload
                    largeDocument = text.length > 64_000
                    if (imported) {
                        source.setText(if (!largeDocument) text else "")
                        markdown.isChecked = md
                    }
                    editorBase = if (largeDocument && imported) "" else text
                    editorMarkdown = md
                    if (restore) {
                        restoredDraft?.let { source.setText(it); markdown.isChecked = restoredMarkdown }
                        restoredDraft = null
                    }
                    documentKey = key
                    savedKey = key.takeIf { !restore || fromLibrary }
                    sessionPlayer = Playback(tokens, wpm, modes.presentation)
                    val prefs = getPreferences(MODE_PRIVATE)
                    if (restore && prefs.getString("cursor_key", null) == key) {
                        player?.restore(prefs.getInt("cursor_index", 0), prefs.getInt("character_offset", 0), now())
                    } else if (fromLibrary || !restore) {
                        player?.restore(places.index(key), places.offset(key), now())
                    }
                    checkpoint(true)
                    status.setText(if (largeDocument) R.string.large_loaded else R.string.ready)
                    render()
                    if (!restore) {
                        source.clearFocus()
                        getSystemService(android.view.inputmethod.InputMethodManager::class.java)
                            ?.hideSoftInputFromWindow(source.windowToken, 0)
                        scroll.scrollTo(0, 0)
                    }
                }.onFailure {
                    if (restore) {
                        restoredDraft?.let { source.setText(it); markdown.isChecked = restoredMarkdown }
                        restoredDraft = null
                    }
                    status.setText(when (it) {
                        is ImportFormat.Unsupported -> R.string.unsupported_file
                        is SecurityException -> R.string.share_error
                        else -> R.string.error
                    })
                    render()
                    scroll.scrollTo(0, 0)
                }
                val uri = pendingFile
                pendingFile = null
                if (uri != null) confirmReplacement { importFile(uri) }
                else if (pendingShare != null) offerShare()
                else if (restore) maybeIntroduction()
            }
        }
    }
    private fun openFullscreen() {
        val current = player ?: return
        if (loading || fullscreen != null) return
        pause()
        val dialog = FullscreenReader(this, appearance, ::toggle, ::seek, { direction ->
            when (appearance.swipe) {
                0 -> seek(direction)
                1 -> boundary(Playback.Boundary.SENTENCE, direction > 0)
                2 -> boundary(Playback.Boundary.PARAGRAPH, direction > 0)
                3 -> changeSpeed(direction * step)
            }
        }, { x, y ->
            appearance = appearance.copy(x = x, y = y)
            word.position(x, y)
            appearance.save(getPreferences(MODE_PRIVATE))
        })
        fullscreen = dialog
        dialog.setOnDismissListener {
            fullscreen = null
            if (!isDestroyed) pause()
        }
        dialog.show()
        dialog.display(current, progress.text)
    }

    private fun toggle() {
        if (loading) return
        val p = player ?: return
        if (p.state == Playback.State.PLAYING) pause()
        else {
            if (p.state == Playback.State.FINISHED) p.seek(0, now())
            scroll.scrollTo(0, 0)
            p.play(now()); render(); schedule()
        }
    }
    private fun seek(delta: Int) {
        val p = player ?: return
        seekTo(p.index + delta)
    }
    private fun seekTo(target: Int) {
        if (loading) return
        val p = player ?: return
        p.seek(target, now()); checkpoint(true); render(); schedule()
    }
    private fun boundary(kind: Playback.Boundary, forward: Boolean) {
        if (loading) return
        val p = player ?: return
        p.seekBoundary(kind, forward, now()); checkpoint(true); render(); schedule()
    }
    private fun changeSpeed(delta: Int) = setSpeed(wpm + delta)
    private fun setSpeed(value: Int) {
        wpm = ReadingSpeed.clamp(value)
        val time = now()
        sessionPlayer?.speed(wpm, time)
        demoPlayer?.speed(wpm, time)
        getPreferences(MODE_PRIVATE).edit().putInt("wpm", wpm).apply()
        render(); schedule()
    }
    private fun showSettings(dialog: AlertDialog) {
        settingsDialog?.dismiss()
        settingsDialog = dialog
        dialog.setOnDismissListener {
            if (sharePrompt === dialog) sharePrompt = null
            if (settingsDialog === dialog) {
                settingsDialog = null
                offerShare()
            }
        }
        dialog.show()
    }
    private fun modeSettings() {
        pause()
        showSettings(modes.dialog(this) { selected ->
            modes = selected
            modes.save(getPreferences(MODE_PRIVATE))
            val time = now()
            sessionPlayer?.present(selected.presentation, time)
            demoPlayer?.present(selected.presentation, time)
            render()
            scroll.scrollTo(0, 0)
        })
    }
    private fun speedSettings() {
        pause()
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), 0, dp(20), 0) }
        fun field(label: Int, initial: Int) = EditText(this).apply {
            hint = getString(label)
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setText(String.format(java.util.Locale.getDefault(), "%d", initial))
            panel.addView(TextView(this@MainActivity).apply { setText(label) })
            panel.addView(this)
        }
        val rate = field(R.string.speed_value, wpm).apply { id = R.id.reader_rate }
        val increment = field(R.string.speed_step, step).apply { id = R.id.reader_increment }
        val dialog = AlertDialog.Builder(this).setTitle(R.string.speed_settings)
            .setView(ScrollView(this).apply { addView(panel) })
            .setNegativeButton(android.R.string.cancel, null).setPositiveButton(android.R.string.ok, null).create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val r = rate.text.toString().toIntOrNull()
                val s = increment.text.toString().toIntOrNull()
                if (r == null || r !in ReadingSpeed.MIN..ReadingSpeed.MAX) { rate.error = getString(R.string.speed_value); return@setOnClickListener }
                if (s == null || s !in 1..200) { increment.error = getString(R.string.speed_step); return@setOnClickListener }
                step = s
                getPreferences(MODE_PRIVATE).edit().putInt("step", step).apply()
                setSpeed(r)
                dialog.dismiss()
            }
        }
        showSettings(dialog)
    }
    private fun appearanceSettings() {
        pause()
        showSettings(appearance.dialog(this) { chosen ->
            val changeTheme = chosen.themeIndex != appearance.themeIndex
            appearance = chosen
            chosen.save(getPreferences(MODE_PRIVATE))
            if (changeTheme) recreate()
            else {
                chosen.applyTo(word)
                render()
            }
        })
    }
    private fun postTick(delayNanos: Long, minimumMillis: Long) {
        val delayMillis = (delayNanos + 999_999L) / 1_000_000L
        handler.postDelayed(tick, delayMillis.coerceAtLeast(minimumMillis))
    }

    private fun cancelSchedule() {
        handler.removeCallbacks(tick)
        handler.removeCallbacks(drawTimeout)
        awaitingDraw?.afterDraw = null
        awaitingDraw = null
    }

    private fun schedule() {
        cancelSchedule()
        val p = player ?: return
        if (!resumed || p.state != Playback.State.PLAYING) return
        val active = fullscreen?.word ?: word
        val requested = now()
        awaitingDraw = active
        active.afterDraw = {
            awaitingDraw = null
            handler.removeCallbacks(drawTimeout)
            val drawn = now()
            val delay = p.nextDelay(drawn)
            if (delay != null) {
                // Keep a late frame for at least one nominal 60 Hz refresh.
                postTick(delay, 17L)
                drawObserver?.invoke(p.index, requested, drawn)
            }
        }
        active.invalidate()
        // A clipped or hidden field may never be drawn. Pause instead of polling or skipping.
        handler.postDelayed(drawTimeout, 2000L)
    }
    private fun checkpoint(force: Boolean) {
        if (deletingCurrent || demoPlayer != null) return
        val p = sessionPlayer ?: return
        val key = documentKey ?: return
        val t = now()
        if (!force && t - lastCheckpoint < 2_000_000_000L && p.state != Playback.State.FINISHED) return
        lastCheckpoint = t
        if (savedKey == key) places.save(key, p.index, p.frame?.characterOffset ?: 0)
        getPreferences(MODE_PRIVATE).edit().putString("cursor_key", key).putInt("cursor_index", p.index)
            .putInt("character_offset", p.frame?.characterOffset ?: 0).apply()
    }
    private fun pause() {
        cancelSchedule()
        player?.pause(now())
        checkpoint(true)
        if (::play.isInitialized) render()
    }
    private fun renderFrame() {
        val p = player
        val frame = p?.frame
        word.display(frame)
        progress.text = when {
            frame == null -> getString(R.string.progress, 0, 0)
            frame.wordCount > 1 -> getString(R.string.group_progress, p.index + 1, p.index + frame.wordCount, p.size)
            else -> getString(R.string.progress, p.index + 1, p.size)
        }
        if (p != null) fullscreen?.display(p, progress.text)
        measured.text = p?.measuredWpm?.let { getString(R.string.measured_speed, it) }
            ?: getString(R.string.no_speed)
        if (!dragging) {
            position.max = ((p?.size ?: 0) - 1).coerceAtLeast(0)
            position.progress = p?.index ?: 0
        }
        previous.isEnabled = !loading && p != null && p.index > 0
        next.isEnabled = !loading && p != null && p.index + 1 < p.size
    }

    private fun render() {
        val p = player
        renderFrame()
        val showContext = modes.preview && !loading && p != null && p.state != Playback.State.PLAYING
        previewContext.visibility = if (showContext) View.VISIBLE else View.GONE
        previewContext.text = if (showContext) p?.context() else null
        modeButton.text = getString(R.string.mode_label, getString(modes.title))
        speed.text = getString(R.string.speed, wpm)
        speed.contentDescription = getString(R.string.base_speed, wpm)
        slower.text = getString(R.string.speed_down, step)
        faster.text = getString(R.string.speed_up, step)
        word.keepScreenOn = resumed && p?.state == Playback.State.PLAYING
        play.setText(if (p?.state == Playback.State.PLAYING) R.string.pause else R.string.play)
        position.isEnabled = !loading && (p?.size ?: 0) > 1
        val editing = !loading && demoPlayer == null
        exitDemo.visibility = if (demoPlayer != null) View.VISIBLE else View.GONE
        status.visibility = if (demoPlayer != null || status.text == getString(R.string.ready)) View.GONE else View.VISIBLE
        findViewById<Button>(R.id.reader_library).isEnabled = editing
        findViewById<Button>(R.id.reader_bookmarks).isEnabled = editing && savedKey != null
        loadButton.isEnabled = editing
        openButton.isEnabled = editing
        helpButton.isEnabled = editing
        source.isEnabled = editing
        markdown.isEnabled = editing
        slower.isEnabled = wpm > ReadingSpeed.MIN
        faster.isEnabled = wpm < ReadingSpeed.MAX
        findViewById<Button>(R.id.reader_appearance).isEnabled = !loading
        findViewById<Button>(R.id.reader_jump).isEnabled = !loading && p != null
        fullButton.isEnabled = !loading && p != null
        play.isEnabled = !loading && p != null && p.size > 0
    }
    // A large editor draft can survive recreation in memory without occupying the Binder bundle.
    override fun onRetainNonConfigurationInstance(): Any? {
        val text = restoredDraft ?: source.text
        val draft = if (text.length > 32_000 && (!deletingCurrent || hasDraft()))
            Draft(text.toString(), if (restoredDraft != null) restoredMarkdown else markdown.isChecked)
        else null
        return Retained(draft, pendingShare)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("editor_open", (source.parent as View).visibility == View.VISIBLE)
        if (deletingCurrent && !hasDraft()) return
        val draft = restoredDraft ?: source.text.toString()
        if (draft.length <= 32_000) {
            outState.putString("draft", draft)
            outState.putBoolean("draft_md", if (restoredDraft != null) restoredMarkdown else markdown.isChecked)
        }
    }
    override fun onResume() { super.onResume(); resumed = true; offerShare(); maybeIntroduction() }
    override fun onPause() { resumed = false; pause(); super.onPause() }
    override fun onDestroy() {
        fullscreen?.dismiss()
        settingsDialog?.dismiss()
        introDialog?.dismiss()
        generation++
        pending?.cancel(true)
        handler.removeCallbacksAndMessages(null)
        worker.shutdownNow()
        super.onDestroy()
    }
}
