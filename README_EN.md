<div align="center">
  <img src="assets/banner.svg" alt="Thermal Doctor v1.0.1 iOS Liquid Glass Banner" width="100%" />

  <br/><br/>

  [![Release](https://img.shields.io/github/v/release/huyzxr/Thermal-Doctor?style=for-the-badge&color=007aff&label=Release)](https://github.com/huyzxr/Thermal-Doctor/releases/latest)
  [![Downloads](https://img.shields.io/github/downloads/huyzxr/Thermal-Doctor/total?style=for-the-badge&color=34c759&label=Downloads)](https://github.com/huyzxr/Thermal-Doctor/releases)
  [![Size](https://img.shields.io/badge/APK-91%20KB-ff5e3a?style=for-the-badge)](#installation--checksum)
  [![UI](https://img.shields.io/badge/UI-iOS%20Liquid%20Glass-5856d6?style=for-the-badge)](https://huyzxr.github.io/Thermal-Doctor/)
  [![License](https://img.shields.io/badge/License-MIT-636366?style=for-the-badge)](LICENSE)

  <br/>

  **[🇻🇳 Tiếng Việt](README.md)** · **🇺🇸 English** · **[🇨🇳 简体中文](README_ZH.md)** · **[🇷🇺 Русский](README_RU.md)**

  <br/>

  **[🌐 Landing Page & Interactive 92°C Demo](https://huyzxr.github.io/Thermal-Doctor/)** ·
  **[⬇️ Download APK v1.0.1 (91 KB)](https://github.com/huyzxr/Thermal-Doctor/releases/download/v1.0.1/ThermalDoctor_v1.0.1_huyzxr.apk)** ·
  **[📜 Changelog](CHANGELOG.md)**

</div>

---

## Overview

**Thermal Doctor v1.0.1** (`com.huyzxr.thermaldoctor`) is an ultra-lightweight (**91 KB**) native Android app built with an **iOS 18 / 26 Liquid Glass UI (Auto Light / Dark)**, **4 languages (`VI · EN · 中文 · RU`)**, and **0% background usage** — combining live CPU/GPU/Skin/Battery/Watt telemetry with an automated **10-Point Overheating Root-Cause Scanner** and **1-Tap Safe Fixes**.

- **Dual Mode (Root + Non-Root Safe Mode)**: Automatically unlocks deep kernel/logcat/module checks & 1-tap fixes when granted Root (`su`), and degrades gracefully on unrooted devices using official Android `BatteryManager` & `PowerManager` Thermal APIs.
- **0% Background Drain**: Zero background services; pauses sampling immediately on `onPause()`.
- **100% Safety-First**: Never disables or fakes thermal protection, never touches user data, and strictly protects critical system processes.

---

## 10-Point Automated Overheating Diagnosis

1. **Duplicate Root Module Daemons** (catches Soft-Reboot stacked daemons like `COPG x12`) — *1-Tap Dedup Fix*
2. **Logcat / `dumpsys` Storms** (measures lines/sec throughput & identifies spam tags) — *1-Tap Clear Logcat*
3. **Runaway High-CPU User Apps** (live 1s `top` delta measurement) — *1-Tap Safe Force-Stop*
4. **High `system_server` / Kernel `sys%` Load** (inspects hottest internal thread inside `system_server`)
5. **Thermal Throttling Detection** (live CPU cluster & Adreno GPU clock-cap comparison) — *1-Tap Cool Boost*
6. **Stuck CPU/GPU Clocks** (`performance` governor, high `min_freq`, GPU `force_no_nap=1`, `idle_timer > 400ms`) — *1-Tap Reset Clocks*
7. **Thermal Protection Integrity** (verifies `thermal-engine` / `thermal-service` is alive)
8. **ART / `dex2oat` / Post-Boot JIT Awareness** (distinguishes temporary warmth from real bugs)
9. **Init Native Service Crash-Loops** (`dmesg` scanner)
10. **Charging Heat & Abnormal Power Draw (`W / mA`)**

---

## Architecture

<div align="center">
  <img src="assets/architecture.svg" alt="Thermal Doctor Architecture" width="100%" />
</div>

---

## Installation & Checksum

1. Download **[ThermalDoctor_v1.0.1_huyzxr.apk](https://github.com/huyzxr/Thermal-Doctor/releases/download/v1.0.1/ThermalDoctor_v1.0.1_huyzxr.apk)** (`91 KB`).
2. Install on Android 8.0–16.
3. Grant Root (optional) in **KernelSU / APatch / Magisk** and tap **"Diagnose Overheating Root Cause (10 Checks)"**.

```text
SHA-256: 155bae271491b0eab303331470a3cacb4270eb5363a228bbb146a977240d14a4
```

---

## Author & License

- Built by **[@huyzxr](https://github.com/huyzxr)** · Released under the **[MIT License](LICENSE)**.
