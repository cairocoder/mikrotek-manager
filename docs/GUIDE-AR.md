<div dir="rtl">

# دليل استخدام Mikrotek Manager — الإصدار v1.3.0

## 1. التثبيت والإعداد لأول مرة (معالج الإعداد)
1. نزّل أحدث نسخة **APK** من صفحة [Releases](https://github.com/cairocoder/mikrotek-manager/releases/latest) وثبّتها على هاتفك الأندرويد.
2. عند أول تشغيل يفتح **معالج الإعداد (3 خطوات)** — ويمكنك إعادة فتحه في أي وقت من **الإعدادات ← إعادة تشغيل معالج الإعداد**:
   - **الخطوة 1:** اختر اللغة (**العربية** أو **English**)، أدخل عنوان الراوتر الافتراضي، اسم مستخدم الـ API، وكلمة المرور، ثم اضغط **اختبار الاتصال** لمشاهدة التشخيص خطوة بخطوة.
   - **الخطوة 2:** فعّل **حماية الواي فاي** (حظر الأجهزة الجديدة تلقائياً حتى توافق عليها).
   - **الخطوة 3:** اضغط **إعداد تلقائي بضغطة واحدة** لإنشاء سيرفر OpenVPN على الراوتر وتشغيل الـ VPN المدمج، أو اختر تخطي الآن.

## 2. الـ VPN المدمج وتشخيص الأخطاء
- في أعلى الشاشة يوجد مفتاح واضح لحالة الـ VPN (**VPN شغال** باللون الأخضر مع عنوان الـ IP أو **VPN مقفول** بالرمادي).
- أثناء الاتصال تظهر **4 خطوات مرقّمة**، وفي حال حدوث خطأ يظهر **كود الخطأ** مع الشرح والنصيحة العملية:

</div>

<div dir="ltr">

| Code | Meaning | Quick Fix |
| :--- | :--- | :--- |
| `ERR-VPN-PERM` | Android VPN permission denied | Toggle VPN ON again and tap OK |
| `ERR-VPN-CONFIG` | Missing/invalid `.ovpn` profile | Re-run Auto-Setup or re-import `.ovpn` |
| `ERR-VPN-DNS` | Cannot resolve DDNS hostname | Check internet & MikroTik IP Cloud |
| `ERR-VPN-PORT443` | TCP 443 blocked or unreachable | Forward `TCP 443 -> MikroTik WAN IP` on ISP router |
| `ERR-VPN-CERT` | TLS certificate mismatch | Re-run Auto-Setup on Home Wi-Fi |
| `ERR-VPN-AUTH` | Wrong VPN username/password | Use PPP/OpenVPN credentials (not API user) |
| `ERR-VPN-TUN` | Tunnel/route setup failed | Restart VPN or check conflicting VPN apps |
| `ERR-API-AUTH` | RouterOS API 401 Unauthorized | Check API username/password & allowed subnet |
| `ERR-API-REST-OFF` | REST API disabled (404) | Enable `www` service or switch to Native API |

</div>

<div dir="rtl">

- اضغط **سجل VPN** لمشاهدة **سجل كل محاولة اتصال بشكل منفصل** (#1 الأحدث، #2، ...) مع 3 أزرار للنسخ: **نسخ الخطأ**، **نسخ هذه المحاولة**، و **نسخ الكل**.

## 3. حصص البيانات والرقابة الأبوية
اضغط على أي جهاز في تبويب **الأجهزة** لفتح لوحة التحكم الكاملة:
- **أيقونة نوع الجهاز:** هاتف، لابتوب، تلفزيون، ألعاب، منزل ذكي، أخرى.
- **حصة البيانات (Data Quota):** اختر من **100 MB، 500 MB، 1 GB، 2 GB، 3 GB، 10 GB، أو غير محدود** مع شريط تقدم استهلاك وسرعة حية وزر **تصفير الحصة**.
- **إيقاف مؤقت للإنترنت:** أوقف الإنترنت عن الجهاز لمدة **ساعة** أو **ساعتين** (ينفّذ على الراوتر مباشرة ويعود تلقائياً حتى لو هاتفك مغلق!).
- **جدول النوم اليومي (Bedtime):** حدد وقت البداية والنهاية (مثل 22:00 إلى 07:00) لحجب الإنترنت يومياً عن الجهاز تلقائياً.

## 4. الإشعارات الفورية ومشاركة QR والتحديث التلقائي
- **إشعارات الأجهزة الجديدة:** يصلك إشعار فوري عند اتصال جهاز جديد مع زري **قبول** و **رفض** مباشرة من الإشعار.
- **مشاركة الإعدادات (QR):** من الإعدادات شارك إعدادات الراوتر والـ VPN عبر QR Code (كلمات المرور مستبعدة افتراضياً للأمان) واستوردها على هاتف آخر من صورة QR أو كود الإعداد.
- **التحديث من داخل التطبيق (OTA):** يفحص التطبيق أحدث إصدار على GitHub ويسمح بتنزيله وتثبيته مباشرة بضغطة واحدة.

</div>
