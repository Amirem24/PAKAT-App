# PAKAT — Product & Engineering Specification Pack

**نام فارسی:** پاکت  
**نام انگلیسی:** PAKAT  
**نوع محصول:** برنامه بومی اندروید برای جایگزینی برنامه پیش‌فرض SMS/MMS  
**نسخه بسته مشخصات:** 1.3.1  
**وضعیت:** Baseline بازبینی‌شده برای پیاده‌سازی مرحله‌ای  
**زبان اسناد:** فارسی، با نام‌های فنی انگلیسی در صورت نیاز

---

## فهرست اسناد

1. [`01-APPLICATION-SPEC.md`](./01-APPLICATION-SPEC.md) — مشخصات محصول، قابلیت‌ها، معماری Android، داده، بکاپ، اعلان‌ها، مخزن‌ها، به‌روزرسانی و تست.
2. [`02-AI-CORE-SPEC.md`](./02-AI-CORE-SPEC.md) — موتور تشخیص آفلاین، حالت‌های حفاظت، یادگیری شخصی، امتیازدهی ریسک، محافظت OTP، reputation، قرنطینه و انتشار مستقل AI Core.
3. [`03-UI-UX-SPEC.md`](./03-UI-UX-SPEC.md) — تجربه کاربری، سیستم طراحی، تم‌ها، paletteها، صفحات، اعلان‌ها و تنظیمات.
4. [`04-IMPLEMENTATION-PLAN.md`](./04-IMPLEMENTATION-PLAN.md) — نقشه اجرای M0 تا M4 (با تفکیک M2/M3 به زیر-milestone)، Risk Register و معیار خروج هر مرحله.

## خلاصه تصمیم‌های تأییدشده

