package com.pmdeveloper.qshield;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 1-tap bilingual localization engine (EN / TH) with system-locale auto-detection (KAIZEN-010).
 */
public final class AppLang {
    private static final String PREFS = "qshield_lang_prefs";
    private static final String KEY_LANG = "app_lang";
    public static final String EN = "en";
    public static final String TH = "th";

    private static volatile String cachedLang = null;
    private static final Map<String, String> EN_TO_TH;

    static {
        Map<String, String> m = new HashMap<>();
        m.put("Free today %d/3 · 100%% Offline", "ฟรีวันนี้ %d/3 · ออฟไลน์ 100%%");
        m.put("Pro Active · 100% Offline", "Pro พร้อมใช้งาน · ออฟไลน์ 100%");
        m.put("Shield", "เบลอภาพ");
        m.put("Rules", "ตรวจอัตโนมัติ");
        m.put("History", "ประวัติ");
        m.put("History (%d)", "ประวัติ (%d)");
        m.put("Offline AI Privacy Blur", "เบลอข้อมูลส่วนตัวออฟไลน์ด้วย AI");
        m.put("Auto-hide faces, license plates, phones & bank numbers cleanly on-device. Strips all EXIF GPS tags.",
                "ตรวจจับและปิดใบหน้า ป้ายทะเบียน เบอร์โทร และเลขบัญชีในเครื่องทันที ล้างพิกัด EXIF GPS อัตโนมัติ");
        m.put("Select Photo", "เลือกรูปภาพ");
        m.put("Take Photo", "ถ่ายรูปใหม่");
        m.put("Recent: %s", "ล่าสุด: %s");
        m.put("%d protected · Tap to open", "ปิดแล้ว %d จุด · แตะเพื่อเปิด");
        m.put("Scanning faces & sensitive text offline...", "กำลังตรวจหาใบหน้าและข้อความอ่อนไหวออฟไลน์...");
        m.put("Fit Overview", "ภาพรวม");
        m.put("Zoom 100%", "ซูม 100%");
        m.put("Undo", "ย้อนกลับ");
        m.put("Add Box", "วาดเพิ่ม");
        m.put("%d active boxes · EXIF stripped", "ปิดใช้งาน %d จุด · ล้าง EXIF แล้ว");
        m.put("Tap box to toggle · Drag photo to add custom box", "แตะกรอบเพื่อเปิด/ปิด · ลากบนรูปเพื่อเพิ่มจุดปิดเอง");
        m.put("Mosaic", "โมเสก");
        m.put("Blur", "เบลอ");
        m.put("Bar", "แถบดำ");
        m.put("Save Clean Photo", "บันทึกภาพปลอดภัย");
        m.put("Share", "แชร์");
        m.put("New Photo", "รูปใหม่");
        m.put("Auto-Detection Rules", "กฎตรวจจับอัตโนมัติ");
        m.put("Auto-Detect Faces", "ตรวจจับใบหน้าอัตโนมัติ");
        m.put("On-device face detection (ML Kit + local fallback)", "ตรวจจับใบหน้าในเครื่อง (ML Kit + ระบบสำรองในตัว)");
        m.put("Auto-Detect Plates & Digits", "ตรวจจับป้ายทะเบียนและตัวเลขสำคัญ");
        m.put("Masks phone numbers, bank/card digits, license plates & emails", "ปิดบังเบอร์โทร เลขบัญชี/บัตร ป้ายทะเบียน และอีเมล");
        m.put("Strip EXIF & GPS Metadata", "ล้างข้อมูล EXIF และพิกัด GPS");
        m.put("Always enabled on export for complete privacy", "เปิดใช้งานตลอดเมื่อบันทึกเพื่อความปลอดภัยสูงสุด");
        m.put("Default Privacy Style", "รูปแบบการปิดข้อมูลเริ่มต้น");
        m.put("Saved Exports (%d)", "รายการที่บันทึกแล้ว (%d)");
        m.put("No exports yet — pick a photo in Shield tab", "ยังไม่มีประวัติ — เลือกรูปในแท็บเบลอภาพได้เลย");
        m.put("Clear All", "ล้างทั้งหมด");
        m.put("More & Settings", "เมนูเพิ่มเติม & ตั้งค่า");
        m.put("Switch to Carbon Dark", "สลับเป็นธีม Carbon Dark");
        m.put("Switch to Ceramic Light", "สลับเป็นธีม Ceramic Light");
        m.put("Language: English -> ไทย", "Language: English -> ไทย");
        m.put("ภาษา: ไทย -> English", "ภาษา: ไทย -> English");
        m.put("Unlock QShield Pro (%s Lifetime)", "ปลดล็อก QShield Pro (%s ตลอดชีพ)");
        m.put("QShield Pro Active (Unlimited)", "QShield Pro ใช้งานอยู่ (ไม่จำกัด)");
        m.put("Restore Purchase", "กู้คืนสิทธิ์การซื้อ (Restore Purchase)");
        m.put("Offline Privacy Engine", "สถานะเครื่องยนต์ความปลอดภัยออฟไลน์");
        m.put("On-Device ML Kit Face & Text + Zero-EXIF Ready 100%", "ML Kit Face & Text + ตัวล้าง EXIF ในเครื่องพร้อมใช้งาน 100%");
        m.put("All photos are processed strictly on-device. Zero cloud uploads.", "รูปภาพทั้งหมดประมวลผลในเครื่อง 100% ไม่อัปโหลดขึ้นคลาวด์");
        m.put("Engine Ready (%d boxes found)", "พร้อมใช้งาน (พบ %d จุดที่ควรปิด)");
        m.put("Saved cleanly to Pictures/QShield (%d boxes, EXIF removed)", "บันทึกลง Pictures/QShield สำเร็จ (%d จุด, ล้าง EXIF แล้ว)");
        m.put("Save failed: %s", "บันทึกไม่สำเร็จ: %s");
        m.put("Share failed: %s", "แชร์ไม่สำเร็จ: %s");
        m.put("Daily free limit (3/3) reached — Unlock Pro for unlimited exports", "ใช้ครบโควตาฟรีวันนี้ (3/3) — ปลดล็อก Pro เพื่อส่งออกไม่จำกัด");
        m.put("Could not open photo", "ไม่สามารถเปิดรูปภาพได้");
        m.put("Camera permission is required to capture a photo", "ต้องอนุญาตใช้กล้องก่อนถ่ายรูป");
        m.put("Unlock QShield Pro (%s · One-Time)", "ปลดล็อก QShield Pro (%s · จ่ายครั้งเดียว)");
        m.put("Pay once, own forever — unlimited 4K EXIF-free privacy exports on this device.", "จ่ายครั้งเดียวจบ ไม่ต้องต่อรายเดือน — ส่งออกไม่จำกัดความละเอียดเต็มตลอดชีพ");
        m.put("Unlimited daily privacy exports & batch clean saves", "ส่งออกภาพปิดบังข้อมูลได้ไม่จำกัดครั้งต่อวัน");
        m.put("All redaction styles: Mosaic, Smooth Blur & Solid Bar", "ครบทุกรูปแบบ: โมเสก เบลอเนียน และแถบดำ");
        m.put("100% Offline ML Kit AI with zero cloud uploads", "AI ออฟไลน์ 100% ในเครื่อง ไม่ส่งรูปออกนอกเครื่อง");
        m.put("Unlock Forever (%s)", "ปลดล็อกถาวร (%s)");
        m.put("Checking Play Store...", "กำลังเชื่อมต่อ Google Play...");
        m.put("Purchase completed — QShield Pro is active!", "ชำระเงินสำเร็จ — เปิดใช้งาน QShield Pro แล้ว!");
        m.put("Purchase restored — QShield Pro is active!", "กู้คืนสิทธิ์สำเร็จ — QShield Pro พร้อมใช้งาน!");
        m.put("No previous QShield Pro purchase found on this Google account", "ไม่พบประวัติการซื้อ QShield Pro ในบัญชี Google นี้");
        m.put("Play Store unavailable offline — check connection to buy or restore", "ไม่สามารถเชื่อมต่อ Google Play — ตรวจสอบอินเทอร์เน็ตเมื่อซื้อหรือกู้คืนสิทธิ์");
        m.put("Cancel", "ยกเลิก");
        m.put("Close", "ปิด");
        m.put("Face", "ใบหน้า");
        m.put("Plate / Digits", "ป้าย / ตัวเลข");
        m.put("Custom", "วาดเอง");
        m.put("Watch Ad for +2 Free Credits", "ดูโฆษณาสั้น รับเพิ่ม +2 ครั้งฟรี");
        m.put("Earned +2 free credits!", "รับสิทธิ์เพิ่มฟรี +2 ครั้งแล้ว!");
        m.put("Ad loading... please try again in a moment", "กำลังโหลดโฆษณา กรุณาลองอีกครั้งสักครู่");
        EN_TO_TH = Collections.unmodifiableMap(m);
    }

