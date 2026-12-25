<div align="center">
  <h1>Sahl Calc · سهل حاسبة</h1>
  <a href="https://github.com/AliSherif1309/SahlCalc/releases/latest"><img src="https://img.shields.io/github/v/release/AliSherif1309/SahlCalc?label=Download%20APK&color=0E2A22&style=for-the-badge" alt="Download APK"/></a>
  <img src="https://img.shields.io/badge/Language-Arabic%20%26%20English-E5BC54?style=for-the-badge" alt="Arabic & English"/>
  <img src="https://img.shields.io/badge/Permissions-Zero-091E18?style=for-the-badge" alt="Zero Permissions"/>
</div>

A fast, ad-free, offline Arabic & English calculator crafted in the Sahl Dark Emerald (`#091E18` / `#0E2A22`) and Gold (`#E5BC54`) design language.

## Highlights

| Feature | Details |
|---|---|
| **Calculator & Scientific Mode** | Exact `BigDecimal`-backed expression parser with operator precedence, parentheses, `sin/cos/tan`, `log/ln`, `√`, `xʸ`, `%`, `π`, `e`, DEG/RAD toggle, live preview, and haptic feedback. |
| **Calculation History** | Local persistent history (last 100 entries) with one-tap expression reuse, copy result, long-press delete, or clear all. |
| **Unit Converter** | Offline conversion across 8 categories: Length, Weight, Temperature, Area, Volume, Speed, Data Size (SI & binary), and Pressure (`Pa`, `kPa`, `bar`, `mbar`, `psi`, `mmHg`, `Torr`, `atm`). |
| **Percentage & Discount** | Instant `X% of Y`, percentage change (`Δ` & `%`), and price after discount + VAT/tax calculators. |
| **Zero Permissions & Pure Platform** | 100% pure Kotlin + Java 17 + Android Views/JDK. Zero third-party runtime dependencies, zero AndroidManifest permissions, bundled offline **Thmanyah Sans**, full Arabic RTL, and `١٢٣` / `123` numeral toggle. |

## Install

1. Download the latest signed `SahlCalc-v*.apk` from [GitHub Releases](https://github.com/AliSherif1309/SahlCalc/releases/latest).
2. Verify the SHA-256 checksum against `SHA256SUMS.txt`.
3. Open the APK on your Android device to install.

## Build & Test

Requires JDK 17 and Android SDK 35:

```bash
./gradlew testDebugUnitTest assembleDebug assembleRelease
python3 tools/prepare_thmanyah.py --check-apk app/build/outputs/apk/debug/app-debug.apk
```

Part of **The Sahl Apps Family · عائلة تطبيقات سهل**.
