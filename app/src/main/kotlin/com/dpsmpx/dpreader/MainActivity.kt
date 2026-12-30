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
    private var lastCheckpoint = 0L
    private var largeDocument = false
    private var fontSize = 34
    private var dragging = false
    internal var introDialog: AlertDialog? = null
        private set
    internal var settingsDialog: AlertDialog? = null
        private set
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
    private val tick = Runnable {
        if (resumed) {
            if (player?.tick(now()) == true) {
                checkpoint(false)
                if (player?.state == Playback.State.PLAYING) renderFrame() else render()
            }
            schedule()
        }
    }
    private fun now() = SystemClock.elapsedRealtimeNanos()
    private fun dp(value: Int) = (value * resources.displayMetrics.density + 0.5f).toInt()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sessions = SessionStore(this)
        val prefs = getPreferences(MODE_PRIVATE)
        modes = ModeSettings.read(prefs)
        wpm = ReadingSpeed.clamp(prefs.getInt("wpm", ReadingSpeed.DEFAULT))
        step = prefs.getInt("step", ReadingSpeed.DEFAULT_STEP).coerceIn(1, 200)
        fontSize = prefs.getInt("font_size", 34).coerceIn(18, 60)
        restoredDraft = savedInstanceState?.getString("draft")
        restoredMarkdown = savedInstanceState?.getBoolean("draft_md") ?: false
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
        fun label(text: Int, size: Float = 16f) = TextView(this).apply { setText(text); textSize = size }
        fun button(text: Int, action: () -> Unit) = Button(this).apply { setText(text); setOnClickListener { action() } }
        fun row(vararg views: View) = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            views.forEach { addView(it, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)) }
        }
        root.addView(label(R.string.app_name, 26f).apply { if (android.os.Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true })
        status = label(R.string.ready).apply { id = R.id.reader_status; accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }
        root.addView(status)
        exitDemo = button(R.string.exit_demo) { leaveDemo() }.apply { id = R.id.reader_exit_demo }
        root.addView(exitDemo)
        word = ReaderWordView(this).apply {
            id = R.id.reader_word
            gravity = Gravity.CENTER; textSize = fontSize.toFloat(); minHeight = dp(112)
            setPadding(dp(8), dp(12), dp(8), dp(12))
        }
        root.addView(word, LinearLayout.LayoutParams(-1, -2))
        previewContext = label(R.string.ready).apply { id = R.id.reader_context; gravity = Gravity.CENTER }
        root.addView(previewContext)
        progress = label(R.string.ready).apply { id = R.id.reader_progress; gravity = Gravity.CENTER }; root.addView(progress)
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
        root.addView(position)
        play = button(R.string.play) { toggle() }.apply { id = R.id.reader_play }
        previous = button(R.string.previous) { seek(-1) }.apply { id = R.id.reader_previous }
        next = button(R.string.next) { seek(1) }.apply { id = R.id.reader_next }
        root.addView(row(previous, play, next))
        root.addView(row(button(R.string.previous_sentence) { boundary(Playback.Boundary.SENTENCE, false) }, button(R.string.next_sentence) { boundary(Playback.Boundary.SENTENCE, true) }))
        root.addView(row(button(R.string.previous_paragraph) { boundary(Playback.Boundary.PARAGRAPH, false) }, button(R.string.next_paragraph) { boundary(Playback.Boundary.PARAGRAPH, true) }))
        modeButton = button(R.string.mode_settings) { modeSettings() }.apply { id = R.id.reader_mode }
        fullButton = button(R.string.reader_full) { openFullscreen() }.apply { id = R.id.reader_full }
        root.addView(row(modeButton, fullButton))
        speed = label(R.string.ready).apply { gravity = Gravity.CENTER }
        measured = label(R.string.no_speed).apply { id = R.id.reader_measured; gravity = Gravity.CENTER }
        root.addView(row(speed, measured))
        slower = button(R.string.slower) { changeSpeed(-step) }.apply { id = R.id.reader_slower }
        faster = button(R.string.faster) { changeSpeed(step) }.apply { id = R.id.reader_faster }
        root.addView(row(slower, faster))
        root.addView(row(
            button(R.string.speed_settings) { speedSettings() }.apply { id = R.id.reader_speed_settings },
            button(R.string.appearance) { appearanceSettings() }.apply { id = R.id.reader_appearance }
        ))
        root.addView(label(R.string.source_title, 20f).apply {
            setPadding(0, dp(18), 0, 0)
            if (android.os.Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
        })
        source = EditText(this).apply {
            id = R.id.reader_source; isSaveEnabled = false
            hint = getString(R.string.source_hint); minLines = 2; maxLines = 4
            setText(getString(R.string.demo))
        }
        root.addView(source)
        markdown = CheckBox(this).apply { setText(R.string.markdown) }
        root.addView(markdown)
        loadButton = button(R.string.load_text) { loadEditor() }.apply { id = R.id.reader_load }
        openButton = button(R.string.open_file) { openFile() }
        root.addView(row(loadButton, openButton))
        helpButton = button(R.string.help) { introduction() }.apply { id = R.id.reader_help }
        root.addView(row(helpButton, button(R.string.about) { pause(); AboutDialog.show(this) }))
        render()
        restoreSession()

    }
    private fun maybeIntroduction() {
        if (resumed && !loading && !getPreferences(MODE_PRIVATE).getBoolean("introduced", false)) introduction()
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
        loadAsync {
            require(uri.scheme == "content") { "Unsupported URI scheme" }
            val name = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }.orEmpty()
            val isMd = ImportFormat.isMarkdown(name, contentResolver.getType(uri))
            val text = contentResolver.openInputStream(uri)?.use { TextInput.readUtf8(it) } ?: error("No stream")
            Triple(text, isMd, true)
        }
    }
    private fun loadEditor() {
        val text = source.text.toString()
        if (text.isBlank()) { status.setText(if (largeDocument) R.string.large_loaded else R.string.empty); return }
        val md = markdown.isChecked
        loadAsync { Triple(text, md, false) }
    }
    private fun restoreSession() {
        val demo = getString(R.string.demo)
        loadAsync(restore = true) {
            val saved = sessions.read()
            if (saved == null) Triple(demo, false, false) else Triple(saved.text, saved.markdown, true)
        }
    }
    private fun loadAsync(restore: Boolean = false, input: () -> Triple<String, Boolean, Boolean>) {
        if (loading || demoPlayer != null) return
        pause()
        val request = ++generation
        loading = true
        status.setText(R.string.loading)
        render()
        pending?.cancel(true)
        pending = worker.submit {
            val result = runCatching {
                val (raw, md, imported) = input()
                val text = raw.removePrefix("\uFEFF")
                val tokens = WordIndex.build(text, md)
                require(tokens.isNotEmpty()) { "No readable words" }
                val key = if (restore) SessionStore.key(text.toByteArray(Charsets.UTF_8), md) else sessions.write(text, md)
                Triple(text, md, tokens) to (imported to key)
            }
            handler.post {
                if (isDestroyed || request != generation) return@post
                loading = false
                result.onSuccess { (payload, metadata) ->
                    val (imported, key) = metadata
                    val (text, md, tokens) = payload
                    largeDocument = text.length > 64_000
                    if (imported) {
                        source.setText(if (!largeDocument) text else "")
                        markdown.isChecked = md
                    }
                    if (restore) {
                        restoredDraft?.let { source.setText(it); markdown.isChecked = restoredMarkdown }
                        restoredDraft = null
                    }
                    documentKey = key
                    sessionPlayer = Playback(tokens, wpm, modes.presentation)
                    val prefs = getPreferences(MODE_PRIVATE)
                    if (restore && prefs.getString("cursor_key", null) == key) {
                        player?.restore(prefs.getInt("cursor_index", 0), prefs.getInt("character_offset", 0), now())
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
                    status.setText(if (it is ImportFormat.Unsupported) R.string.unsupported_file else R.string.error); render()
                }
                if (restore) maybeIntroduction()
            }
        }
    }
    private fun openFullscreen() {
        val current = player ?: return
        if (loading || fullscreen != null) return
        pause()
        val dialog = FullscreenReader(this, fontSize, ::toggle, ::seek)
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
        dialog.setOnDismissListener { if (settingsDialog === dialog) settingsDialog = null }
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
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(24), dp(12), dp(24), dp(12)) }
        val preview = TextView(this).apply {
            text = getString(R.string.preview_word); gravity = Gravity.CENTER; textSize = fontSize.toFloat()
        }
        val sizeLabel = TextView(this).apply { text = getString(R.string.font_value, fontSize) }
        var chosen = fontSize
        val slider = SeekBar(this).apply {
            id = R.id.reader_font_slider
            max = 42; progress = fontSize - 18; contentDescription = getString(R.string.font_size)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onStartTrackingTouch(bar: SeekBar) {}
                override fun onStopTrackingTouch(bar: SeekBar) {}
                override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) {
                    chosen = value + 18
                    preview.textSize = chosen.toFloat()
                    sizeLabel.text = getString(R.string.font_value, chosen)
                }
            })
        }
        panel.addView(preview); panel.addView(sizeLabel); panel.addView(slider)
        val dialog = AlertDialog.Builder(this).setTitle(R.string.appearance)
            .setView(ScrollView(this).apply { addView(panel) })
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                fontSize = chosen
                word.textSize = fontSize.toFloat()
                getPreferences(MODE_PRIVATE).edit().putInt("font_size", fontSize).apply()
            }.create()
        showSettings(dialog)
    }
    private fun schedule() {
        handler.removeCallbacks(tick)
        if (!resumed) return
        val delay = player?.nextDelay(now()) ?: return
        handler.postDelayed(tick, ((delay + 999_999) / 1_000_000).coerceAtLeast(1L))
    }
    private fun checkpoint(force: Boolean) {
        if (demoPlayer != null) return
        val p = sessionPlayer ?: return
        val key = documentKey ?: return
        val t = now()
        if (!force && t - lastCheckpoint < 2_000_000_000L && p.state != Playback.State.FINISHED) return
        lastCheckpoint = t
        getPreferences(MODE_PRIVATE).edit().putString("cursor_key", key).putInt("cursor_index", p.index)
            .putInt("character_offset", p.frame?.characterOffset ?: 0).apply()
    }
    private fun pause() {
        handler.removeCallbacks(tick)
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
        speed.text = getString(R.string.base_speed, wpm)
        slower.text = getString(R.string.speed_down, step)
        faster.text = getString(R.string.speed_up, step)
        word.keepScreenOn = resumed && p?.state == Playback.State.PLAYING
        play.setText(if (p?.state == Playback.State.PLAYING) R.string.pause else R.string.play)
        position.isEnabled = !loading && (p?.size ?: 0) > 1
        val editing = !loading && demoPlayer == null
        exitDemo.visibility = if (demoPlayer != null) View.VISIBLE else View.GONE
        status.visibility = if (demoPlayer != null) View.GONE else View.VISIBLE
        loadButton.isEnabled = editing
        openButton.isEnabled = editing
        helpButton.isEnabled = editing
        source.isEnabled = editing
        markdown.isEnabled = editing
        slower.isEnabled = wpm > ReadingSpeed.MIN
        faster.isEnabled = wpm < ReadingSpeed.MAX
        fullButton.isEnabled = !loading && p != null
        play.isEnabled = !loading && p != null && p.size > 0
    }
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val draft = restoredDraft ?: source.text.toString()
        if (draft.length <= 32_000) {
            outState.putString("draft", draft)
            outState.putBoolean("draft_md", if (restoredDraft != null) restoredMarkdown else markdown.isChecked)
        }
    }
    override fun onResume() { super.onResume(); resumed = true; maybeIntroduction() }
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
