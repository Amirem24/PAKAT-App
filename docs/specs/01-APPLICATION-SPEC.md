# PAKAT — Application Development Specification

**نام محصول:** پاکت (PAKAT)  
**سند:** Application / Android Engineering Specification  
**دامنه:** اپلیکیشن اصلی SMS/MMS و زیرساخت محصول  
**نسخه سند:** 1.3.0  
**وضعیت:** مشخصات بازبینی‌شده؛ مبنای طراحی و پیاده‌سازی مرحله‌ای

---

## 1. هدف محصول و تعریف موفقیت

PAKAT یک برنامه بومی اندروید برای مدیریت کامل SMS و MMS است که باید بتواند به‌عنوان برنامه پیش‌فرض پیامک سیستم جایگزین Google Messages یا برنامه پیامک سازنده دستگاه شود. تمرکز نسخه نخست روی کاربران ایران و زبان فارسی است؛ با این حال، معماری، مدل داده، لایه متن و UI باید از ابتدا توسعه بین‌المللی و زبان‌های بیشتر را ممکن کنند.

PAKAT صرفاً یک ظاهر جدید برای صندوق پیامک نیست. محصول باید سه مسئولیت را هم‌زمان و قابل اعتماد انجام دهد:

1. مدیریت استاندارد و پایدار چرخه دریافت، ذخیره، ارسال و نمایش SMS/MMS اندروید.
2. ارائه تجربه پیام‌رسانی مدرن و کامل با ابزارهای سازمان‌دهی، جست‌وجو، مخاطبان، اعلان‌ها و پشتیبان‌گیری.
3. اجرای موتور ضداسپم آفلاین و قابل به‌روزرسانی مستقل که در سند `02-AI-CORE-SPEC.md` تعریف شده است.

### معیار موفقیت محصول

- پس از گرفتن نقش Default SMS، پیام‌های جدید بدون وابستگی به باز بودن Activity دریافت، ذخیره و در UI منعکس شوند.
- ارسال و دریافت SMS روی یک و چند سیم‌کارت قابل اتکا باشد.
- MMS با توجه به پیکربندی اپراتور و محدودیت‌های دستگاه کار کند و خطاهای شبکه/اپراتور به‌صورت قابل فهم نشان داده شوند.
- داده‌های پیامک در Telephony Provider باقی بمانند و Room فقط داده‌های تکمیلی PAKAT را مدیریت کند.
- هیچ متن پیام، شماره مخاطب یا Personal AI Profile به سرویس آنلاین ارسال نشود.
- نسخه APK و AI Core مستقل از هم منتشر و به‌روزرسانی شوند.
- رابط کاربری فارسی RTL و انگلیسی LTR، تم روشن/تاریک و هر سه چیدمان خانه را پشتیبانی کند.

## 2. محدوده نسخه اول

### 2.1 موارد داخل محدوده

- SMS: دریافت، ارسال، ارسال چندبخشی، گزارش وضعیت، پاسخ و Forward.
- MMS: دریافت و ارسال تصویر، ویدئو و فایل‌های پیوست سازگار با محدودیت MMS.
- گفتگوهای فردی و گروهی.
- Dual SIM / multi-SIM با انتخاب سیم‌کارت در سطح دستگاه، گفتگوی جدید و گفتگوی موجود؛ برچسب سفارشی سیم‌کارت.
- Inbox با سه چیدمان Classic، Categorized و Combined.
- آرشیو، Pin، Mute، پوشه‌های سفارشی/هوشمند، Trash و Restore.
- پیش‌نویس خودکار، ارسال زمان‌بندی‌شده، جست‌وجوی سراسری و داخل گفتگو.
- تشخیص OTP، استخراج سریع کد، تشخیص لینک و شماره تلفن.
- واکنش ایموجی بومی PAKAT با ذخیره محلی؛ ارسال واکنش سازگار با الگوی Tapback از طریق SMS فقط به‌صورت گزینه اختیاری و خاموش در حالت پیش‌فرض.
- تشخیص و نمایش واکنش‌های Tapback دریافتی فقط وقتی الگوی متن و پیام اصلی با اطمینان کافی به هم مرتبط شوند؛ در غیر این صورت متن به‌شکل پیام عادی نمایش داده شود.
- عملیات گروهی روی گفتگوها و پیام‌ها.
- آمار پیام‌ها و آمار محلی اسپم/AI.
- Contacts integration با دسترسی فقط‌خواندنی به دفترچه تلفن اندروید و پروفایل اختصاصی داخل PAKAT.
- اعلان‌های کامل و قابل تنظیم در سطح دسته پیام و گفتگوی مشخص، شامل Android MessagingStyle، پاسخ سریع، علامت‌گذاری به‌عنوان خوانده‌شده، سرکوب اعلان گفتگوی باز و سازگاری اعلان‌ها با Android Auto و Wear OS.
- مسدودسازی سیستمی فرستنده با `BlockedNumberContract` و تأیید صریح کاربر.
- بکاپ و بازیابی آفلاین، انتخابی و رمزنگاری‌شده.
- دریافت به‌روزرسانی مستقل APK از مخزن خصوصی Application در مرحله توسعه شخصی (با دریافت دستی و احراز هویت GitHub) و به‌روزرسانی خودکار/دستی AI Core از مخزن عمومی مستقل.
- پشتیبانی Android 11 تا Android 17.

### 2.2 موارد خارج از محدوده

- RCS، چت اینترنتی، گروه‌های مبتنی بر اینترنت و رسید خواندن RCS.
- ذخیره یا همگام‌سازی پیام‌ها در فضای ابری.
- حساب کاربری یا ثبت‌نام.
- App Lock، PIN داخلی، قفل گفتگو و Biometric Gate در نسخه اول.
- Undo Send / ارسال با پنجره تأخیر و امکان لغو (به backlog پس از v1 منتقل شد).
- ایجاد، ویرایش یا حذف مخاطب اصلی اندروید از داخل PAKAT.
- ارسال داده پیامک به سرویس AI ابری.
- ML و قرنطینه خودکار روی پیام‌های MMS (متن MMS فقط از Fast Rule Engine عبور می‌کند؛ سند 02).
- نصب APK بدون تأیید کاربر/سیستم اندروید.
- پشتیبانی از نسخه‌های پایین‌تر از Android 11.

## 3. پلتفرم و پشته فنی

| لایه | انتخاب پایه |
|---|---|
| زبان | Kotlin |
| UI | Jetpack Compose |
| Design System | Material 3 + کامپوننت‌ها و توکن‌های اختصاصی PAKAT |
| Architecture | Clean Architecture + MVVM / Unidirectional Data Flow |
| Dependency Injection | Hilt یا Koin؛ انتخاب نهایی در ADR پیاده‌سازی |
| Database | Room + SQLCipher (SQLite رمزنگاری‌شده) |
| Background Work | WorkManager برای کارهای قابل تعویق و دوره‌ای |
| Exact user scheduling | AlarmManager با کنترل مجوز و fallback شفاف |
| SMS/MMS | Android Telephony APIs و Telephony Provider |
| AI Runtime | LiteRT یا Runtime سبک سازگار؛ تثبیت پس از benchmark مدل فارسی |
| Serialization | Kotlin Serialization یا Moshi؛ یک گزینه در کل برنامه |
| Navigation | Navigation Compose |
| Testing | JUnit, Turbine, MockK، Compose UI tests، Instrumentation tests |
| CI | GitHub Actions |

### SDK

- `minSdk = 30` (Android 11)
- `compileSdk = 37` (Android 17)
- `targetSdk = 37` به‌عنوان baseline توسعه فعلی؛ پیش از هر انتشار با تغییرات رسمی Android و تست‌های سازگاری بازبینی شود.
- تست روی APIهای 30، 31، 32، 33، 34، 35، 36 و 37.

Android 17 برابر API 37 است. هدف‌گیری API 37 نیازمند بررسی behavior changes آن نسخه است؛ از جمله OTP protection، محدودیت حافظه RemoteViews و رفتار پنجره‌ها در نمایشگرهای بزرگ. برای notification سفارشی از bitmapهای بزرگ و RemoteViews غیرضروری پرهیز شود.

### 3.1 الزامات سازگاری پلتفرم (الزامی از M0/M1)

- **16KB Page Size:** همه کتابخانه‌های native (SQLCipher، LiteRT، پیاده‌سازی Argon2id و هر依赖 native دیگر) باید نسخه‌های سازگار با page size های ۱۶ کیلوبایتی را استفاده کنند. با targetSdk 35+ این الزام برای دستگاه‌های Android 15 به بعد enforcing است. تست نصب و اجرای کامل (باز/بسته شدن DB و inference) روی حداقل یک دستگاه یا emulator اعمال‌کننده 16KB اجباری است.
- **Edge-to-Edge:** با targetSdk 35+ حالت edge-to-edge اجباری است. محتوا پشت system bars کشیده می‌شود و همه صفحات باید با `WindowInsets` (status bar، navigation bar شامل gesture hint، و IME) مدیریت شوند. هیچ صفحه‌ای نباید روی محتوا overlap بگذارد یا از inset پیش‌فرض غیرedge-to-edge استفاده کند.
- **Predictive Back:** پیمایش back با `onBackInvokedCallback` و انیمیشن پیش‌نمایش سیستم پشتیبانی شود؛ رفتار back سفارشی غیراستاندارد ممنوع است.
- **SplashScreen:** از SplashScreen API استاندارد (Android 12+ و compat library برای پایین‌تر) استفاده شود؛ splash سفارشی طولانی یا برندینگ چندثانیه‌ای ممنوع است.
- **تغییر اندازه/چرخش:** همه Activityها باید resize و state preservation را تحمل کنند (foldable، multi-window، تغییر orientation بدون از دست رفتن draft/state).

## 4. اصول معماری

### 4.1 Android Telephony Provider مرجع SMS/MMS است

پیام‌های واقعی SMS/MMS باید در مخزن استاندارد اندروید نگهداری شوند. PAKAT نباید یک کپی مستقل از تمام پیام‌ها را به‌عنوان منبع حقیقت ایجاد کند.

- خواندن گفتگوها و پیام‌ها از `Telephony` Content Provider.
- درج پیام دریافتی/ارسالی، تغییر وضعیت خوانده‌شدن و حذف/بازیابی مطابق اختیارات برنامه پیش‌فرض SMS.
- Room برای metadata اختصاصی PAKAT: Pin، Archive، Mute، دسته‌بندی، پوشه‌ها، reaction محلی، یادداشت/برچسب، وضعیت قرنطینه، Sender Reputation، پیش‌نویس‌های توسعه‌یافته، تنظیمات، بکاپ manifest و Personal AI Profile.
- نگهداری شناسه Provider (`_id`, `thread_id`, نوع SMS/MMS) به‌عنوان مرجع خارجی؛ از ایجاد duplicate message row در Room اجتناب شود.
- تغییرات Provider باید با ContentObserver یا refresh امن منعکس شوند.
- کش‌ها باید قابلیت invalidation داشته باشند و هیچ cacheای جایگزین داده Provider نشود.

**موقعیت FTS — اینندکس مشتق، نه منبع حقیقت:** جدول FTS داخل Room یک ایندکس مشتق‌شده و **قابل بازسازی (rebuildable)** از محتوای Provider است، نه یک منبع داده موازی. متن اصلی پیام فقط در Telephony Provider مرجع است. پیامدهای این تعریف:

- FTS باید بتواند در هر زمان از Provider به‌طور کامل rebuild شود؛ حذف کامل آن نباید هیچ داده‌ای را از بین ببرد.
- همگام‌سازی FTS با تغییرات Provider (درج، ویرایش، حذف) از طریق ContentObserver + reconciliation دوره‌ای انجام می‌شود؛ ناهمگامی موقت قابل تحمل است چون query نهایی همیشه با Provider اعتبارسنجی می‌شود.
- پس از خرابی/بازسازی DB، FTS فقط پس از recovery و به‌صورت پس‌زمینه بازسازی می‌شود.
- ساخت ایندکس اولیه (توضیح کامل در بخش 8) یک فرایند پس‌زمینه، قابل لغو و با نمایش پیشرفت است.

