# Privacy Policy — LiveWatt

**Last updated:** December 24, 2026

LiveWatt (`com.livewatt.app`) is built to operate **100% offline** with **zero data collection**.

## Data We Collect
**None.** LiveWatt does not collect, transmit, sell, or share any personal information, usage analytics, advertising identifiers, or device telemetry.

- **No network permission:** LiveWatt does not request `android.permission.INTERNET`.
- **No advertising ID:** `com.google.android.gms.permission.AD_ID` is explicitly removed from the app manifest.
- **No third-party analytics or ads:** Zero tracking SDKs are included.

## Local On-Device Storage
All app settings (calibration preferences, selected dial theme, alarm thresholds) and charging session history curves are stored exclusively on your device using Android DataStore and Room SQLite. Uninstalling the app or clearing app storage removes all local data permanently.

## Permissions Used
- `POST_NOTIFICATIONS` (optional): Displays live charging wattage and target/temperature alarms.
- `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` (optional): Only runs while plugged in when you enable background alarms or curve recording; stops immediately when unplugged.
- `SYSTEM_ALERT_WINDOW` (optional, off by default): Only used if you explicitly enable instant auto-launch on charger plug-in.
- `VIBRATE` / `WAKE_LOCK`: Used for charging alarms and keeping the screen awake while monitoring.

## In-App Purchases
Lifetime Pro upgrades are processed securely by Google Play Billing. LiveWatt does not receive or store any payment information.

## Contact
If you have questions about this policy, please open an issue in the public repository: `https://github.com/sheng656/LiveWatt`.
