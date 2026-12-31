<div align="center">

<img src="docs/banner.svg" alt="Sahl Calc · سهل حاسبة" width="100%"/>

<br/><br/>

[![Latest Release](https://img.shields.io/github/v/release/AliSherif1309/SahlCalc?label=Latest%20Release&color=0B5D4B&style=for-the-badge)](https://github.com/AliSherif1309/SahlCalc/releases/latest)
![License](https://img.shields.io/badge/License-Open%20Source-1E8A70?style=for-the-badge)
![Android API](https://img.shields.io/badge/Android-API%2026%E2%80%9335-073D32?style=for-the-badge)
![Kotlin](https://img.shields.io/badge/Kotlin-1.9.24-D4AF37?style=for-the-badge&labelColor=073D32)
![Zero Ads](https://img.shields.io/badge/Privacy-Zero%20Ads%20%26%20Perms-0B5D4B?style=for-the-badge)

</div>

---

**Sahl Calc (`سهل حاسبة`)** is a fast, ad-free, bilingual scientific calculator, live currency converter, universal unit converter, and smart everyday & engineering tools suite (`com.sahl.calc`) built with pure platform Android Views and zero third-party runtime dependencies.

> **سهل حاسبة:** حاسبة علمية، محوّل عملات مباشر، محوّل وحدات شامل (١٥ فئة)، وحاسبات يومية وهندسية (الزكاة، الأقساط وجدول السداد، التاريخ الهجري وأيام العمل، تقسيم الفاتورة والضريبة، الخصم وفصل الضريبة، مؤشر الكتلة، المحول الرقمي، وحل المعادلات) — بهوية الزمرد الداكن والذهب وخط ثمانية المدمج مع دعم كامل للعربية والإنجليزية (RTL/LTR) وتبديل الأرقام (`١٢٣` / `123`).

---

## ✨ Highlights · أبرز المميزات (v0.3.0)

| Feature | What it gives you |
|---|---|
| 🧮 **Pro Scientific Calculator** | Exact `BigDecimal` parser with live thousands grouping & cursor-safe editing, inline mini-tape, `2nd` inverse/hyperbolic keys (`sin⁻¹`, `cos⁻¹`, `tan⁻¹`, `log₂`, `eˣ`, `∛`, `n!`, `|x|`, `mod`, `Ans`, `±`), smart `()` balancing, undo stack, exact fraction chip (`≈ 3/8`), memory (`MC/MR/M+/M−`), and **Send to…** cross-tab flow. |
| 💱 **Live Currency Converter** | Offline-cached live rates for 150+ currencies (`open.er-api.com`), inline math expression amounts, custom direct rate override per pair, currency symbols, and a user-customizable pinned multi-currency board. |
| 📏 **Universal Unit Converter** | Offline conversion across **15 categories** (Length, Weight, Temperature, Area incl. Feddan/Qirat, Volume, Speed, Data Size, Pressure, Flow Rate, Power, Energy, Time, Fuel, Angle, Frequency) with universal bilingual search, inline math input, localized unit names, pinned favorite pairs, and tap-to-target "All units" list. |
| 🧰 **Smart Everyday & Engineering Tools** | **Zakat Calculator** (Gold/Silver Nisab, 24K/22K/21K/18K), **Loan & Installment** (down payment, reducing/flat modes, full amortization schedule sheet), **Date & Duration** (Umm al-Qura Hijri subtitles & workdays counter with Fri–Sat / Sat–Sun toggle), **Bill Split & Tip** (tax + round-up), **Percent, Discount & Reverse VAT**, **BMI & BMR** (visual scale bar & healthy range), **Programmer & Bitwise** (`DEC/HEX/OCT/BIN` + `AND/OR/XOR/NOT/<< />>`), and **Equation Solver** (Quadratic & 2×2 Linear). |
| 🕘 **Searchable History** | Last 100 entries with live search, pin-to-top stars, custom notes, relative timestamps, tap-to-insert result, reuse expression chip, and copy. |
| 🎨 **Pure Platform & Offline Font** | 100% pure Kotlin + Java 17 + Android Views/JDK. Zero third-party runtime dependencies, Dark Emerald & Gold + Warm Parchment themes, bundled offline **Thmanyah Sans**, full Arabic RTL, and `١٢٣` / `123` numeral toggle. |

---

## 📲 Install & Update

### 1. SahlHub (Recommended)
Install and keep **Sahl Calc** automatically verified and updated via **[Sahl Hub](https://github.com/AliSherif1309/SahlHub/releases/latest)**.

### 2. GitHub Releases
1. Tap **[Latest Release](https://github.com/AliSherif1309/SahlCalc/releases/latest)** above and download `SahlCalc-v*.apk`.
2. Verify the APK SHA-256 checksum against `SHA256SUMS.txt` attached to the release.
3. Open the downloaded `.apk` on your Android device (Android 8.0+ / API 26+) to install.

### 3. Obtainium
Track signed releases automatically in **[Obtainium](https://github.com/ImranR98/Obtainium)**:
- **App Source URL:** `https://github.com/AliSherif1309/SahlCalc`
- **APK Asset Pattern:** `SahlCalc-v.*\.apk`

### Signing Key Transparency
- **Package ID:** `com.sahl.calc`
- **Release Signer:** `CN=Sahl Apps`
- **SHA-256 Fingerprint:** `29:74:9F:66:4C:0B:22:34:98:14:F7:10:F6:D8:56:FB:3D:85:7B:15:B9:E8:A2:17:CB:FA:4B:74:E6:6C:79:BE`

---

## 🛠️ Build & Test

Requires JDK 17 and Android SDK 35 (`minSdk = 26`, `targetSdk = 35`):

```bash
./gradlew testDebugUnitTest assembleDebug assembleRelease
python3 tools/prepare_thmanyah.py --check-apk app/build/outputs/apk/debug/app-debug.apk
```

---

## 🌿 The Sahl Apps Family · عائلة تطبيقات سهل

A calm, ad-free, bilingual (**Arabic & English**) suite of everyday Android apps crafted in **Dark Emerald & Gold**:

| App | Purpose |
|---|---|
| [Sahl Hub](https://github.com/AliSherif1309/SahlHub) | Verified catalog & updater for the Sahl suite |
| [Sahl Adhan](https://github.com/AliSherif1309/SahlAdhan) | Offline prayer times, adhan alerts & widgets |
| [Sahl Qibla](https://github.com/AliSherif1309/SahlQibla) | Qibla compass & orientation |
| [Sahl Clock](https://github.com/AliSherif1309/SahlClock) | Alarms, Fajr prayer-linked alarms, world clock, timer & stopwatch |
| [Sahl Calendar](https://github.com/AliSherif1309/SahlCalendar) | Dual Gregorian & Hijri (Umm al-Qura) calendar |
| [Sahl Weather](https://github.com/AliSherif1309/SahlWeather) | Weather, Gulf dust & air quality via Open-Meteo |
| [Sahl Calc](https://github.com/AliSherif1309/SahlCalc) | Zero-permission scientific calculator & unit converter |
| [Sahl Recorder](https://github.com/AliSherif1309/SahlRecorder) | Offline AAC/M4A voice recorder with waveform & bookmarks |
| [Sahl Tasks](https://github.com/AliSherif1309/SahlTasks) | Offline task, habit & focus manager |
| [Sahl Notes](https://github.com/AliSherif1309/SahlNotes) | Offline-first dark-emerald notes & checklists |
| [Sahl Bookmarks](https://github.com/AliSherif1309/SahlBookmarks) | Lightweight Share-to-Save inbox |

Also in the family: [Sahl Theme](https://github.com/AliSherif1309/SahlHome) · [Sahl Phone](https://github.com/AliSherif1309/SahlPhone) · [Sahl Contacts](https://github.com/AliSherif1309/SahlContacts) · [Sahl Messages](https://github.com/AliSherif1309/SahlMessages) · [Sahl Voice](https://github.com/AliSherif1309/SahlVoice) · [Sahl Camera](https://github.com/AliSherif1309/SahlCamera) · [Sahl Gallery](https://github.com/AliSherif1309/SahlGallery) · [Sahl Files](https://github.com/AliSherif1309/SahlFiles) · [Sahl PDF](https://github.com/AliSherif1309/SahlPDF) · [Sahl Maps](https://github.com/AliSherif1309/SahlMaps) · [Sahl Tools](https://github.com/AliSherif1309/SahlTools) · [Sahl Sync](https://github.com/AliSherif1309/SahlSync) · [Sahl Kids](https://github.com/AliSherif1309/SahlKids) · [Sahl TV](https://github.com/AliSherif1309/SahlTV-Launcher)

---

## 📄 License

Part of the **Sahl Apps** open-source suite by Aly Sherif. See repository history for licensing details.