**رفتار قرنطینه:** پیام اسپم از Telephony Provider حذف نمی‌شود. Room یک وضعیت قرنطینه به شناسه پیام متصل می‌کند و UI آن را از Inbox عادی مخفی می‌کند. این تصمیم برای بازیابی پیام‌های اشتباه و حفظ سازگاری سیستم ضروری است.

### 4.1.1 رمزنگاری دیتابیس محلی و مدیریت کلید

- دیتابیس Room باید روی SQLCipher for Android یا راهکار رمزنگاری‌شدهٔ ممیزی‌پذیر و هم‌سطح اجرا شود؛ SQLite بدون رمزنگاری fallback مجاز نیست.
- یک کلید تصادفی مستقل ۲۵۶بیتی برای دیتابیس با CSPRNG تولید شود. این کلید با کلید AES-256 داخل Android Keystore و ترجیحاً با `AES/GCM/NoPadding` wrap شود (hardware-backed در TEE/StrongBox، در صورت پشتیبانی دستگاه)؛ material کلید Keystore قابل export نیست. nonce/tag و ciphertext کلید wrap‌شده در app-private CE و مسیر no-backup ذخیره شوند.
- به‌دلیل نیاز به پردازش پس‌زمینه SMS، کلید Keystore نباید به احراز هویت تعاملی کاربر در هر بار استفاده وابسته باشد. hardware-backed بودن در صورت پشتیبانی ترجیح دارد اما StrongBox پیش‌شرط اجرا نیست.
- کلید خام دیتابیس فقط در حافظه فرایند و فقط هنگام بازبودن DB نگهداری شود؛ ذخیره plaintext آن در SharedPreferences، DataStore، فایل، log یا backup ممنوع است. پاک‌سازی حافظه پس از بستن DB تا حد امکان انجام شود.
- وضعیت `DB_HEALTHY` فقط پس از unwrap موفق کلید، بازشدن SQLCipher، اجرای integrity check سازگار با نسخه SQLCipher و اعتبارسنجی schema/migration Room فعال شود؛ هر خطا DB را unhealthy نگه می‌دارد.
- تمام جدول‌های Room، از جمله FTS، Personal AI Profile، metadata و snapshotهای Trash، باید در همان DB رمزنگاری‌شده باشند. هیچ FTS index یا cache متن پیام به شکل plaintext در فایل جداگانه ساخته نشود.
- فایل‌های WAL/journal، فایل‌های موقت SQLite، migration temp و نسخه‌های staging نیز باید رمزنگاری یا طوری پیکربندی شوند که متن plaintext روی storage ننویسند؛ temporary store ترجیحاً memory-only باشد. این مورد باید با بررسی فایل‌های واقعی در instrumentation test تأیید شود.
- پیوست‌های Trash که به‌صورت فایل محلی نگهداری می‌شوند باید با AEAD مانند AES-256-GCM و nonce تصادفی مستقل رمزنگاری شوند؛ کلید هر attachment یا کلید داده آن فقط به‌شکل wrap‌شده در DB رمزنگاری‌شده نگهداری شود.
- دیتابیس و فایل‌های حساس آن فقط در app-private **Credential Encrypted (CE)** storage قرار بگیرند؛ قرار دادن آن‌ها در Device Encrypted (DE)، shared/external storage یا cache غیررمزنگاری‌شده ممنوع است. PAKAT برای خواندن این داده‌ها پیش از اولین unlock پس از boot به Direct Boot متکی نیست.

**سیاست Key Loss و بازنشدن DB:**

1. خطای Keystore قبل از اولین unlock، موقت‌بودن Keystore، invalidation/loss کلید، خطای authentication tag، خرابی ciphertext و شکست migration باید از هم تشخیص داده و reason code محلی داشته باشند؛ هیچ‌کدام نباید به‌صورت «DB خالی» تفسیر شوند.
2. اگر DB باز نشد، رمزگشایی/اعتبارسنجی integrity موفق نبود یا migration امن کامل نشد، **لایهٔ DB و عملیات مخرب باید fail-closed بمانند**: ساخت DB جایگزین، حذف فایل قبلی، reset خودکار schema یا fallback به SQLite plaintext ممنوع است. این قاعده دریافت SMS را متوقف نمی‌کند؛ مسیر دریافت مطابق بخش 6.1 باید مستقل از Room در Provider ثبت و با verdict مؤثر `Unknown` اعلان شود.
3. **تا وقتی DB با موفقیت باز نشده و integrity آن تأیید نشده است، حذف هیچ SMS/MMS از Telephony Provider مطلقاً ممنوع است.** این ممنوعیت شامل حذف برای انتقال به Trash، حذف گروهی، فاز حذف Restore به حالت Replace (بخش 12.4) و هر عملیات destructive دیگری است. در این وضعیت دکمه‌های destructive غیرفعال می‌شوند.
4. در خطای موقت Keystore/قبل از unlock، برنامه فقط پس از رویداد unlock یا بازیابی دسترسی دوباره تلاش می‌کند؛ کلید جدید ایجاد نمی‌کند و DB را reset نمی‌کند.
5. اگر کلید واقعاً از دست رفته/invalidated باشد، بازیابی دادهٔ Room فقط از بکاپ رمزنگاری‌شدهٔ معتبر و با رمز/کلید صحیح ممکن است. حدس‌زدن یا بازسازی کلید از device identifiers ممنوع است؛ در نبود بکاپ، metadata و Personal AI Profile رمزنگاری‌شده ممکن است غیرقابل‌بازیابی باشند و این موضوع باید صریح به کاربر گفته شود.
6. ساخت دیتابیس تازه فقط پس از تأیید آگاهانه کاربر مجاز است. فایل DB قدیمی تا زمان تصمیم صریح کاربر برای حذف، به‌صورت ciphertext و جدا از DB جدید حفظ شود. پس از ساخت DB جدید، داده‌های Provider فقط read-only بازخوانی/بازایندکس می‌شوند؛ هیچ پیام Provider به‌طور خودکار حذف نمی‌شود.
7. همه مسیرهای Delete-to-Trash، Delete Forever، bulk delete، cleanup و فاز حذف Replace-restore باید قبل از اقدام، DB health را بررسی کنند و در وضعیت `DB_UNAVAILABLE` یا `DB_INTEGRITY_FAILED` بدون side effect روی Provider متوقف شوند.

**مدل تهدید و نقش Android FBE:**

- در دستگاه‌های سازگار که از Android 10 به بعد با FBE عرضه شده‌اند، File-Based Encryption لایه پایهٔ محافظت فایل‌سیستم است. فایل‌های خصوصی PAKAT در CE storage قرار می‌گیرند که پس از اولین unlock کاربر بعد از boot در دسترس سیستم/برنامه قرار می‌گیرد؛ قفل‌کردن دوباره صفحه لزوماً CE key را تا reboot از دسترس خارج نمی‌کند. در برخی دستگاه‌های ارتقایافته ممکن است طرح رمزنگاری ذخیره‌سازی متفاوت باشد؛ بنابراین SQLCipher در همه دستگاه‌های پشتیبانی‌شده الزامی است و به تشخیص FBE مشروط نمی‌شود.
- SQLCipher از محتوای Room/FTS/Trash در برابر خوانده‌شدن فایل DB کپی‌شده یا دسترسی خارج از فرایند مجاز محافظت لایه‌ای می‌کند؛ Keystore از کلید رمزنگاری دیتابیس محافظت می‌کند. Telephony Provider همچنان دیتابیس مدیریت‌شده توسط سیستم است و PAKAT کلید/قالب داخلی آن را کنترل نمی‌کند؛ حفاظت آن به Android sandbox و FBE دستگاه متکی است.
- این مدل در برابر دستگاه rootشده/bootloader باز و OS دست‌کاری‌شده، بدافزاری که داخل UID یا فرایند PAKAT اجرا شود، memory dump هنگام بازبودن DB، دسترسی فیزیکی به صفحهٔ باز/اعلان‌های دارای preview، یا استخراج متن از خود UI تضمین کامل نمی‌دهد. متن پیام در RAM هنگام نمایش/تحلیل plaintext خواهد بود.
- داده حساس در log، crash report، analytics، clipboard یا notification preview بدون سیاست/رضایت جداگانه ثبت نشود. اعلان‌های صفحه قفل باید از تنظیم privacy کاربر تبعیت کنند.

### 4.2 لایه‌بندی پیشنهادی

```text
:app
  ├── application bootstrap, navigation, Android components, DI
  ├── :core:domain
  │     ├── entities, use cases, repository interfaces
  ├── :core:data
  │     ├── Room, repositories, migrations, preferences
  ├── :core:telephony
  │     ├── SMS/MMS provider, receivers, SmsManager, subscriptions
  ├── :core:ai
  │     ├── local classifier runtime, rule evaluator, explanations
  ├── :core:backup
  │     ├── encrypted archive, import/export, restore orchestration
  ├── :core:designsystem
  │     ├── PAKAT theme, palettes, typography, reusable components
  ├── :feature:inbox
  ├── :feature:conversation
  ├── :feature:contacts
  ├── :feature:search
  ├── :feature:spam
  ├── :feature:scheduled
  ├── :feature:backup
  ├── :feature:analytics
  └── :feature:settings
```

تقسیم ماژول‌ها می‌تواند هنگام implementation کم‌وزیاد شود؛ هدف جداسازی وابستگی‌ها و قابل تست بودن است، نه الزام به تعداد دقیق ماژول‌ها.

### 4.3 قرارداد معماری

- UI فقط با ViewModel و Use Case صحبت کند؛ UI نباید مستقیماً ContentResolver یا Room را صدا بزند.
- `TelephonyRepository` مسئول تمام دسترسی‌های provider باشد.
- `ConversationRepository` می‌تواند داده Provider و metadata محلی را به یک domain model ترکیب کند.
- `SpamDecisionEngine` از لایه Telephony جدا باشد و از طریق interface فراخوانی شود.
- پردازش طولانی روی Main Thread ممنوع است.
- همه APIهای I/O قابل لغو و دارای خطاهای مشخص باشند.
- زمان‌ها در دیتابیس به UTC epoch ذخیره شوند و فقط در UI locale-aware (و برای فارسی با تقویم جلالی، بخش مربوط در سند 03) نمایش داده شوند.
- شماره‌ها با normalization قابل توسعه مدیریت شوند؛ کشور ایران برای تجربه اولیه پیش‌فرض است، اما کد کشور hard-code دائمی نباشد.

### 4.4 مدل داده محلی — نمای کلی

جدول‌های اصلی Room (همه در همان DB رمزنگاری‌شده بخش 4.1.1):

