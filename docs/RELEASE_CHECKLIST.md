# QShield Production Release Checklist (`com.pmdeveloper.qshield`)

- **Developer:** `PM.Developer` (`4674917186032183887`) | **GitHub:** `https://github.com/motza007/qshield`
- **Website:** `https://motza007.github.io` | **Privacy Policy:** `https://gist.github.com/motza007/448844af72910e880d055368562dfd98`

## 1. Verified Green (Build, Signing, 16 KB & Live S10 Lite QA)
- [x] **SDK & ABI:** `targetSdk 36`, `minSdk 26`, `compileSdk 34`, AGP `8.7.2`, `versionCode 1`, `versionName 1.0.0`.
- [x] **Release AAB:** `QShield-release.aab` (`2,347,404` bytes / `2.24 MB`, SHA-256 `263BC31AF8D77B7976E833C2948570F9283A1A78E59F1432B3C7EB7E6AF210FE`, `jarsigner -verify` passed `jar verified.`).
- [x] **Release APK:** `QShield-release.apk` (`1,407,125` bytes / `1.34 MB`, SHA-256 `76927F6A4EB9C383A1232FCF9E46405B1303C71708BC395558E09FA0EFE3A528`).
- [x] **Upload Keystore & Cert:** `release-keystore/qshield-release-upload.jks` (`CN=PM.Developer, OU=QShield, O=PM.Developer, L=Bangkok, ST=Bangkok, C=TH`), `apksigner verify` SHA-256 `f274358657774b230ce0cfff434ff89c1d381ed606b4990fe49b489338635366`.
- [x] **16 KB Alignment:** `useLegacyPackaging = false`; `zipalign -c -P 16 4` exited `0` (zero unaligned native `.so` bloat thanks to unbundled Play Services ML Kit).
- [x] **Live R8 Device Smoke Test:** Passed on Samsung Galaxy S10 Lite (`SM_G770F`, `643 ms` cold start, `TH ↔ EN` Menu toggle, 0 logcat crashes).
- [x] **Play Store Graphics (`playstore_assets/`):** `icon_512.png`, `feature_graphic_1024x500_en.png`, `feature_graphic_1024x500_th.png`, `en/01..04.png`, `th/01..04.png`.
- [x] **Billing & Permissions:** Play Billing `8.0.0` (`qshield_pro_lifetime`), localized `getFormattedPrice()`, zero `READ_MEDIA_IMAGES`.
