# PAKAT — Implementation Plan


> **وضعیت زندهٔ پروژه:** وضعیت اجرایی هر milestone (پیاده‌سازی‌شده / دارای تست / تأییدشده روی دستگاه) در `docs/STATUS.md` نگه‌داری می‌شود و منبع معتبر وضعیت است؛ این سند نقشه و معیارهای خروج را تعریف می‌کند.
**نام محصول:** پاکت (PAKAT)  
**سند:** نقشه اجرایی، Risk Register و معیارهای پذیرش  
**نسخه سند:** 1.3.0  
**مبنای الزامات:** `01-APPLICATION-SPEC.md`، `02-AI-CORE-SPEC.md`، `03-UI-UX-SPEC.md`  
**ترتیب اجرا:** M0 → M1 → M2a → M2b → M2c → M3a → M3b → M3c → M4

---

## 1. قواعد اجرای milestoneها

- Milestoneها به‌ترتیب اجرا می‌شوند؛ هیچ قابلیت وابسته به Telephony Provider پیش از عبور M0 وارد توسعهٔ محصولی نمی‌شود. کارهای مستقل مثل ساخت Design System یا نمونهٔ بصری می‌توانند جداگانه پیش بروند، اما نباید دسترسی Provider را مفروض بگیرند.
- هر milestone باید PRهای کوچک، CI سبز، تست خودکار و گزارش پذیرش داشته باشد. خروج از milestone بر اساس معیارهای این سند است، نه صرفاً تکمیل ظاهری UI.
- هیچ مرحله‌ای مجاز نیست `fail-open` دریافت را با `fail-closed` عملیات مخرب اشتباه بگیرد: خرابی Room نباید دریافت SMS را متوقف کند؛ ولی در همان وضعیت حذف یا mutation مخرب Provider ممنوع است.
- **Accessibility، RTL و Performance به M4 موکول نمی‌شوند:** هر milestone باید معیار خروج خودش را برای صفحات جدید داشته باشد — RTL/LTR درست، touch targetها، TalkBack smoke test و font scale برای صفحات همان مرحله، و بنچمارک سبک CI برای رگرسیون عملکرد.
- بودجه‌های عددی سند 01 بخش 16.1 برای همه milestoneهای پس از M1 الزام‌آور است.
- مقادیر حساس واقعی (SMS، OTP، شماره تلفن و مخاطبان) در fixtureهای عمومی، CI عمومی یا repository عمومی قرار نمی‌گیرند. تست‌ها از داده synthetic یا داده محلیِ رضایت‌مندانه و redacted استفاده می‌کنند.
- هر تغییر در تصمیم‌های مصوب باید با ADR و Change Log در نسخه بعدی مشخصات ثبت شود.

## 2. نقشه milestoneها

| Milestone | عنوان | خروجی اصلی | شرط عبور |
|---|---|---|---|
| **M0** | **Default SMS Role Release Gate** | اثبات عملی نصب، گرفتن نقش Default SMS و کارکرد پایهٔ Provider روی گوشی واقعی | تمام معیارهای M0 پاس شوند؛ در غیر این صورت توسعهٔ قابلیت‌های Provider-dependent متوقف می‌ماند |
| **M1** | زیرساخت امن و پیام‌رسانی پایه | اسکلت اپ، DB رمزنگاری‌شده، SMS send/receive، مسیر DB unhealthy، اعلان‌های پایه و SIM foundation | دریافت/ارسال پایدار، تست جداسازی fail-open/fail-closed و سازگاری پلتفرم (16KB، edge-to-edge) پاس شود |
| **M2a** | MMS، گروه‌ها و تجربه سیم‌کارت | MMS کامل، Group messaging، SIM UX کامل، برچسب سفارشی سیم، System Block | سناریوهای End-to-End SMS/MMS روی OEMها و رفتار حذف/تعویض سیم پاس شود |
| **M2b** | مدیریت گفتگو و سازمان‌دهی | سه Inbox layout، Archive/Pin/Mute، پوشه‌ها، Trash، واکنش‌ها، عملیات گروهی | حفظ state پس از process death و gating تمام عملیات destructive پاس شود |
| **M2c** | جست‌وجو، مخاطبان و اعلان‌های پیشرفته | FTS رمزنگاری‌شده + indexing اولیه، جست‌وجو و فیلترها، Contacts، کنترل اعلان، ارسال زمان‌بندی‌شده | ایندکس‌سازی صندوق بزرگ، suppression/grouping اعلان و scheduled در شرایط مرزی پاس شود |
| **M3a** | Rule Engine، OTP Guard و حالت Advisory | Fast Rules، هشدارهای USSD/تماس/OTP، reputation، قرنطینه دستی، انتشار و آپدیتر AI Core امضاشده | تست امنیتی بسته AI و کل باتری OTP پاس شود؛ **v1 از نظر AI همینجا کامل است (حالت Advisory)** |
| **M3b** | مدل ML، داده و calibration | pipeline داده/labeling، آموزش و benchmark مدل، calibrator سراسری، Personal AI Profile و offset مقید | گیت ارزیابی precision (≥98% با CI) با داده مستقل ممیزی شود |
| **M3c** | حالت Protective و قرنطینه خودکار | فعال‌سازی قرنطینه خودکار پشت واجد‌شرایط‌بودن manifest + رضایت کاربر | تمام safety gateها و رفتار mixed-sender در حالت Protective پاس شود |
| **M4** | تکمیل محصول و Release Readiness | بکاپ/restore، تنظیمات نهایی، accessibility کامل، performance، localization، بسته انتشار | ماتریس نهایی دستگاه، regression، امنیت، backup/restore و release checks پاس شوند |

