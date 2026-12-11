# Changelog — Thermal Doctor

## v1.0.1 (2026-12-11) — Android 16 Stability Fix & Release
- **Sửa lỗi crash khi khởi động trên Android 16 / OriginOS 6**:
  - Di chuyển lệnh đặt màu icon thanh trạng thái (`WindowInsetsController`) xuống chạy sau `setContentView()` trong `webView.post(...)` kèm lớp bảo vệ `try/catch` (khắc phục lỗi `NullPointerException` trên `PhoneWindow.getInsetsController()` khi `DecorView` chưa sẵn sàng).
- **Tối ưu hiệu năng khởi động APK**: Lưu `classes.dex` không nén (`stored 0%`) + căn chỉnh 4-byte (`zipalign`) giúp Android 10–16 nạp thẳng vào bộ nhớ (`mmap`) nhanh hơn.

## v1.0.0 (2026-12-11) — Initial Release
- Phát hành lần đầu bởi **@huyzxr** (`com.huyzxr.thermaldoctor`):
  - Giao diện **iOS 18 / 26 Liquid Glass** hỗ trợ **Tự động / Sáng / Tối**, 4 ngôn ngữ (`VI / EN / 中文 / RU`) và **0% chạy nền** (tự tạm dừng đo ngay khi thu nhỏ app).
  - **Giám sát phần cứng trực tiếp**: Điểm sức khỏe nhiệt (`0–100`), biểu đồ đường nhiệt độ CPU & Pin theo thời gian thực, nhiệt độ đa vùng (CPU Peak/Avg, GPU, Vỏ máy `tz_shell`, Pin), dòng xả `mA` & công suất `W`, 3 cụm CPU + GPU Adreno kèm cảnh báo bóp xung.
  - **Chẩn đoán nguyên nhân nóng máy 10 lớp**: Phát hiện trùng lặp daemon Module Root (lỗi Soft Reboot), bão spam Logcat/`dumpsys`, ứng dụng ăn CPU bất thường, `system_server` tải cao kèm tên luồng nóng, Thermal Throttling, kẹt xung nghỉ/GPU `force_no_nap`/`idle_timer`, thiếu Thermal Daemon, `dex2oat`/ART/post-boot JIT, dịch vụ crash-loop trong `dmesg` và nóng khi sạc nhanh / xả điện bất thường.
  - **Sửa lỗi an toàn 1 chạm** (chế độ Root): Dọn bản trùng daemon module, buộc dừng app người dùng ăn CPU, khôi phục xung nghỉ CPU/GPU gốc, làm mát nhanh (dọn nền & cache), xóa đệm logcat, Khởi động lại đầy đủ (Full Reboot có hộp thoại xác nhận).
  - **Chế độ An toàn (Không Root)**: Tự hạ cấp mượt mà khi không cấp Root (`su`), vẫn đọc được nhiệt Pin, dòng xả `W/mA`, Android Thermal Status/Headroom và RAM.
