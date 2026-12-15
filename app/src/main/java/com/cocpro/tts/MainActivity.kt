package com.cocpro.tts

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.View
import android.widget.*
import java.io.File
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : Activity() {
    private val bg = Color.rgb(17, 30, 42)
    private val panel = Color.rgb(33, 50, 68)
    private val gold = Color.rgb(225, 202, 139)
    private val pale = Color.rgb(235, 241, 247)
    private val muted = Color.rgb(164, 182, 198)
    private lateinit var root: LinearLayout
    private lateinit var sampleLabel: TextView
    private lateinit var status: TextView
    private lateinit var name: EditText
    private lateinit var consent: CheckBox
    private lateinit var select: Button
    private lateinit var preview: Button
    private lateinit var remove: Button
    private lateinit var prepare: Button
    private lateinit var previewClip: Button
    private lateinit var startOffset: EditText
    private var player: MediaPlayer? = null
    private val worker = Executors.newSingleThreadExecutor()
    private val prefs by lazy { getSharedPreferences("nano-reference", MODE_PRIVATE) }
    private val dir by lazy { File(filesDir, "nano-reference").apply { mkdirs() } }
    private val busy: Boolean get() = processing.get()
    private fun dp(v: Int) = (v * resources.displayMetrics.density + .5f).toInt()
    private fun rounded(color: Int, stroke: Int? = null) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(12).toFloat()
        stroke?.let { setStroke(dp(1), it) }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(28), dp(18), dp(32))
            setBackgroundColor(bg)
        }
        setContentView(ScrollView(this).apply { setBackgroundColor(bg); isFillViewport = true; addView(root) })
        label("▥  CÓC PRO VOICE", 25f, gold, true)
        label("Android Offline Edition", 14f, muted)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = rounded(panel)
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        add(card)
        TextView(this).apply {
            text = "VieNeu-TTS v3 Nano"; textSize = 18f; setTextColor(pale)
            setTypeface(typeface, Typeface.BOLD); card.addView(this)
        }
        TextView(this).apply {
            text = "48M · ONNX · Chưa tích hợp runtime Nano"; textSize = 13f
            setTextColor(muted); card.addView(this)
        }
        consent = CheckBox(this).apply {
            text = "Tôi có quyền sử dụng mẫu giọng này."
            setTextColor(pale); buttonTintList = android.content.res.ColorStateList.valueOf(gold)
            isChecked = savedInstanceState?.getBoolean("consent") ?: false
        }
        add(consent)
        select = button("▥  Chọn file MP3 / WAV", false) {
            if (!consent.isChecked) { status.text = "Xác nhận quyền sử dụng mẫu giọng trước."; return@button }
            try {
                startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "audio/*"
                }, PICK)
            } catch (_: android.content.ActivityNotFoundException) { status.text = "Không có trình chọn tệp." }
        }
        sampleLabel = label("", 14f, muted)
        add(WaveDecoration(), 94)
        label("Minh họa sóng âm · không phải kết quả phân tích", 11f, muted)
        label("Tên giọng đọc", 14f, pale, true)
        name = EditText(this).apply {
            setSingleLine(true); setTextColor(pale); setHintTextColor(muted)
            setText(savedInstanceState?.getString("name") ?: prefs.getString("name", "Giọng đọc cá nhân"))
            background = rounded(panel); setPadding(dp(12), dp(12), dp(12), dp(12))
            filters = arrayOf(android.text.InputFilter.LengthFilter(80))
        }
        add(name)
        label("▯  Xử lý trực tiếp trên điện thoại", 14f, pale)
        preview = button("Nghe mẫu gốc", false) { sampleFile()?.let { playSample(it) } }
        label("Vị trí bắt đầu mẫu (giây)", 14f, pale)
        startOffset = EditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText("0"); setTextColor(pale); background = rounded(panel)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        add(startOffset)
        prepare = button("Chuẩn hóa mẫu 5 giây · 24 kHz", false) { prepareReference() }
        previewClip = button("Nghe đoạn mẫu đã chuẩn hóa", false) { clipFile()?.let { playSample(it) } }
        button("Làm mới trạng thái", false) { refresh() }
        remove = button("Xóa mẫu cục bộ", false) {
            AlertDialog.Builder(this).setTitle("Xóa mẫu giọng?").setMessage("Không xóa tệp MP3 gốc.")
                .setNegativeButton("Hủy", null).setPositiveButton("Xóa") { _, _ ->
                    if (busy) { status.text = "Đang xử lý mẫu."; return@setPositiveButton }
                    stopPlayback()
                    val file = sampleFile()
                    val clip = clipFile()
                    if (file != null && file.exists() && !file.delete()) {
                        status.text = "Không thể xóa mẫu."; return@setPositiveButton
                    }
                    clip?.delete()
                    prefs.edit().clear().commit()
                    refresh()
                    status.text = "Đã xóa bản sao cục bộ."
                }.show()
        }
        button("TẠO GIỌNG AI NGOẠI TUYẾN", true) {
            status.text = "Chưa thể tạo giọng: runtime VieNeu-TTS Nano Android chưa được tích hợp."
        }.isEnabled = false
        status = label("Bản thử nghiệm: nhập và nghe mẫu, chưa nhân bản AI.", 14f, gold)
        button("Mở cài đặt giọng đọc Android", false) {
            try { startActivity(Intent("com.android.settings.TTS_SETTINGS")) }
            catch (_: android.content.ActivityNotFoundException) { status.text = "Thiết bị không hỗ trợ màn hình này." }
        }
        label("Không gửi MP3 lên mạng. Mẫu chỉ nằm trong vùng dữ liệu riêng của ứng dụng.", 12f, muted)
        refresh()
    }
    private fun add(view: View, height: Int = -2) {
        root.addView(view, LinearLayout.LayoutParams(-1, if (height < 0) height else dp(height)).apply { topMargin = dp(10) })
    }
    private fun label(value: String, size: Float, color: Int, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = value; textSize = size; setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            add(this)
        }
    private fun button(title: String, primary: Boolean, action: () -> Unit): Button =
        Button(this).apply {
            text = title; isAllCaps = false; setTextColor(if (primary) bg else pale)
            background = rounded(if (primary) gold else bg, if (primary) null else muted)
            minHeight = dp(48); setPadding(dp(12), dp(10), dp(12), dp(10))
            setOnClickListener { action() }; add(this)
        }
    private fun sampleFile(): File? {
        val id = prefs.getString("id", null) ?: return null
        if (!id.matches(Regex("[a-f0-9-]{36}"))) return null
        return File(dir, id + ".audio").takeIf { it.isFile }
    }
    private fun refresh() {
        val file = sampleFile()
        val duration = prefs.getLong("duration", 0)
        sampleLabel.text = if (file == null) "Chưa chọn mẫu. Nên dùng đoạn nói rõ 3–8 giây."
            else prefs.getString("display", "Mẫu giọng") + " · " + (duration / 1000.0) + " giây"
        select.isEnabled = !busy; preview.isEnabled = !busy && file != null; remove.isEnabled = !busy && file != null
        prepare.isEnabled = !busy && file != null
        previewClip.isEnabled = !busy && clipFile()?.isFile == true
    }
    @Deprecated("Legacy Activity result API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data ?: return
        if (requestCode != PICK || resultCode != RESULT_OK || busy || !consent.isChecked) return
        stopPlayback()
        if (!processing.compareAndSet(false, true)) return
        refresh(); status.text = "Đang kiểm tra mẫu âm thanh..."
        val voiceName = name.text.toString().trim().ifEmpty { "Giọng đọc cá nhân" }
        val app = applicationContext
        val previous = sampleFile()
        worker.execute {
            val id = UUID.randomUUID().toString()
            val target = File(dir, id + ".audio")
            val tmp = File(dir, id + ".part")
            val result = try {
                val display = app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                    if (it.moveToFirst()) it.getString(0) else null
                } ?: "Mẫu giọng"
                require(display.endsWith(".mp3", true) || display.endsWith(".wav", true)) { "Chỉ hỗ trợ MP3 và WAV." }
                var bytes = 0L
                requireNotNull(app.contentResolver.openInputStream(uri)).use { input ->
                    tmp.outputStream().use { output ->
                        val buffer = ByteArray(65536)
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            bytes += n
                            require(bytes <= 64L * 1024 * 1024) { "Mẫu vượt quá 64 MiB." }
                            output.write(buffer, 0, n)
                        }
                    }
                }
                val meta = MediaMetadataRetriever()
                val duration = try {
                    meta.setDataSource(tmp.absolutePath)
                    require(meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes") { "Tệp không có âm thanh." }
                    requireNotNull(meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull())
                } finally { meta.release() }
                require(duration >= 3000) { "Mẫu phải dài ít nhất 3 giây." }
                android.system.Os.rename(tmp.absolutePath, target.absolutePath)
                check(prefs.edit().putString("id", id).putString("display", display.take(200))
                    .putString("name", voiceName).putLong("duration", duration).commit()) { "Không lưu được thông tin mẫu." }
                previous?.let { File(dir, it.nameWithoutExtension + ".wav").delete(); it.delete() }
                if (duration > 8000) "Đã lưu mẫu. Cần cắt đoạn rõ 3–8 giây trước khi nhân bản."
                else "Đã lưu mẫu cục bộ. Chưa tạo giọng AI."
            } catch (e: Exception) {
                target.delete()
                "Không nhập được mẫu: " + (e.message ?: "lỗi đọc tệp")
            } finally { tmp.delete() }
            processing.set(false)
            runOnUiThread {
                if (!isDestroyed) { refresh(); status.text = result }
            }
        }
    }
    private fun stopPlayback() { player?.release(); player = null }
    private fun clipFile(): File? = sampleFile()?.let { File(dir, it.nameWithoutExtension + ".wav") }
    private fun prepareReference() {
        val source = sampleFile() ?: return
        val target = clipFile() ?: return
        val start = startOffset.text.toString().toDoubleOrNull()
        val duration = prefs.getLong("duration", 0) / 1000.0
        if (start == null || !start.isFinite() || start < 0 || start + 3 > duration) {
            status.text = "Chọn vị trí còn ít nhất 3 giây âm thanh."; return
        }
        if (!processing.compareAndSet(false, true)) return
        stopPlayback(); refresh(); status.text = "Đang giải mã mẫu trên điện thoại..."
        worker.execute {
            val result = try {
                val pcm = NanoReferenceAudio.decode(source, start)
                NanoReferenceAudio.writeWav(target, pcm)
                "Đã chuẩn hóa mẫu PCM 24 kHz mono. Chưa tạo hồ sơ AI."
            } catch (e: Exception) { "Lỗi chuẩn hóa: " + (e.message ?: "không rõ") }
            finally { processing.set(false) }
            runOnUiThread { if (!isDestroyed) { refresh(); status.text = result } }
        }
    }
    private fun playSample(file: File) {
        stopPlayback()
        try {
            player = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnPreparedListener { if (player === it) it.start() }
                setOnCompletionListener { stopPlayback() }
                setOnErrorListener { _, _, _ -> stopPlayback(); status.text = "Không phát được mẫu."; true }
            }
            player?.prepareAsync()
        } catch (_: Exception) { stopPlayback(); status.text = "Không phát được mẫu." }
    }
    override fun onStop() { stopPlayback(); super.onStop() }
    override fun onDestroy() { worker.shutdown(); super.onDestroy() }
    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("name", name.text.toString())
        outState.putBoolean("consent", consent.isChecked)
        super.onSaveInstanceState(outState)
    }
    private inner class WaveDecoration : View(this@MainActivity) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gold; strokeCap = Paint.Cap.ROUND }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val count = 73
            val step = width.toFloat() / count
            paint.strokeWidth = (step * .48f).coerceAtLeast(1f)
            for (i in 0 until count) {
                val envelope = .15f + .85f * kotlin.math.abs(kotlin.math.sin(i * .27)).toFloat()
                val h = height * .44f * envelope * (.3f + ((i * 37) % 11) / 14f)
                val x = step * (i + .5f)
                canvas.drawLine(x, height / 2f - h, x, height / 2f + h, paint)
            }
        }
    }
    companion object {
        private const val PICK = 4012
        private val processing = AtomicBoolean(false)
    }
}