**استراتژی انتشار v1:** نسخه اول قابل انتشار پس از **M3a** با حالت Advisory است — یعنی قابلیت ضداسپم مبتنی بر قوانین (لغو۱۱، دامنه فیشینگ، الگوی جایزه، هشدار USSD/تماس/OTP) از روز اول فعال است، بدون ریسک قرنطینه خودکار پیش از تأیید گیت دقت. M3b و M3c بعداً و از طریق release عمومی AI Core (بدون APK جدید) قابلیت Protective را فعال می‌کنند. اگر گیت precision در زمان‌بندی اولیه پاس نشود، انتشار v1 به تأخیر نمی‌افتد.

## M0 — Default SMS Role Release Gate (مسدودکننده)

**هدف:** قبل از ساخت محصول وابسته به پیامک، روی گوشی واقعی ثابت شود که PAKAT پس از نصب سایدلودشده می‌تواند نقش Default SMS را بگیرد و مسیر الزامی Android Telephony را اجرا کند.

### محدوده کار

1. ساخت یک APK حداقلی با package/applicationId موقتِ قابل تعویض تا زمان تصمیم نهایی؛ تنظیم `minSdk 30` و manifest لازم برای SMS/MMS؛ build باید با کتابخانه‌های native سازگار 16KB page size تهیه شود.
2. پیش از Role فقط صفحهٔ توضیحی و CTA برای درخواست `RoleManager.ROLE_SMS` نمایش داده شود. هیچ `ContentResolver` query/read یا پیش‌نمایش پیام قبل از اعطای Role انجام نشود.
3. درخواست نقش از مسیر رسمی RoleManager؛ ثبت stateهای Granted، Denied، Later و Revoked.
4. اعتبارسنجی manifest: `SMS_DELIVER` و `WAP_PUSH_DELIVER` receiverها با permissionهای محافظتی درست و activityهای `SENDTO` با schemeهای لازم.
5. پس از اعطای Role، بررسی مجوزهای واقعی runtime و قابلیت read/write در Telephony Provider؛ وجود مجوز در Manifest به‌تنهایی موفقیت تلقی نشود.
6. اجرای یک سناریوی واقعی SMS دریافتی و یک SMS ارسالی از سیم‌کارت فعال؛ تأیید دریافت broadcast، درج/خواندن Provider و callback ارسال.
7. بررسی revoke/transfer نقش: وقتی PAKAT دیگر Default نیست، مسیرهای نوشتن Provider و affordanceهای نامجاز متوقف شوند.

### معیار خروج M0 — همه موارد اجباری‌اند

- [ ] نصب clean و sideload APK روی حداقل یک گوشی واقعی Android 11 / API 30 موفق باشد.
- [ ] نصب و اجرای آزمایشی روی یک نسخه جدید Android از محدوده پشتیبانی (ترجیحاً API 37) و حداقل یک پیاده‌سازی OEM دیگر انجام شود.
- [ ] APK روی حداقل یک دستگاه/emulator اعمال‌کننده 16KB page size (Android 15+) نصب و اجرا شود.
- [ ] قبل از Role، فقط صفحه توضیحی دیده شود؛ با instrumentation/spy ثابت شود هیچ query به SMS/MMS Provider رخ نداده است.
- [ ] کاربر بتواند از system role picker، PAKAT را Default SMS کند و برنامه وضعیت را از `RoleManager` راستی‌آزمایی کند.
- [ ] پس از Role، یک SMS واقعی دریافت و در Telephony Provider ثبت و از آن خوانده شود؛ receiver و permissions دقیقاً مطابق قرارداد Android باشند.
- [ ] یک SMS واقعی ارسال شود و نتیجهٔ sent callback ثبت شود؛ ادعای Delivered فقط با گزارش معتبر شبکه مجاز باشد.
- [ ] رد Role، لغو Role، تغییر Default به اپ دیگر و بازگشت Role تست شوند؛ هیچ رفتار غیرمجاز Provider باقی نماند.
- [ ] رفتار READ_SMS/RECEIVE_SMS روی APK سایدلودشده و allowlisting مربوط به hard-restricted permissions روی دستگاه واقعی تأیید شود.
- [ ] نتیجه با مدل دستگاه، نسخه Android، build fingerprint، مجوزهای اعطاشده، ویدئو/لاگ redacted و checklist امضاشده ثبت شود.

