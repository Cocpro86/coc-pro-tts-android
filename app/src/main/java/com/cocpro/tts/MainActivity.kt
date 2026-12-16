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
import android.speech.tts.TextToSpeech
import java.util.Locale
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
    private lateinit var cloneButton: Button
    private lateinit var testButton: Button
    private lateinit var deleteRemote: Button
    private lateinit var serverButton: Button
    private lateinit var newText: EditText
    private val online by lazy { OnlineVoice(applicationContext) }
    private val cloudAccount by lazy { CocProVoiceAccount(applicationContext) }
    private lateinit var cloudState: TextView
    private var systemTts: TextToSpeech? = null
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
        label("Android Online Edition", 14f, muted)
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
            text = "48M · ONNX · AI xử lý trên máy chủ riêng"; textSize = 13f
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
        label("Tự chọn đoạn mẫu trên điện thoại", 14f, pale)
        preview = button("Nghe mẫu gốc", false) { sampleFile()?.let { playSample(it) } }
        prepare = button("TỰ ĐỘNG CHUẨN BỊ MẪU GIỌNG", true) { prepareReference() }
        label("Không cần cắt MP3: ứng dụng tự chọn đoạn mẫu khoảng 5 giây.", 13f, muted)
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

        label("CÓC PRO CLOUD · GEMINI", 17f, gold, true)
        label("AI tư vấn bằng văn bản, không gửi MP3/WAV lên Gemini.", 13f, muted)
        cloudState = label("Đăng nhập Cloud một lần để tự kết nối.", 13f, gold)
        button("Đăng nhập Cóc Pro Cloud", false) { cloudLogin() }
        button("Kiểm tra kết nối Cloud", false) {
            runCloud("Đang kiểm tra Cloud...", false) { CocProCloudAi.status(cloudAccount.idToken()) }
        }
        button("AI tư vấn chuẩn bị mẫu giọng", false) { aiAdvice() }
        button("Đăng xuất Cloud", false) {
            cloudAccount.signOut(); refresh()
            status.text = "Đã đăng xuất Cloud; mẫu giọng cục bộ vẫn được giữ."
        }
        label("NANO NHÂN BẢN GIỌNG · TÙY CHỌN", 15f, pale, true)
        label("Chỉ máy chủ VieNeu Nano tương thích mới tạo được giọng từ MP3. Cóc Pro Cloud hiện không thay thế bộ máy này.", 12f, muted)
        serverButton = button("Máy chủ Nano riêng HTTPS (nâng cao)", false) { configureServer() }
        cloneButton = button("TẠO GIỌNG AI ONLINE", true) { cloneOnline() }
        label("Văn bản mới để nghe thử", 14f, pale, true)
        newText = EditText(this).apply {
            setText("Hôm nay, chúng ta sẽ cùng nghe một câu chuyện mới.")
            setTextColor(pale); background = rounded(panel)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            filters = arrayOf(android.text.InputFilter.LengthFilter(300))
        }
        add(newText)
        button("▶ Nghe thử bằng giọng Android", true) { playWithAndroidTts() }
        button("■ Dừng giọng Android", false) { systemTts?.stop(); status.text = "Đã dừng giọng Android." }
        testButton = button("Nghe văn bản bằng giọng AI (Nano VPS)", false) {
            val text = newText.text.toString().trim()
            if (text.isNotEmpty()) runOnline("Đang tạo âm thanh...") { online.synthesize(text) }
        }
        deleteRemote = button("Xóa giọng trên máy chủ", false) {
            AlertDialog.Builder(this).setTitle("Xóa giọng AI trên VPS?")
                .setMessage("Mẫu gốc trên điện thoại không bị xóa.")
                .setNegativeButton("Hủy", null).setPositiveButton("Xóa") { _, _ ->
                    runOnline("Đang xóa...") { online.delete(); null }
                }.show()
        }
        status = label("Cần máy chủ Nano HTTPS hoạt động để tạo giọng.", 14f, gold)
        button("Mở cài đặt giọng đọc Android", false) {
            try { startActivity(Intent("com.android.settings.TTS_SETTINGS")) }
            catch (_: android.content.ActivityNotFoundException) { status.text = "Thiết bị không hỗ trợ màn hình này." }
        }
        label("Chỉ gửi đoạn WAV ngắn sau khi bạn xác nhận. Máy chủ lưu mẫu để đọc văn bản mới; bạn có thể xóa giọng trên máy chủ.", 12f, muted)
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
        sampleLabel.text = if (file == null) "Chưa chọn mẫu. Nhập MP3 nguyên bản từ 3 giây trở lên."
            else prefs.getString("display", "Mẫu giọng") + " · " + (duration / 1000.0) + " giây"
        select.isEnabled = !busy; preview.isEnabled = !busy && file != null; remove.isEnabled = !busy && file != null
        prepare.isEnabled = !busy && file != null
        previewClip.isEnabled = !busy && clipFile()?.isFile == true
        cloneButton.isEnabled = !busy && file != null
        testButton.isEnabled = !busy && online.ready
        deleteRemote.isEnabled = !busy && online.origin.isNotEmpty()
        serverButton.isEnabled = !busy
        if (::cloudState.isInitialized)
            cloudState.text = if(cloudAccount.signedIn) "Cóc Pro Cloud: "+cloudAccount.signedInEmail+" · Phiên tự gia hạn"
                else "Chưa đăng nhập Cloud. Dùng tài khoản email Cóc Pro Truyện."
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
                "Đã lưu mẫu. Nghe mẫu gốc rồi bấm tự động chuẩn bị. Không cần cắt thủ công."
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
        val duration = prefs.getLong("duration", 0)
        if (!consent.isChecked) { status.text = "Xác nhận quyền sử dụng mẫu giọng."; return }
        if (!processing.compareAndSet(false, true)) return
        stopPlayback(); refresh(); status.text = "Đang tự chọn đoạn mẫu trên điện thoại..."
        worker.execute {
            val result = try {
                val pcm = NanoReferenceAudio.autoSelect(source, duration)
                NanoReferenceAudio.writeWav(target, pcm)
                "Đã tự chọn và chuẩn hóa đoạn mẫu. Bấm nghe mẫu đã chuẩn hóa; chưa tạo giọng AI."
            } catch (e: Exception) {  "Không tự chuẩn bị được mẫu: " + (e.message ?: "không rõ") }
            finally { processing.set(false) }
            runOnUiThread { if (!isDestroyed) { refresh(); status.text = result } }
        }
    }

    private fun cloudLogin() {
        if(busy)return
        val form=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            setPadding(dp(18),dp(8),dp(18),dp(8))
        }
        val email=EditText(this).apply {
            hint="Email Cóc Pro Truyện"
            setSingleLine(true)
            inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            setText(cloudAccount.signedInEmail)
        }
        val pass=EditText(this).apply {
            hint="Mật khẩu"
            setSingleLine(true)
            inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        form.addView(email);form.addView(pass)
        AlertDialog.Builder(this).setTitle("Đăng nhập Cóc Pro Cloud")
            .setMessage("Dùng tài khoản Firebase email/mật khẩu của Cóc Pro Truyện. Mật khẩu không được lưu; phiên đăng nhập mã hóa trên điện thoại. Tài khoản Google/Facebook cần liên kết email trước.")
            .setView(form).setNegativeButton("Hủy",null)
            .setPositiveButton("Đăng nhập"){_,_->
                val e=email.text.toString().trim()
                val p=pass.text.toString()
                pass.text.clear()
                runCloud("Đang đăng nhập Firebase...",false){
                    cloudAccount.signIn(e,p)
                    "Đăng nhập thành công: "+e+". Lần sau ứng dụng tự dùng phiên đã lưu."
                }
            }.show()
    }
    private fun aiAdvice() {
        if(!cloudAccount.signedIn){cloudLogin();return}
        val seconds=prefs.getLong("duration",0)/1000
        val prepared=clipFile()?.isFile==true
        AlertDialog.Builder(this).setTitle("Chỉ gửi mô tả mẫu giọng")
            .setMessage("Tôi chỉ gửi số giây của tệp và tình trạng chuẩn hóa. File âm thanh không được tải lên Gemini, AI chưa thể xác minh âm sắc thực tế.")
            .setNegativeButton("Hủy",null)
            .setPositiveButton("Đồng ý"){_,_->
                val prompt="Tôi có file giọng tiếng Việt dài "+seconds+" giây, "+
                  (if(prepared)"đã có đoạn WAV chuẩn hóa" else "chưa chuẩn hóa WAV")+
                  ". Tư vấn quy trình chọn mẫu sạch, cách giảm tạp âm và kiểm tra mẫu để tạo giọng TTS hợp pháp. Không khẳng định đã nghe hay phân tích âm thanh. Trả lời văn bản thuần, không Markdown."
                runCloud("Đang nhận tư vấn Cóc Pro AI...",true){CocProCloudAi.request(cloudAccount.idToken(),prompt)}
            }.show()
    }
    private fun runCloud(message:String,showAnswer:Boolean,action:()->String) {
        if(!processing.compareAndSet(false,true))return
        status.text=message;refresh()
        worker.execute {
            val response=runCatching{action()}
            processing.set(false)
            runOnUiThread {
                if(isDestroyed||isFinishing)return@runOnUiThread
                refresh()
                val value=response.getOrElse{"Không thể kết nối Cloud: "+(it.message?:"Không rõ lỗi")}
                status.text=if(response.isSuccess&&showAnswer)"Cóc Pro AI đã gửi tư vấn." else value
                if(response.isSuccess&&showAnswer)
                    AlertDialog.Builder(this).setTitle("Cóc Pro AI · Tư vấn")
                        .setMessage(value).setPositiveButton("Đóng",null).show()
            }
        }
    }
    private fun playWithAndroidTts(){
        val content=newText.text.toString().trim()
        if(content.isBlank()){status.text="Nhập văn bản muốn nghe.";return}
        val available=packageManager.queryIntentServices(Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE),0)
            .mapNotNull{it.serviceInfo?.packageName}.distinct()
        val engine=available.firstOrNull{it!=packageName}
        if(engine==null){
            status.text="Chưa có bộ TTS Android khác. Cài giọng tiếng Việt trong Cài đặt hệ thống."
            return
        }
        systemTts?.shutdown()
        systemTts=TextToSpeech(this,{code->
            runOnUiThread {
                if(isDestroyed||isFinishing)return@runOnUiThread
                val t=systemTts
                if(code!=TextToSpeech.SUCCESS||t==null){
                    status.text="Không khởi tạo được giọng Android.";return@runOnUiThread
                }
                val language=t.setLanguage(Locale("vi","VN"))
                if(language==TextToSpeech.LANG_MISSING_DATA||language==TextToSpeech.LANG_NOT_SUPPORTED){
                    status.text="Bộ đọc Android thiếu giọng tiếng Việt.";return@runOnUiThread
                }
                t.setSpeechRate(1f)
                val outcome=t.speak(content.take(1000),TextToSpeech.QUEUE_FLUSH,null,"cocpro-voice-preview")
                status.text=if(outcome==TextToSpeech.SUCCESS)"Đang phát giọng Android, không phải giọng nhân bản."
                  else "Không phát được văn bản."
            }
        },engine)
    }

    private fun configureServer() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(8))
        }
        val url = EditText(this).apply { hint = "https://..."; setSingleLine(); setText(online.origin) }
        val token = EditText(this).apply {
            hint = "Mã truy cập máy chủ"
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText(online.token)
        }
        layout.addView(url); layout.addView(token)
        AlertDialog.Builder(this).setTitle("Máy chủ AI riêng")
            .setView(layout).setNegativeButton("Hủy", null)
            .setPositiveButton("Lưu và kiểm tra") { _, _ ->
                val address = url.text.toString()
                val secret = token.text.toString()
                runOnline("Đang kiểm tra HTTPS...") {
                    online.configure(address, secret); online.health(); null
                }
            }.show()
    }

    private fun cloneOnline() {
        val source = sampleFile() ?: return
        val clip = clipFile() ?: return
        if (!consent.isChecked) { status.text = "Xác nhận quyền sử dụng mẫu."; return }
        if (online.origin.isEmpty()) {
            AlertDialog.Builder(this).setTitle("Máy chủ nhân bản giọng riêng")
                .setMessage("Cóc Pro Cloud hiện chỉ tư vấn bằng văn bản. Để nhân bản giọng MP3 cần máy chủ VieNeu Nano hoặc mô hình Android đã được kiểm chứng. Không cần cấu hình VPS để sử dụng giọng Android và Cloud.")
                .setNegativeButton("Đóng",null)
                .setPositiveButton("Cấu hình Nano riêng"){_,_->configureServer()}.show()
            return
        }
        val duration = prefs.getLong("duration", 0)
        val label = name.text.toString().trim().ifEmpty { "Giọng cá nhân" }
        AlertDialog.Builder(this).setTitle("Gửi mẫu giọng tới VPS?")
            .setMessage("Ứng dụng tự chọn đoạn khoảng 5 giây, gửi tới máy chủ đã cấu hình và lưu mẫu ở đó để tổng hợp lời mới. Việc tạo giọng mới thay thế giọng đang dùng.")
            .setNegativeButton("Hủy", null).setPositiveButton("Đồng ý và tạo giọng") { _, _ ->
                runOnline("Đang chuẩn bị và tạo giọng AI...") {
                    if (!clip.isFile) NanoReferenceAudio.writeWav(clip, NanoReferenceAudio.autoSelect(source, duration))
                    online.create(clip, label)
                }
            }.show()
    }

    private fun runOnline(message: String, action: () -> ByteArray?) {
        if (!processing.compareAndSet(false, true)) return
        stopPlayback(); refresh(); status.text = message
        worker.execute {
            var output: File? = null
            val result = try {
                val pcm = action()
                if (pcm != null) {
                    output = File(cacheDir, "online-preview.wav")
                    OnlineVoice.savePreview(requireNotNull(output), pcm)
                }
                if (pcm != null) "Máy chủ đã tạo âm thanh mới. Đang nghe thử."
                else "Thao tác máy chủ thành công."
            } catch (e: Exception) { "Lỗi kết nối hoặc xử lý AI: " + (e.message ?: "không rõ") }
            finally { processing.set(false) }
            runOnUiThread {
                if (!isDestroyed) { refresh(); status.text = result; output?.let { if (it.isFile) playSample(it) } }
            }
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
    override fun onStop() { stopPlayback();systemTts?.stop();super.onStop() }
    override fun onDestroy() { systemTts?.shutdown();systemTts=null;worker.shutdown();super.onDestroy() }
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
