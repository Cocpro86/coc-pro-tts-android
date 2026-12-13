package com.cocpro.tts

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Local control panel. The model storage is functional, but imported assets are
 * NOT runnable voice packs until a real synthesis runtime is integrated.
 */
class MainActivity : Activity() {
    private lateinit var container: LinearLayout
    private lateinit var status: TextView
    private lateinit var inventory: TextView
    private lateinit var importButton: Button
    private lateinit var clearButton: Button
    private lateinit var packField: EditText
    private lateinit var nameField: EditText
    private lateinit var shaField: EditText
    private lateinit var sizeField: EditText
    private lateinit var draft: EditText
    private lateinit var speedLabel: TextView
    private lateinit var speedBar: SeekBar
    private val prefs by lazy { getSharedPreferences("voice-control", MODE_PRIVATE) }
    private val busy: Boolean get() = importing.get()
    private var pending: ImportSpec? = null
    private data class ImportSpec(val pack: String, val name: String, val sha: String, val bytes: Long)

    private fun dp(n: Int) = (n * resources.displayMetrics.density + 0.5f).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(17, 33, 48)
        window.navigationBarColor = Color.rgb(17, 33, 48)
        container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(36), dp(20), dp(36))
            setBackgroundColor(Color.rgb(244, 247, 249))
        }
        setContentView(ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            addView(container)
        })
        text(container, "CÓC PRO VOICE", 26f, true)
        text(container, "Bảng điều khiển · Bản thử nghiệm", 15f)
        val overview = section("Trạng thái bộ máy")
        text(overview, "Chưa có bộ tổng hợp giọng tiếng Việt.", 17f, true)
        text(overview, "Dịch vụ TTS đã được khai báo. Bản này chưa phát âm thanh, không dùng engine khác để giả lập.", 14f)
        action(overview, "Mở cài đặt TTS Android") {
            try {
                startActivity(Intent("com.android.settings.TTS_SETTINGS"))
            } catch (_: ActivityNotFoundException) {
                status.text = "Thiết bị không có màn hình cài đặt TTS riêng."
            }
        }

        val preview = section("Văn bản nghe thử")
        draft = field(preview, "Nhập văn bản tiếng Việt", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE).apply {
            minLines = 3
            setText(savedInstanceState?.getString("draft") ?: "Xin chào, đây là Cóc Pro Voice.")
        }
        speedLabel = text(preview, "", 15f, true)
        speedBar = SeekBar(this).apply {
            max = 15
            progress = prefs.getInt("rate_step", 5).coerceIn(0, 15)
        }
        preview.addView(speedBar)
        fun showSpeed(value: Int) {
            speedLabel.text = String.format(Locale.US, "Tốc độ dự kiến: %.1fx", 0.5 + value / 10.0)
        }
        showSpeed(speedBar.progress)
        speedBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar?, value: Int, fromUser: Boolean) {
                showSpeed(value)
            }
            override fun onStartTrackingTouch(bar: SeekBar?) = Unit
            override fun onStopTrackingTouch(bar: SeekBar?) = Unit
        })
        action(preview, "Lưu tốc độ") {
            prefs.edit().putInt("rate_step", speedBar.progress).apply()
            status.text = "Đã lưu tốc độ trên thiết bị. Chưa áp dụng vào tổng hợp giọng."
        }
        action(preview, "Nghe thử — chưa có runtime") {}.isEnabled = false

        val assets = section("Kho tệp mô hình cục bộ")
        text(assets, "Chỉ nhập tệp có quyền sử dụng và SHA-256, dung lượng từ nguồn đáng tin cậy. Nhập tệp không có nghĩa giọng đã sẵn sàng đọc.", 14f)
        packField = field(assets, "Mã gói (ví dụ: vi-local)").apply { setText(savedInstanceState?.getString("pack").orEmpty()) }
        nameField = field(assets, "Tên tệp (ví dụ: model.onnx)").apply { setText(savedInstanceState?.getString("name").orEmpty()) }
        shaField = field(assets, "SHA-256 (64 ký tự hex)").apply { setText(savedInstanceState?.getString("sha").orEmpty()) }
        sizeField = field(assets, "Dung lượng chính xác (byte)", InputType.TYPE_CLASS_NUMBER).apply { setText(savedInstanceState?.getString("bytes").orEmpty()) }
        importButton = action(assets, "Chọn tệp và xác minh") { chooseAsset() }
        inventory = text(assets, "", 14f)
        action(assets, "Làm mới danh sách") { refreshInventory() }
        clearButton = action(assets, "Xóa toàn bộ tệp mô hình") {
            AlertDialog.Builder(this)
                .setTitle("Xóa kho tệp cục bộ?")
                .setMessage("Chỉ xóa bản sao của ứng dụng, không xóa tệp nguồn.")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Xóa") { _, _ ->
                    if (!importing.compareAndSet(false, true)) {
                        status.text = "Đang nhập tệp, chưa thể xóa kho."
                        return@setPositiveButton
                    }
                    val root = File(filesDir, "voice-packs")
                    val ok = try { !root.exists() || root.deleteRecursively() } finally { importing.set(false) }
                    refreshInventory()
                    status.text = if (ok) "Đã xóa kho tệp." else "Không xóa hết được tệp."
                }.show()
        }
        val studio = section("AI Studio")
        text(studio, "Nhân bản giọng, phân tích âm thanh và sao lưu giọng: chưa triển khai.", 14f)
        text(studio, "Ứng dụng này không tự tải âm thanh lên mạng.", 14f)
        status = text(container, "Sẵn sàng quản lý tệp cục bộ.", 14f, true)

        savedInstanceState?.let { state ->
            val pack = state.getString("pending_pack")
            val name = state.getString("pending_name")
            val sha = state.getString("pending_sha")
            val bytes = state.getLong("pending_bytes")
            if (pack != null && name != null && sha != null && bytes > 0) pending = ImportSpec(pack, name, sha, bytes)
        }
        refreshInventory()
    }

    private fun section(title: String): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.WHITE)
            }
        }
        container.addView(card, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })
        text(card, title, 19f, true)
        return card
    }

    private fun text(parent: LinearLayout, label: String, size: Float, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = label
            textSize = size
            setTextColor(Color.rgb(17, 33, 48))
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(7), 0, dp(7))
            parent.addView(this)
        }

    private fun field(parent: LinearLayout, placeholder: String, type: Int = InputType.TYPE_CLASS_TEXT): EditText =
        EditText(this).apply {
            hint = placeholder
            inputType = type
            setTextSize(15f)
            parent.addView(this, LinearLayout.LayoutParams(-1, -2))
        }

    private fun action(parent: LinearLayout, title: String, click: () -> Unit): Button =
        Button(this).apply {
            text = title
            isAllCaps = false
            setOnClickListener { click() }
            parent.addView(this, LinearLayout.LayoutParams(-1, -2))
        }

    private fun chooseAsset() {
        if (busy) return
        val pack = packField.text.toString().trim()
        val name = nameField.text.toString().trim()
        val sha = shaField.text.toString().trim()
        val bytes = sizeField.text.toString().toLongOrNull()
        val validName = Regex("[A-Za-z0-9][A-Za-z0-9_.-]{0,127}")
        if (!pack.matches(validName) || !name.matches(validName) ||
            !sha.matches(Regex("[a-fA-F0-9]{64}")) || bytes == null || bytes !in 1..2_147_483_648L) {
            status.text = "Kiểm tra mã gói, tên tệp, SHA-256 và số byte (tối đa 2 GiB)."
            return
        }
        pending = ImportSpec(pack, name, sha, bytes)
        try {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }, PICK_ASSET)
        } catch (_: ActivityNotFoundException) {
            pending = null
            status.text = "Không tìm thấy trình chọn tệp."
        }
    }

    @Deprecated("Activity result API is used for compatibility without additional dependencies")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != PICK_ASSET) return
        val spec = pending
        pending = null
        val uri = data?.data
        if (resultCode != RESULT_OK || spec == null || uri == null || busy) return
        if (!importing.compareAndSet(false, true)) return
        importButton.isEnabled = false
        clearButton.isEnabled = false
        status.text = "Đang xác minh kích thước và SHA-256..."
        val app = applicationContext
        Thread {
            val result = try {
                val source = requireNotNull(app.contentResolver.openInputStream(uri))
                source.use { VoicePackStore(app).installAsset(spec.pack, spec.name, it, spec.sha, spec.bytes) }
                "Đã lưu tệp đã xác minh: " + spec.name
            } catch (_: Exception) {
                "Không nhập được tệp. Kiểm tra nguồn, dung lượng, checksum và bộ nhớ."
            }
            importing.set(false)
            runOnUiThread {
                if (!isDestroyed) {
                    importButton.isEnabled = true
                    refreshInventory()
                    status.text = result
                }
            }
        }.start()
    }

    private fun refreshInventory() {
        val root = File(filesDir, "voice-packs")
        val packs = root.listFiles()?.filter { it.isDirectory }.orEmpty()
        val files = packs.flatMap { pack ->
            pack.listFiles()?.filter { it.isFile && !it.name.startsWith(".incoming-") }.orEmpty()
        }
        val total = files.sumOf { it.length() }
        inventory.text = String.format(Locale.US, "%d tệp · %.2f MiB\n", files.size, total / 1048576.0) +
            files.sortedBy { it.path }.take(30).joinToString("\n") { (it.parentFile?.name ?: "") + "/" + it.name } +
            if (files.size > 30) "\n… và các tệp khác" else ""
        importButton.isEnabled = !busy
        clearButton.isEnabled = !busy && files.isNotEmpty()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("draft", draft.text.toString())
        outState.putString("pack", packField.text.toString())
        outState.putString("name", nameField.text.toString())
        outState.putString("sha", shaField.text.toString())
        outState.putString("bytes", sizeField.text.toString())
        pending?.let {
            outState.putString("pending_pack", it.pack)
            outState.putString("pending_name", it.name)
            outState.putString("pending_sha", it.sha)
            outState.putLong("pending_bytes", it.bytes)
        }
        super.onSaveInstanceState(outState)
    }

    companion object {
        private const val PICK_ASSET = 4001
        private val importing = AtomicBoolean(false)
    }
}