**Gate:** تا وقتی همه موارد پاس نشده‌اند، M1 برای UI/Domain مستقل می‌تواند اسکلت‌سازی کند، اما پیاده‌سازی Inbox، Conversation، sync یا هر قابلیت متکی به Provider وارد مسیر اصلی نشود.

---

## M1 — زیرساخت امن و پیام‌رسانی پایه

**هدف:** ساخت پایهٔ قابل اتکا برای ذخیره پیام، رمزنگاری metadata و ادامهٔ دریافت حتی هنگام خرابی DB محلی.

### محدوده کار

1. ایجاد Gradle multi-module و معماری Kotlin/Compose، Clean Architecture، DI و CI اولیه؛ تصمیم Hilt/Koin با ADR ثبت شود.
2. پیاده‌سازی abstraction برای `Telephony Provider`، role/permission state و repositoryهای پیام؛ Provider مرجع پیام‌های فعال بماند.
3. پیاده‌سازی SQLCipher + Room، کلید تصادفی DB، wrapper در Android Keystore، CE/no-backup storage، integrity/schema validation و state machine سلامت DB.
4. پیاده‌سازی مسیر Key Loss/Keystore unavailable/DB corruption/migration failure بدون reset خودکار، plaintext fallback یا حذف فایل ciphertext قدیمی.
5. SMS دریافت/ارسال، multipart reassembly مبتنی بر UDH (سند 01 بخش 6.1)، idempotency مستقل از Room (duplicate check محافظه‌کارانه روی ردیف‌های اخیر Provider)، sent/delivered/failure callbacks و بازیابی پس از process death.
6. پیاده‌سازی مسیر قطعی DB unhealthy هنگام دریافت: Provider-first insert مستقل از DB، اعلان مستقل از Room، verdict مؤثر `Unknown`، بدون AI/FTS/quarantine/metadata write و reconciliation بعد از recovery.
7. پیاده‌سازی اعلان پایهٔ MessagingStyle و channelهای ضروری؛ notification permission/privacy مطابق Android.
8. foundation چندسیم‌کارته: خواندن active subscriptionها، ثبت subscription/slot در صورت وجود و انتخاب SIM برای ارسال پایه.
9. foundation UI سازگار با edge-to-edge/WindowInsets و predictive back؛ SplashScreen استاندارد؛ RTL پایه برای صفحات موجود.
10. ثبت baseline عملکرد در CI (startup، paging سبک) برای دروازه Performance.

### معیار خروج M1

- [ ] SQLCipher/Room فقط در حالت `DB_HEALTHY` query/write عادی انجام دهد؛ تمام stateهای unhealthy قابل شبیه‌سازی و observable باشند.
- [ ] فایل DB، FTS، WAL/journal، Trash و فایل‌های جانبی در تست instrumentation حاوی متن پیام plaintext نباشند.
- [ ] در هرکدام از وضعیت‌های `DB_UNAVAILABLE`، `KEY_UNAVAILABLE`، key loss، integrity failure و migration failure، SMS واقعی/آزمایشی همچنان در Provider درج شود.
- [ ] در همان سناریو، اعلان مستقل از DB صادر/تلاش شود و پیام در UI با verdict مؤثر `Unknown` ظاهر شود؛ هیچ ML، Room write، FTS write یا quarantine اجرا نشود.
- [ ] پس از بازیابی DB، Provider scan/reconciliation metadata را idempotent بسازد و پیام duplicate تولید نکند؛ شکست enqueue در WorkManager نیز پیام را از دسترس خارج نکند.
- [ ] با DB unhealthy، Delete-to-Trash، Delete Forever، bulk delete و cleanup بدون هیچ side effect روی Provider مسدود باشند.
- [ ] با DB healthy، مسیر Trash فقط پس از encrypted snapshot commit + read-back + integrity success اجازه حذف Provider داشته باشد.
- [ ] SMS تک‌بخشی، چندبخشی فارسی و انگلیسی (با UDH و بدون UDH)، SMS بلند و callbackهای ارسال روی دستگاه واقعی پاس شوند.
- [ ] process kill، reboot و broadcast retry باعث از دست‌رفتن پیام یا duplicate همان PDU نشوند؛ دو SMS مستقل با متن/فرستنده یکسان در فاصله کوتاه نیز نباید به‌اشتباه یکی تلقی شوند.
- [ ] build روی دستگاه/emulator اعمال‌کننده 16KB page size نصب شود و باز/بسته شدن DB سالم باشد.
- [ ] صفحات پایه در edge-to-edge با keyboard/gesture nav بدون overlap رندر شوند؛ predictive back کار کند.
- [ ] TalkBack smoke test و RTL/LTR روی صفحات پایه پاس شود.
- [ ] رگرسیون بیش از 10% نسبت به baseline عملکردی ثبت‌شده در CI مانع merge باشد.

---

## M2a — MMS، گروه‌ها و تجربه سیم‌کارت

