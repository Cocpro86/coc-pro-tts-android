# Cóc Pro TTS – Free Open Source AI

Android TTS engine độc lập cho tiếng Việt. Package: `com.cocpro.tts`.

## Hiện trạng V0.1.0 Alpha

Đây là **bộ khung Android TextToSpeechService**, không phải bộ máy AI TTS đã hoàn thành.
Ứng dụng đăng ký TTS service với Android, cung cấp màn hình trạng thái và đường dẫn tới cài đặt TTS.
Chưa chứa giọng nói, chưa hỗ trợ tổng hợp tiếng Việt, chưa nhân bản từ MP3.
Service chủ động trả lỗi khi ứng dụng khác yêu cầu đọc, thay vì giả lập có giọng.

## Mục tiêu tiếp theo

1. Kiểm chứng APK compile trên GitHub Actions và nhận diện TTS service trên điện thoại thật.
2. Chọn mô hình TTS tiếng Việt ngoại tuyến có giấy phép phân phối hợp lệ, tích hợp JNI/ONNX hoặc runtime phù hợp.
3. Kiểm thử đọc, ngắt, chuyển giọng trong ứng dụng bên thứ ba.
4. Nhân bản giọng từ MP3 chỉ khi runtime đã được kiểm chứng.
5. AI Studio online bằng phần mềm mã nguồn mở, không tự upload bản ghi riêng tư.

## Kiểm thử và bảo mật

- Một CI build thành công **không** chứng minh đã kiểm thử trên điện thoại.
- Không commit MP3 cá nhân, trọng số mô hình chưa được phép phân phối, API key hoặc keystore.
- Đọc truyện mục tiêu hoạt động offline; AI Studio có thể cần server và chi phí vận hành.
- Chỉ nhân bản giọng có quyền sử dụng; giọng phong cách phải ghi rõ là mô phỏng, không mạo danh.

## Build

GitHub Actions chạy Gradle 8.10.2, JDK 17, Android Gradle Plugin 8.7.3.
Artifact `coc-pro-tts-v0.1.0-alpha-debug` chỉ dành cho kiểm thử nội bộ.