| موجودیت | مسئولیت | کلید / ارتباط |
|---|---|---|
| `MessageMetadata` | دسته AI، برچسب، وضعیت قرنطینه، pin پیام، یادداشت | PK ترکیبی: `providerId` + `transportType` (SMS/MMS) |
| `AnalysisRecord` | نتیجه تحلیل: `P_final`، `P_category`، reason codes، نسخه AI Core، timestamp | FK به `MessageMetadata` |
| `ThreadMetadata` | Pin، Archive، Mute، پوشه، عنوان سفارشی، SIM انتخابی | PK: `threadId` (شناسه Provider) |
| `Folder` / `FolderMembership` | پوشه سفارشی و هوشمند | PK: `folderId`؛ رابطه چند‌به‌چند با thread |
| `ContactProfile` | alias، favorite، trusted، سیاست اعلان، دسته اختصاصی | PK: `contactKey` (lookupKey یا شماره normalize شده) |
| `SenderReputation` | پرچم reputation، رویدادها، دلیل، زمان ایجاد | PK: `senderKey` |
| `QuarantineRecord` | پیام قرنطینه‌شده + snapshot وضعیت `read` اصلی | FK به `MessageMetadata` |
| `TrashSnapshot` | snapshot کامل قابل بازیابی پیام/گفتگو + ارجاع پیوست رمزنگاری‌شده | PK: `snapshotId`؛ نگهداری `providerFingerprint` |
| `Reaction` | واکنش محلی به پیام | FK به `MessageMetadata` |
| `Draft` / `ScheduledMessage` | متن، گیرندگان، پیوست، SIM، زمان ارسال | PK مستقل |
| `PersonalAIProfile` | featureهای hash شده، labelها، `profileSchemaVersion`، `featureSchemaVersion` | — |
| `AppSettings` / `NotificationPolicy` | تنظیمات و سیاست اعلان در سطح دسته/گفتگو | — |
| `SimLabel` | برچسب سفارشی هر سیم‌کارت | PK: `subscriptionId` |
| `BackupHistory` | metadata بکاپ‌ها (تاریخ، بخش‌ها، نام فایل) — بدون محتوا | — |
| `FTS_*` (virtual table) | ایندکس مشتق و rebuildable جست‌وجو | external content؛ طبق بخش 4.1 |

قواعد عمومی:

- هیچ جدولی متن کامل پیام را ذخیره نمی‌کند، به‌جز `TrashSnapshot` (لازم برای بازیابی) و `FTS` (ایندکس مشتق قابل بازسازی).
- هیچ جدولی به‌عنوان منبع حقیقت پیام عمل نمی‌کند؛ حذف یک row از Room هرگز به معنی حذف پیام نیست و برعکس.
- شناسه‌های Provider هرگز توسط PAKAT بازتولید یا حدس زده نمی‌شوند؛ فقط از خواندن Provider به‌دست می‌آیند.

## 5. نقش Default SMS و یکپارچگی اندروید

### 5.1 دریافت نقش

- روی Android 11 به بالا (`minSdk 30`) از `RoleManager.ROLE_SMS` و `createRequestRoleIntent(ROLE_SMS)` استفاده شود.
- پیش از اعطای نقش، فقط صفحه معرفی/توضیحی نمایش داده شود: مزایا، محدودیت‌ها، نقش Default SMS و مجوزهای لازم.
- پیش از اعطای نقش هیچ Inbox، Preview یا Read-only مبتنی بر خواندن `Telephony Provider` نمایش داده نشود و هیچ Query به SMS/MMS Provider انجام نشود.
- پس از دریافت نقش، وضعیت مجوزهای لازم جداگانه بررسی و فقط در صورت دسترسی معتبر خواندن تاریخچه آغاز شود؛ این مسیر باید روی APK سایدلودشده و دستگاه واقعی تست شود.
- وضعیت نقش در شروع برنامه و پس از بازگشت از تنظیمات دوباره بررسی شود.
- تغییر نقش از طریق `ACTION_DEFAULT_SMS_PACKAGE_CHANGED` دریافت و مدیریت شود.
- اگر نقش از دست رفت، عملیات نوشتن/ارسال وابسته به نقش متوقف، UI هشدار داده و گزینه بازگشت به Default SMS نمایش داده شود.

### 5.2 اجزای لازم Manifest / Intent

پیاده‌سازی باید الزامات نقش SMS را طبق مستندات Android رعایت کند، از جمله:

- Receiver برای `android.provider.Telephony.SMS_DELIVER` با permission سیستمی `android.permission.BROADCAST_SMS`.
- Receiver برای `android.provider.Telephony.WAP_PUSH_DELIVER` با permission `android.permission.BROADCAST_WAP_PUSH` و MIME type برابر `application/vnd.wap.mms-message`.
- Activity با `ACTION_SENDTO` و schemeهای `sms:`, `smsto:`, `mms:`, `mmsto:` برای دریافت درخواست ارسال از برنامه‌های دیگر.
- Service برای `RESPOND_VIA_MESSAGE` با permission مناسب سیستم و schemeهای SMS/MMS.
- پشتیبانی از `ACTION_DEFAULT_SMS_PACKAGE_CHANGED`.
- اعلان‌های ورودی با Notification Channels و permission مربوط در Android 13+.

### 5.3 مجوزها

درخواست مجوز باید Just-in-time و همراه با rationale باشد؛ تمام مجوزها در اولین اجرا یکجا درخواست نشوند.

| Permission / Access | کاربرد |
|---|---|
| `READ_SMS` | خواندن پیام‌ها از Telephony Provider |
| `RECEIVE_SMS` | دریافت broadcastهای SMS طبق نقش/محدودیت سیستم |
| `SEND_SMS` | ارسال SMS |
| `RECEIVE_MMS` و `RECEIVE_WAP_PUSH` | دریافت MMS و WAP Push |
| `READ_CONTACTS` | خواندن دفترچه تلفن، فقط‌خواندنی |
| `POST_NOTIFICATIONS` | اعلان‌ها در Android 13+ |
| `READ_PHONE_STATE` | فقط در صورت نیاز API برای فهرست Subscription؛ با fallback در صورت رد |
| `RECEIVE_BOOT_COMPLETED` | بازسازی Alarmها و کارهای لازم پس از reboot |
| `SCHEDULE_EXACT_ALARM` | زمان‌بندی دقیق پیام با رضایت/دسترسی ویژه کاربر در نسخه‌های مربوط |
| `INTERNET` | دریافت manifest، مدل‌ها، قوانین و Release assets مربوط به AI Core از مخزن عمومی `PAKAT-AI-Core`؛ در دوره خصوصی برای دانلود APK اپلیکیشن استفاده نمی‌شود |
| `ACCESS_NETWORK_STATE` | تشخیص Wi-Fi/Mobile Data برای سیاست دانلود AI Core |

مجوزهای غیرضروری مثل دسترسی موقعیت، میکروفون، دوربین، Notification Listener، Accessibility یا خواندن مخاطبان برای ارسال به سرور نباید درخواست شوند. برای سخت‌افزار تلفنی از `PackageManager.FEATURE_TELEPHONY` در زمان اجرا بررسی انجام شود؛ دستگاه فاقد telephony باید پیام عدم پشتیبانی مناسب بگیرد.

دسترسی به `BlockedNumberContract` مجوز جداگانه‌ای نمی‌خواهد؛ برنامه پیش‌فرض SMS به‌طور خودکار به خواندن/نوشتن فهرست مسدودی‌های سیستم مجاز است (بخش 7.5).

## 6. SMS و MMS

### 6.1 SMS دریافت‌شده

1. دریافت `SMS_DELIVER` در BroadcastReceiver اختصاصی و اعتبارسنجی حداقلی PDUها.
2. بازسازی درست SMS چندبخشی بر اساس **User Data Header (UDH)**: شماره مرجع (Concatenated SMS Reference Number)، شمار کل اجزا و ایندکس ترتیبی هر بخش. تطبیق اجزا باید محافظه‌کارانه باشد؛ در صورت نبود یا خرابی UDH، بخش‌ها به‌عنوان پیام‌های مستقل ثبت شوند و هیچ بخشی به‌صورت حدسی ادغام یا حذف نشود. استخراج sender، timestamp و Subscription ID در صورت وجود.
3. درج پایدار و idempotent پیام در Telephony Provider؛ duplicate check باید مستقل از Room و بر پایهٔ تطبیق محافظه‌کارانهٔ ردیف‌های اخیر Provider با ویژگی‌های پیام، زمان و SIM باشد. اگر تطبیق مبهم است، پیام جدید نباید حذف یا سرکوب شود. Provider باید پیش از تحلیل سنگین مرجع پیام باشد.
4. پس از Provider insert، وضعیت `DB_HEALTHY` بررسی شود. فقط در حالت سالم، مسیر سریع و کم‌هزینه OTP/rule checks با زمان محدود اجرا شود؛ در حالت unhealthy تمام تحلیل‌ها skip و مسیر fallback با `Unknown` اجرا شود. در صورت نیاز از `goAsync()` و executor محدود استفاده شود؛ receiver نباید برای inference سنگین یا شبکه معطل بماند.
5. اگر DB سالم است و پیام با اطمینان بالا OTP/بانکی تشخیص داده شد، اعلان آن پس از ثبت پایدار پیام و بدون انتظار برای ML سنگین ارسال شود؛ اگر DB unhealthy است، اعلان عادی پیام مستقل از Room صادر/تلاش شود و verdict مؤثر `Unknown` بماند.
6. تحلیل کامل ML، reputation و شخصی‌سازی فقط در حالت DB سالم روی executor پس‌زمینه محدود اجرا شود؛ نتیجه و reason codeها در Room ثبت شوند.
7. در صورت مرگ process یا ناتمام ماندن تحلیل سنگین، WorkManager فقط برای recovery/reconciliation و کارهای قابل‌تعویق استفاده شود؛ WorkManager مسیر اصلی اعلان فوری SMS نیست.
8. اعلان بر اساس سیاست privacy و تنظیمات کاربر ساخته شود؛ در DB unhealthy اعلان نباید به Room یا طبقه‌بندی AI وابسته باشد. کش گفتگو invalidation و UI refresh شود. اگر کاربر در حال حاضر همان گفتگو را باز و فعال مشاهده می‌کند، اعلان طبق سیاست suppression بخش 11.5 صادر نمی‌شود.

**قواعد تحویل و مسیر DB unhealthy (الزامی):**

- سلامت Room/SQLCipher پیش‌شرط دریافت SMS نیست. پس از parsing حداقلی PDU، درج idempotent در Telephony Provider باید مستقل از وضعیت DB انجام شود؛ Provider تنها مرجع پایدار پیام فعال است.
- اگر درج Provider موفق بود اما وضعیت DB برابر `DB_UNAVAILABLE`، `DB_INTEGRITY_FAILED`، `KEY_UNAVAILABLE` یا `MIGRATION_FAILED` بود، دریافت fail-open ادامه می‌یابد: پیام در Provider باقی می‌ماند، اعلان استاندارد پیام مطابق مجوز notification و تنظیمات privacy کاربر صادر/تلاش می‌شود و verdict مؤثر پیام `Unknown` / `Not analyzed` است.
- در این شاخه هیچ query/write به Room، FTS، Personal AI Profile یا metadata انجام نشود؛ ML و reputation اجرا نشوند؛ هیچ قرنطینه یا حذف/تغییر destructive روی Provider انجام نشود. UI برای هر پیام Provider که metadata معتبر AI ندارد، verdict مؤثر `Unknown` نشان می‌دهد. چون DB خراب است، ذخیرهٔ این verdict داخل DB ممنوع است.
- اعلان با `MessagingStyle` و دادهٔ دریافت‌شده/Provider URI ساخته شود و برای ساختن آن به Room وابسته نباشد. اگر Android به‌دلیل notification permission یا تنظیمات کاربر اعلان را مسدود کند، پیام همچنان در Provider پایدار است و نباید به‌عنوان تحویل اعلان‌شده گزارش شود.
- پس از بازیابی DB، reconciliation باید پیام‌های Provider فاقد metadata را به‌شکل idempotent شناسایی کند و فقط آن زمان تحلیل/ایندکس را اجرا کند. WorkManager برای reconciliation قابل‌تعویق مجاز است؛ اسکن Provider هنگام startup و پس از DB recovery مسیر پشتیبان اجباری است تا شکست enqueue باعث گم‌شدن پیام نشود.
- اگر خود درج Telephony Provider (مستقل از DB محلی) شکست خورد، این یک خطای جداگانهٔ مسیر دریافت است: retry محدود و idempotent انجام شود، نتیجهٔ خطا به سیستم گزارش شود و اعلان موفقیت‌آمیز/ثبت‌شدن جعلی صادر نشود.
- **مرزبندی سیاست:** `fail-open` برای دریافت/تحویل و طبقه‌بندی است؛ `fail-closed` فقط برای عملیات مخرب و تغییرات غیرقابل‌بازگشت است. هیچ‌گاه برای سالم‌ماندن DB نباید دریافت SMS را متوقف کرد؛ و هیچ‌گاه برای دریافت SMS نباید محدودیت حذف Provider را دور زد.