**هدف:** تکمیل لایه پیام‌رسانی سخت (MMS و گروه‌ها) و تجربه کامل چندسیم‌کارته، جدا از سازمان‌دهی گفتگوها تا ریسک OEM/اپراتور زودهنگام و ایزوله تست شود.

### محدوده کار

1. MMS، attachmentها، Group SMS/MMS، دریافت/ارسال چندقسمتی و خطاهای APN/Carrier با رعایت محدودیت اپراتور (سند 01 بخش 6.3 و 6.4).
2. تکمیل SIM UX: SIM پیش‌فرض، انتخاب برای پیام جدید، remember SIM per conversation، نمایش SIM دریافت/ارسال، تغییر قبل ارسال و هشدار حذف subscription (سند 01 بخش 6.5).
3. برچسب سفارشی سیم‌کارت: تنظیم، ذخیره در `SimLabel`، نمایش در همه UIها و رفتار پس از تعویض/حذف.
4. System Block درون‌برنامه‌ای با `BlockedNumberContract`: تأیید صریح، فهرست فرستندگان مسدود، Unblock، رفتار هنگام از دست رفتن نقش (سند 01 بخش 7.5).
5. پیوست‌های MMS در Trash با رمزنگاری AEAD مطابق سند 01 بخش 4.1.1.

### معیار خروج M2a

- [ ] تست End-to-End برای SMS/MMS یک‌به‌یک و گروهی روی حداقل دو OEM و سناریوهای شکست carrier/APN پاس شود.
- [ ] dual-SIM روی دستگاه واقعی: انتخاب، یادآوری SIM مکالمه، رفتار حذف SIM و ارسال MMS با SIMهای مختلف تست شود.
- [ ] برچسب سفارشی SIM در گفتگو، اعلان، composer و تنظیمات نمایش شود و با تعویض سیم‌کارت رفتار تعریف‌شده داشته باشد.
- [ ] System Block فقط با تأیید صریح اعمال شود؛ اثر سیستمی آن روی دستگاه واقعی تأیید و Unblock درون‌برنامه‌ای کار کند؛ هیچ مسیر خودکار مسدودسازی وجود نداشته باشد.
- [ ] متن MMS از Fast Rule Engine عبور کند (وقتی در M3a فعال شد) — برای این milestone کافی است مسیر داده MMS برای Rule Engine آماده باشد.
- [ ] عملیات مخاطب، دادهٔ Android Contacts را create/edit/delete نکند.

---

## M2b — مدیریت گفتگو و سازمان‌دهی

**هدف:** تکمیل تجربه مدیریت گفتگو بدون وابستگی به AI.

### محدوده کار

1. سه Inbox mode: Classic (پیش‌فرض)، Categorized و Combined؛ Archive، Pin، Mute، Drafts و bulk actions (سند 01 بخش 7.1 و 7.2).
2. پوشه‌های custom و smart.
3. Trash، restore، Delete Forever و پاک‌سازی retention؛ همه عملیات destructive به DB health gate مقید باشند (سند 01 بخش 7.4).
4. Reaction محلی native و اختیاری‌کردن ارسال Tapback-compatible SMS با setting خاموش به‌صورت پیش‌فرض.

### معیار خروج M2b

- [ ] Classic/Categorized/Combined، folders، archive، pin، mute، drafts و bulk operations با وضعیت Provider پس از process death سازگار باشند.
- [ ] تغییر layout هیچ state‌ای را خراب نکند؛ حالت خالی/پر قرنطینه در Classic قابل مشاهده باشد (شمارنده برای حالت Advisory هم کار کند).
- [ ] Trash restore، حذف دائمی و retention با DB سالم/ناسالم تست شوند؛ در DB unhealthy هیچ پیام Provider حذف نشود.
- [ ] reaction محلی پس از restart حفظ شود؛ ارسال reaction متنی فقط با setting روشن انجام شود و ادعای universal compatibility نداشته باشد.
- [ ] هر عملیات destructive در این milestone (bulk delete، delete forever) pre-flight DB health check داشته باشد.
- [ ] صفحات جدید این milestone معیار RTL/TalkBack/touch target خودش را پاس کند.

---

## M2c — جست‌وجو، مخاطبان و اعلان‌های پیشرفته

**هدف:** تکمیل قابلیت‌های سازمان‌دهی و اتصال به کاربر: جست‌وجو، مخاطبان، اعلان‌های کامل و ارسال زمان‌بندی‌شده.

### محدوده کار

