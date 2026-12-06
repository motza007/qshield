# QShield — Architecture & Product Spec (`com.pmdeveloper.qshield`)

## 1. Identity & Compliance
- **Package / App ID:** `com.pmdeveloper.qshield` | **Version:** `1.0.0` (`versionCode 1`)
- **SDK / ABI:** `compileSdk 34`, `minSdk 26`, `targetSdk 36`, `arm64-v8a`, `useLegacyPackaging = false` (16 KB page-aligned)
- **Permissions:** `CAMERA`, `INTERNET` (Play Billing only), `com.android.vending.BILLING`, `ACCESS_NETWORK_STATE` — **ZERO** `READ_MEDIA_IMAGES` / `READ_EXTERNAL_STORAGE` (SAF + `MediaStore` only).
- **Signing & ProGuard:** Permanent release upload keystore (`release-keystore/keystore.properties`, gitignored), R8 `minifyEnabled true` + `shrinkResources true` + NDK `SYMBOL_TABLE`.

## 2. On-Device Privacy AI Engine (Zero Cloud Uploads)
1. **Google Play Services ML Kit Face Detection (`17.1.0`):** Zero bundled `.so` bloat, 16 KB safe; auto-detects faces on-device + fallback to `android.media.FaceDetector` when GMS module is warming up.
2. **Google Play Services ML Kit Text Recognition (`19.0.1`):** Detects sensitive text blocks (license plates, phone numbers, card/account/ID numbers, email/URLs) strictly offline with smart regex + pattern rules.
3. **Interactive Redaction Canvas (`RedactionCanvasView`):**
   - Opens zoomed-out Fit Overview of full photo by default (`KAIZEN-008`), 1-tap toggle to 100% Zoom.
   - Tap any detected box to toggle ON/OFF; drag anywhere to paint custom privacy boxes; 1-tap Undo & Reset.
   - 3 Privacy Styles: **Mosaic (Pixelate)**, **Smooth Blur**, and **Solid Black Bar**.
4. **EXIF Privacy Scrubbing (`androidx.exifinterface`):** Clean output `Bitmap` stripped of all GPS coordinates, camera serials, timestamps, and thumbnails saved to `Pictures/QShield/`.

## 3. Monetization (Hybrid Decision Matrix — `KAIZEN-014`)
- **Free Tier:** 3 full-resolution privacy-scrubbed exports/day (reset daily offline) + clean Hybrid hook ready for Rewarded Ad (+3 bonus exports) + Pro upsell.
- **One-Time Pro Unlock (`qshield_pro_lifetime`):** Play Billing `8.0.0` (`PendingPurchasesParams.enableOneTimeProducts()`, localized `getFormattedPrice()`, offline `is_pro` cache, Restore Purchase, `฿129` fallback when offline).

## 4. Global Localization (`KAIZEN-010`)
- 1-tap `EN / ไทย` Language Switcher inside top-right 3-line Menu (`AppLang.java`, auto-detect system locale, zero restarts, zero leaked strings).
