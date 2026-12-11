<div align="center">
  <img src="assets/banner.svg" alt="Thermal Doctor v1.0.2 iOS Liquid Glass Banner" width="100%" />

  <br/><br/>

  [![Release](https://img.shields.io/github/v/release/huyzxr/Thermal-Doctor?style=for-the-badge&color=007aff&label=版本)](https://github.com/huyzxr/Thermal-Doctor/releases/latest)
  [![Downloads](https://img.shields.io/github/downloads/huyzxr/Thermal-Doctor/total?style=for-the-badge&color=34c759&label=下载量)](https://github.com/huyzxr/Thermal-Doctor/releases)
  [![Size](https://img.shields.io/badge/APK-91%20KB-ff5e3a?style=for-the-badge)](#安装与校验)
  [![UI](https://img.shields.io/badge/UI-iOS%20Liquid%20Glass-5856d6?style=for-the-badge)](https://huyzxr.github.io/Thermal-Doctor/)
  [![License](https://img.shields.io/badge/License-MIT-636366?style=for-the-badge)](LICENSE)

  <br/>

  **[🇻🇳 Tiếng Việt](README.md)** · **[🇺🇸 English](README_EN.md)** · **🇨🇳 简体中文** · **[🇷🇺 Русский](README_RU.md)**

  <br/>

  **[🌐 展示页面与 92°C 交互演示](https://huyzxr.github.io/Thermal-Doctor/)** ·
  **[⬇️ 下载 APK v1.0.2 (91 KB)](https://github.com/huyzxr/Thermal-Doctor/releases/download/v1.0.2/ThermalDoctor_v1.0.2_huyzxr.apk)** ·
  **[📜 更新日志](CHANGELOG.md)**

</div>

---

## 简介

**Thermal Doctor v1.0.2** (`com.huyzxr.thermaldoctor`) 是一款仅 **91 KB** 的原生 Android 温控监测与发热根因诊断应用，采用 **iOS 18 / 26 液态玻璃界面（自动浅色/深色）**、支持四语（**VI · EN · 中文 · RU**）、**0% 后台常驻**。

- **双模式支持（Root + 安全无 Root 模式）**：授予 Root (`su`) 即解锁全部 10 项深度诊断与一键修复；无 Root 时自动优雅降级，仍可监测电池温度、实时功耗瓦数与系统温控状态。
- **10 项发热根因诊断**：精准揪出软重启导致的 Root 模块重复进程（如 `COPG x12`）、Logcat / `dumpsys` 刷屏风暴、高载第三方应用、`system_server` 热点线程、高温降频、CPU/GPU 锁频、温控守护缺失、ART/`dex2oat`、`dmesg` 崩溃循环与充电/放电异常发热。
- **一键安全修复**：一键清理重复模块进程、强停第三方异常应用、重置卡高频率、快速降温清理后台、清空 Logcat 与二次确认完整重启。

---

## 安装与校验

1. 下载 **[ThermalDoctor_v1.0.2_huyzxr.apk](https://github.com/huyzxr/Thermal-Doctor/releases/download/v1.0.2/ThermalDoctor_v1.0.2_huyzxr.apk)**（91 KB）。
2. 直接安装（支持 Android 8.0–16），按需在 KernelSU / APatch / Magisk 中授权 Root。

```text
SHA-256: 37810cc63f5a60ed743f75cc5427ed46db4c1d783121fe29ad9b36f5dba8d870
```

---

## 作者与许可

- 由 **[@huyzxr](https://github.com/huyzxr)** 开发 · 基于 **[MIT License](LICENSE)** 开源。