| موضوع | تصمیم |
|---|---|
| مخاطب نسخه نخست | کاربران ایران و فارسی‌زبان |
| توسعه بین‌المللی | معماری از ابتدا چندزبانه و قابل توسعه باشد |
| زبان UI | فارسی و انگلیسی؛ تشخیص خودکار locale (`fa` فارسی، `en` انگلیسی، سایر زبان‌ها fallback انگلیسی) و امکان انتخاب دستی |
| تقویم نمایش | فارسی: پیش‌فرض جلالی (شمسی) با گزینه میلادی؛ انگلیسی: میلادی؛ ذخیره‌سازی همه زمان‌ها UTC epoch مستقل از تقویم نمایش |
| برند | پاکت / PAKAT |
| مرجع قابلیت‌ها | GheychiApp فقط مرجع محصول و رفتار؛ پیاده‌سازی مستقل از صفر |
| پلتفرم | Android Native |
| زبان و UI | Kotlin + Jetpack Compose + Material 3 با Design System اختصاصی |
| معماری | Clean Architecture + MVVM/UDF |
| داده محلی | Room روی SQLCipher برای metadata، FTS، Trash و پروفایل شخصی؛ Android Telephony Provider مرجع SMS/MMS |
| نسخه اندروید | Android 11 تا Android 17؛ `minSdk 30`، `compileSdk 37`، `targetSdk 37` به‌عنوان baseline فعلی |
| سازگاری پلتفرم | پشتیبانی 16KB page size برای همه کتابخانه‌های native الزامی است؛ edge-to-edge، predictive back و SplashScreen استاندارد الزامی است |
| پیام‌رسانی | SMS و MMS کامل؛ RCS خارج از محدوده |
| اینترنت | فقط برای دریافت به‌روزرسانی Application و AI Core از GitHub؛ بدون سرویس ابری محصول |
| رضابت شبکه | اولین بررسی/دانلود آپدیت AI Core فقط پس از رضایت صریح کاربر در onboarding انجام می‌شود؛ Auto Update پس از رضایت روشن و Wi-Fi Only پیش‌فرض است |
| AI | تحلیل روی دستگاه؛ قوانین سریع + مدل سبک + Personal AI Profile محلی |
| حالت حفاظت AI | **Advisory** پیش‌فرض (برچسب/هشدار/دسته‌بندی بدون قرنطینه خودکار)؛ **Protective** فقط وقتی AI Core با گیت precision واجد شرایط اعلام شود و کاربر فعال کند؛ ارتقا از طریق آپدیت AI Core بدون APK جدید |
| تحلیل MMS | متن MMS فقط از Fast Rule Engine عبور می‌کند؛ ML و قرنطینه خودکار روی MMS در v1 اعمال نمی‌شود |
| امضای AI Core | Ed25519 به‌صورت detached signature با key-id و سیاست rotation نسخه‌دار |
| واکنش‌ها | reaction بومی و محلی پیش‌فرض؛ ارسال قالب Tapback-compatible از طریق SMS اختیاری و خاموش به‌صورت پیش‌فرض |
| AI Core | repository مستقل و Public از ابتدا؛ به‌روزرسانی بدون token و مستقل از APK |
| Application repository | repository مستقل و Private در دوره توسعه شخصی؛ بعداً فقط با تصمیم مالک Public می‌شود |
| به‌روزرسانی APK در دوره Private | دانلود دستی از GitHub با نشست/حساب مجاز؛ هیچ PAT یا credential داخل APK قرار نمی‌گیرد |
| نسخه‌های قابل مشاهده | فقط Application Version و AI Core Version |
| شبکه آپدیت AI | Wi-Fi Only پیش‌فرض؛ گزینه Mobile Data و خاموش‌کردن Auto Update |
| قرنطینه | در سطح هر پیام؛ پیام از Telephony Provider حذف نمی‌شود؛ mixed sender باعث قرنطینه کل thread نمی‌شود؛ قرنطینه خودکار فقط در حالت Protective |
| حفاظت OTP | Guard قانون‌محور Banking/OTP با OTP/context و sender+template؛ هشدار لینک، USSD و تماس حتی بدون URL؛ موارد محافظت‌شده در Inbox می‌مانند |
| reputation فرستنده | علامت‌گذاری داخلی فقط یک prior محدود است؛ شمارش آن بر اساس verdict پرریسک مستقل از اجرای قرنطینه انجام می‌شود؛ مسدودسازی سیستمی فقط با تأیید کاربر |
| مسدودسازی سیستمی | با `BlockedNumberContract` به‌صورت درون‌برنامه‌ای (دسترسی اپ پیش‌فرض SMS) و فقط با تأیید صریح کاربر؛ مدیریت Unblock نیز داخل PAKAT |
| شخصی‌سازی امتیاز | calibrator سراسری بدون ویژگی شخصی آموزش می‌بیند؛ اثر Personal AI Profile به‌صورت offset مقید و کران‌دار پس از fusion اعمال می‌شود و هرگز safety gateها را override نمی‌کند |
| اعلان‌ها | MessagingStyle، Person، inline reply، mark read، سازگاری Android Auto/Wear OS؛ سرکوب اعلان گفتگوی باز و grouping اعلان چندگفتگو |
| طراحی | الهام از Signal، اما هویت بصری مستقل |
| تم | روشن، تاریک و پیروی از سیستم؛ هفت palette آماده با سنجش WCAG AA + پالت داینامیک (Material You) اختیاری در Android 12+؛ بدون Color Picker |
| چیدمان خانه | Classic پیش‌فرض، Categorized و Combined قابل انتخاب؛ شمارنده قرنطینه در Classic قابل مشاهده |
| بکاپ | محلی، رمزنگاری‌شده و انتخابی؛ بدون فضای ابری |
| بکاپ هوش مصنوعی | فقط Personal AI Profile؛ مدل عمومی و دیتابیس AI Core داخل بکاپ نیستند |
| مخاطبان | خواندن از دفترچه تلفن اندروید؛ عدم ایجاد/ویرایش/حذف مخاطب سیستم |
| SIM | پشتیبانی کامل چندسیم‌کارته؛ نمایش SIM 1 / SIM 2 یا برچسب سفارشی کاربر؛ بدون نام اپراتور |
| اعلان Promotions | بی‌صدا و قابل‌مشاهده (silent / low priority) به‌صورت پیش‌فرض؛ خاموش نیست |
| امنیت داخل برنامه | PIN/App Lock در نسخه اول نیست؛ احتمال افزودن در آینده |

## معماری دو مخزن

```text
PAKAT-App/                 PRIVATE (during personal development)
  Android application
  Kotlin / Compose / Telephony / Room / UI / backup
  app-vX.Y.Z releases

PAKAT-AI-Core/             PUBLIC (from the beginning)
  on-device models / declarative rules / schemas / tools
  signed AI Core packages and public manifests
  ai-vX.Y.Z releases
```