خطای مدل، دیتابیس AI، کمبود حافظه یا timeout نباید موجب حذف یا تأخیر ناموجه در تحویل پیام شود. اعلان OTP در حالت DB سالم نباید منتظر inference سنگین بماند؛ در حالت DB unhealthy، مسیر عمومی اعلان مستقل از AI اجرا می‌شود.

### 6.2 ارسال SMS

- استفاده از `SmsManager` و تقسیم متن با `divideMessage` یا منطق API معادل.
- محاسبه تعداد segment با درنظرگرفتن GSM-7 و UCS-2؛ برای فارسی از محدودیت Unicode segment استفاده شود.
- درج/queue پیام outgoing در Provider پیش از آغاز ارسال، سپس تغییر status بر اساس callback.
- مدیریت `PendingIntent`های sent/delivered و ثبت failure reason.
- وضعیت‌ها حداقل شامل Draft، Queued، Sending، Sent، Delivered (فقط با گزارش معتبر)، Failed و Scheduled باشند.
- retry دستی با حفظ شناسه منطقی پیام؛ جلوگیری از ارسال تکراری در retry.
- کاربر پیش از ارسال پیام چندبخشی باید تعداد segment و در صورت امکان هزینه/تعداد SMS را ببیند.

### 6.3 MMS دریافت و ارسال

- دریافت WAP Push/MMS، دانلود اجزای پیام از مسیر استاندارد Android و اتصال parts به یک conversation.
- ارسال با APIهای MMS مانند `SmsManager.sendMultimediaMessage` و Subscription صحیح.
- پشتیبانی از متن به‌همراه تصویر/ویدئو/فایل در حدود محدودیت اپراتور، MMSC و دستگاه.
- محدودیت حجم و نوع فایل قبل از ارسال به کاربر نمایش داده شود؛ محدودیت‌ها باید از CarrierConfig/داده دستگاه تا جای ممکن گرفته شوند و مقدار fallback مستند داشته باشند.
- نگهداری media URI و lifecycle دسترسی به پیوست‌ها امن باشد.
- خطاهای APN، MMSC، no data connection، size limit و subscription ambiguity به حالت‌های قابل فهم تبدیل شوند.
- متن MMS (subject و بخش متنی) از Fast Rule Engine سند 02 عبور می‌کند (برچسب/هشدار بدون قرنطینه خودکار)؛ ML و قرنطینه خودکار روی MMS در v1 اعمال نمی‌شود.
- چون MMS به پیکربندی اپراتور و OEM حساس است، تست روی چند سیم‌کارت و دستگاه واقعی اجباری است.

### 6.4 گفتگوهای گروهی

- تشخیص threadهای دارای چند recipient.
- ارسال Group SMS یا Group MMS مطابق تنظیم دستگاه/اپراتور و انتخاب کاربر.
- امکان تغییر رفتار Group Messaging در تنظیمات، در صورت پشتیبانی سیستم.
- نمایش گیرندگان و عنوان گروه قابل تنظیم داخل PAKAT؛ عنوان سفارشی در metadata محلی ذخیره شود.
- مدیریت مخاطبان گروهی و نمایش هویت هر پیام بر اساس metadata provider.

### 6.5 سیم‌کارت‌ها

- دریافت فهرست subscriptionهای فعال از `SubscriptionManager` و نمایش پیش‌فرض به‌صورت SIM 1، SIM 2 و در صورت وجود SIMهای بیشتر؛ نام اپراتور نمایش داده نمی‌شود.
- کاربر می‌تواند برای هر سیم‌کارت **برچسب سفارشی** (مانند «شخصی» / «کاری») تعیین کند؛ برچسب در `SimLabel` ذخیره و به‌جای SIM 1/2 در همه UIها نمایش داده می‌شود. برچسب‌ها با حذف/تعویض سیم‌کارت بی‌اعتبار می‌شوند و دوباره پرسیده نمی‌شوند مگر سیم‌کارت همان شناسه فعال شود.
- استفاده از `SmsManager.getSmsManagerForSubscriptionId(subId)` در API 31 به بالا و `SmsManager.createForSubscriptionId(subId)` در API 30 (متد اول جایگزین متد deprecated شده دوم است).
- انتخاب سیم پیش‌فرض دستگاه، سیم پیش‌فرض اپ و override در سطح گفتگو.
- ذخیره subscription انتخابی هر conversation در metadata، ولی بررسی مجدد معتبر بودن آن هنگام ارسال.
- نمایش SIM دریافت‌کننده کنار پیام‌ها و SIM ارسال‌کننده کنار پیام‌های ارسالی در صورت وجود اطلاعات قابل اعتماد (برچسب سفارشی در صورت وجود مقدم بر SIM 1/2 است).
- اگر SIM ذخیره‌شده حذف/غیرفعال شد، ارسال خودکار از SIM دیگری بدون اجازه انجام نشود؛ UI برای انتخاب مجدد سؤال کند.
- Dual SIM در MMS به شکل مستقل و اجباری تست شود؛ استفاده از SmsManager پیش‌فرض روی دستگاه چندسیم‌کارته ممکن است ambiguity ایجاد کند.

## 7. مدیریت گفتگوها و پیام‌ها

### 7.1 Inbox

سه Layout قابل انتخاب:

- **Classic (پیش‌فرض):** یک لیست ساده و یکپارچه گفتگوها، مرتب‌شده بر اساس آخرین فعالیت؛ هنگام وجود پیام قرنطینه‌شده، دسترسی مستقیم و قابل‌مشاهده به قرنطینه همراه با شمارنده نمایش داده شود و صرفاً در منوی overflow پنهان نباشد.
- **Categorized:** دسته‌بندی‌های قابل دسترس شامل Personal، Banking/OTP، Service، Promotions و Spam/Quarantine؛ دسته‌ها از روی برچسب‌های AI و قواعد کاربر ساخته می‌شوند.
- **Combined:** لیست ساده با quick filters، بخش‌های خلاصه مثل Unread/Pinned و دسترسی فوری به پوشه‌ها و قرنطینه.

تغییر layout نباید اطلاعات، read state، ترتیب سفارشی یا metadata گفتگوها را خراب کند.

### 7.2 عملیات گفتگو

- Pin/Unpin و ترتیب سنجاق‌شده.
- Archive/Unarchive.
- Mute/Unmute و تنظیم مدت بی‌صدا بودن.
- Mark read/unread.
- Delete to Trash و Restore.
- حذف دائمی با تأیید.
- ساخت پوشه سفارشی و پوشه هوشمند بر اساس قوانین قابل تعریف.
- عملیات چندانتخابی روی چند گفتگو.

### 7.3 عملیات پیام

- انتخاب چند پیام و حذف/بازیابی/کپی/اشتراک‌گذاری.
- Forward و Copy.
- Pin message در صورت پشتیبانی metadata.
- مشاهده جزئیات زمان، فرستنده، SIM و وضعیت ارسال.
- واکنش ایموجی بومی (local annotation) قابلیت اصلی و پیش‌فرض است و در Room به شناسه پیام اصلی متصل می‌شود.
- تنظیم اختیاری «ارسال واکنش سازگار از طریق SMS» به‌صورت پیش‌فرض خاموش است. در صورت فعال بودن، PAKAT می‌تواند از قالب‌های متنی Tapback شناخته‌شده (مانند Loved/Liked/Laughed at/Disliked/Emphasized/Questioned) استفاده کند؛ این قالب‌ها پروتکل استاندارد SMS نیستند و نمایش صحیح آن‌ها در همه برنامه‌ها/دستگاه‌ها تضمین نمی‌شود.
- واکنش دریافتی فقط وقتی به‌عنوان reaction بومی parse شود که قالب شناخته‌شده و ارتباط آن با پیام اصلی با اطمینان کافی مشخص باشد؛ در غیر این صورت همان متن دریافتی به‌عنوان SMS عادی حفظ و نمایش داده شود.
- هیچ واکنش محلی بدون فعال‌سازی صریح این گزینه به گیرنده ارسال نمی‌شود.
- Reply داخل UI؛ اگر قابلیت پاسخ به‌صورت quote ارسال شود، متن quoted باید به شکل SMS عادی و با preview روشن ارسال شود، نه ادعای reply protocol.

### 7.4 Trash

- هنگام حذف کاربر، PAKAT ابتدا یک snapshot قابل بازیابی از پیام/گفتگو و metadata لازم می‌سازد و آن را در Trash محلی ذخیره می‌کند؛ برای MMS، پیوست‌ها نیز باید به‌صورت محلی و قابل‌بازیابی ذخیره شوند.
- فقط پس از commit کامل snapshot در DB رمزنگاری‌شده، read-back موفق و اعتبارسنجی رمزنگاری/integrity می‌توان حذف ردیف فعال از Telephony Provider را آغاز کرد. اگر DB باز نشود، integrity check، commit، read-back یا رمزگشایی هر attachment ناموفق باشد، پیام از Provider حذف نشود و علت به کاربر اعلام شود.
- **قانون قطعی: اگر DB باز نشد، حذف از Provider ممنوع است.** این قانون مستقل از درخواست کاربر یا وضعیت AI است و در تمام مسیرهای حذف (شامل فاز حذف Replace-restore بخش 12.4) باید enforce شود.
- در نتیجه، Provider منبع حقیقت پیام‌های فعال است و Trash یک archive محلی برای آیتم‌های حذف‌شده، نه یک منبع موازی برای Inbox.
- Quarantine و علامت‌گذاری reputation فرستنده با Trash متفاوت‌اند: پیام قرنطینه‌شده از Provider حذف نمی‌شود؛ پیام حذف‌شده به Trash snapshot می‌رود و از Provider فعال حذف می‌شود.
- حذف دائمی باید با تأیید صریح باشد.
- نگهداری Trash دارای مدت پیش‌فرض پیشنهادی ۳۰ روز و قابل تغییر در Settings باشد؛ این مقدار باید قبل از Release نهایی با UX نهایی شود.
- Restore باید پیام را از snapshot به Telephony Provider برگرداند، thread مناسب را بازسازی کند، وضعیت خوانده‌شدن/زمان/partها را تا حد امکان حفظ کند و از duplicate prevention استفاده کند.
- اگر restore به Provider به‌دلیل از دست رفتن Default SMS role ممکن نبود، snapshot در Trash باقی بماند و کاربر برای بازگرداندن نقش راهنمایی شود.

### 7.5 مسدودسازی سیستمی فرستنده (System Block)

- برنامه پیش‌فرض SMS به `BlockedNumberContract` دسترسی خواندن/نوشتن دارد؛ PAKAT از همین مسیر استاندارد برای مسدودسازی سیستمی استفاده می‌کند و کاربر برای اعمال آن نیازی به خروج از برنامه و مراجعه دستی به تنظیمات سیستم ندارد.
- مسدودسازی **فقط** با اقدام و تأیید صریح کاربر انجام می‌شود؛ هیچ مدل، rule، reputation flag یا تنظیمی به‌تنهایی مسدودسازی ایجاد نمی‌کند.
- قبل از اعمال، dialog تأیید جداگانه با label مستقل «مسدودسازی در سطح اندروید» نمایش داده شود و توضیح داده شود که اثر آن سیستمی است (پیام‌های فرستنده مسدودشده توسط سیستم دریافت/نمایش داده نمی‌شوند).
- فهرست «فرستندگان مسدود» با علت و تاریخ مسدودسازی در PAKAT قابل مشاهده است و Unblock نیز درون‌برنامه‌ای انجام می‌شود.
- مسدودسازی سیستمی از پرچم reputation داخلی (سند 02 بخش 7) کاملاً جدا است؛ آن پرچم هیچ اثر سیستمی ندارد.
- اعمال/لغو مسدودسازی باید idempotent باشد و با از دست رفتن نقش Default SMS، این گزینه غیرفعال و علت آن به کاربر اعلام شود.

