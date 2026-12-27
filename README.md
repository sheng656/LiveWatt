# LiveWatt

A zero-ad, 100% offline-first Android app that turns your OLED screen into a pure-black (`#000000`) real-time charging wattage and battery temperature monitor.

## Features

### Free (Forever, Zero Ads)
- Real-time charging wattage (`W`), current (`mA`), voltage (`V`), battery temperature (`°C`/`°F`), and live session sparkline
- Pure Digital OLED dial supporting both Portrait and Landscape StandBy layout
- Automatic OLED burn-in pixel shift (`±12dp` slow orbit)
- Tap-to-hide immersive mode for nightstand or photography
- Native Android Screensaver (`DreamService`) with zero dangerous permissions
- Optional instant auto-launch on charger plug-in (`SYSTEM_ALERT_WINDOW`)
- Hardware calibration: auto/manual `µA`/`mA` detection, polarity inversion, EMA smoothing, and Dual-Cell `2×` multiplier

### LiveWatt Pro (One-Time Lifetime Purchase)
- Custom target charge alarm (default `80%`, `50%–100%`)
- High-temperature safety alarm (default `40°C` / `104°F`)
- Persistent local charging history with interactive dual-axis wattage & temperature curves
- Extra OLED dials: **Dot Matrix**, **7-Segment LED**, **Analog Watt Gauge**, plus 5 Pro accent colors

## Privacy
LiveWatt collects **zero data**, declares **no `INTERNET` permission**, strips `AD_ID`, and stores all preferences and charging sessions strictly on-device. See [PRIVACY_POLICY.md](PRIVACY_POLICY.md).

## Download
Get the latest pre-built Release APK (R8-minified, zero `DebugSimulator`, zero ads, zero network permissions) directly from [GitHub Releases](https://github.com/sheng656/LiveWatt/releases/latest) — binaries are hosted on Releases instead of Git history so the repository stays lightweight.

> **Note on signing & promo codes:** Pre-Play GitHub test APKs are signed with a temporary debug keystore until production Google Play signing is configured. Lifetime Pro promo codes are distributed via **Google Play Console → Monetize → Promo codes** (no hardcoded codes exist in this repository).

## Tech Stack
- Kotlin + Jetpack Compose + Material 3
- Room (local charging session storage)
- Jetpack DataStore Preferences
- Android `BatteryManager` + `DreamService` + opt-in `specialUse` Foreground Service
- Google Play Billing v7 (`livewatt_pro_lifetime`)

## Build & Test
```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew bundleRelease
```

Release signing credentials are read strictly from environment variables (`LIVEWATT_KEYSTORE_PATH`, `LIVEWATT_KEYSTORE_PASSWORD`, `LIVEWATT_KEY_ALIAS`, `LIVEWATT_KEY_PASSWORD`).