- اپلیکیشن از مخزن عمومی AI Core manifest و Release assets را بدون credential دریافت می‌کند.
- مخزن خصوصی Application در مرحله شخصی، به‌روزرسانی ناشناس ندارد؛ دریافت APK با نشست مجاز GitHub و نصب دستی انجام می‌شود.
- با Public شدن مخزن Application، قابلیت in-app update ناشناس قابل فعال‌سازی است.
- هیچ Personal AI Profile، متن SMS، شماره تلفن، فایل Backup یا گزارش شامل محتوای پیام نباید وارد مخزن عمومی AI Core شود.
- داده آموزشی قابل انتشار باید synthetic یا دارای مجوز/رضایت معتبر و ناشناس‌سازی قابل دفاع باشد.
- توزیع آپدیت AI Core در v1 صرفاً از GitHub انجام می‌شود؛ این تصمیم مالک است و در Risk Register سند 04 به‌صورت ریسک پذیرفته‌شده ثبت شده است.

## حالت‌های حفاظت AI

- **Advisory Mode (پیش‌فرض v1):** تمام تحلیل‌ها اجرا می‌شوند — دسته‌بندی، هشدارها، reason codeها و صفحه «چرا مشکوک است؟» فعال‌اند؛ اما هیچ قرنطینه خودکاری وجود ندارد. قرنطینه فقط با اقدام صریح کاربر («اسپم است») و در سطح همان پیام انجام می‌شود.
- **Protective Mode:** فقط زمانی فعال می‌شود که یک release از AI Core با عبور از گیت precision (سند 02، بخش 5.4) «واجد شرایط» اعلام شود **و** کاربر آن را در تنظیمات روشن کند. در این حالت قرنطینه خودکار طبق سیاست تصمیم و تمام safety gateهای سند 02 بخش 8.3 اجرا می‌شود.
- ارتقا از Advisory به Protective از طریق آپدیت AI Core و بدون آپدیت APK ممکن است؛ کاربر همیشه می‌تواند به Advisory برگردد.

## اصول غیرقابل‌نقض محصول

1. **Offline-first:** قابلیت‌های پیام‌رسانی و تشخیص پایه باید بدون اینترنت کار کنند.
2. **No message upload:** متن SMS/MMS، شماره مخاطبان، محتوای بکاپ و Personal AI Profile به سرور ارسال نمی‌شوند.
3. **No cloud account:** حساب کاربری یا فضای ابری اختصاصی وجود ندارد.
4. **No RCS in v1:** هیچ وابستگی یا وعده‌ای درباره RCS در نسخه اول داده نمی‌شود.
5. **No destructive spam handling:** قرنطینه و علامت‌گذاری reputation نباید پیام اصلی را از Android Telephony Provider حذف کنند.
6. **Fail-open دریافت / fail-closed عملیات مخرب:** خرابی یا unavailable بودن DB محلی نباید دریافت SMS را متوقف کند. برنامه باید ابتدا پیام را مستقل از Room در Telephony Provider ثبت کند، برای اعلان متناسب با تنظیمات سیستم/کاربر اقدام کند و verdict مؤثر را `Unknown` قرار دهد؛ در این مسیر AI، FTS، قرنطینه و نوشتن metadata وابسته به DB اجرا نمی‌شوند. در مقابل، هر عملیات مخرب یا حذف پیام از Provider فقط با DB سالم و integrity تأییدشده مجاز است؛ ساخت DB خالی یا fallback plaintext ممنوع است.
7. **Message-level decisions:** تصمیم قرنطینه برای هر پیام مستقل است؛ reputation فرستنده به‌تنهایی نباید همه پیام‌های یک شناسه را پنهان کند.
8. **OTP safety gate:** Guard قانون‌محور Banking/OTP را بر اساس OTP pattern/context یا sender+template معتبر فعال می‌کند؛ درخواست مشکوک USSD/تماس/اشتراک OTP حتی بدون URL هشدار می‌گیرد و پیام محافظت‌شده در Inbox می‌ماند.
9. **No untrusted executable updates:** AI Core فقط مدل، داده و قوانین declarative است؛ نباید DEX، APK، اسکریپت یا کد اجرایی قابل دانلود باشد.
10. **No embedded GitHub credentials:** هیچ PAT، رمز یا کلید خصوصی در APK قرار نمی‌گیرد.
11. **User-visible simplicity:** فقط دو شماره نسخه به کاربر نشان داده می‌شود: Application و AI Core. شماره نسخه داخلی schemaها و قالب داده برای توسعه و سازگاری است و در UI نمایش داده نمی‌شود.
12. **No false promises:** موفقیت ارسال SMS با تحویل قطعی یکی نیست؛ وضعیت Delivered فقط در صورت دریافت گزارش معتبر اپراتور/شبکه اعلام می‌شود.