1. Room FTS درون DB رمزنگاری‌شده + تجربه indexing اولیه: پس‌زمینه، پیشرفت، لغو، ادامه و incremental (سند 01 بخش 8).
2. Global Search و In-chat Search با فیلترهای کامل، نرمال‌سازی فارسی/ارقام، voice search با fallback دستگاه بدون سرویس و location filter مبتنی بر متن بدون مجوز GPS.
3. Contacts read-only و لایه پروفایل اختصاصی PAKAT: alias، چند شماره، favorite، category، trusted state و notification preference (سند 01 بخش 10).
4. Notification controls per category/conversation، lock-screen privacy، inline reply، mark read، quick reply، conversation shortcutها (با lifecycle سند 03 بخش 4.3)، سرکوب اعلان گفتگوی باز و grouping اعلان چندگفتگو (سند 01 بخش 11).
5. Scheduled send با AlarmManager/WorkManager، رفتار reboot/timezone/role-loss/SIM حذف‌شده (سند 01 بخش 9).
6. OTP text extraction/copy action به‌صورت قابلیت متنی بدون verdict هوشمند؛ قواعد امنیتی/تشخیص هوشمند در M3a.
7. تقویم جلالی/میلادی در تمام نمایش‌های تاریخ (سند 03 بخش 2).

### معیار خروج M2c

- [ ] FTS در DB رمزنگاری‌شده باشد؛ جست‌وجو پس از rebuild/recovery سازگار و هیچ index plaintext ایجاد نشود.
- [ ] ساخت ایندکس اولیه روی صندوق بزرگ آزمایشی (هدف ۵۰k پیام): پیشرفت نمایش داده شود، لغو و ادامه بدون duplicate کار کند، ANR/freeze رخ ندهد.
- [ ] جست‌وجو با ارقام فارسی/عربی/لاتین و نیم‌فاصله پاس شود؛ روی دستگاه بدون سرویس تشخیص گفتار، voice search غیرفعالِ توضیح‌دار باشد.
- [ ] notification privacy، inline reply، mark read، suppression گفتگوی باز، grouping و shortcutها روی نسخه‌های هدف تست شوند.
- [ ] scheduled send در reboot، تغییر timezone، از دست دادن نقش و حذف SIM رفتار تعریف‌شده داشته باشد.
- [ ] تاریخ‌ها در فارسی جلالی و در انگلیسی میلادی نمایش داده شوند؛ داده‌ها epoch بمانند.
- [ ] هیچ عملیات مخاطب، دادهٔ Android Contacts را create/edit/delete نکند.

---

## M3a — Rule Engine، OTP Guard و حالت Advisory (AI برای v1)

**هدف:** افزودن تحلیل قانون‌محور و کنترل‌های هشدار ضداسپم/فیشینگ بدون ML و بدون قرنطینه خودکار؛ این milestone نسخه AI قابل انتشار v1 را کامل می‌کند.

### محدوده کار

1. Fast Rule Engine فارسی/انگلیسی، text normalization، URL/domain signals، opt-out markers و rule evidence/reason codes (سند 02 بخش 3 و 4).
2. OTP Guard قانون‌محور شامل OTP context، sender+template، شماره تماس، USSD/MMI، درخواست افشای کد و sender ID mismatch/spoof test (سند 02 بخش 4.3).
3. اجرای Rule Engine روی متن MMS (فقط برچسب/هشدار، بدون ML و قرنطینه).
4. Sender Reputation با شمارش مبتنی بر verdict و پنجره‌های burst/sustained (سند 02 بخش 7).
5. حالت Advisory: برچسب، هشدار، دسته‌بندی و قرنطینه دستی پیام‌محور؛ صفحه «چرا مشکوک است؟» بر مبنای reason code/evidence؛ گزارش false positive قابل مرور و redaction دستی.
6. مخزن Public `PAKAT-AI-Core`: manifest امضاشده Ed25519 (detached، key-id)، hash، مدل/قوانین declarative، min app version، atomic staging، smoke test و rollback (سند 02 بخش 10 و 11).
7. AI Core updater با Wi-Fi Only پیش‌فرض، رضابت onboarding، update settings، changelog، progress، خطاها و نمایش AI Core version مستقل (سند 02 بخش 9).

### معیار خروج M3a

- [ ] تمام inference روی دستگاه انجام شود؛ تست شبکه نشان دهد متن SMS، شماره و Personal AI Profile به endpoint ارسال نمی‌شوند؛ هیچ درخواست شبکه‌ای پیش از رضابت onboarding وجود نداشته باشد.
- [ ] AI package هیچ DEX/APK/script/executable payload نداشته باشد؛ فقط قالب‌های مدل/داده/قانون مجاز load شوند.
- [ ] تست OTP شامل پیام معتبر، sender ناشناخته با OTP context، پیام تبلیغاتی از همان sender، Sender ID تقلیدی، template mismatch، URL مخرب، شماره تماس و USSD بدون URL باشد.
- [ ] Banking/OTP protected gate با argmax یا reputation قابل override نباشد؛ پیام مشکوک در Inbox با warning بماند.
- [ ] در حالت Advisory هیچ قرنطینه خودکاری رخ ندهد؛ قرنطینه دستی کاربر در سطح همان پیام کار کند و در feedback ثبت شود.
- [ ] شمارش reputation مستقل از قرنطینه باشد: در Advisory (بدون قرنطینه خودکار)، عبور از پنجره‌های burst/sustained پرچم ثبت کند.
- [ ] متن MMS با سیگنال‌های پرریسک فقط برچسب/هشدار بگیرد و در Inbox بماند.
- [ ] هیچ AI/DB failure باعث حذف، توقف دریافت یا quarantine پیش‌فرض پیام نشود؛ verdict مؤثر Unknown باشد.
- [ ] signature/hash/schema/min-app-version/rollback برای AI Core با package خراب، ناقص، قدیمی و tampered تست شود؛ فایل‌های امضا مطابق ساختار جدید (manifest.sig / digests.sha256) اعتبارسنجی شوند.
- [ ] هیچ داده شخصی یا SMS کاربر در repository عمومی، release asset یا training data ناخواسته وجود نداشته باشد.