## 8. قابلیت‌های جست‌وجو و هوشمندی متن

- Global Search در تمام گفتگوها و پیام‌ها.
- جست‌وجوی صوتی فقط در صورت وجود سرویس تشخیص گفتار روی دستگاه (بررسی `RecognizerIntent` availability) فعال است؛ روی دستگاه‌های بدون سرویس (از جمله بسیاری از دستگاه‌های بدون GMS)، action مخفی/غیرفعال با توضیح کوتاه نمایش داده می‌شود و هیچ خطای زمان اجرا رخ نمی‌دهد. استفاده از سرویس ابری برای تشخیص گفتار جزو رفتار پیش‌فرض PAKAT نیست و در صورت وابستگی سرویس سیستم‌عامل به سرویس بیرونی باید به‌صراحت به کاربر اعلام شود.
- فیلتر براساس شماره/نام، بازه تاریخ، نوع SMS/MMS، دارای لینک، دارای media، unread، pinned، category، SIM و مکان‌های استخراج‌شده از متن پیام.
- فیلتر مکان فقط بر اساس مکان/نام مکانی است که از متن پیام استخراج شده؛ برای این قابلیت مجوز Location یا دریافت GPS کاربر لازم نیست.
- In-chat Search فقط در متن همان conversation.
- استخراج لینک، شماره تلفن، تاریخ/ساعت، مکان و داده قابل تشخیص از متن؛ هر استخراج باید محافظه‌کارانه باشد و در صورت ambiguity فقط متن ساده بماند.
- لینک قبل از باز شدن قابلیت warning داشته باشد، به‌خصوص اگر AI Core یا URL reputation آن را مشکوک تشخیص داده باشد.
- پشتیبانی از جست‌وجوی فارسی با نرمال‌سازی `ي/ی`، `ك/ک`، ارقام فارسی/عربی/لاتین، نیم‌فاصله و تفاوت‌های متداول Unicode؛ متن اصلی دست‌نخورده باقی بماند.
- Room FTS درون همان دیتابیس SQLCipher رمزنگاری‌شده برای index محلی استفاده شود؛ ساخت FTS database جدا یا plaintext index/cache از متن پیام ممنوع است. FTS طبق بخش 4.1 یک ایندکس مشتق و rebuildable است؛ fallback query در Provider فقط با دسترسی معتبر انجام شود؛ index پس از حذف دائمی/restore synchronize و در صورت خرابی DB فقط پس از recovery بازسازی شود.

### ساخت ایندکس اولیه (Initial Indexing)

- پس از اولین اعطای نقش Default SMS (یا پس از recovery/rebuild DB)، ساخت FTS روی تاریخچه Provider یک فرایند پس‌زمینه با اولویت پایین است که از طریق WorkManager و با backoff اجرا می‌شود.
- UI باید پیشرفت (تعداد گفتگو/پیام پردازش‌شده)، امکان **لغو** و **ادامه از محل توقف** را ارائه کند؛ لغو، استفاده عادی از برنامه را کامل می‌کند و جست‌وجو تا تکمیل ایندکس روی زیرمجموعه ایندکس‌شده + fallback نتیجه می‌دهد.
- ایندکس‌سازی incremental است: پیام‌های جدید همزمان با دریافت ایندکس می‌شوند؛ اسکن کامل تاریخچه فقط یک‌بار و هرگز در هر startup تکرار نمی‌شود.
- برای صندوق‌های ورودی بزرگ (هدف طراحی: ۵۰,۰۰۰ پیام) فرایند نباید ANR، freeze UI یا تخلیه باتری قابل توجه ایجاد کند؛ بودجه عملکردی در بخش 16 تعریف شده است.

### OTP

- تشخیص الگوهای کد یک‌بارمصرف در متن فارسی و انگلیسی.
- نمایش action «کپی کد» در preview گفتگو/اعلان، بدون اینکه متن پیام به سرور ارسال شود.
- تشخیص OTP نباید پیام را به‌طور خودکار پاک، قرنطینه یا برای سرور ارسال کند.
- اگر پیام از فرستنده معتبر بانکی/سرویس باشد، در طبقه Banking/OTP قرار بگیرد.
- Android 17 و رفتارهای OTP protection در تست‌های API 37 بررسی شوند. Default SMS Handler در مسیر استاندارد SMS از تأخیر عمومی OTP مستثناست؛ بااین‌حال WebOTP و تغییرات بعدی سیستم باید مجدداً بررسی شوند.

## 9. ارسال زمان‌بندی‌شده و پیش‌نویس

### Drafts

- ذخیره خودکار متن، گیرندگان، پیوست‌های انتخاب‌شده و SIM انتخابی.
- حفظ draft در خروج ناگهانی Activity/process death.
- ذخیره امن reference پیوست؛ در صورت عدم دسترسی به URI، به کاربر اعلام شود و ارسال بی‌صدا انجام نشود.

### Scheduled Messages

- کاربر تاریخ و ساعت را با timezone محلی انتخاب کند.
- امکان ویرایش، لغو، ارسال فوری و مشاهده صف برنامه‌ریزی‌شده.
- زمان، متن، گیرنده، SIM، نوع پیام و پیوست‌ها تا زمان ارسال ذخیره شوند.
- زمان‌بندی دقیق از AlarmManager استفاده کند؛ `SCHEDULE_EXACT_ALARM` ممکن است از Android 12 به بعد به دسترسی ویژه کاربر نیاز داشته باشد و در نصب جدید Android 14+ لزوماً از پیش مجاز نیست.
- اگر کاربر دسترسی دقیق را نداد، PAKAT باید توضیح دهد و فقط با انتخاب کاربر به زمان‌بندی تقریبی از طریق WorkManager/inexact alarm برود. ارسال با زمان نامطمئن نباید به‌عنوان «دقیق» معرفی شود.
- پس از reboot، تغییر timezone، تغییر ساعت و اعطای مجوز exact alarm، زمان‌بندی‌ها بازسازی/محاسبه شوند.
- اگر Default SMS role از دست رفت، ارسال زمان‌بندی‌شده تا برگشت نقش Pause شود و پیام گم نشود.
- اگر SIM انتخابی دیگر در دسترس نبود، ارسال متوقف شود و به کاربر اعلان failure/نیاز به انتخاب مجدد داده شود.

## 10. Contacts — خواندن سیستم، پروفایل اختصاصی

- PAKAT فقط با `READ_CONTACTS` دفترچه تلفن اندروید را بخواند.
- هیچ API برای INSERT/UPDATE/DELETE مخاطب سیستم استفاده نشود.
- شروع گفتگو از Contact Picker/فهرست داخلی مخاطبان.
- نمایش نام، عکس، شماره‌ها و چند شماره برای یک contact.
- Favorites، دسته‌بندی اختصاصی، نام مستعار شماره، trusted sender، mute و notification policy در Room ذخیره شوند.
- پروفایل مخاطب می‌تواند تاریخچه گفتگوها، آمار محلی، شماره‌های متصل، تنظیمات اعلان و وضعیت اعتماد را نشان دهد.
- برای مخاطبی که از سیستم حذف/تغییر کرده، metadata اختصاصی بی‌دلیل پاک نشود؛ orphaned contact data قابل اتصال مجدد یا حذف دستی باشد.
- normalize شماره براساس E.164 در صورت امکان و country context؛ فرستنده‌های short code/alphanumeric به‌عنوان آدرس مستقل ذخیره شوند.

## 11. اعلان‌ها و یکپارچگی Android

### 11.1 دسته‌بندی پیش‌فرض پیشنهادی

| دسته | رفتار پیش‌فرض |
|---|---|
| Personal | اعلان فوری با preview مطابق تنظیم lock screen |
| Banking / OTP | اعلان فوری پس از ثبت پایدار پیام؛ action کپی کد فقط با تشخیص مطمئن |
| Service / Transactional | اعلان عادی و محافظه‌کارانه |
| Promotions | اعلان **بی‌صدا و قابل‌مشاهده** (low priority، بدون sound/vibration)؛ خاموش نیست و کاربر می‌تواند خاموش/بلند کند |
| Quarantine | بدون اعلان عادی؛ شمارنده قرنطینه و digest اختیاری با فعال‌سازی کاربر |
| مشکوک به فیشینگ در پیام بانکی/OTP | پیام در Inbox باقی بماند، هشدار امنیتی برجسته بگیرد و به‌صورت خودکار قرنطینه نشود |

توجه: پیش‌فرض Promotions عمداً «خاموش» نیست. خاموش‌بودن اعلان بر اساس دسته AI، عملاً پنهان‌سازی پیام است و دقت دسته‌بندی را به سطح دقت قرنطینه گره می‌زند؛ پیام‌های مهمی که اشتباهاً Promotion طبقه‌بندی شوند (مثل کد رهگیری پیک) باید اعلان بی‌صدا但仍 قابل مشاهده بگیرند.

**سیاست ترکیب sender و message:** طبقه‌بندی و قرنطینه در سطح پیام انجام می‌شود، نه کل thread یا تمام پیام‌های یک sender. یک سرشماره ممکن است پیام تبلیغاتی و بانکی هر دو بفرستد؛ بنابراین سابقه sender فقط یک سیگنال است و اجازه ندارد پیام OTP/بانکی را به‌صورت کورکورانه پنهان کند.

### 11.2 قابلیت‌های اعلان اندروید

- استفاده از `NotificationCompat.MessagingStyle` / `Notification.MessagingStyle` و `Person` برای اعلان‌های مکالمه‌ای استاندارد.
- ایجاد و نگهداری Long-lived Conversation Shortcuts در صورت واجد شرایط بودن سیستم/نسخه اندروید، با پیوند پایدار به conversation.
- **Lifecycle شورتکات‌ها:** شورتکات هر گفتگو با اولین تعامل/اعلان ساخته می‌شود (ساخت eager برای همه گفتگوها ممنوع است)؛ سقف تعداد مطابق محدودیت سیستم با سیاست LRU مدیریت می‌شود؛ با Archive/Mute به‌روز و با حذف گفتگو حذف می‌شود.
- پاسخ سریع در خود اعلان با `RemoteInput` و action مناسب؛ پیام پاسخ‌داده‌شده باید از مسیر استاندارد ارسال SMS و status callback عبور کند.
- action «علامت‌گذاری به‌عنوان خوانده‌شده» با به‌روزرسانی سازگار Telephony Provider و metadata محلی.
- action «کپی کد» برای OTP فقط در صورت تشخیص مطمئن و بدون ثبت OTP در log.
- پشتیبانی از اعلان مکالمه‌ای که توسط Android Auto و Wear OS قابل ارائه/تعامل باشد؛ برای فضای Conversations اندروید، `MessagingStyle` باید به Long-lived Shortcut معتبر همان conversation متصل شود. در نسخه اول نیاز به اپ مستقل Wear OS نیست، اما سازگاری notification actionها باید روی دستگاه‌های واقعی بررسی شود.
- اعلان‌های چندپیامی باید از پیام درست، timestamp، sender و SIM قابل‌اعتماد استفاده کنند؛ preview مطابق privacy setting کاربر باشد.
- **Grouping:** وقتی چند گفتگوی متفاوت پیام خوانده‌نشده دارند، اعلان‌ها به‌صورت گروهی با notification خلاصه (summary) نمایش داده شوند؛ رد کردن خلاصه نباید وضعیت خوانده‌شدن را تغییر دهد.

### 11.3 کنترل کاربر