## Errata 1.3.1

- **اصلاح API سیم‌کارت (سند 01، بخش 6.5):** `SmsManager.createForSubscriptionId` در Android SDK وجود ندارد (نام متد اشتباهاً در Patch 1.3.0 وارد شد). مسیر صحیح: `getSmsManagerForSubscriptionId(subId)` فقط در API 31+؛ در API 30 API عمومی انتخاب سیم‌کارت وجود ندارد و ارسال از سیم پیش‌فرض دستگاه با `SmsManager.getDefault()` (deprecated از API 31) انجام می‌شود. کد M0 (`SmsSender.kt`) مطابق همین اصلاح شد.

## Patch 1.3.0

این نسخه خروجی بازبینی کامل v1.2.1 است و تغییرات زیر را اعمال می‌کند:

- **تقویم جلالی** از «تصمیم باز» به تصمیم قطعی تبدیل شد: پیش‌فرض نمایش فارسی جلالی با گزینه میلادی؛ ذخیره‌سازی UTC epoch.
- **حالت‌های حفاظت Advisory/Protective** تعریف شدند تا ریسک «منتشرشدن v1 با قرنطینه خاموش» به یک تصمیم محصولی صریح و طراحی‌شده تبدیل شود؛ v1 با Advisory و rules-complete قابل انتشار است.
- **دامنه تحلیل MMS** صریح شد: متن MMS فقط از Fast Rule Engine عبور می‌کند؛ ML و قرنطینه خودکار MMS خارج از v1.
- **مسدودسازی سیستمی** بر اساس `BlockedNumberContract` درون‌برنامه‌ای بازطراحی شد (اپ پیش‌فرض SMS به آن دسترسی دارد)؛ همچنان فقط با تأیید صریح کاربر.
- **سازگاری پلتفرم:** الزام 16KB page size برای کتابخانه‌های native (SQLCipher، LiteRT، پیاده‌سازی Argon2id)، edge-to-edge با مدیریت WindowInsets، predictive back و SplashScreen استاندارد به سند 01 اضافه شد.
- **FTS** به‌صورت «ایندکس مشتق و rebuildable» تعریف شد (نه منبع حقیقت) و **تجربه indexing اولیه** (پیشرفت، لغو، ادامه، صندوق ورودی بزرگ) مشخص شد.
- **بازسازی multipart SMS** با ارجاع صریح به UDH (شماره مرجع، تعداد و ایندکس اجزا) تعریف شد.
- **API سیم‌کارت** اصلاح شد: `getSmsManagerForSubscriptionId` (API 31+) و `createForSubscriptionId` (API 30)؛ عبارت مبهم «مسیر سازگار APIهای قبل» حذف شد.
- **برچسب سفارشی سیم‌کارت** اضافه شد تا بدون مجوز اضافه، تمایز سیم‌ها ممکن شود.
- **اعلان‌ها:** سرکوب اعلان گفتگوی باز، grouping اعلان چندگفتگو، سیاست lifecycle شورتکات‌ها و پیش‌فرض silent-visible برای Promotions (به‌جای خاموش) تعریف شد.
- **Restore:** معناشنسی Replace (مخرب، مشمول DB-health gate و snapshot پیش از حذف) و سیاست fallback برای MMS restore تعریف شد؛ ساختار فرمت بکاپ (chunked AEAD با AAD و version) مشخص شد.
- **فرمت امضای AI Core** تصمیم‌گیری شد: Ed25519 detached با key-id و rotation؛ نام‌گذاری فایل‌های امضا اصلاح شد.
- **Reputation engine** بازطراحی شد: شمارش بر اساس verdict پرریسک (مستقل از اجرای قرنطینه، تا در Advisory هم کار کند) با پنجره‌های burst و پایدار.
- **Calibrator** اصلاح شد: مدل سراسری بدون `delta_personal` آموزش می‌بیند؛ شخصی‌سازی به‌صورت offset کران‌دار پس از fusion اعمال می‌شود و safety gateها را override نمی‌کند.
- **Numeric budgets** (حجم APK/مدل، تأخیر اعلان، fast path، cold start) به سند 01 اضافه شد.
- **Crash/diagnostics محلی opt-in** با export دستی تعریف شد.
- **Voice search fallback** برای دستگاه‌های بدون سرویس تشخیص گفتار تعریف شد.
- **Undo/Delay Send** از محدوده v1 خارج شد (از plan حذف و به backlog موکول شد).
- **سند 04** بازسازی شد: M2 به M2a/M2b/M2c و M3 به M3a/M3b/M3c تفکیک شد؛ milestone ابزار داده/labeling اضافه شد؛ Accessibility، RTL و Performance از M4 به معیارهای خروج همان milestone منتقل شدند؛ **Risk Register** اضافه شد.
- خطای ترتیب Change Log سند 01 اصلاح شد.

