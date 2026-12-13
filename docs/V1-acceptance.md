# Cóc Pro TTS V1.0 — tiêu chí phát hành

Không phát hành V1 chỉ vì build thành công. Không giả lập TTS bằng engine khác.

- [ ] Engine Android nhận diện và đọc tiếng Việt offline trên thiết bị thật.
- [ ] Runtime và trọng số có giấy phép phân phối phù hợp; ghi nguồn, phiên bản, SHA-256.
- [ ] Gói giọng tải riêng, kiểm tra checksum, cài đặt nguyên tử, xóa và quản lý dung lượng.
- [ ] Nghe thử, tốc độ 0.5–2x, cao độ nếu runtime hỗ trợ, lưu cấu hình.
- [ ] Nhân bản từ MP3/WAV/M4A được phép sử dụng, tạo lời mới offline; không tự tải bản ghi lên mạng.
- [ ] AI Studio online mã nguồn mở, phân tích và trả cấu hình hợp lệ; đồng ý rõ ràng trước khi gửi âm thanh; không nhúng khóa bí mật.
- [ ] Có phương án vận hành miễn phí cho người dùng, ghi rõ giới hạn hạ tầng; offline không phụ thuộc server.
- [ ] Sao lưu/khôi phục giọng và cấu hình; kiểm tra dữ liệu nhập.
- [ ] Kiểm thử hủy đọc, đọc dài, RAM, tốc độ, lỗi thiếu model, mất mạng và nâng cấp.
- [ ] Kiểm thử Cóc Pro Truyện và app TTS bên thứ ba; giữ package com.cocpro.tts và chữ ký phát hành ổn định.
- [ ] APK ký phát hành, checksum, hướng dẫn tiếng Việt, thông báo giấy phép.

Hiện trạng: V0.1 build CI thành công; chưa có xác nhận thiết bị, runtime giọng Việt, cloning hay máy chủ AI. Các mục trên là tiêu chí chưa đạt, không phải tính năng đã triển khai.

## Điều chỉnh nghiệm thu 13/12/2026
Theo yêu cầu chủ dự án, kiểm thử trên điện thoại thật được hoãn. V1.0 phải ghi rõ chưa kiểm thử thiết bị; vẫn yêu cầu runtime thật, giấy phép, build CI và kiểm thử tự động khả thi. Không đánh dấu các chức năng chưa triển khai là hoàn thành.