---

## M3b — مدل ML، داده و calibration

**هدف:** ساخت قابلیت ML با پایه داده معتبر؛ خروجی این مرحله هنوز حالت را عوض نمی‌کند مگر گیت ارزیابی پاس شود.

### محدوده کار

1. **Pipeline داده و ابزار:** ابزار labeling با فرآیند review، ساخت dataset نسخه‌دار (synthetic + رضایت‌مندانه redacted)، evaluation harness قابل اجرا در CI و مستندسازی split بدون data leakage (سند 02 بخش 5.4).
2. انتخاب/آموزش مدل سبک (LiteRT)، benchmark روی دستگاه میان‌رده، quantization و model card.
3. آموزش calibrator سراسری (بدون delta_personal) روی داده validation مستقل با ارزیابی calibration در هر category و زیرگروه sender/locale.
4. Personal AI Profile: یادگیری آنلاین سبک (FTRL-Proximal روی n-gram های hash شده)، feature schema مستقل از tokenizer، export/import و مهاجرت نسخه‌دار.
5. Offset شخصی مقید (`delta_personal` با `D_max`) پس از fusion و تست عدم override گیت‌ها.
6. ارزیابی گیت precision ≥ 98% با حداقل ~۷۵۰ نمونه spam مستقل و گزارش CI؛ تولید بلوک `protection` در manifest از روی نتیجه واقعی ارزیابی.

### معیار خروج M3b

- [ ] pipeline داده/labeling/evaluation قابل تکرار در CI باشد و نتیجه ارزیابی هر run نسخه‌دار ثبت شود.
- [ ] گزارش مدل شامل precision/recall/F1 هر دسته، confusion matrix و calibration باشد؛ split بدون leakage مستند شود.
- [ ] بودجه‌ها: مدل ≤ 10MB؛ fast path p95 ≤ 50ms؛ ML p95 ≤ 300ms روی دستگاه میان‌رده.
- [ ] feedback کاربر فقط offset مقید را تغییر دهد؛ `|delta_personal| ≤ D_max` در تمام تست‌ها برقرار بماند و hard exemption مربوط به Banking/OTP با هیچ deltaای دور زده نشود.
- [ ] آپدیت AI Core پروفایل شخصی را reset نکند؛ migration ناموفق profile قبلی را حفظ کند.
- [ ] اگر گیت precision پاس شد: manifest با `protection.eligible=true` و بلوک ارزیابی منتشر شود؛ در غیر این صورت `eligible=false` بماند و ادامه بدون تغییر حالت برنامه باشد.

---

## M3c — حالت Protective و قرنطینه خودکار

**هدف:** فعال‌سازی قرنطینه خودکار فقط پشت واجد‌شرایط‌بودن manifest و رضایت کاربر.

### محدوده کار

1. فعال‌سازی حالت Protective در UI فقط با `protection.eligible=true` در AI Core فعال + toggle کاربر (سند 02 بخش 1.1).
2. قرنطینه خودکار پیام‌محور با تمام safety gateهای سند 02 بخش 8.3.
3. رفتار mixed-sender، OTP exemption، unread reconciliation و شمارنده‌های جداگانه در حالت Protective.
4. مسیر بازگشت از Protective به Advisory و رفتار rollback نسخه AI Core.
5. آمار/داشبورد محلی حالت Protective (قرنطینه‌شده، release شده، false positive گزارش‌شده).

### معیار خروج M3c

- [ ] در Protective، قرنطینه خودکار فقط با عبور همه gateها رخ دهد؛ پیام Banking/OTP حتی با risk بالا قرنطینه نشود.
- [ ] message-level quarantine برای mixed-sender ثابت شود؛ هیچ فرستنده‌ای به‌خاطر reputation به‌صورت blanket تمام پیام‌هایش را از Inbox پنهان نکند.
- [ ] کاربر بتواند به Advisory برگردد و پیام‌های قرنطینه‌شده خودکار حفظ/مدیریت شوند.
- [ ] rollback به نسخه AI Core غیرمجاز (eligible=false) حالت را به Advisory برگرداند بدون از دست رفتن داده.
- [ ] regression کامل باتری OTP tests در حالت Protective پاس شود.

---

## M4 — تکمیل محصول و Release Readiness

**هدف:** آماده‌سازی نسخه قابل انتشار با بکاپ امن، تنظیمات کامل، طراحی نهایی، کیفیت و سازگاری دستگاه.