## تغییرات نسخه 1.2.1 نسبت به 1.2

- تفکیک صریح `fail-open` برای دریافت پیام از `fail-closed` برای عملیات مخرب: در صورت DB unhealthy، SMS همچنان در Telephony Provider درج می‌شود، برای اعلان مستقل از DB اقدام می‌شود و verdict مؤثر `Unknown` است؛ هیچ AI/قرنطینه/metadata write وابسته به DB انجام نمی‌شود.
- افزودن الزام reconciliation پس از بازیابی DB و تست دریافت در وضعیت Keystore unavailable، key loss و DB corruption؛ دریافت SMS به سلامت Room وابسته نیست.
- محدودکردن مسیر in-app APK updater و بررسی manifest/hash/signature به زمانی که `PAKAT-App` عمداً Public شده باشد؛ در دوره Private نصب APK همچنان دستی و از طریق GitHub احراز هویت‌شده است.
- افزودن تصمیم باز درباره license مستقل پروژه، کد، مدل، داده و وابستگی‌های هر دو repository.
- افزودن `04-IMPLEMENTATION-PLAN.md` با milestoneهای M0 تا M4 و معیار خروج قابل آزمون؛ M0 دروازه مسدودکننده Default SMS Role است.

## تغییرات نسخه 1.2 نسبت به نسخه 1.1

- افزودن رمزنگاری محلی SQLCipher برای Room/FTS/Trash و حفاظت کلید با Android Keystore؛ تعریف Key Loss، threat model شامل FBE و قانون «اگر DB باز نشد، حذف از Provider ممنوع».
- حذف Preview/Read-only مبتنی بر Provider پیش از دریافت Default SMS role؛ پیش از Role فقط صفحه توضیحی نمایش داده می‌شود.
- حذف `REQUEST_INSTALL_PACKAGES` و اصلاح توضیح `INTERNET` برای دوره Private؛ اینترنت در این مرحله برای AI Core عمومی است.
- تعریف عملیاتی OTP Guard و هشدار مستقل از URL برای دستورهای USSD و درخواست تماس/اشتراک OTP؛ افزودن تست جعل Sender ID و template mismatch.
- جایگزینی اصطلاح قبلی App Block در UI با «علامت‌گذاری فرستنده به‌عنوان مزاحم» و تصریح اینکه این علامت به معنی مسدودسازی/پنهان‌سازی نیست.
- اصلاح محدوده Android به Android 11+؛ حفظ مسیر سازگار APIهای پیش از `createForSubscriptionId` برای API 30 (در 1.3.0 بازنویسی شد).
- تیره‌تر کردن Accentهای هفت palette و تعیین `onPrimary = #FFFFFF` با نسبت AA برای تمام رنگ‌ها.

## تغییرات نسخه 1.1 نسبت به نسخه پایه