    private AppLang() {}

    public static String getLang(Context ctx) {
        if (cachedLang != null) return cachedLang;
        if (ctx == null) return EN;
        SharedPreferences sp = ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String saved = sp.getString(KEY_LANG, null);
        if (EN.equals(saved) || TH.equals(saved)) {
            cachedLang = saved;
            return saved;
        }
        String sys = Locale.getDefault().getLanguage();
        cachedLang = "th".equalsIgnoreCase(sys) ? TH : EN;
        return cachedLang;
    }

    public static boolean isThai(Context ctx) {
        return TH.equals(getLang(ctx));
    }

    public static String toggle(Context ctx) {
        String next = isThai(ctx) ? EN : TH;
        setLang(ctx, next);
        return next;
    }

    public static void setLang(Context ctx, String lang) {
        String norm = TH.equals(lang) ? TH : EN;
        cachedLang = norm;
        if (ctx != null) {
            ctx.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_LANG, norm)
                    .apply();
        }
    }

    public static String t(Context ctx, String enKey) {
        if (!isThai(ctx)) return enKey;
        String th = EN_TO_TH.get(enKey);
        return th != null ? th : enKey;
    }

    public static String tf(Context ctx, String enKey, Object... args) {
        return String.format(isThai(ctx) ? Locale.forLanguageTag("th") : Locale.US, t(ctx, enKey), args);
    }
}
