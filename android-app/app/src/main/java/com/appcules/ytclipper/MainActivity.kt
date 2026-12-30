package com.appcules.ytclipper

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.text.InputType
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import androidx.core.content.FileProvider
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File
import kotlin.concurrent.thread

/**
 * ytclipper for Android — direct distribution only, never Play Store.
 *
 * Engine: youtubedl-android (yt-dlp + Python + QuickJS + ffmpeg bundled),
 * same yt-dlp options as the desktop app. Everything on-device.
 */
class MainActivity : Activity() {

    private lateinit var urlInput: EditText
    private lateinit var startInput: EditText
    private lateinit var endInput: EditText
    private lateinit var qualitySpinner: Spinner
    private lateinit var statusView: TextView
    private lateinit var logView: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var clipButton: Button
    private lateinit var shareButton: Button
    private var lastClip: File? = null
    @Volatile private var engineReady = false

    private val qualities = listOf(
        "480p (small, WhatsApp-friendly)" to
            "bv*[height<=480][ext=mp4]+ba[ext=m4a]/b[height<=480][ext=mp4]/bv*[height<=480]+ba/b",
        "720p" to
            "bv*[height<=720][ext=mp4]+ba[ext=m4a]/b[height<=720][ext=mp4]/bv*[height<=720]+ba/b",
        "Best" to "bv*[ext=mp4]+ba[ext=m4a]/b[ext=mp4]/bv*+ba/b",
        "360p" to
            "bv*[height<=360][ext=mp4]+ba[ext=m4a]/b[height<=360][ext=mp4]/bv*[height<=360]+ba/b",
        "Audio only (MP3)" to "ba/b",
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        handleShareIntent(intent)
        initEngine()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShareIntent(intent)
    }

    private fun handleShareIntent(intent: Intent?) {
        val text = intent?.getStringExtra(Intent.EXTRA_TEXT) ?: return
        // Shared text often wraps the URL in a sentence; pull the URL out.
        val url = Regex("""https?://\S+""").find(text)?.value?.trimEnd('.', ',', ')', ']', '"', '\'', '!') ?: text
        urlInput.setText(url)
    }

    private fun initEngine() {
        setStatus("Preparing yt-dlp engine (first run unpacks Python)…")
        thread {
            try {
                YoutubeDL.getInstance().init(this)
                FFmpeg.getInstance().init(this)
                engineReady = true
                runOnUiThread { setStatus("Ready. Paste a YouTube link, set start/end, clip.") }
            } catch (e: Exception) {
                runOnUiThread { setStatus("Engine failed to start: ${e.message}") }
            }
        }
    }

    // ---------- UI (programmatic; no Compose dependency) ----------