- تنظیم جداگانه برای هر دسته: روشن/خاموش، اهمیت، صدا، ویبره، preview، lock-screen visibility.
- override در سطح conversation/contact.
- mute موقت/دائمی.
- Notification Channelهای بومی Android؛ تنظیمات سیستم می‌توانند بر تنظیمات داخلی اولویت داشته باشند و UI باید این تفاوت را توضیح دهد.
- اعلان قرنطینه به‌صورت پیش‌فرض silent/off؛ digest اختیاری فقط با فعال‌سازی کاربر.
- کاربر بتواند quick reply و mark-as-read را از صفحه تنظیمات اعلان‌ها فعال/غیرفعال کند، مشروط بر قابلیت سیستم‌عامل.
- از RemoteViews سفارشی و پرحجم اجتناب شود؛ اولویت با MessagingStyle استاندارد و actionهای سیستم باشد.

### 11.4 رفتار unread و قرنطینه

- هنگام قرنطینه، مقدار اصلی `read`/`seen` پیام در Telephony Provider باید حفظ و در metadata قرنطینه snapshot شود؛ صرف انتقال UI به Quarantine نباید پیام را به‌عنوان خوانده‌شده ثبت کند.
- شمارنده Inbox عادی، پیام قرنطینه‌شده را نشمارد و شمارنده قرنطینه مستقل باشد.
- هنگام Release از قرنطینه، همان read state ذخیره‌شده بازگردانده شود؛ فقط اگر کاربر عمداً پیام را در صفحه قرنطینه باز/خوانده باشد، state به Read تغییر کند.
- اگر reconciliation با Provider شکست خورد، metadata قرنطینه و پیام حفظ شوند و وضعیت ناسازگار به‌صورت خاموش رها نشود؛ repair/retry لازم ثبت شود.
- همه تغییرات باید با تراکنش metadata، reconciliation با Provider و تست race condition انجام شوند.

### 11.5 سرکوب اعلان گفتگوی باز (In-App Suppression)

- وقتی PAKAT در foreground است، کاربر **در همان گفتگو** است و **در انتهای timeline** قرار دارد، پیام جدید آن گفتگو بدون اعلان و به‌صورت زنده در UI نمایش داده می‌شود.
- اگر کاربر در تاریخچه بالاتر اسکرول کرده باشد، پیام جدید اعلان می‌گیرد و در داخل صفحه یک affordance «پرش به آخر» نمایش داده می‌شود.
- suppression فقط اعلان است: پیام همچنان در Provider ثبت، در آمار شمرده و در صورت خروج کاربر از گفتگو، unread badge می‌گیرد.
- این رفتار با تنظیم کاربر قابل خاموش‌کردن است (پیش‌فرض: روشن).
- پیام‌های گفتگوهای دیگر همیشه طبق سیاست بخش 11.1 اعلان می‌گیرند.

## 12. بکاپ و بازیابی آفلاین

### 12.1 سیاست

- فضای ابری PAKAT وجود ندارد.
- بکاپ به فایل محلی توسط Storage Access Framework صادر می‌شود.
- فایل بکاپ رمزنگاری‌شده و با رمز انتخابی کاربر محافظت می‌شود.
- Android Auto Backup / انتقال خودکار ابری برای داده‌های حساس برنامه باید غیرفعال و با `dataExtractionRules` / `fullBackupContent` به‌طور صریح exclude شود؛ این exclusion به‌طور مشخص شامل DB رمزنگاری‌شده، FTS، WAL/SHM، کلید wrap‌شده، فایل‌های Trash و پیوست‌های رمزنگاری‌شده است. فقط فایل backup خروجی که خود PAKAT با AEAD ساخته است قابل انتقال/بازیابی است؛ رفتار انتقال OEM نیز تست شود.
- هیچ متن SMS، مخاطب، بکاپ یا Personal AI Profile به GitHub ارسال نمی‌شود.

### 12.2 انتخاب ماژول‌های بکاپ

کاربر می‌تواند هر گروه را مستقل انتخاب کند:

1. SMS Messages (پیام‌های فعال و snapshot پیام‌های متنی موجود در Trash).
2. MMS & Media attachments (پیوست‌های فعال و snapshotهای پیوست موجود در Trash).
3. Conversation metadata (Pin, Archive, Mute, folders, custom titles, labels، local reactions، quarantine/release metadata و وضعیت‌های قابل بازیابی).
4. App Settings (language, theme, palette, home layout, notification policies, SIM preferences, برچسب‌های سفارشی SIM).
5. Sender Reputation & Trust Lists (reputation-flagged senders, trusted senders, user exceptions).
6. **Personal AI Profile** (تنها داده یادگیری/شخصی‌سازی محلی AI).

**AI Core عمومی، مدل پایه، rule database عمومی و لیست‌های توزیع‌شده عمومی داخل فایل بکاپ قرار نمی‌گیرند.** این‌ها پس از نصب مجدد از APK baseline یا GitHub AI Core قابل بازیابی‌اند. گزینه UI باید به‌صراحت «Personal AI Profile» نام داشته باشد تا با AI Core عمومی اشتباه نشود.

### 12.3 فرمت و امنیت فایل

- Container اختصاصی **نسخه‌دار** با ساختار زیر:
  - Header خامِ قابل‌خواندن: `formatVersion`، تاریخ ایجاد، فهرست بخش‌های موجود (بدون محتوا)، پارامترهای KDF (الگوریتم، salt، iterations/memory)، اندازه chunk.
  - Payload به‌صورت **chunked AEAD**: داده به chunkهای با اندازه ثابت تقسیم و هر chunk با AES-256-GCM و nonce تصادفی مستقل رمزنگاری می‌شود؛ AAD هر chunk شامل `formatVersion` + شناسه بخش + شماره chunk + hash هدر است تا جابه‌جایی/حذف chunk قابل تشخیص باشد.
  - در انتهای فایل، manifest شامل digest همه chunkها و شمارش کل.
- این ساختار streaming، fail-safe و در حد امکان قابل resume می‌کند: خرابی یک chunk به معنی ناخوانایی کل فایل نیست و بخش‌های سالم قابل استخراج‌اند.
- کلید از password با KDF مقاوم **Argon2id** (پارامترها benchmark‌شده روی دستگاه پایه؛ پیاده‌سازی native بررسی‌شده و سازگار با 16KB page size) استخراج شود. Salt تصادفی و مستقل برای هر backup.
- authentication tag هر chunk هنگام restore بررسی شود؛ کلید رمزنگاری در فایل plaintext ذخیره نشود.
- نام فایل شامل تاریخ/نسخه قابل خواندن باشد، اما اطلاعات شخصی/شماره پیام داخل filename نیاید.
- فضای موقت پس از اتمام/خطا پاک‌سازی شود.

### 12.4 Restore

- پیش‌نمایش محتویات، تعداد پیام‌ها/پیوست‌ها و بخش‌های موجود پیش از تأیید.
- دو حالت: **Merge (پیش‌فرض)** و **Replace (با warning و تأیید مجدد)**.
- **معناشنسی Replace (الزامی):** Replace یک عملیات مخرب است و مشمول همان قواعد fail-closed بخش 4.1.1 است:
  1. تنها با DB سالم و integrity تأییدشده قابل اجراست.
  2. پیش از هر حذف، از پیام‌های فعال فعلی یک **بکاپ ایمنی pre-replace** (با همان فرمت رمزنگاری‌شده) ساخته و اعتبارسنجی می‌شود؛ کاربر مکان ذخیره آن را انتخاب می‌کند.
  3. حذف ردیف‌های فعلی Provider پیام‌به‌پیام و با همان gating مسیر Delete Forever (snapshot + commit + read-back) انجام می‌شود.
  4. اگر هر مرحله شکست بخورد، فرایند متوقف، پیام‌های باقی‌مانده دست‌نخورده می‌مانند و هیچ حذف ناقص بدون گزارش باقی نمی‌ماند.
  5. در DB unhealthy، Replace به‌کلی غیرفعال است (فقط Merge ممکن باشد) و علت به کاربر اعلام می‌شود.
- پیام‌ها از طریق مسیرهای مجاز Telephony Provider و فقط وقتی PAKAT نقش لازم را دارد restore شوند؛ Room صرفاً metadata را بازیابی کند.
- جلوگیری از duplicate با fingerprint ترکیبی از sender, timestamp, body, type و شناسه منبع بکاپ؛ fingerprint تنها جایگزین provider ID نیست.
- **سیاست MMS restore (best-effort با جداسازی):** restore پیام‌های SMS مسیر اصلی است و هرگز به موفقیت MMS گره نمی‌خورد. درج MMS با parts/attachments در Provider best-effort است؛ موارد ناموفق در یک گزارش restore فهرست می‌شوند، محتوایشان در فایل بکاپ باقی می‌ماند (قابل مشاهده در viewer اختصاصی) و رسانه‌آن‌ها به‌صورت فایل قابل خروجی‌گیری است. شکست MMS هرگز باعث شکست کل restore یا حذف داده‌های بازیابی‌شده SMS نمی‌شود.
- اگر دسترسی/نقش لازم وجود ندارد، restore پیام‌ها اجرا نشود ولی به کاربر توضیح داده شود.
- پیوست‌های MMS پس از restore باید با URIهای جدید و مجوز دسترسی معتبر باز شوند.
- امکان import/export جداگانه Personal AI Profile وجود داشته باشد.

### 12.5 خروجی‌های دیگر

- CSV برای فهرست پیام‌ها/گزارش‌ها با هشدار درباره محتوای حساس و بدون ادعای backup کامل.
- JSON برای داده ساخت‌یافته/انتقال برنامه‌نویسی؛ در صورت export بدون encryption، هشدار داده شود.
- CSV/JSON جایگزین فایل Backup رمزنگاری‌شده نیستند.

## 13. آمار و گزارش‌ها

- شمار پیام‌های دریافتی/ارسالی در بازه زمانی.
- تعداد گفتگوهای فعال، unread، pinned و archived.
- تعداد پیام‌های طبقه‌بندی‌شده، quarantined، released و false positive/false negative گزارش‌شده.
- آمار بر اساس دسته و تاریخ.
- مدل/AI Core version هنگام تشخیص برای audit محلی ثبت شود.
- هیچ آمار یا محتوایی به telemetry سرور ارسال نشود.
- داده‌های آمار از provider و Room ترکیب شوند و امکان پاک‌سازی داده تحلیلی محلی باشد.

## 14. انتشار و به‌روزرسانی با دو مخزن مستقل GitHub

### 14.1 ساختار مخزن‌ها و سطح دسترسی

پروژه از ابتدا به دو repository مستقل تقسیم می‌شود:

| Repository | Visibility | مسئولیت |
|---|---|---|
| `PAKAT-App` | **Private** در مرحله توسعه شخصی؛ انتشار عمومی فقط با تصمیم جداگانه مالک | کد Kotlin/Compose، داده و metadata محلی، UI، Telephony، backup و APK |
| `PAKAT-AI-Core` | **Public از ابتدا** | منبع/ابزار AI Core، مدل‌های عمومی، قوانین declarative، manifestها و GitHub Releases بسته‌های AI |

نام‌های بالا نام پیشنهادی مخزن‌اند و مالک/namespace واقعی هنگام ایجاد مخزن تعیین می‌شود. هیچ وابستگی build-time بین دو repository لازم نیست؛ Application فقط قرارداد package/manifest نسخه‌دار AI Core را مصرف می‌کند.

مخزن عمومی AI Core نباید شامل SMS کاربران، شماره تلفن واقعی، Personal AI Profile، backup، داده قابل‌شناسایی یا گزارش خطای حاوی محتوای پیام باشد. داده آموزشی/ارزیابی قابل انتشار باید synthetic، دارای مجوز روشن یا با رضایت و ناشناس‌سازی معتبر تهیه شود. انتشار یک مدل عمومی به معنی انتشار پروفایل شخصی کاربران نیست.

توزیع آپدیت AI Core در v1 صرفاً از GitHub انجام می‌شود؛ این تصمیم مالک است و به‌عنوان ریسک پذیرفته‌شده در Risk Register سند 04 ثبت شده است.

