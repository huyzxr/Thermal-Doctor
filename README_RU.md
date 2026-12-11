<div align="center">
  <img src="assets/banner.svg" alt="Thermal Doctor v1.0.2 iOS Liquid Glass Banner" width="100%" />

  <br/><br/>

  [![Release](https://img.shields.io/github/v/release/huyzxr/Thermal-Doctor?style=for-the-badge&color=007aff&label=Версия)](https://github.com/huyzxr/Thermal-Doctor/releases/latest)
  [![Downloads](https://img.shields.io/github/downloads/huyzxr/Thermal-Doctor/total?style=for-the-badge&color=34c759&label=Загрузки)](https://github.com/huyzxr/Thermal-Doctor/releases)
  [![Size](https://img.shields.io/badge/APK-91%20КБ-ff5e3a?style=for-the-badge)](#установка-и-контрольная-сумма)
  [![UI](https://img.shields.io/badge/UI-iOS%20Liquid%20Glass-5856d6?style=for-the-badge)](https://huyzxr.github.io/Thermal-Doctor/)
  [![License](https://img.shields.io/badge/License-MIT-636366?style=for-the-badge)](LICENSE)

  <br/>

  **[🇻🇳 Tiếng Việt](README.md)** · **[🇺🇸 English](README_EN.md)** · **[🇨🇳 简体中文](README_ZH.md)** · **🇷🇺 Русский**

  <br/>

  **[🌐 Страница проекта и интерактивное демо 92°C](https://huyzxr.github.io/Thermal-Doctor/)** ·
  **[⬇️ Скачать APK v1.0.2 (91 КБ)](https://github.com/huyzxr/Thermal-Doctor/releases/download/v1.0.2/ThermalDoctor_v1.0.2_huyzxr.apk)** ·
  **[📜 История изменений](CHANGELOG.md)**

</div>

---

## Описание

**Thermal Doctor v1.0.2** (`com.huyzxr.thermaldoctor`) — сверхлёгкое (**91 КБ**) нативное Android-приложение с интерфейсом **iOS 18 / 26 Liquid Glass (Авто / Светлая / Тёмная тема)**, 4 языками (**VI · EN · 中文 · RU**) и **0% работы в фоне**.

- **Два режима (Root + Безопасный без Root)**: С Root (`su`) открываются все 10 проверок перегрева и исправления в 1 клик; без Root приложение безопасно работает через официальные Android API (`BatteryManager`, `PowerManager`).
- **10-уровневая диагностика перегрева**: Дубли демонов Root-модулей после Soft Reboot (`COPG x12`), штормы Logcat/`dumpsys`, тяжёлые приложения, горячие потоки `system_server`, тепловой троттлинг CPU/GPU, застрявшие частоты, проверка `thermal-engine`, `dex2oat`/JIT, сбойные циклы `dmesg` и перегрев зарядки.
- **Безопасные исправления в 1 клик**: Удаление дублей процессов модулей, безопасный Force Stop сторонних приложений, сброс частот CPU/GPU, быстрое охлаждение, очистка Logcat и подтверждённый Full Reboot.

---

## Установка и контрольная сумма

1. Скачайте **[ThermalDoctor_v1.0.2_huyzxr.apk](https://github.com/huyzxr/Thermal-Doctor/releases/download/v1.0.2/ThermalDoctor_v1.0.2_huyzxr.apk)** (`91 КБ`).
2. Установите на Android 8.0–16 и при желании выдайте Root в KernelSU / APatch / Magisk.

```text
SHA-256: 37810cc63f5a60ed743f75cc5427ed46db4c1d783121fe29ad9b36f5dba8d870
```

---

## Автор и лицензия

- Разработано **[@huyzxr](https://github.com/huyzxr)** · Лицензия **[MIT License](LICENSE)**.