    private fun buildUi() {
        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        fun label(text: String) = TextView(this).apply {
            this.text = text
            textSize = 15f
            setPadding(0, pad / 2, 0, 4)
        }
        fun input(hint: String, numeric: Boolean = false) = EditText(this).apply {
            this.hint = hint
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
            if (numeric) inputType = InputType.TYPE_CLASS_TEXT
        }

        root.addView(TextView(this).apply {
            text = "ytclipper"
            textSize = 30f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        root.addView(TextView(this).apply {
            text = "Clip a segment from a YouTube video. Everything happens on " +
                "your device — no uploads, no account. Clips save to Downloads/ytclipper."
            textSize = 14f
        })

        root.addView(label("Video URL"))
        urlInput = input("https://www.youtube.com/watch?v=…")
        root.addView(urlInput)

        val times = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val startCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
        }
        startCol.addView(label("Start"))
        startInput = input("9900 or 2:45:00", numeric = true)
        startCol.addView(startInput)
        val endCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
            setPadding(pad / 2, 0, 0, 0)
        }
        endCol.addView(label("End"))
        endInput = input("9930 or 2:45:30", numeric = true)
        endCol.addView(endInput)
        times.addView(startCol)
        times.addView(endCol)
        root.addView(times)
        root.addView(TextView(this).apply {
            text = "Times in seconds, mm:ss, or hh:mm:ss."
            textSize = 12f
        })

        root.addView(label("Quality"))
        qualitySpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                qualities.map { it.first },
            )
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        }
        root.addView(qualitySpinner)

        val fetchButton = Button(this).apply { text = "Fetch info" }
        fetchButton.setOnClickListener { fetchInfo() }
        root.addView(fetchButton)

        clipButton = Button(this).apply { text = "Clip segment" }
        clipButton.setOnClickListener { clip() }
        root.addView(clipButton)

        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        shareButton = Button(this).apply {
            text = "Share clip"
            isEnabled = false
            layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
        }
        shareButton.setOnClickListener { shareClip() }
        val updateButton = Button(this).apply {
            text = "Update yt-dlp"
            layoutParams = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
        }
        updateButton.setOnClickListener { updateYtDlp() }
        row.addView(shareButton)
        row.addView(updateButton)
        root.addView(row)

        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        }
        root.addView(progressBar)

        statusView = TextView(this).apply { textSize = 14f; setPadding(0, pad / 2, 0, 4) }
        root.addView(statusView)

        logView = TextView(this).apply {
            textSize = 11f
            typeface = android.graphics.Typeface.MONOSPACE
        }
        val logScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, (220 * resources.displayMetrics.density).toInt())
            addView(logView)
        }
        root.addView(logScroll)

        root.addView(TextView(this).apply {
            text = "Only clip videos you have the right to download. Downloading may " +
                "violate YouTube's Terms of Service; ytclipper is a local tool and " +
                "you are responsible for how you use it."
            textSize = 11f
            setPadding(0, pad / 2, 0, 0)
        })

        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun setStatus(s: String) { statusView.text = s }

    private fun appendLog(line: String) {
        runOnUiThread {
            logView.append(line + "\n")
            val scroll = logView.parent as? ScrollView
            scroll?.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
        }
    }

    // ---------- URL / time parsing (mirrors desktop normalize.js) ----------

    private data class Normalized(val url: String, val startSeconds: Int?, val id: String)

    private fun normalizeUrl(raw: String): Normalized? {
        var s = raw.trim()
        // Argument-injection guard (desktop 0.1.3 parity): input that could
        // be parsed as a yt-dlp flag (e.g. --exec=...) or contains
        // whitespace is never a link. Only a canonical watch URL built
        // here from a validated 11-char ID ever reaches yt-dlp.
        if (s.isEmpty() || s.startsWith("-") || s.any { it.isWhitespace() }) return null
        val idRe = Regex("^[A-Za-z0-9_-]{11}$")
        if (idRe.matches(s)) return Normalized("https://www.youtube.com/watch?v=$s", null, s)
        if (!s.startsWith("http://", true) && !s.startsWith("https://", true)) s = "https://$s"
        val uri = try { Uri.parse(s) } catch (e: Exception) { return null }
        val host = (uri.host ?: return null)
            .removePrefix("www.").removePrefix("m.").removePrefix("music.")
        val parts = uri.pathSegments ?: emptyList()
        val t = parseTimestamp(uri.getQueryParameter("t") ?: uri.getQueryParameter("start"))
        fun done(id: String?) =
            if (id != null && idRe.matches(id))
                Normalized("https://www.youtube.com/watch?v=$id", t, id) else null
        return when {
            host == "youtu.be" -> done(parts.getOrNull(0))
            host != "youtube.com" && host != "youtube-nocookie.com" -> null
            parts.getOrNull(0) == "watch" -> done(uri.getQueryParameter("v"))
            parts.getOrNull(0) in listOf("shorts", "embed", "live", "v") ->
                done(parts.getOrNull(1))
            parts.size == 1 -> done(parts[0]) // youtube.com/<id> missing watch?v=
            else -> null
        }
    }

    private fun parseTimestamp(t: String?): Int? {
        if (t.isNullOrBlank()) return null
        val s = t.trim()
        if (s.all { it.isDigit() }) return s.toIntOrNull()
        val m = Regex("""(?:(\d+)h)?(?:(\d+)m)?(?:(\d+)s)?""").matchEntire(s) ?: return null
        val (h, min, sec) = m.destructured
        if (h.isEmpty() && min.isEmpty() && sec.isEmpty()) return null
        return (h.toIntOrNull() ?: 0) * 3600 + (min.toIntOrNull() ?: 0) * 60 +
            (sec.toIntOrNull() ?: 0)
    }

    /** Seconds, mm:ss, or hh:mm:ss -> seconds. */
    private fun parseTimeInput(raw: String): Int? {
        val s = raw.trim()
        if (s.isEmpty()) return null
        if (s.all { it.isDigit() }) return s.toIntOrNull()
        val parts = s.split(":")
        if (parts.size !in 2..3 || parts.any { it.isEmpty() || !it.all { c -> c.isDigit() } })
            return null
        val nums = parts.map { it.toInt() }
        return if (nums.size == 2) nums[0] * 60 + nums[1]
        else nums[0] * 3600 + nums[1] * 60 + nums[2]
    }

    private fun fmtTime(totalSeconds: Int): String {
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }

    // ---------- Actions ----------

    private fun normalizedOrWarn(): Normalized? {
        val raw = urlInput.text.toString()
        val n = normalizeUrl(raw)
        if (n == null) {
            setStatus("That doesn't look like a YouTube video link. Paste a watch, " +
                "youtu.be, shorts, or embed link (or the 11-character video ID).")
            return null
        }
        if (n.url != raw.trim()) appendLog("Normalized URL: ${n.url}")
        if (n.startSeconds != null && startInput.text.isBlank()) {
            startInput.setText(n.startSeconds.toString())
        }
        return n
    }

    private fun fetchInfo() {
        if (!engineReady) { setStatus("Engine still preparing — try again in a moment."); return }
        val n = normalizedOrWarn() ?: return
        setStatus("Fetching info…")
        thread {
            try {
                val info = YoutubeDL.getInstance().getInfo(n.url)
                runOnUiThread {
                    setStatus("${info.title}\nDuration ${fmtTime(info.duration)}" +
                        (info.uploader?.let { " · $it" } ?: ""))
                }
            } catch (e: Exception) {
                runOnUiThread { setStatus(friendlyError(e.message) ?: "Fetch failed: ${e.message}") }
                appendLog(e.message ?: e.toString())
            }
        }
    }

    private fun clip() {
        if (!engineReady) { setStatus("Engine still preparing — try again in a moment."); return }
        val n = normalizedOrWarn() ?: return
        val start = parseTimeInput(startInput.text.toString())
        val end = parseTimeInput(endInput.text.toString())
        if (start == null || end == null || end <= start) {
            setStatus("Set a valid start and end (end after start), e.g. 9900 and 9930.")
            return
        }
        val (qualityLabel, format) = qualities[qualitySpinner.selectedItemPosition]
        val audioOnly = qualityLabel.startsWith("Audio")
        val outDir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "ytclipper",
        )
        outDir.mkdirs()

        clipButton.isEnabled = false
        shareButton.isEnabled = false
        progressBar.progress = 0
        setStatus("Clipping ${fmtTime(start)} → ${fmtTime(end)} ($qualityLabel)…")
        appendLog("Clipping ${fmtTime(start)} -> ${fmtTime(end)} from ${n.url}")

        thread {
            try {
                val request = YoutubeDLRequest(n.url).apply {
                    addOption("--no-playlist")
                    addOption("--download-sections", "*$start-$end")
                    addOption("--force-keyframes-at-cuts")
                    addOption("-f", format)
                    if (audioOnly) {
                        addOption("-x")
                        addOption("--audio-format", "mp3")
                    } else {
                        addOption("--merge-output-format", "mp4")
                    }
                    addOption("-o", File(outDir, "%(title)s [%(id)s] $start-$end clip.%(ext)s").absolutePath)
                    // Trust yt-dlp's own final path (desktop 0.1.1 lesson:
                    // constructed filenames mismatch on odd titles).
                    addOption("--print", "after_move:filepath")
                    addOption("--no-simulate")
                    // Defense in depth: options precede the URL in
                    // youtubedl-android's buildCommand(), so "--" makes
                    // yt-dlp treat the (already canonicalized) URL as a
                    // positional argument, never as a flag.
                    addOption("--")
                }
                val before = outDir.listFiles()?.map { it.absolutePath }?.toSet() ?: emptySet()
                val response = YoutubeDL.getInstance().execute(request, "clip") { progress, _, line ->
                    runOnUiThread { progressBar.progress = progress.toInt().coerceIn(0, 100) }
                    if (!line.isNullOrBlank()) appendLog(line)
                }
                val printed = response.out.lineSequence()
                    .map { it.trim() }
                    .lastOrNull { !it.startsWith("[") && (it.endsWith(".mp4") || it.endsWith(".mp3") || it.endsWith(".mkv") || it.endsWith(".webm")) }
                // Brief retry: after_move rename may still be settling.
                var produced = printed?.let { File(it) }
                for (attempt in 0 until 10) {
                    if (produced?.exists() == true) break
                    Thread.sleep(300)
                }
                if (produced?.exists() != true) {
                    produced = outDir.listFiles()
                        ?.filter { it.absolutePath !in before && it.isFile && it.name.contains("[${n.id}]") && it.name.contains("$start-$end clip") }
                        ?.maxByOrNull { it.lastModified() }
                }
                runOnUiThread {
                    clipButton.isEnabled = true
                    progressBar.progress = 100
                    if (produced != null && produced.exists()) {
                        lastClip = produced
                        shareButton.isEnabled = true
                        setStatus("Done: ${produced.name} " +
                            "(${"%.1f".format(produced.length() / 1_000_000.0)} MB) " +
                            "in Downloads/ytclipper")
                    } else {
                        setStatus("Clip finished but output file not found in " +
                            "Downloads/ytclipper — check the log.")
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    clipButton.isEnabled = true
                    setStatus(friendlyError(e.message) ?: "Clip failed: ${e.message}")
                }
                appendLog(e.message ?: e.toString())
            }
        }
    }

    private fun shareClip() {
        val file = lastClip ?: return
        try {
            val uri = FileProvider.getUriForFile(
                this, "com.appcules.ytclipper.fileprovider", file,
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = if (file.extension.equals("mp3", true)) "audio/mpeg" else "video/mp4"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, "Share clip"))
        } catch (e: Exception) {
            setStatus("Share failed: ${e.message}. File is in Downloads/ytclipper.")
        }
    }

    private fun updateYtDlp() {
        if (!engineReady) { setStatus("Engine still preparing — try again in a moment."); return }
        setStatus("Updating yt-dlp…")
        thread {
            try {
                val status = YoutubeDL.getInstance()
                    .updateYoutubeDL(this, YoutubeDL.UpdateChannel.STABLE)
                runOnUiThread { setStatus("yt-dlp update: $status") }
            } catch (e: Exception) {
                runOnUiThread { setStatus("Update failed: ${e.message}") }
            }
        }
    }

    private fun friendlyError(msg: String?): String? {
        val s = msg ?: return null
        return when {
            Regex("HTTP Error 404|Unable to download API page", RegexOption.IGNORE_CASE)
                .containsMatchIn(s) ->
                "YouTube returned 404 — the link may be wrong, or the video was removed."
            s.contains("Private video", true) || s.contains("This video is private", true) ->
                "This video is private, so it can't be clipped."
            s.contains("Sign in to confirm your age", true) ||
                s.contains("age-restricted", true) ->
                "This video is age-restricted; ytclipper can't download it without an account."
            s.contains("members-only", true) -> "This video is members-only."
            s.contains("Video unavailable", true) || s.contains("has been removed", true) ->
                "This video is unavailable (removed or blocked in your region)."
            s.contains("Sign in to confirm you're not a bot", true) ||
                s.contains("HTTP Error 403", true) ->
                "YouTube is bot-checking downloads right now. Tap Update yt-dlp, then retry."
            s.contains("Requested format is not available", true) ->
                "That quality isn't available for this video. Try a different quality."
            else -> null
        }
    }
}