### محدوده کار

1. Backup محلی encrypted با انتخاب بخش‌ها، preview restore، merge/replace (با pre-replace backup و gating)، سیاست MMS restore best-effort و export/import جداگانه Personal AI Profile (سند 01 بخش 12).
2. تنظیمات کامل notification، privacy، theme، palettes (شامل dynamic)، language، calendar، inbox mode، AI Core update، protection mode و reaction sending.
3. نهایی‌سازی فارسی/انگلیسی، RTL/LTR، accessibility (باقی‌مانده‌ها)، contrast، font scaling، TalkBack و حالت‌های نمایش.
4. analytics محلی، spam statistics، retention و diagnostics بدون upload خودکار محتوای پیام.
5. کارایی، battery usage، memory, startup, large inbox paging، process death و error recovery؛ اندازه‌گیری و مستندسازی همه بودجه‌های سند 01 بخش 16.1.
6. Release workflow برای APK خصوصی با دانلود دستی؛ in-app APK updater فقط پس از Public شدن PAKAT-App فعال شود.
7. license review برای app، AI Core، مدل، dataset، فونت و تمام dependencyها؛ privacy notice، changelog و release notes.
8. تست نهایی روی ماتریس Android 11–17، OEMها، dual SIM، language، backup/restore و upgrade path.
9. بازبینی نهایی Risk Register و ثبت تصمیم صریح برای هر ریسک باز.

### معیار خروج M4

- [ ] backup رمزنگاری‌شده پس از export/import روی نصب تمیز، restore و merge/replace با صحت پیام‌ها و metadata اعتبارسنجی شود؛ chunk خراب رفتار تعریف‌شده داشته باشد.
- [ ] در Replace-restore: pre-replace backup ساخته و اعتبارسنجی شود؛ در DB unhealthy فاز حذف به‌کلی مسدود باشد؛ شکست midway گزارش و قابل ادامه باشد.
- [ ] MMS restore best-effort: شکست MMS باعث شکست SMS restore نشود؛ گزارش موارد ناموفق و خروجی رسانه کار کند.
- [ ] DB key loss و فقدان backup به UX صریح و بدون ادعای recovery ناممکن منجر شود؛ Provider messages دست‌نخورده بمانند.
- [ ] theme/light/dark/system، تمام paletteها (شامل dynamic) با WCAG AA، RTL/LTR، Persian/English، تقویم جلالی/میلادی و font scaling تست شوند.
- [ ] notification privacy، inline reply، OTP display و settings per conversation تست شوند.
- [ ] benchmarkهای performance و AI روی دستگاه میان‌رده هدف ثبت شوند؛ هیچ AI یا DB work روی Main Thread نباشد؛ بودجه‌های سند 01 بخش 16.1 محقق یا صریحاً بازنگری و مستند شوند.
- [ ] تست regression کامل دریافت/ارسال، DB unhealthy path، Trash، quarantine (Advisory و Protective)، SIM، MMS و restore پاس شود.
- [ ] SBOM/license notices، privacy notice، signing-key backup و change/release notes آماده باشند.
- [ ] هیچ P0/P1 باز، crash/ANR بحرانی یا سناریوی از دست‌رفتن پیام شناخته‌شده وجود نداشته باشد.
- [ ] برای release خصوصی، نصب/به‌روزرسانی دستی APK با امضای صحیح تست شود؛ قابلیت updater عمومی تا Public شدن مخزن خاموش بماند.
- [ ] Risk Register بازبینی شود و وضعیت هر ریسک (بسته/پذیرفته‌شده/فعال با mitigation) ثبت شود.

---

## 3. دروازه‌های سراسری کیفیت

- **Data safety gate:** هیچ خطای Room/SQLCipher نباید دریافت SMS یا Provider persistence را متوقف کند؛ همان خطا باید تمام عملیات destructive را متوقف کند.
- **No plaintext fallback gate:** هیچ DB، FTS، WAL، Trash یا cache متنی plaintext در فضای خصوصی برنامه ایجاد نشود.
- **Privacy gate:** هیچ محتوای SMS/شماره/OTP/Personal AI Profile به شبکه یا telemetry ارسال نشود؛ هیچ درخواست شبکه‌ای پیش از رضابت onboarding وجود نداشته باشد.
- **OTP safety gate:** پیام محافظت‌شده هرگز به‌صورت خودکار quarantine نشود؛ warning بر اساس evidence و بدون ادعای احراز قطعی sender باشد.
- **Update integrity gate:** هیچ AI Core package بدون signature/hash/schema validation و smoke test فعال نشود.
- **License gate:** مجوز تمام کد، مدل، داده و assetهای شخص ثالث پیش از انتشار بررسی و ثبت شود.
- **Platform compliance gate:** هر build باید با 16KB page size سازگار باشد؛ صفحات جدید باید edge-to-edge/insets و predictive back را در همان milestone پاس کنند.
- **Accessibility gate:** RTL/LTR، touch targetها، TalkBack و font scale برای صفحات جدید در همان milestone تست شوند، نه در M4.
- **Performance gate:** بنچمارک سبک CI از M1 برای startup و paging و از M3a برای fast path AI؛ رگرسیون بیش از 10% نسبت به baseline مانع merge است.

