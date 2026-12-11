<div align="center">
  <img src="assets/banner.svg" alt="Thermal Doctor v1.0.1 iOS Liquid Glass Banner" width="100%" />

  <br/><br/>

  [![Release](https://img.shields.io/github/v/release/huyzxr/Thermal-Doctor?style=for-the-badge&color=007aff&label=Phiên%20bản)](https://github.com/huyzxr/Thermal-Doctor/releases/latest)
  [![Downloads](https://img.shields.io/github/downloads/huyzxr/Thermal-Doctor/total?style=for-the-badge&color=34c759&label=Lượt%20tải)](https://github.com/huyzxr/Thermal-Doctor/releases)
  [![Size](https://img.shields.io/badge/APK-91%20KB-ff5e3a?style=for-the-badge)](#cài-đặt--xác-thực)
  [![UI](https://img.shields.io/badge/UI-iOS%20Liquid%20Glass-5856d6?style=for-the-badge)](https://huyzxr.github.io/Thermal-Doctor/)
  [![License](https://img.shields.io/badge/License-MIT-636366?style=for-the-badge)](LICENSE)

  <br/>

  **🇻🇳 Tiếng Việt** · **[🇺🇸 English](README_EN.md)** · **[🇨🇳 简体中文](README_ZH.md)** · **[🇷🇺 Русский](README_RU.md)**

  <br/>

  **[🌐 Trang Giới Thiệu & Thử Bắt Lỗi 92°C Trực Tiếp](https://huyzxr.github.io/Thermal-Doctor/)** ·
  **[⬇️ Tải APK v1.0.1 (91 KB)](https://github.com/huyzxr/Thermal-Doctor/releases/download/v1.0.1/ThermalDoctor_v1.0.1_huyzxr.apk)** ·
  **[📜 Changelog](CHANGELOG.md)**

</div>

---

## Giới thiệu

**Thermal Doctor v1.0.1** (`com.huyzxr.thermaldoctor`) là ứng dụng Android thuần siêu nhẹ (**91 KB**), thiết kế theo phong cách **iOS 18 / 26 Liquid Glass (Sáng / Tối tự động)**, đa ngôn ngữ (**VI · EN · 中文 · RU**), **0% chạy nền** — vừa giám sát trực tiếp nhiệt độ/xung nhịp/công suất, vừa **tự động chẩn đoán 10 lớp nguyên nhân gây nóng máy** và cung cấp **nút Sửa lỗi an toàn 1 chạm** ngay trong app.

- **Hỗ trợ cả Root (`su`) lẫn Không Root**: Tự động bật quét sâu & sửa 1 chạm khi có Root (KernelSU / APatch / Magisk); tự hạ về Chế độ An toàn mượt mà nếu không cấp Root.
- **0% hao pin nền**: Không có Service chạy ngầm, tự động tạm dừng đọc cảm biến ngay khi thu nhỏ hoặc thoát ứng dụng (`onPause()`).
- **An toàn tuyệt đối**: Không bao giờ tắt hay giả mạo cảm biến nhiệt, không xóa dữ liệu người dùng, không buộc dừng ứng dụng hệ thống quan trọng.

---

## Chẩn đoán 10 lớp nguyên nhân gây nóng máy

| # | Lớp kiểm tra | Phát hiện lỗi gì? | Nút sửa nhanh trong app |
| :---: | :--- | :--- | :---: |
| 1 | **Trùng lặp Daemon Module Root** | Module bị Soft Reboot làm chạy chồng nhiều bản (2x–20x, VD `COPG x12`) gây quá tải CPU | ✅ **Dọn bản trùng 1 chạm** |
| 2 | **Bão Spam Logcat / `dumpsys`** | Đo mật độ dòng/giây và chỉ đích danh thẻ gây bão (VD `dumpsys` gọi 50–100 lần/s) | ✅ **Xóa bộ đệm Logcat** |
| 3 | **Ứng dụng ăn CPU bất thường** | Đo `% CPU` trực tiếp từng app qua `top` 1s delta | ✅ **Buộc dừng app (3rd-party)** |
| 4 | **`system_server` / `sys%` cao** | Soi tên luồng nóng nhất bên trong `system_server` (LSPosed / Binder / Soft Reboot) | Hướng dẫn xử lý cụ thể |
| 5 | **Thermal Throttling** | Cảnh báo ngay khi GPU/CPU bị bóp trần xung (VD GPU `255 / 1100 MHz`) | ✅ **Làm mát & Dọn nền** |
| 6 | **Kẹt xung CPU / GPU** | Phát hiện `performance` governor, `min_freq` bị ghim cao, GPU `force_no_nap=1`, `idle_timer` lớn | ✅ **Khôi phục xung chuẩn mát** |
| 7 | **Bảo vệ Thermal Daemon** | Kiểm tra `thermal-engine` / `thermal-service` còn sống hay bị module tắt mất | Cảnh báo bảo vệ phần cứng |
| 8 | **ART / `dex2oat` / Post-boot JIT** | Phân biệt nóng tạm thời khi biên dịch ART hoặc trong 10 phút đầu sau khởi động | Giải thích trấn an |
| 9 | **Crash-Loop trong `dmesg`** | Quét `dmesg` tìm dịch vụ native bị `init` khởi động lại liên tục | Chỉ đích danh tên dịch vụ |
| 10 | **Nóng sạc & Xả điện bất thường** | Cảnh báo sạc nhanh quá nhiệt (nhận diện cả module tăng tốc sạc) hoặc dòng xả `> 7W` | Hướng dẫn hạ nhiệt & Làm mát |

---

## Kiến trúc hệ thống

<div align="center">
  <img src="assets/architecture.svg" alt="Thermal Doctor Architecture" width="100%" />
</div>

---

## Cài đặt & Xác thực

1. Tải **[ThermalDoctor_v1.0.1_huyzxr.apk](https://github.com/huyzxr/Thermal-Doctor/releases/download/v1.0.1/ThermalDoctor_v1.0.1_huyzxr.apk)** (`91 KB`).
2. Cài đặt trực tiếp như ứng dụng Android bình thường (Android 8.0–16).
3. Mở app → cấp quyền Root trong **KernelSU / APatch / Magisk** (tùy chọn) → bấm **"Chẩn đoán nguyên nhân nóng máy (10 lớp)"**.

```text
SHA-256: 155bae271491b0eab303331470a3cacb4270eb5363a228bbb146a977240d14a4
```

### Hệ sinh thái tối ưu từ `@huyzxr`
- **[RAM & Storage Optimizer](https://github.com/huyzxr/RAM-Storage-Optimizer)** — Module tối ưu RAM (MGLRU), UFS 4.0, F2FS, TCP `fq_codel` & Xóa ART 1 chạm.
- **[Snapdragon Perf & Game Engine](https://github.com/huyzxr/Snapdragon-Perf-Engine)** — Module hiệu năng & gaming Perf-per-Watt Sweet-Spot cho Snapdragon.

---

## Tác giả & Giấy phép

- Phát triển bởi **[@huyzxr](https://github.com/huyzxr)** · Giấy phép **[MIT License](LICENSE)**.
