# QA Report — QShield (v1.0.0, versionCode 1)
- **Device:** Samsung Galaxy S10 Lite (`SM_G770F`, `adb-RF8N30L7JBE-qFTOoF._adb-tls-connect._tcp`, Android 13, 1080×2400)
- **Build Tested:** Signed R8 `QShield-release.apk` (`1,407,125` bytes, `targetSdk 36`, `minSdk 26`, `zipalign -c -P 16` exit `0`)
- **VERDICT:** PASS (`0 P0, 0 P1, 0 P2, 0 P3`)

## 1. Live R8 Device Verification (`RF8N30L7JBE`)
- **Install & Launch:** `adb install -r QShield-release.apk` succeeded; COLD start `com.pmdeveloper.qshield/.MainActivity` in `643 ms`; `logcat -d -s AndroidRuntime:E FATAL:E` = **0 crashes**.
- **UI & KAIZEN-008/009/010 Visual Audit:**
  - `qa_qshield_live_home.png`: Swiss Ceramic `#F5F5F7` canvas, pure white card, single Electric Indigo `#4F46E5` primary CTA, crisp 24dp monochrome VectorDrawables (zero emojis), clean Thai typography.
  - `qa_qshield_live_rules.png`: Single-viewport Rules tab (`58dp+` cards, clean ON/OFF pills, Mosaic/Blur/Bar segmented style chips).
  - `qa_qshield_live_menu_v2.png`: Menu Sheet (`ic_theme_moon`, `ic_language`, `ic_crown` Pro `฿129`, Restore Purchase, Offline Privacy Engine showing clean `100%`).
  - `qa_qshield_live_en.png`: Instant 1-tap switch to English mode with zero leaked Thai text and clean typography.