- تفکیک repositoryها: `PAKAT-App` خصوصی و `PAKAT-AI-Core` عمومی از ابتدا.
- اصلاح مسیر به‌روزرسانی APK در دوره خصوصی؛ دانلود دستی احراز هویت‌شده، بدون PAT داخل برنامه.
- اصلاح رفتار reaction: بومی و محلی به‌صورت پیش‌فرض؛ ارسال Tapback-compatible SMS اختیاری و خاموش.
- افزودن MessagingStyle، Person، Conversation Shortcuts، RemoteInput، quick reply، mark-as-read و سازگاری Android Auto/Wear OS.
- افزودن voice search و location filter مبتنی بر متن پیام، بدون مجوز موقعیت مکانی.
- افزودن مسیر سریع دریافت و اعلان OTP پیش از ML سنگین.
- اصلاح مدل ریسک با `P_category`، `P_ml_risk` و `P_final` کالیبره‌شده و تعریف روشن calibrator.
- اصلاح Personal AI Profile با feature schema مستقل از tokenizer و الگوریتم یادگیری شخصی محلی.
- اصلاح sender reputation و قرنطینه در سطح پیام؛ حفاظت قطعی Banking/OTP و رفتار mixed-sender.
- اصلاح visibility قرنطینه در Classic و کنترل WCAG AA برای تمام paletteها.
- افزودن کنترل export دستی/redacted برای گزارش false positive بدون upload خودکار.

## موارد باز پیش از شروع پیاده‌سازی

این موارد مانع تثبیت تصمیم‌های محصول نیستند، اما باید در milestone مربوط و پیش از Release مرتبط نهایی شوند:

1. نام مالک/namespace واقعی دو repository و `applicationId` نهایی.
2. Hilt یا Koin.
3. فونت فارسی و license آن.
4. **لایسنس خود پروژه** برای `PAKAT-App` و `PAKAT-AI-Core` به‌صورت مستقل؛ بررسی سازگاری مجوز کد، مدل، داده آموزشی، فونت و وابستگی‌های third-party پیش از انتشار.
5. کلید امضای APK و AI Core: الگوریتم امضای AI Core (Ed25519) تعیین شده است؛ روش تولید، پشتیبان آفلاین امن و فرآیند عملیاتی rotation باقی می‌ماند.
6. انتخاب مدل پایه، tokenizer و dataset با مجوز روشن و benchmark واقعی.
7. آستانه‌های AI و reputation پس از calibration روی مجموعه داده مستقل.
8. پارامترهای نهایی KDF (Argon2id) و اندازه chunk بکاپ پس از benchmark روی دستگاه پایه؛ ساختار فرمت در سند 01 بخش 12.3 تعریف شده است.
9. retention قرنطینه و Trash.
10. سیاست دقیق Group SMS/MMS روی OEMهای مختلف.
11. سیاست پیش‌فرض export CSV/JSON (محتوا یا metadata-only).
12. مقدار نهایی سقف offset شخصی‌سازی (`D_max`) پس از نمونه‌سازی الگوریتم یادگیری شخصی.

## منابع فنی اصلی

- [PAKAT reference project — GheychiApp](https://github.com/MahdiyarGHD/GheychiApp)
- [Android Telephony API — default SMS application](https://developer.android.com/reference/android/provider/Telephony)
- [Android RoleManager](https://developer.android.com/reference/android/app/role/RoleManager)
- [Android SMS Manager](https://developer.android.com/reference/android/telephony/SmsManager)
- [BlockedNumberContract](https://developer.android.com/reference/android/provider/BlockedNumberContract)
- [Android MessagingStyle](https://developer.android.com/develop/ui/views/notifications/conversations)
- [Android notifications](https://developer.android.com/develop/ui/views/notifications)
- [Android Auto messaging notifications](https://developer.android.com/training/cars/communication/notification-messaging)
- [Support 16 KB page sizes](https://developer.android.com/guide/practices/page-sizes)
- [Edge-to-edge enforcement](https://developer.android.com/develop/ui/views/layout/edge-to-edge)
- [Predictive back](https://developer.android.com/develop/ui/views/touch-and-input/gestures/predictive-back)
- [Splash Screen](https://developer.android.com/develop/ui/views/launch/splash-screen)
- [GitHub REST API — Releases and release assets](https://docs.github.com/en/rest/releases)
- [Android 17 behavior changes](https://developer.android.com/about/versions/17/behavior-changes-17)
- [Android exact alarms](https://developer.android.com/develop/background-work/services/alarms)
- [LiteRT for Android](https://developers.google.com/edge/litert/android)

---

**این اسناد مشخصات مبنای توسعه‌اند، نه ادعای آماده‌بودن یا تست‌شدن کد. هر تغییر در تصمیم‌های تأییدشده باید در نسخه بعدی Change Log مستند شود.**