### 14.2 به‌روزرسانی AI Core

- `PAKAT-AI-Core` از ابتدا Public است؛ بنابراین index، manifest و Release assets آن برای دانلود عمومی بدون توکن قابل دسترس خواهند بود.
- AI Core tag: `ai-vMAJOR.MINOR.PATCH` و release workflow کاملاً مستقل.
- Application فقط `updates/stable/ai-core.json` یا endpoint/versioned index اختصاصی AI Core را می‌خواند؛ از `/releases/latest` مشترک و مبهم استفاده نمی‌شود.
- دریافت AI Core هیچ credential یا GitHub token از کاربر نمی‌خواهد.
- اولین بررسی/دانلود آپدیت AI Core فقط پس از رضایت صریح کاربر در onboarding انجام می‌شود (سند 03 بخش 6.1)؛ پس از آن Auto Update مطابق تنظیمات کار می‌کند.

### 14.3 به‌روزرسانی Application در دوره Private

- چون `PAKAT-App` خصوصی است، بررسی/دانلود ناشناس GitHub Release برای آن ممکن نیست.
- در دوره خصوصی، مسیر پایه به‌روزرسانی دستی است: PAKAT صفحه Release/راهنمای دانلود را باز می‌کند؛ کاربر در مرورگر یا کلاینت رسمی GitHub با حساب مجاز خود وارد می‌شود، APK امضاشده را دریافت و نصب را با تأیید Android انجام می‌دهد.
- نسخه خصوصی می‌تواند Application Version و changelog محلی را نشان دهد، اما نباید ادعای auto-update ناشناس یا دانلود بدون احراز هویت داشته باشد.
- **هرگز Personal Access Token، کلید خصوصی یا credential ثابت GitHub داخل APK، منابع، assets، Remote Config یا فایل قابل استخراج برنامه قرار نگیرد.**
- افزودن OAuth/Device Flow برای دانلود از مخزن خصوصی فقط در صورت نیاز آینده و با طراحی امنیتی مجزا قابل بررسی است؛ برای فاز شخصی، پیچیدگی و سطح حمله آن توصیه نمی‌شود.

### 14.4 پس از عمومی‌شدن مخزن Application

- پس از آنکه مالک `PAKAT-App` را عمداً Public کرد، بررسی و دانلود ناشناس Release می‌تواند به‌صورت in-app فعال شود.
- manifest نسخه اپ با مسیر مستقل مانند `updates/stable/app.json` منتشر می‌شود.
- فعال‌سازی مسیر عمومی باید از تنظیمات release/build انجام شود؛ به کد مخزن خصوصی و public یکسان، توکن مخفی اضافه نمی‌شود.

### 14.5 Signing و Workflow — از مرحله Private هم لازم‌الاجرا

- Application tag: `app-vMAJOR.MINOR.PATCH`؛ فقط در `PAKAT-App`.
- AI Core tag: `ai-vMAJOR.MINOR.PATCH`؛ فقط در `PAKAT-AI-Core`.
- workflowهای دو مخزن نباید artifact یا release یکدیگر را بسازند.
- کلید امضای APK و کلید امضای AI Core مستقل‌اند.
- کلید release APK در سورس/مخزن ذخیره نشود؛ پشتیبان آفلاین امن از کلید الزامی است.
- برای امضای AI Core، روش ترجیحی signing خارج از runner یا سرویس امضای محدود و ممیتی‌پذیر است؛ کلید خصوصی بلندمدت نباید بی‌دلیل در اختیار CI عمومی باشد.
- انتشار APK خصوصی در این مرحله از طریق GitHub احراز هویت‌شده و نصب دستی کاربر انجام می‌شود؛ هیچ in-app updater برای دریافت Release خصوصی وجود ندارد.

### 14.6 In-app APK updater — فقط پس از Public شدن `PAKAT-App`

تمام موارد این بخش تا زمانی که مالک مخزن `PAKAT-App` را عمداً Public نکرده و مسیر انتشار عمومی را فعال نکرده است، غیرفعال و خارج از محدودهٔ APK خصوصی هستند:

- بررسی manifest عمومی نسخه اپ و دریافت ناشناس Release فقط پس از Public شدن مخزن Application مجاز است.
- در مسیر in-app updater عمومی، hash، امضای manifest و تطبیق signing certificate با نسخه نصب‌شده بررسی شود؛ نصب نهایی از Android Package Installer و با تأیید کاربر است.
- قطع اینترنت، hash/signature نامعتبر، دانلود ناقص یا لغو نصب نباید نسخه فعال را مختل کند.
- فعال‌سازی مسیر عمومی از تنظیمات release/build انجام شود؛ هیچ PAT یا credential خصوصی به APK افزوده نشود.

## 15. امنیت و حریم خصوصی

- هیچ backend کاربردی، حساب یا cloud sync وجود ندارد.
- دسترسی اینترنت فقط برای update metadata و assetهای GitHub باشد.
- پیام‌ها، شماره‌ها، مخاطبان و Personal AI Profile در درخواست‌های update یا telemetry گنجانده نشوند.
- URLهای پیام قبل از باز شدن قابل warning باشند؛ اپ نباید link preview را خودکار از سرور مقصد دریافت کند مگر در آینده با opt-in صریح و مدل حریم خصوصی جدید.
- فایل‌های بکاپ با رمزنگاری احراز اصالت‌شده محافظت شوند.
- دیتابیس محلی، FTS و Trash با SQLCipher/راهکار هم‌سطح رمزنگاری شوند؛ کلید DB با Android Keystore محافظت شود و key-loss policy بخش 4.1.1 اجرا شود.
- خطای بازشدن/اعتبارسنجی DB فقط برای دسترسی به Room و عملیات مخرب fail-closed است؛ دریافت SMS باید fail-open بماند و طبق بخش 6.1 در Provider ثبت و با verdict مؤثر `Unknown` اعلان شود. حذف از Telephony Provider در این وضعیت ممنوع است.
- receiverها و exported components حداقل permission لازم را داشته باشند.
- deeplinkهای داخلی validate شوند؛ داده پیامک به‌عنوان دستور/کد اجرا تفسیر نشود.
- Logها نباید متن کامل SMS، شماره کامل یا OTP را شامل شوند؛ در debug نیز masking اجباری است.
- **Crash/Diagnostics محلی (opt-in):** برای اشکال‌زدایی توسعه‌دهنده بدون شکستن سیاست no-telemetry، یک crash log محلی opt-in تعریف می‌شود: فقط stack trace و reason code (بدون متن پیام، شماره یا OTP — با masking)، retention کوتاه (پیشنهاد ۷ روز)، ذخیره در DB رمزنگاری‌شده، غیرفعال‌شدن با پاک‌سازی داده، و export فقط دستی از مسیر Share پس از نمایش preview محتوا به کاربر. هیچ ارسال خودکار وجود ندارد.
- گزارش خطای تشخیص و feedback برای بهبود AI به‌صورت محلی نگهداری می‌شود. هیچ SMS یا متن پیام به‌طور خودکار upload نمی‌شود؛ اگر کاربر قصد ارسال گزارش برای توسعه را داشت، باید ابتدا محتوای گزارش را ببیند، داده‌های شناسایی‌کننده را redacted کند و سپس فایل را خودش export/share کند.
- App Lock/PIN جزو نسخه اول نیست. توجه: کلید DB عمداً به احراز هویت کاربر وابسته نیست (بخش 4.1.1)؛ بنابراین App Lock آینده صرفاً یک لایه محافظ UI است و نباید به‌عنوان حفاظت داده معرفی شود.
- SMS/MMS ذاتاً رمزنگاری سرتاسری ندارد؛ PAKAT نباید ادعای E2EE برای پیامک شبکه تلفن همراه داشته باشد.

## 16. کیفیت، کارایی و تاب‌آوری

### 16.1 بودجه‌های عددی (اولیه؛ پس از baseline device test قابل بازنگری)

| مورد | بودجه اولیه |
|---|---|
| حجم APK (شامل Base AI Pack) | ≤ 40 MB |
| حجم مدل پایه AI داخل APK | ≤ 10 MB |
| تأخیر دریافت تا post اعلان (مسیر سالم، بدون ML) | p95 < 1s روی دستگاه میان‌رده |
| مسیر سریع Rule/OTP (fast path) | p95 < 50ms |
| inference کامل ML برای یک SMS | p95 < 300ms (مطابق سند 02) |
| cold start تا Inbox تعاملی | ≤ 2.5s روی دستگاه میان‌رده |
| ساخت ایندکس اولیه ۵۰k پیام | بدون ANR/تخلیه باتری قابل توجه؛ قابل لغو؛ از سرگیری از محل توقف |

هر رگرسیون بیش از ۱۰٪ نسبت به baseline ثبت‌شده در CI باید مانع merge شود (سند 04، دروازه Performance).

### 16.2 اصول عملکردی

- UI اصلی بدون load کل تاریخچه پیام در حافظه باز شود؛ paging الزامی.
- فهرست گفتگوها و پیام‌ها با Paging/limit و diff مناسب.
- پردازش متن و AI روی Main Thread ممنوع.
- دریافت پیام در صورت خرابی AI همچنان موفق و پایدار باشد.
- مصرف حافظه و حجم مدل پایه در نسخه نخست محدود باشد؛ اندازه نهایی مدل پس از ارزیابی انتخاب شود.
- عملیات دیتابیس تراکنشی و دارای migration تست‌شده باشد.
- crash در receiver باعث ازدست‌رفتن SMS نشود؛ مسیر recovery و idempotency اجباری است.
- App update / AI update در صورت قطع اینترنت یا کمبود فضا به نسخه نیمه‌نصب‌شده منجر نشود.

## 17. تست و معیار پذیرش

### 17.1 ماتریس دستگاه

- Android API 30 تا 37.
- حداقل یک دستگاه Pixel/AOSP، Samsung، Xiaomi/HyperOS و یک دستگاه با dual SIM واقعی.
- حداقل یک دستگاه/emulator با اعمال 16KB page size (Android 15+).
- SIM تک‌سیم، دو سیم فیزیکی، eSIM در صورت دسترس بودن.
- صفحه کوچک، عادی و بزرگ؛ portrait/landscape و multi-window.

### 17.2 تست‌های الزامی

**Default SMS / Provider**
- اعطای Role، رد Role، لغو Role پس از نصب، انتقال Role از اپ دیگر.
- دریافت SMS تک‌بخشی و چندبخشی (با تأیید UDH: مرجع، تعداد و ترتیب اجزا؛ و رفتار بخش‌های بدون UDH به‌عنوان پیام مستقل).
- دریافت MMS با متن، تصویر و چند part.
- عدم duplicate در process death و retry.
- sync صحیح read/unread، delete/restore و تغییرات Provider.
- تست نصب سایدلودشده: پیش از Default SMS role فقط صفحه توضیحی دیده شود و هیچ Query به Telephony Provider اجرا نشود؛ پس از اعطای Role، خواندن Provider روی دستگاه واقعی تأیید شود.
- تست SQLCipher: کپی DB، FTS، WAL/journal و Trash نباید متن SMS را به‌صورت plaintext نشان دهد؛ تست شامل migration، temp files و process kill باشد.
- تست Key Loss/Keystore unavailable/DB corruption: هیچ reset خاموش یا fallback plaintext رخ ندهد؛ تمام مسیرهای حذف از Provider fail-closed باشند.
- تست مسیر دریافت با `DB_UNAVAILABLE`، `KEY_UNAVAILABLE`، key loss، DB corruption و migration failure: SMS تک‌بخشی و چندبخشی باید بدون بازشدن Room در Telephony Provider درج پایدار و idempotent شود؛ اعلان مستقل از DB صادر/تلاش شود؛ verdict مؤثر `Unknown` باشد؛ هیچ AI/FTS/Room write، quarantine یا delete رخ ندهد.
- تست recovery پس از DB unhealthy: پس از بازیابی کلید/DB، reconciliation از Provider پیام‌های فاقد metadata را پیدا کند، بدون duplicate آن‌ها را sync و فقط پس از آن AI را اجرا کند؛ شکست WorkManager enqueue نباید پیام را از دسترس خارج کند.
- تست جداسازی fail-open/fail-closed: با DB unhealthy دریافت و اعلان مجاز بماند، اما Delete-to-Trash، Delete Forever، bulk delete، cleanup و فاز حذف Replace-restore روی Provider بدون side effect مسدود باشند.
- تست Trash: فقط پس از snapshot encrypted commit + read-back + integrity success حذف Provider انجام شود؛ DB بازنشدنی یا خراب باید حذف را مسدود کند.
- تست restore با backup رمزنگاری‌شده و رفتار fresh-DB فقط پس از تأیید صریح کاربر.

