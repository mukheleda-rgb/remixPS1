# PS1 Oil App — محطة الضخ PS1

تطبيق مساند لحسابات ومراجعة قراءات استلام وضخ النفط والمخزون، بواجهة React/TypeScript تعمل على الويب وAndroid عبر Capacitor. ليس محاكي ألعاب أو أداة للتحكم بالمعدات.

## فروع المشروع

| Branch | التطبيق | معرّف Android |
| --- | --- | --- |
| `main` | React + Vite + Capacitor (هذا الدليل) | `com.ps1.dashboard` |
| [`native-android`](https://github.com/mukheleda-rgb/remixPS1/tree/native-android) | Kotlin + Jetpack Compose | `com.mokhalad.ps1engineer` |

الفرعان مستقلان؛ لا تستبدل بيانات أحد التطبيقين أو توقيعه بتوقيع الآخر.

## المتطلبات

- Node.js 22، npm
- JDK 21
- Android SDK Platform 36 وBuild Tools 36.0.0 وPlatform Tools
- Gradle Wrapper 8.14.3 (داخل مجلد `android`)

## البناء والاختبارات

من جذر المستودع:

```sh
npm ci
npx --no-install tsx --test tests/calculations.test.ts
npx --no-install vite build
npx --no-install cap sync android
cd android
./gradlew assembleDebug
```

على Windows استخدم `gradlew.bat assembleDebug`. ملف APK التجريبي في
`android/app/build/outputs/apk/debug/`. الحد الأدنى Android 7 (API 24)،
وقد تختلف نتائج التشغيل الفعلي باختلاف الجهاز وWebView.

لتجربة الويب محلياً، نفّذ `npm run dev`. مسار بناء خادم الويب
(`npm run build`) منفصل عن مسار الأصول المضمّنة في APK.

تقوم [GitHub Actions](https://github.com/mukheleda-rgb/remixPS1/actions)
بتثبيت الاعتماديات، تشغيل اختبارات الحسابات، بناء واجهة الويب ومزامنتها،
وبناء APK تجريبي وإرفاقه كـ artifact. ملفات Debug ليست إصداراً رسمياً
موقعاً بمفتاح الإنتاج. لا تحذف تطبيقاً مثبتاً لتجاوز خطأ اختلاف التوقيع.

## هيكل الكود

- `src/`: واجهة الويب والمنطق البرمجي.
- `src/lib/calculations.ts`: وظائف الحسابات.
- `tests/`: اختبارات وحدات الحسابات.
- `public/`: أصول الويب.
- `android/`: مشروع Capacitor Android.
- `.github/workflows/`: عمليات CI.

## محاكي الضخ والأيقونة

من تبويب المخططات اختر **محاكي الضخ**. أُدرج ملف HTML التدريبي
المستقل (مراجعة 9) في `public/simulator/PS1-Simulator-RPM.html` دون
تغيير معاملاته. يعمل من داخل التطبيق دون تحميل خارجي، في إطار معزول،
مع خيار ملء الشاشة. النموذج تقريبي للتدريب وليس مرجع تشغيل.

الأيقونة الجديدة موجودة في `resources/ps1-icon.svg` مع أصول Android
العادية والمتكيفة ونسخ PWA. يتحقق CI من نسخ ملف المحاكي ذاته إلى
APK، وكذلك فتح الواجهة واختبار تبديل مظهر المحاكي.

## السلامة والخصوصية

التطبيق أداة مراجعة مساعدة وليس مصدراً معتمداً للقرارات التشغيلية أو
إثباتاً للحالة الميدانية. لا تعدّل معادلات الحساب أو طريقة التعامل مع
القراءات المفقودة دون مراجعة المستخدم والمرجع الفني. لا تضف مفاتيح
التوقيع أو أسرار API أو ملفات المحطة غير المصرح بنشرها إلى المستودع
العام؛ ولا تدخل مفاتيح سرية ضمن متغيرات `VITE_*` التي يمكن تضمينها في
ملفات العميل. اختبارات CI لا تعادل اختباراً على الهاتف الحقيقي.
