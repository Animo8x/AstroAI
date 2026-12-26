# AstroAI

مساعد ذكاء اصطناعي متقدم واستوديو متكامل لإنشاء مشاريع وألعاب HTML، مبني أصلياً لنظام أندرويد باستخدام **Kotlin** و**Jetpack Compose** و**Material 3**.

An advanced AI assistant & HTML creation studio built natively for Android with **Kotlin**, **Jetpack Compose**, and **Material 3**.

---

## تحميل ملف APK الجاهز / Download Ready APK

- **[releases/AstroAI.apk](./releases/AstroAI.apk)** — نسخة أندرويد `v1.2` موقّعة وجاهزة للتثبيت المباشر (APK Signature Scheme v2).
- Signed, install-ready Android APK (`v1.2`, `versionCode 2`, `com.aistudio.astroai.kxmvzr`, `minSdk 24`, `targetSdk 37`).

> لتحديث نسخة الـ APK تلقائياً عند كل تعديل، راجع سير العمل في `.github/workflows/build-apk.yml` ثم نزّل الملف من تبويب **Actions → Artifacts**.

---

## المزايا الرئيسية / Features

- **المحادثة الذكية (Chat)**: محادثات متصلة بـ Gemini مع حفظ فوري للرسائل واستعادة تلقائية لآخر محادثة بعد إعادة تشغيل التطبيق، ودعم Markdown، وتحليل حتى 5 صور أو فيديو واحد في الرسالة.
- **استوديو HTML (HTML Studio)**: إنشاء وتعديل ألعاب ومواقع وتطبيقات HTML/CSS/JS متعددة الملفات مع حفظ كامل لمحادثات الاستوديو، معاينة مباشرة في WebView، سجل أخطاء JavaScript، محرر أكواد، سجل إصدارات، وتصدير كملف **ZIP** أو **HTML مستقل**.
- **مولّد الصور (Image Generator)**: إنشاء صور بالذكاء الاصطناعي، عرض ملء الشاشة، حفظ مباشر في المعرض، ومشاركة.
- **وضع الضيف وتبديل الحساب**: إمكانية الاستخدام الفوري بوضع الضيف (تخزين محلي عبر Room) أو تسجيل الدخول عبر Google للمزامنة السحابية عبر Firestore مع زر **تبديل الحساب** داخل الإعدادات.
- **الواجهة واللغة**: دعم كامل للعربية (**RTL**) والإنجليزية (**LTR**)، الوضع الداكن والفاتح، وثيمات متعددة مع تخصيص شخصية Astro.

---

## البناء من المصدر / Build from Source

```bash
chmod +x gradlew
./gradlew :app:assembleDebug
```

الناتج / Output:

```
app/build/outputs/apk/debug/app-debug.apk
```