**Platform Compliance**
- نصب و اجرای کامل (باز/بسته شدن DB و inference) روی دستگاه/emulator اعمال‌کننده 16KB page size.
- رفتار edge-to-edge روی همه صفحات اصلی: بدون overlap با status/nav bar و IME؛ composer زیر کیبورد نرود.
- predictive back و انیمیشن پیش‌نمایش روی مسیرهای اصلی.
- SplashScreen استاندارد روی Android 12+.
- چرخش/foldable/multi-window بدون از دست رفتن draft و state.

**Sending / SIM**
- ارسال فارسی UCS-2، انگلیسی GSM-7، پیام بلند، پیام خالی نامعتبر.
- send callback، delivery callback، no service، invalid subscription، SIM removal.
- ارسال MMS با SIMهای مختلف و خطای APN.
- برچسب سفارشی SIM: ذخیره، نمایش در همه UIها، رفتار پس از تعویض/حذف سیم‌کارت.

**System Block**
- مسدودسازی با `BlockedNumberContract` فقط با تأیید صریح: اعمال، تأیید اثر سیستمی، نمایش در فهرست فرستندگان مسدود، Unblock درون‌برنامه‌ای.
- عدم امکان مسدودسازی توسط هر مسیر خودکار (rule/reputation/مدل).
- رفتار هنگام از دست رفتن نقش Default SMS.

**Features**
- draft، schedule، reboot، timezone change، permission denied برای exact alarm.
- archive, pin, mute, folders, trash, restore, bulk operations.
- search با ارقام فارسی/عربی/لاتین و نیم‌فاصله، voice search (و fallback روی دستگاه بدون سرویس تشخیص گفتار) و location filter مبتنی بر مکان‌های استخراج‌شده از متن بدون مجوز GPS.
- ساخت ایندکس اولیه روی صندوق بزرگ (هدف ۵۰k پیام): پیشرفت، لغو، ادامه، عدم freeze، عدم duplicate پس از ادامه.
- OTP، link detection، reaction محلی و حالت اختیاری Tapback-SMS؛ parse ورودی فقط در صورت association مطمئن.
- sender مختلط: پیام تبلیغاتی و پیام OTP از یک sender؛ قرنطینه فقط در سطح پیام و عدم پنهان‌سازی خودکار OTP.
- Quarantine read/unread reconciliation، release و شمارنده جداگانه Inbox/Quarantine.

**Notifications & interoperability**
- MessagingStyle، Person، Conversation Shortcut، RemoteInput quick reply و mark-as-read.
- suppression اعلان گفتگوی باز: بدون اعلان هنگام مشاهده فعال گفتگو + در انتهای timeline؛ اعلان در صورت اسکرول به بالا؛ خاموش‌کردن toggle.
- grouping اعلان چندگفتگو با summary و semantics رد کردن.
- notification previews با privacy setting و channel overrides.
- سازگاری actionهای اعلان با Android Auto و Wear OS؛ روی سخت‌افزار/شبیه‌سازهای قابل دسترس تست شود.

**Privacy / Backup**
- بکاپ هر بخش به‌صورت مستقل.
- رمز اشتباه و فایل دستکاری‌شده (از جمله جابه‌جایی/حذف chunk) باید fail شود؛ chunkهای سالم قابل استخراج باشند.
- restore merge و replace: در Replace، ساخت pre-replace backup، gating حذف روی DB health و رفتار شکست midway تست شود.
- MMS restore best-effort: شکست MMS نباید SMS restore را متوقف کند؛ گزارش موارد ناموفق و خروجی رسانه.
- Personal AI Profile backup بدون مدل و rule database عمومی.
- عدم وجود متن SMS در logs و network payload.

**Updates**
- App release فقط App update را نشان دهد.
- AI release فقط AI update را نشان دهد.
- checksum/signature fail، manifest قدیمی، مدل ناسازگار، قطع اینترنت، storage کم و rollback.
- APK با کلید امضای متفاوت باید نصب نشود.
- هیچ درخواست شبکه‌ای پیش از رضایت صریح onboarding انجام نشود.

### 17.3 معیار پذیرش Release اولیه

- هیچ تست P0 مرتبط با دریافت/ارسال SMS، از دست‌رفتن پیام، duplicate ناخواسته یا leak متن پیام باز نباشد.
- تمام critical flows روی حداقل دو OEM و APIهای 30 و 37 تست شده باشند.
- تمام migrationهای Room در تست خودکار پوشش داده شوند.
- اپ در حالت offline قابل استفاده کامل برای SMS/MMS باشد (به‌جز قابلیت‌هایی که وابستگی واقعی به شبکه تلفن همراه دارند، مانند ارسال/دریافت و به‌روزرسانی online).
- بودجه‌های عددی بخش 16.1 روی دستگاه پایه اندازه‌گیری و ثبت شده باشند.
- changelog، privacy notice، license notices و راهنمای گرفتن Default SMS role آماده باشد.

---

## 18. تصمیم‌های باز فنی

1. **لایسنس پروژه:** انتخاب license مستقل برای `PAKAT-App` و `PAKAT-AI-Core` و بررسی سازگاری آن با کد، مدل، داده‌های آموزشی، فونت و dependencyهای third-party پیش از انتشار.
2. `applicationId` نهایی.
3. نام مالک/namespace واقعی دو repository؛ نام‌های پیشنهادی `PAKAT-App` (Private) و `PAKAT-AI-Core` (Public) هستند.
4. Hilt یا Koin.
5. انتخاب فونت فارسی و license آن.
6. پارامترهای نهایی Argon2id (memory/iterations/time) و اندازه chunk بکاپ پس از benchmark روی دستگاه پایه؛ ساختار فرمت در بخش 12.3 تعریف شده است.
7. نوع دقیق LiteRT model و tokenizer پس از نمونه‌سازی AI.
8. thresholdهای واقعی AI و ثبت reputation flag بر اساس validation dataset و precision/false-positive CI.
9. retention نهایی Quarantine/Trash.
10. سیاست دقیق group SMS/MMS در صورت تفاوت OEMها.
11. تصمیم نهایی در مورد export CSV/JSON: آیا محتوای کامل پیام صادر شود یا metadata-only به‌صورت پیش‌فرض.
12. جزئیات UX برای نمایش وضعیت دریافت دستی APK در دوره Private؛ auto-update عمومی فقط پس از Public شدن مخزن قابل فعال‌سازی است.
13. بازنگری بودجه‌های عددی بخش 16.1 پس از اولین benchmark واقعی روی دستگاه پایه.

## منابع رسمی توسعه

- [Telephony Provider و الزامات Default SMS App](https://developer.android.com/reference/android/provider/Telephony)
- [RoleManager / ROLE_SMS](https://developer.android.com/reference/android/app/role/RoleManager)
- [SmsManager و getSmsManagerForSubscriptionId](https://developer.android.com/reference/android/telephony/SmsManager)
- [BlockedNumberContract](https://developer.android.com/reference/android/provider/BlockedNumberContract)
- [AlarmManager و Exact Alarms](https://developer.android.com/develop/background-work/services/alarms)
- [Android 14 Exact Alarm behavior](https://developer.android.com/about/versions/14/changes/schedule-exact-alarms)
- [Android 17 Behavior Changes](https://developer.android.com/about/versions/17/behavior-changes-17)
- [Support 16 KB page sizes](https://developer.android.com/guide/practices/page-sizes)
- [Edge-to-edge enforcement](https://developer.android.com/develop/ui/views/layout/edge-to-edge)
- [Predictive back navigation](https://developer.android.com/develop/ui/views/touch-and-input/gestures/predictive-back)
- [Splash screen](https://developer.android.com/develop/ui/views/launch/splash-screen)
- [Android File-Based Encryption (FBE)](https://source.android.com/docs/security/features/encryption/file-based)
- [Android Keystore / hardware-backed keys](https://source.android.com/docs/security/features/keystore)
- [People and conversations notifications](https://developer.android.com/develop/ui/views/notifications/conversations)
- [Extend messaging notifications to Android Auto](https://developer.android.com/training/cars/communication/notification-messaging)
- [GitHub REST API — Releases](https://docs.github.com/en/rest/releases/releases)
- [GitHub REST API — Release assets](https://docs.github.com/en/rest/releases/assets)
- [LiteRT for Android](https://developers.google.com/edge/litert/android)


---

## Change Log

- **1.3.0:** تقویم جلالی به تصمیم قطعی تبدیل و به بخش 4.3/منابع اضافه شد؛ الزامات سازگاری پلتفرم (16KB، edge-to-edge، predictive back، SplashScreen) در بخش 3.1؛ تعریف FTS به‌صورت ایندکس مشتق rebuildable و سیاست sync آن در بخش 4.1؛ افزودن نمای مدل داده (بخش 4.4)؛ جزئیات UDH برای multipart در 6.1؛ اصلاح API سیم‌کارت و افزودن برچسب سفارشی SIM در 6.5؛ بخش 7.5 مسدودسازی سیستمی با BlockedNumberContract؛ تجربه indexing اولیه در بخش 8؛ fallback جست‌وجوی صوتی؛ اعلان‌ها: پیش‌فرض silent-visible برای Promotions، suppression گفتگوی باز (11.5)، grouping و lifecycle شورتکات؛ فرمت بکاپ chunked AEAD با AAD و نسخه (12.3)؛ معناشنسی Replace و سیاست MMS restore best-effort (12.4)؛ crash/diagnostics محلی opt-in (بخش 15)؛ بودجه‌های عددی (بخش 16.1)؛ تست‌های جدید در 17.2؛ حذف Undo/Delay Send از محدوده v1؛ اصلاح ترتیب Change Log.
- **1.2.1:** تفکیک fail-open دریافت از fail-closed عملیات مخرب؛ تعریف شاخهٔ DB unhealthy با Provider insert، notification و verdict مؤثر Unknown؛ reconciliation پس از recovery؛ محدودکردن in-app APK updater به پس از Public شدن `PAKAT-App`؛ افزودن تصمیم باز license پروژه.
- **1.2:** رمزنگاری DB/FTS/Trash با SQLCipher و Android Keystore؛ تعریف مدل تهدید همراه با Android FBE؛ سیاست صریح Key Loss و fail-closed؛ ممنوعیت حذف از Provider در صورت بازنشدن یا تأییدنشده‌بودن DB؛ حذف Preview پیش از Default SMS role؛ اصلاح مجوزهای دوره Private؛ تغییر Android 10+ به Android 11+ و تست‌های پذیرش مرتبط.
- **1.1:** جداسازی مخزن خصوصی Application از مخزن عمومی AI Core؛ مسیر به‌روزرسانی متفاوت در دوره Private؛ واکنش بومی با ارسال Tapback اختیاری؛ اعلان‌های مکالمه‌ای اندروید و سازگاری Android Auto/Wear OS؛ Voice Search/Location Filter؛ fast-path OTP؛ قرنطینه پیام‌محور و اصلاح امنیت mixed-sender؛ قرائت مجدد مدل ریسک با P_category/P_ml_risk/P_final.
