# Cóc Pro Voice — lộ trình 13/12/2026

| Phiên bản | Nội dung | Trạng thái |
| --- | --- | --- |
| V0.1 | Nền tảng Android | Đã build CI |
| V0.2 | TTS Việt Offline | Đang phát triển |
| V0.3 | Nhân bản giọng MP3 | Chờ |
| V0.4 | AI Studio Online | Chờ |
| V0.5 | Lọc nhiễu và chỉnh giọng | Chờ |
| V0.6 | Quản lý thư viện giọng | Chờ |
| V0.7 | Hoàn thiện giao diện | Chờ |
| V0.8 | Tương thích ứng dụng khác | Chờ |
| V0.9 | Tối ưu và kiểm thử | Chờ |
| V1.0 | Phát hành chính thức | Chưa hoàn thành |

## V0.2 — thử nghiệm Sherpa-ONNX 2.0.4
- Adapter Kotlin gọi runtime thật, không phát âm giả. Chưa kết nối với service.
- AAR lấy từ release chính thức, CI kiểm tra digest SHA-256 từ metadata GitHub. Cần ghi nhận và pin digest đã xác minh trước phát hành.
- Ứng viên VITS VAIS1000: https://k2-fsa.github.io/sherpa/onnx/tts/pretrained_models/vits.html
- Runtime: https://github.com/k2-fsa/sherpa-onnx/releases/tag/v2.0.4
- Model card: https://huggingface.co/rhasspy/piper-voices/blob/v1.0.0/vi/vi_VN/vais1000/medium/MODEL_CARD (ghi CC BY 4.0 cho dataset; không suy ra mọi artifact cùng giấy phép).
- Không phân phối model hoặc nhập pack tùy ý trước khi xác minh nguồn, giấy phép, digest từng tệp. Adapter nhận thư mục đã được xác minh bởi lớp quản lý pack tương lai.
- Tệp cần có: vi_VN-vais1000-medium.onnx, tokens.txt, lexicon-vi.txt, vietnamese_tn.fst.
- Build local: đặt AAR chính thức đã xác minh vào app/libs/sherpa-onnx-2.0.4.aar, chạy gradle :app:assembleDebug.
- Gate: build đúng commit; tổng hợp thật tiếng Việt offline; kiểm tra PCM, tốc độ, hủy, đọc dài; tích hợp service và lỗi thiếu model. Kiểm thử máy thật hoãn theo yêu cầu, ghi rõ giới hạn.
- Chưa đạt gate V0.2, chưa chuyển V0.3.

Giữ package com.cocpro.tts. Xem docs/V1-acceptance.md cho tiêu chí chính thức.

### 19:17 — V0.2
- CI success for 19b00db: https://github.com/Cocpro86/coc-pro-tts-android/actions/runs/49102939878
- 895be9e adds request-scoped OfflineSynthesisSession bridging verified runtime, text segments and Android PCM callback with cancellation. Not yet called by CocTtsService; no approved model manifest yet. New build pending verification.
- V0.3 remains mandatory: real reference-conditioned Vietnamese generation offline, not fixed-speaker VITS or pitch shifting. No model redistribution or release until license and checksums are verified.
