# حالة المشروع — SolHelper

## الموجود فعلياً
- مشروع Android (Kotlin/Gradle) في `app/` قابل للبناء عبر GitHub Actions (workflow باسم **Android build**).
- محرك قواعد وبحث Klondike بلغة Kotlin (`app/.../engine/Klondike.kt`) مع اختبارات JUnit.
- محرك Python مكافئ للمرجعية والاختبار (`solver/`, `vision/`, `tests/`).
- التقاط الشاشة (MediaProjection) وقراءة نصوص OCR مرشحة (ML Kit)، وخدمة Accessibility جاهزة كطبقة أساس.

## ما تم إصلاحه في هذه النسخة
- خطأ ترجمة: لون `0xff103d2d` كان Long بدل Int.
- خطأ ترجمة: تمرير `Intent?` إلى `IntentCompat.getParcelableExtra`.
- تعطل على Android 14+: تسجيل `MediaProjection.Callback` قبل إنشاء VirtualDisplay، وتمرير نوع الخدمة الأمامية.
- OCR كان يعمل على كل إطار ويُنشئ قارئاً جديداً كل مرة؛ أصبح محدوداً بمرة كل 1.5 ثانية دون تداخل، مع تحرير الصور.
- أيقونة الإشعار كانت مربعاً أبيض؛ أضيفت أيقونة أحادية اللون.
- طلب إذن الإشعارات (Android 13+) وتعامل مع الواجهة الحدية في Android 15.
- ترتيب البطاقات بعد إعادة تدوير المخزون كان معكوساً في Kotlin وPython؛ صُحح مع اختبار.
- إضافة مرآة Maven Central لتجنب خطأ 429، وإعادة محاولة تلقائية في البناء.

## حدود مهمة
التعرف البصري الحالي لا يحدد الرمز (♠ ♥ ♦ ♣) ولا الأوراق المخفية بدقة، ولا توجد نقرات تلقائية؛ المحرك يحل فقط حالة لعبة كاملة ومدخلة صحيحة.

## تشغيل الاختبارات محلياً
```bash
python -m pip install -r requirements-vision.txt
python -m unittest discover -s tests -v
```