## 4. خروجی لازم از هر milestone

برای بسته‌شدن هر M، موارد زیر در PR یا release milestone ضمیمه شوند:

1. فهرست requirements و test IDs که پاس شده‌اند.
2. CI result، unit/instrumentation/UI test report و دستگاه/نسخه سیستم‌عامل تست‌شده.
3. گزارش known issues و تصمیم برای موارد باز.
4. اسکرین‌شات/ویدئو فقط برای UX؛ لاگ‌های فنی باید redacted و فاقد متن SMS/OTP/شماره واقعی باشند.
5. ADR برای هر انتخاب معماری جدید و Change Log برای تغییرات سند.
6. گزارش معیارهای Accessibility و Performance همان milestone (طبق دروازه‌های سراسری).

## 5. Risk Register

| # | ریسک | اثر | احتمال | راهبرد / تصمیم |
|---|---|---|---|---|
| R1 | پراکندگی رفتار MMS روی OEMها و اپراتورهای ایران | بالا | بالا | تست زودهنگام و ایزوله در M2a روی حداقل دو OEM با سیم‌کارت واقعی؛ مستندسازی استثناها؛ پیام خطای قابل فهم؛ جدا بودن M2a از بقیه milestoneها برای محدود کردن انفجار اسکوپ |
| R2 | در دسترس نبودن dataset فارسی باکیفیت کافی | بالا | بالا | راهبرد v1 با rules-complete (M3a/Advisory) قابل انتشار است؛ pipeline داده synthetic + ابزار labeling پیش‌نیاز M3b است؛ گیت precision بدون داده کافی پاس نمی‌شود و انتشار v1 به آن گره نمی‌خورد |
| R3 | ناسازگاری کتابخانه‌های native (SQLCipher/LiteRT/Argon2id) با 16KB page size | بالا | متوسط | بررسی نسخه‌ها از M0؛ تست روی دستگاه/emulator enforcing در M0 و M1؛ pin کردن نسخه‌های سازگار |
| R4 | دسترس‌پذیری GitHub برای دریافت آپدیت AI Core | متوسط | متوسط | **تصمیم مالک: توزیع صرفاً GitHub در v1؛ بدون mirror.** ریسک پذیرفته‌شده؛ بررسی دستی آپدیت همیشه ممکن است؛ در صورت بروز مشکل، نسخه نصب‌شده و Base Pack به کار خود ادامه می‌دهند |
| R5 | تک‌توسعه‌دهنده (bus factor) | بالا | — | مستندسازی ADR، CI سبز، اسناد همیشه به‌روز؛ معماری ماژولار؛ حداقل دانش ضمنی؛ این سند و خواهرانش خودِ mitigation هستند |
| R6 | Scope creep و بزرگ‌شدن v1 | بالا | بالا | معیار خروج هر milestone مبنای merge است؛ قابلیت‌های v1.1 (مثل Undo Send، پوشه‌های هوشمند پیشرفته، نمودارهای بیشتر) فقط پس از انتشار v1؛ حالت Advisory استراتژی کاهش ریسک AI است |
| R7 | رگرسیون عملکردی در صندوق‌های بزرگ | متوسط | متوسط | بودجه‌های عددی سند 01 بخش 16.1 + دروازه Performance از M1 + تست 50k پیام در M2c |
| R8 | از دست رفتن کلید DB توسط کاربر بدون بکاپ | متوسط | متوسط | UX صریح key-loss (سند 01 بخش 4.1.1)؛ یادآوری بکاپ در onboarding/settings؛ پیام‌های Provider دست‌نخورده می‌مانند |

هر ریسک در خروج M4 بازبینی و وضعیت نهایی (بسته/پذیرفته‌شده/فعال با mitigation) ثبت می‌شود.

---

## Change Log

- **1.3.0:** تفکیک M2 به M2a/M2b/M2c و M3 به M3a/M3b/M3c با معیار خروج مستقل هر زیر-milestone؛ تعریف استراتژی انتشار v1 پس از M3a با حالت Advisory؛ افزودن M3b به‌عنوان milestone ابزار داده/labeling و آموزش مدل با گیت ارزیابی؛ انتقال Accessibility/RTL/Performance از M4 به دروازه‌های سراسری و معیارهای هر milestone؛ افزودن دروازه‌های Platform compliance، Accessibility و Performance؛ افزودن Risk Register (R1 تا R8) با ثبت تصمیم مالک درباره توزیع صرفاً GitHub؛ به‌روزرسانی M0/M1 با 16KB و edge-to-edge؛ افزودن تست‌های UDH، برچسب SIM، System Block، indexing اولیه، suppression/grouping اعلان، Replace-restore و MMS restore به معیارهای خروج؛ حذف undo/delay send از scope (انتقال به backlog پس از v1).
