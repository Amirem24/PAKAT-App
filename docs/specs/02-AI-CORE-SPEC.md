# PAKAT — AI Core Specification

**نام محصول:** پاکت (PAKAT)  
**سند:** Offline AI Engine + Independent Online AI Core Update Specification  
**دامنه:** تشخیص اسپم/تبلیغات/فیشینگ، حالت‌های حفاظت، یادگیری شخصی، اعتبار فرستنده، قرنطینه و به‌روزرسانی مستقل  
**نسخه سند:** 1.3.0  
**اصل معماری:** AI کاملاً روی دستگاه اجرا می‌شود؛ اینترنت فقط برای دریافت بسته‌های امضاشده AI Core از مخزن عمومی مستقل GitHub است.

---

## 1. هدف، دامنه تحلیل و اصول طراحی

AI Core باید پیام‌های دریافتی را با تمرکز اولیه بر زبان فارسی ایران تحلیل کند و بین پیام‌های شخصی، خدماتی، بانکی، تبلیغاتی، اسپم، فیشینگ و کلاهبرداری تمایز بگذارد. هدف فقط طبقه‌بندی «Spam / Not Spam» نیست؛ سیستم باید زمینه، فرستنده، الگوی ارسال و احتمال آسیب را هم در نظر بگیرد.

### دامنه تحلیل در v1 (صریح)

- **SMS:** مسیر کامل تحلیل — Rule Engine، OTP Guard، ML، reputation، شخصی‌سازی و (در حالت Protective) قرنطینه خودکار.
- **MMS:** فقط بخش متنی (subject و body text) از **Fast Rule Engine** عبور می‌کند: قوانین، OTP Guard، استخراج لینک/USSD/تماس و برچسب دسته. **ML، شمارش reputation و قرنطینه خودکار روی MMS در v1 اعمال نمی‌شود.** پیام MMS مشکوک حداکثر برچسب/هشدار می‌گیرد و در Inbox می‌ماند.

### 1.1 حالت‌های حفاظت (Protection Modes)

سیستم دو حالت صریح دارد و حالت فعال بخشی از وضعیت قابل نمایش AI است:

- **Advisory Mode (پیش‌فرض v1):**
  - تمام تحلیل‌ها اجرا می‌شوند: دسته‌بندی، risk level، هشدارها، reason codeها و صفحه «چرا مشکوک است؟» فعال‌اند.
  - **هیچ قرنطینه خودکاری وجود ندارد.** قرنطینه فقط با اقدام صریح کاربر («اسپم است») و در سطح همان پیام انجام می‌شود.
  - reputation engine فعال است (چون شمارش آن بر اساس verdict است، نه اجرای قرنطینه — بخش 7.2) و فقط سیگنال/برچسب فرستنده تولید می‌کند.
- **Protective Mode:**
  - فقط زمانی قابل فعال‌سازی است که یک release از AI Core با عبور از گیت ارزیابی (بخش 5.4) در manifest خود را «واجد شرایط قرنطینه خودکار» اعلام کند **و** کاربر آن را در تنظیمات روشن کند.
  - قرنطینه خودکار طبق سیاست تصمیم بخش 8 و با تمام safety gateهای بخش 8.3 اجرا می‌شود.
- **ارتقا/بازگشت:** انتقال از Advisory به Protective از طریق آپدیت AI Core و بدون آپدیت APK ممکن است. کاربر همیشه می‌تواند به Advisory برگردد. اگر AI Core فعال واجد شرایط نباشد، گزینه Protective در UI نمایش داده نمی‌شود.

این تفکیک تضمین می‌کند که نسخه اول محصول با قابلیت ضداسپم واقعی (هشدار/برچسب/دسته‌بندی مبتنی بر قوانین) قابل انتشار است، بدون آنکه قبل از تأیید گیت دقت، ریسک پنهان‌سازی خودکار پیام وجود داشته باشد.

### اصول غیرقابل‌نقض

1. **On-device inference:** متن پیام در هیچ مرحله‌ای برای امتیازدهی به سرور ارسال نمی‌شود.
2. **Offline baseline:** APK باید یک مدل و مجموعه قوانین پایه داشته باشد تا اولین اجرا و تحلیل آفلاین کار کند.
3. **Independent updates:** مدل و دیتابیس عمومی AI با GitHub Release از repository عمومی `PAKAT-AI-Core` و جدا از APK به‌روزرسانی می‌شوند.
4. **Personal profile is local:** اصلاحات کاربر و یادگیری شخصی فقط روی همان دستگاه ذخیره می‌شوند.
5. **No code execution from AI package:** AI Core فقط مدل، داده و قوانین declarative است؛ اجرای DEX، APK، JavaScript، Python یا plugin دانلودی ممنوع است.
6. **Explainability:** هر قرنطینه باید evidence code قابل‌نمایش داشته باشد؛ دلیل نباید توسط متن‌ساز آزاد و بدون شواهد تولید شود.
7. **Fail-open برای دریافت / fail-closed برای عملیات مخرب:** سلامت Room/SQLCipher پیش‌شرط دریافت نیست. در DB unhealthy، SMS باید مستقل از Room در Telephony Provider درج شود، اعلان مستقل از DB صادر/تلاش شود و verdict مؤثر `Unknown` باشد؛ هیچ AI/FTS/metadata write یا quarantine اجرا نمی‌شود. در مقابل، حذف یا هر mutation مخرب Provider فقط وقتی مجاز است که DB سالم و integrity آن تأیید شده باشد.
8. **No automatic system block:** هیچ مدل، rule یا reputation flag به‌تنهایی مجوز مسدودسازی سیستمی نیست؛ System Block فقط با اقدام و تأیید صریح کاربر انجام می‌شود (پیاده‌سازی آن با `BlockedNumberContract` در سند 01 بخش 7.5).

## 2. تفکیک مفاهیم

در پیاده‌سازی باید چهار مفهوم متفاوت باشند:

| مفهوم | معنی |
|---|---|
| Message Category | ماهیت پیام: شخصی، بانکی/OTP، خدماتی، تبلیغاتی، کلاهبرداری، فیشینگ، ناشناخته |
| Risk Level | سطح خطر: Safe، Suspicious، High Risk، Critical |
| Spam Verdict | تصمیم عملیاتی: عادی، علامت‌گذاری، قرنطینه |
| Sender State | وضعیت فرستنده: عادی، Trusted، Reputation-flagged (علامت‌گذاری‌شده)، System-blocked |

یک پیام تبلیغاتی الزاماً کلاهبرداری نیست. «تبلیغاتی بودن» باید از «مخرب بودن» جدا بماند. یک پیام ممکن است Promotional باشد ولی High Risk نباشد؛ همچنین پیام بانکی می‌تواند Banking/OTP باشد ولی یک لینک فیشینگ داخلش باعث هشدار امنیتی شود.

## 3. معماری پردازش چندلایه

```text
Incoming SMS_DELIVER
    │
    ▼
Minimal PDU parse
    │
    ▼
0) Durable, idempotent Telephony Provider insert  ───── independent of Room health
    │
    ▼
DB_HEALTHY?
    ├── NO → effective verdict = Unknown
    │        Provider row remains visible in Inbox
    │        issue MessagingStyle notification (subject to OS/user notification settings)
    │        no Room/FTS/ML/reputation/quarantine write
    │        reconcile Provider rows after DB recovery
    │
    └── YES → Fast path: OTP/rules → immediate safe notification
              │
              ▼
            Sender Context + Text/URL Normalization
              │
              ▼
            Fast Rule Engine → evidence features / reason codes
              │
              ▼
            Lightweight ML → category probabilities + independent risk probability
              │
              ▼
            Sender Reputation + bounded personal offset
              │
              ▼
            Calibrated risk fusion + hard safety policy gates
              │  Advisory: label/warning only
              │  Protective: Inbox / Warning / Message-level Quarantine
              ▼
            Room metadata + notification reconciliation + local analytics

Only the destructive/data-deletion path is fail-closed on DB health.
Message reception and Provider persistence are fail-open with respect to Room/AI failure.
Heavy ML never blocks durable Provider insertion or immediate notification.
```

### قرارداد زمان‌بندی و اجرای دریافت

- BroadcastReceiver فقط parsing، درج پایدار در Provider، مسیر سریع OTP/قواعد در حالت `DB_HEALTHY` و scheduling محدود را انجام می‌دهد؛ در حالت DB unhealthy هیچ تحلیل AI اجرا نمی‌شود و مسیر `Unknown` فعال است.
- `goAsync()` فقط برای کار کوتاه و محدود مجاز است؛ inference سنگین، پردازش شبکه یا انتظار برای WorkManager داخل مهلت receiver انجام نمی‌شود.
- اعلان OTP پس از insert موفق و نتیجه fast-path صادر می‌شود؛ نتیجه ML بعداً می‌تواند category/هشدار را به‌روزرسانی کند، اما نباید اعلان اولیه OTP را به تأخیر بیندازد.
- اجرای ML روی executor محدود و خارج از Main Thread است. WorkManager برای recovery پس از process death، reconciliation و کارهای دوره‌ای است، نه مسیر real-time دریافت SMS.
- شکست هر مرحله AI باید fail-open باشد؛ پیام ثبت‌شده در Provider باقی می‌ماند و در نبود verdict قابل اتکا در Inbox با `Unknown` دیده می‌شود.
- اگر Room/SQLCipher unhealthy باشد، مسیر دریافت نباید منتظر بازشدن DB بماند: ابتدا Provider insert، سپس اعلان مستقل از DB، verdict مؤثر `Unknown` و عدم اجرای AI/قرنطینه. هیچ `fail-closed` روی receive مجاز نیست.
- `fail-closed` فقط برای destructive mutation است: تا DB سالم و integrity-verified نباشد، انتقال به Trash، حذف دائمی، bulk delete، cleanup، فاز حذف Replace-restore یا هر حذف از Provider ممنوع است.
- پس از DB recovery، reconciliation پیام‌های Provider فاقد metadata باید idempotent انجام شود؛ WorkManager کمک می‌کند اما startup/provider rescan مسیر پشتیبان اجباری است.
- متن MMS که وارد Fast Rule Engine می‌شود نیز از همین قرارداد پیروی می‌کند؛ اما هیچ مسیری نباید برای MMS قرنطینه یا ML اجرا کند.

### 3.1 مرحله اول: Sender Context

- نرمال‌سازی sender address بدون فرض اینکه همه فرستنده‌ها شماره موبایل هستند.
- پشتیبانی از موبایل، شماره ثابت، shortcode، sender ID الفبایی و فرستنده ناشناس.
- تشخیص Contact با نگاشت شماره‌های مخاطب؛ شماره‌ها با country context و در صورت امکان E.164 normalize شوند.
- بررسی Trusted Sender، وضعیت علامت‌گذاری reputation فرستنده و user override.
- فرستنده Trusted به‌صورت پیش‌فرض وارد قرنطینه خودکار نشود؛ ولی بررسی لینک خطرناک و هشدار phishing همچنان مجاز است.
- صرف ذخیره بودن یک نام در دفترچه تلفن نباید به‌معنی امن بودن قطعی لینک‌ها یا محتوای پیام باشد.

### 3.2 مرحله دوم: نرمال‌سازی متن

نرمال‌سازی فقط برای مدل و Rule Engine است؛ متن خام Provider باید دست‌نخورده بماند و در UI همان متن اصلی نمایش داده شود.

موارد الزامی:

- تبدیل `ي` به `ی` و `ك` به `ک` برای نمای تحلیلی.
- استانداردسازی ارقام فارسی، عربی و لاتین با نگهداری representation اصلی.
- رسیدگی به ZWNJ/نیم‌فاصله، فاصله‌های تکراری، کنترل‌های bidi و کاراکترهای نامرئی مشکوک.
- استانداردسازی حروف هم‌شکل و Unicode normalization.
- استخراج URLها پیش از masking؛ دامنه، subdomain، path و shortener حفظ/تحلیل شوند.
- شناسایی لینک‌های کوتاه‌شده شناخته‌شده، URLهای با شکل‌های homograph و domainهای شبیه برندها.
- استخراج الگوهای شماره تماس، کد USSD، تاریخ، ساعت، مبلغ، کد OTP و شناسه فرستنده.
- mask کردن اعداد تصادفی برای ورودی مدل در صورت نیاز؛ OTP یا داده حساس نباید وارد log شود.
- پردازش زبان انگلیسی و فارسی در کنار هم؛ پیام‌های mixed-script نباید به‌صورت اشتباه حذف شوند.

Normalization باید versioned و با test vectors مستقل باشد. تغییر رفتار normalization نیازمند سازگاری با مدل/manifest است؛ اما نسخه داخلی normalization در UI کاربر نمایش داده نمی‌شود.

## 4. Rule Engine — قوانین سریع

Rule Engine برای سیگنال‌های سریع، ارزان و قابل توضیح است. قوانین در فایل declarative و schema-validated هستند و با AI Core قابل به‌روزرسانی‌اند. Rule Engine روی متن SMS و متن MMS (طبق دامنه بخش 1) اجرا می‌شود.

### 4.1 قوانین و شاخص‌های مهم نسخه ایران

- عبارت‌ها و الگوهای لغو تبلیغات مانند `لغو ۱۱`، `لغو11` و variants نرمال‌شده.
- فرستنده‌ها/سرشماره‌های تبلیغاتی متداول، از جمله الگوهای خانواده ۳۰۰۰ و ۵۰۰۰.
- لینک‌های کوتاه‌شده و redirectorهای مشکوک.
- دامنه‌های شناخته‌شده فیشینگ یا تقلیدشده از بانک/سرویس.
- عبارت‌های جایزه، برنده‌شدن، واریز مشروط، تهدید به مسدودسازی حساب، درخواست فوری پول یا اطلاعات.
- متن‌های دارای کد تخفیف، فروش، پیشنهاد زمانی و تبلیغات تکراری.
- الگوی ارسال پرتعداد، تکرار متن و شباهت template از یک sender.
- ارسال‌کننده‌های شناخته‌شده خدماتی/بانکی که در دیتاست معتبر allowlist شده‌اند؛ allowlist باید قابل expire و update باشد.

### 4.2 محدودیت حیاتی قوانین ضعیف

هیچ‌کدام از موارد زیر به‌تنهایی نباید نتیجه قطعی Scam یا Phishing بدهد:

- وجود `لغو ۱۱`؛ این نشانه غالباً برای شناسایی تبلیغاتی بودن پیام مفید است.
- شروع شماره با ۳۰۰۰ یا ۵۰۰۰؛ این نشانه می‌تواند sender class یا promotion likelihood باشد، نه اثبات کلاهبرداری.
- وجود لینک کوتاه‌شده؛ نشانه خطر/نیاز به بررسی است، اما ممکن است لینک legitimate باشد.
- وجود کلمه «جایزه»؛ باید با context، sender، URL و مدل ترکیب شود.

قوانین باید evidence و weight تولید کنند. تنها ruleهای دارای شناسه threat معتبر و امضاشده (مانند دامنه‌ای که با confidence بالا در feed بدافزار/فیشینگ شناخته شده) می‌توانند risk را به Critical افزایش دهند؛ حتی آن‌ها هم باید با تست false-positive کنترل شوند.

### 4.3 دروازهٔ عملیاتی Banking/OTP و هشدار اقدام مشکوک

این Guard بخشی از Fast Rule Engine است و پیش از تصمیم ML/قرنطینه اجرا می‌شود. Guard دو خروجی مستقل دارد: `protected_transactional` برای جلوگیری از قرنطینه خودکار، و `security_warning_flags[]` برای هشدار درباره اقدام خطرناک. این دو خروجی نباید به یک label ساده ادغام شوند.

**معیار فعال‌شدن `protected_transactional`:**

- `HIGH_CONFIDENCE_OTP_PATTERN`: الگوی قوی کد یک‌بارمصرف/رمز تأیید همراه با context متنی مرتبط، مانند «رمز یکبارمصرف»، «کد ورود»، «کد تأیید» یا معادل‌های معتبر انگلیسی؛ وجود چند رقم به‌تنهایی کافی نیست.
- `KNOWN_TRANSACTIONAL_SENDER_AND_TEMPLATE`: شناسه دقیق فرستنده در فهرست نسخه‌دار/امضاشده وجود داشته باشد و متن هم با template/ساختار معتبر بانکی یا تراکنشی و شواهد کد/تراکنش تطبیق کند. شناخته‌شده بودن Sender ID به‌تنهایی کافی نیست.
- `TRANSACTIONAL_CONTEXT_WITH_STRONG_CODE`: متن دارای context روشن ورود/پرداخت/تأیید تراکنش و الگوی کد معتبر باشد، حتی اگر sender ناشناخته باشد.

`P_category.argmax` یا reputation فرستنده به‌تنهایی معیار این Gate نیست. اگر Guard فعال شد، پیام در Inbox باقی می‌ماند و auto-quarantine ممنوع است؛ System Block در هر حالت فقط با تأیید صریح کاربر مجاز است. هشدار امنیتی همچنان می‌تواند نمایش داده شود.

**هشدار بدون نیاز به وجود لینک:**

- استخراج دستورهای USSD/MMI با الگوهایی مانند `*...#`؛ اگر پیام در زمینه بانکی/امنیتی از کاربر بخواهد کد را شماره‌گیری کند، برای رفع مسدودی، دریافت وجه، بازپرداخت، فعال‌سازی یا تأیید حساب، `SUSPICIOUS_USSD_ACTION` ثبت شود.
- استخراج شماره موبایل/تلفن ثابت/شماره کوتاه و تشخیص دستور تماس؛ اگر متن در زمینه بانکی/OTP/امنیتی از کاربر بخواهد فوراً با شماره‌ای تماس بگیرد، با «پشتیبانی» ارتباط بگیرد یا کد/اطلاعات محرمانه را تلفنی اعلام کند، `SUSPICIOUS_CALL_REQUEST` و در صورت لزوم `OTP_SHARING_REQUEST` ثبت شود.
- شماره تلفن یا کد USSD به‌تنهایی اثبات فیشینگ نیست. هشدار باید بر اساس ترکیب دستور/درخواست اقدام و زمینه حساس ساخته شود؛ شماره‌های رسمی و راهنمایی عادی بدون context خطرناک نباید خودکار Critical یا قرنطینه شوند.
- این هشدارها حتی وقتی پیام هیچ URL یا لینک کوتاهی ندارد باید فعال باشند. پیام Banking/OTP همچنان در Inbox باقی می‌ماند و توضیح مشخصی درباره درخواست تماس/USSD می‌گیرد.
- صرف متن پیام نمی‌تواند اصالت تماس یا مقصد شماره را تضمین کند؛ PAKAT نباید نمایش شماره را به معنی تأیید هویت آن معرفی کند.

**محدودیت Sender ID و تست جعل:**

- SMS Sender ID از نظر محتوای خود پیام، اثبات رمزنگاری‌شدهٔ هویت فرستنده نیست؛ آدرس/نام آلفانامریک ممکن است جعل یا تقلید شود. Allowlist فقط یک سیگنال کمکی است و برچسب «فرستنده تأییدشده» نباید صرفاً از آن نتیجه شود.
- پیام دارای Sender ID شناخته‌شده ولی template غیرمنتظره، درخواست تماس/USSD، درخواست ارائه OTP یا محتوای فیشینگ باید مستقل از شناسه sender هشدار بگیرد؛ در صورت تشخیص OTP-like همچنان fail-safe در Inbox باقی می‌ماند.
- اگر تطبیق sender و template ناسازگار باشد، در صورت وجود evidence واقعی `SENDER_ID_CONTENT_MISMATCH` ثبت شود؛ بدون evidence نباید ادعای قطعی جعل شود.

### 4.4 ساختار Rule

هر Rule شامل مواردی مانند این باشد:

- `id` پایدار و یکتا.
- `category` و `riskContribution`.
- `matchType` محدود و امن: exact, prefix, token, regex محدود، domain match، sender pattern.
- `pattern` یا `patternRef`.
- `locale`/`region`، تاریخ آغاز و انقضا.
- `reasonCode` برای UI.
- `confidence`/weight و rule priority.
- `falsePositiveGuard` یا allowlist exception.

Regexهای غیرقابل‌کنترل یا با خطر catastrophic backtracking ممنوع‌اند. Rule parser باید size limit، complexity limit و timeout داشته باشد.

## 5. مدل سبک On-device

### 5.1 وظیفه مدل

مدل باید حداقل دو خروجی مستقل فراهم کند:

1. **Category probabilities:** Personal، Banking/OTP، Service/Transactional، Promotion، Scam، Phishing، Unknown.
2. **Risk probability:** احتمال اسپم/مخرب بودن پیام یا سطح خطر آن.

طبقه‌بندی تبلیغاتی و طبقه‌بندی تهدید نباید به یک label واحد تقلیل داده شوند.

### 5.2 Runtime پیشنهادی

- LiteRT به‌عنوان گزینه اصلی runtime برای مدل سبک اندروید بررسی شود.
- CPU inference مسیر مرجع و اجباری باشد تا روی دستگاه‌های مختلف بدون GPU/NPU کار کند.
- از quantization (ترجیحاً INT8 در صورت حفظ کیفیت) برای کاهش حجم و مصرف استفاده شود.
- `CompiledModel` برای شتاب سخت‌افزاری قابل آزمایش است؛ هیچ قابلیت اصلی نباید به GPU/NPU خاص وابسته شود.
- انتخاب دقیق معماری (مثلاً linear/fastText-like، CNN سبک یا مدل sequence کوچک) به benchmark روی corpus فارسی و دستگاه‌های میان‌رده موکول می‌شود.
- از LLM بزرگ برای هر SMS استفاده نشود؛ هزینه باتری، حافظه، زمان و پیچیدگی توجیه‌پذیر نیست.
- کتابخانه runtime باید با 16KB page size سازگار باشد (سند 01 بخش 3.1).

### 5.3 ورودی مدل

- متن normalize‌شده.
- token ids / subword representation با tokenizer همراه مدل.
- ویژگی‌های ساده ساختاری در صورت نیاز: تعداد URL، نسبت رقم، نوع sender، وجود shortener، طول پیام.
- اطلاعات شخصی مخاطب یا نام contact نباید به مدل عمومی ارسال شود؛ فقط flagهای Boolean مانند `isTrusted` در لایه تصمیم‌گیری محلی مصرف شوند.
- آدرس واقعی کاربر، location و اطلاعات دستگاه نباید feature مدل شوند.
- ورودی مدل فقط از متن SMS ساخته می‌شود؛ MMS وارد ML نمی‌شود.

### 5.4 ارزیابی مدل، ابزار داده و گیت precision

مجموعه داده باید از پیام‌های فارسی ایران با برچسب انسانی تهیه شود و حداقل این بخش‌ها را پوشش دهد:

- پیام‌های شخصی روزمره.
- پیام‌های بانکی و OTP از چند بانک/سرویس و چند قالب.
- پیامک‌های اپراتورها و خدمات دولتی/عمومی.
- پیام‌های پیک، سفارش، پرداخت و تراکنش.
- تبلیغات مشروع با و بدون لغو ۱۱.
- تبلیغات تکراری و اسپم.
- فیشینگ، جعل بانک، جایزه جعلی و کلاهبرداری.
- پیام‌های مخلوط فارسی/انگلیسی، ارقام مختلف، نیم‌فاصله و typo.
- پیام‌های کوتاه و بلند، لینک‌دار و بدون لینک.

Split داده باید بر اساس زمان/منبع/فرستنده انجام شود تا یک فرستنده مشابه در Train و Test باعث data leakage نشود. گزارش باید precision، recall، F1، confusion matrix و calibration را در سطح هر category بدهد.

**ابزار داده (پیش‌نیاز M3b در سند 04):** پیش از آموزش مدل، یک pipeline تکرارپذیر لازم است: ابزار labeling با فرآیند review، ساخت dataset نسخه‌دار (synthetic + داده رضایت‌مندانه redacted)، و evaluation harness قابل اجرا در CI. بدون این ابزار، ادعای گیت precision قابل ممیزی نیست.

**حجم نمونه لازم برای گیت:** برای اعلام precision=98% با نیم‌عرض بازه اطمینان ≤1% در سطح 95٪ (تقریب Wald)، حداقل **حدود ۷۵۰ نمونه spam برچسب‌خورده در test set مستقل** لازم است. این عدد باید در برنامه‌ریزی داده لحاظ شود؛ با حجم کمتر، عرض بازه اطمینان بزرگ‌تر گزارش می‌شود و گیت عبور داده نمی‌شود.

**گیت اولیه Auto Quarantine (فعال‌سازی Protective):** precision حداقل 98% روی test set مستقل و دست‌نخورده، همراه با گزارش اندازه نمونه و confidence interval (هدف: کران پایین بازه اطمینان 95% نیز به 98% نزدیک/بالاتر باشد)، با پایش جداگانه false-positive در Banking/OTP و Service. این عدد معیار آزمایشگاهی است، نه تضمین دقت در دنیای واقعی. تا وقتی این گیت پاس نشده، AI Core در manifest خود `protection.eligible = false` اعلام می‌کند و حالت Protective قابل فعال‌سازی نیست. پیام‌های Banking/OTP در هر حال از Auto Quarantine مستثنا هستند.

## 6. Personalization — یادگیری محلی کاربر

### 6.1 مفهوم Personal AI Profile

Personal AI Profile یک لایه شخصی‌سازی محلی است که خروجی مدل پایه را با ترجیحات و اصلاحات همان کاربر تنظیم می‌کند. این بخش مستقل از AI Core عمومی و مستقل از APK باقی می‌ماند.

### 6.2 سیگنال‌های یادگیری

- کاربر روی پیام «اسپم نیست» می‌زند: پیام از قرنطینه خارج و feedback با label معتبر ثبت می‌شود.
- کاربر روی پیام «اسپم است» می‌زند: پیام قرنطینه (در هر دو حالت Advisory و Protective) و feedback ثبت می‌شود.
- Trusted / Reputation-flagged / System-blocked sender: هر state مستقل و با semantics جداگانه ذخیره می‌شود؛ reputation flag به معنی system block نیست.
- خطاهای تکراری برای دسته‌های مشخص می‌توانند threshold شخصی را تنظیم کنند.
- پیام‌های حساس بانکی/OTP نباید صرفاً با یک feedback مثبت عمومی به allowlist قطعی تبدیل شوند.

### 6.3 شیوه ذخیره

- داده در Room/فایل app-private ذخیره شود.
- الگوریتم پایه پیشنهادی برای یادگیری آنلاین سبک: FTRL-Proximal یا روش آنلاین مشابه با ارزیابی مستقل؛ روی featureهای hash‌شده کلمه‌ای/کاراکتری (word/character n-gram) اجرا شود، نه بر اساس token IDهای tokenizer مدل عمومی.
- تا حد امکان feedback به صورت feature vector، hashed n-gram features، sender key hash و label نگهداری شود، نه نسخه دوم متن خام پیام.
- Personal AI Profile باید `profileSchemaVersion` و `featureSchemaVersion` مستقل از tokenizer/model token IDs داشته باشد؛ update مدل یا tokenizer نباید به‌صورت ناخواسته profile را invalidate کند.
- هر نسخه AI Core باید محدوده سازگاری profile feature schema را در manifest اعلام کند. در migration از adapter نسخه‌دار استفاده شود؛ در صورت عدم امکان، profile قبلی حفظ و به حالت read-only/rollback نگهداری شود، نه اینکه reset یا حذف خاموش شود.
- اگر برای بهبود مدل شخصی نیاز به نمونه متن باشد، باید data minimization، retention و encryption محلی رعایت شود و متن خام بدون ضرورت ذخیره نشود.
- هیچ نمونه، embedding، وزن شخصی یا متن feedback به GitHub/سرور ارسال نشود.
- گزارش false positive/false negative به‌صورت محلی ذخیره شود. ارسال برای توسعه فقط با export دستی، preview کامل، redaction قابل کنترل توسط کاربر و اقدام صریح Share/Send مجاز است؛ upload خودکار یا telemetry متن پیام ممنوع است.
- Personal AI Profile با آپدیت AI Core عمومی reset یا overwrite نمی‌شود.
- Personal AI Profile باید مستقل قابل export/import و در Backup انتخابی قابل انتخاب باشد.

### 6.4 سازگاری و مهاجرت

Personal AI Profile دارای schema و feature schema مستقل از tokenizer مدل عمومی است. در تغییر schema، migration/adapter نسخه‌دار محلی اجرا شود. اگر migration ممکن نبود، profile قبلی حفظ و قابل بازیابی بماند؛ داده یادگیری نباید بی‌صدا حذف شود یا با شناسه‌های token مدل جدید اشتباه تفسیر شود.

### 6.5 نحوه اثرگذاری — offset مقید (تطبیق با بخش 8.2)

خروجی یادگیری شخصی به‌صورت یک **offset کران‌دار** (`delta_personal`) اعمال می‌شود که پس از calibrator سراسری روی امتیاز نهایی اثر می‌گذارد، نه به‌عنوان feature ورودی calibrator. جزئیات و کرانها در بخش 8.2 آمده است. این طراحی تضمین می‌کند calibrator سراسری بدون داده شبیه‌سازی‌شده شخصی قابل آموزش باشد و اثر شخصی‌سازی همیشه مشهود، مقید و غیرقابل override گیت‌های ایمنی باشد.

## 7. Sender Reputation Engine

این بخش سابقه پیام‌های همان فرستنده را در پنجره‌های زمانی تحلیل می‌کند و در صورت عبور از آستانه فقط یک reputation flag داخلی ثبت می‌کند؛ پیام‌ها همچنان مستقل ارزیابی می‌شوند.

### 7.1 داده‌های مورد استفاده

- تعداد پیام‌های اخیر.
- فاصله زمانی پیام‌ها.
- تعداد پیام‌های دارای **verdict پرریسک مطمئن** (طبق تعریف 7.2).
- شباهت template پیام‌ها.
- تکرار لینک یا دامنه مشکوک.
- feedbackهای کاربر برای همان sender.
- Trusted/Contact state.

### 7.2 علامت‌گذاری reputation فرستنده، شمارش مستقل از قرنطینه و پنجره‌های چندگانه

- `reputation_flagged` یک state داخلی PAKAT و **صرفاً سیگنال reputation** است؛ در UI با عبارت «علامت‌گذاری فرستنده به‌عنوان مزاحم» نمایش داده می‌شود. این state به‌خودی‌خود به معنی مسدودسازی، حذف، رد، مخفی‌سازی یا قرنطینه پیام‌های آینده نیست.
- **مبنای شمارش، verdict است نه عملیات:** سیگنال شمرده‌شده «پیام با verdict پرریسک مطمئن» است (پیامی که `P_final ≥ T_quarantine` را با evidence معتبر عبور داده باشد)، **مستقل از اینکه عملیات قرنطینه اجرا شده یا نه.** به این ترتیب موتور reputation در حالت Advisory نیز فعال و معنادار می‌ماند و به فعال‌بودن قرنطینه خودکار گره نمی‌خورد. (برای MMS: پیام‌های MMS در شمارش reputation وارد نمی‌شوند.)
- **پنجره‌های چندگانه (مقادیر اولیه، مشمول calibration بخش 17):**
  - **burst:** حداقل ۵ پیام با verdict پرریسک مطمئن از یک sender در پنجره rolling ۳۰ دقیقه‌ای و حداقل ۳ event مستقل (segmentهای یک SMS چندبخشی event مستقل نیستند).
  - **پایدار (sustained):** حداقل ۱۵ پیام با verdict پرریسک مطمئن از یک sender در پنجره ۲۴ ساعته.
  - عبور از هر یک از دو پنجره فقط موجب ثبت پرچم reputation می‌شود.
- اثر پرچم فقط به‌صورت **تغییر کالیبره‌شده و محدود risk prior** در ارزیابی پیام بعدی است، نه دستور قطعی قرنطینه یا پنهان‌سازی.
- هر SMS دریافتی، حتی از sender علامت‌گذاری‌شده، باید به‌صورت مستقل از نظر category و risk ارزیابی شود. تصمیم نهایی قرنطینه در سطح پیام است، نه sender یا thread.
- یک sender/shortcode/alphanumeric ID می‌تواند پیام تبلیغاتی، خدماتی و OTP بانکی متفاوت بفرستد؛ reputation نباید پیام Banking/OTP را مخفی کند یا پیام مشروع را صرفاً به‌خاطر هم‌فرستنده‌بودن قرنطینه کند.
- فرستندگان دارای پیام‌های mixed-category، شناسه‌های مشترک/عمومی، short codeهای مشترک، contact/trusted یا senderهای مالی/خدماتی نباید به‌طور خودکار به حالت suppress-all تبدیل شوند.
- پرچم reputation قابل لغو/پاک‌سازی است. صفحه «فرستندگان علامت‌گذاری‌شده» باید reason، تعداد eventها، پنجره فعال (burst/sustained) و زمان ایجاد و امکان پاک‌کردن علامت را نشان دهد.
- کاربر می‌تواند به‌صورت دستی هم فرستنده را علامت‌گذاری کند؛ این علامت همان state را فعال می‌کند و باز هم فقط prior است.
- System Block اندروید فقط با اقدام و تأیید صریح کاربر انجام می‌شود (سند 01 بخش 7.5)؛ این قابلیت از reputation flag داخلی جداست.
- کاربر باید همیشه بتواند پیام مشروعی را از قرنطینه خارج کند؛ این feedback باید در Personal AI Profile اعمال شود، اما safety guard مربوط به OTP همچنان پابرجا بماند.

### 7.3 System Block با تأیید

- از صفحه sender profile می‌توان گزینه «مسدودسازی در سطح اندروید» را جداگانه نمایش داد؛ این گزینه اجرای پرچم reputation نیست.
- اعمال مسدودسازی با `BlockedNumberContract` درون‌برنامه‌ای انجام می‌شود (سند 01 بخش 7.5) و پیش از اعمال، اثر سیستمی آن به کاربر توضیح داده می‌شود.
- کاربر باید تأیید صریح انجام دهد.

## 8. ادغام امتیازها، سیاست تصمیم و Explainability

آستانه‌ها در AI Core قابل تنظیم‌اند، اما scoreها باید معنا و منبع مشخص داشته باشند. یک مقدار مبهم به نام `score` که هم category و هم risk را نشان دهد مجاز نیست.

### 8.1 خروجی‌های مجزا

مدل دو خروجی مستقل دارد:

- `P_category[k]`: احتمال هر دسته پیام (Personal، Banking/OTP، Service/Transactional، Promotion، Scam، Phishing، Unknown). این خروجی الزاماً جمعاً 1 است، اگر مدل softmax چندکلاسه انتخاب شود.
- `P_ml_risk`: احتمال خام خطر/اسپم برآوردشده توسط مدل؛ مقدار مستقل از Category است.

اجزای دیگر:

- `R_rule[]`: بردار شواهد Rule Engine؛ هر عنصر دارای rule ID، نوع evidence، strength و reason code است.
- `P_sender_risk`: برآورد ریسک reputation فرستنده همراه با confidence و sample count؛ مقدار sender به‌تنهایی حکم قرنطینه نیست.
- `delta_personal`: offset مقید و محلی بر اساس feedback/preference همان کاربر؛ طبق بخش 8.2 پس از calibrator اعمال می‌شود و hard safety guardها را override نمی‌کند.

### 8.2 احتمال نهایی ریسک — calibrator سراسری + offset شخصی مقید

**مرحله ۱ — calibrator سراسری (بدون ویژگی شخصی):** یک calibrator نسخه‌دار و آموزش‌دیده روی داده validation مستقل، ورودی‌های عمومی را ترکیب می‌کند:

`P_calibrated = Calibrator(P_ml_risk, R_rule[], P_sender_risk)`

پیاده‌سازی مرجع یک logistic calibrator منظم‌شده و monotonic است؛ به‌صورت مفهومی:

`P_calibrated = sigmoid(b0 + b1·logit(P_ml_risk) + Σ(bj·R_rule[j]) + bs·logit(P_sender_risk))`

- ضرایب `b` از داده برچسب‌خورده و calibration مستقل به‌دست می‌آیند؛ وزن‌های دلخواه و دستی بدون ارزیابی قابل انتشار نیستند.
- **`delta_personal` ورودی calibrator نیست.** calibrator سراسری روی داده عمومی آموزش می‌بیند و ویژگی user-specific ندارد؛ به این ترتیب آموزش آن به داده شبیه‌سازی‌شده حالت‌های شخصی‌سازی نیاز ندارد و برای همه کاربران یکسان و قابل ممیزی است.
- برای احتمال‌های صفر/یک، logit با epsilon محدود می‌شود.
- featureهای unavailable باید با mask/version مشخص شوند؛ مقدار missing نباید به‌صورت عدد ساختگی صفر معناگذاری شود.
- calibration باید روی هر category مهم و در زیرگروه‌های sender/locale نیز ارزیابی شود.
- پارامترهای calibrator، schema و نسخه آموزش در AI Core package امضاشده و نسخه‌دار هستند.

**مرحله ۲ — offset شخصی مقید:** خروجی نهایی:

`P_final = clamp(P_calibrated + delta_personal, 0.01, 0.99)`

- `|delta_personal| ≤ D_max`؛ مقدار اولیه `D_max = 0.15` است و در manifest AI Core نسخه‌دار می‌شود.
- علامت و اندازه delta از feedbackهای همان کاربر (بخش 6) یاد گرفته می‌شود؛ کاربر حساس به اسپم می‌تواند امتیاز را محدوداً بالا و کاربر حساس به false-positive محدوداً پایین ببرد.
- **کران‌ها و گیت‌ها:** به‌دلیل کوچک بودن `D_max`، شخصی‌سازی به‌تنهایی نمی‌تواند پیامی را که امتیاز عمومی پایینی دارد مستقیماً به قرنطینه برساند؛ و مهم‌تر اینکه hard safety gateهای بخش 8.3 **پیش از** اعمال delta ارزیابی می‌شوند و هیچ مقداری از `delta_personal` نمی‌تواند آن‌ها را دور بزند (مثلاً پیام محافظت‌شده Banking/OTP هرگز با delta شخصی قرنطینه نمی‌شود).
- `P_final` تخمین ریسک نهایی است؛ `P_category` همچنان جداگانه برای سیاست UX و guardها استفاده می‌شود.

### 8.3 دروازه‌های ایمنی اجباری

این قواعد قبل از هر تصمیم قرنطینه یا ثبت reputation flag اثرگذار بر تصمیم پیام اعمال می‌شوند و با personal preference، `delta_personal` یا reputation قابل دور زدن نیستند. System Block اقدام مستقلی است و فقط با تأیید کاربر انجام می‌شود:

1. **Banking/OTP hard exemption:** فقط در صورت `protected_transactional=true` طبق معیارهای عملیاتی بخش 4.3، پیام به‌صورت خودکار قرنطینه نمی‌شود و در Inbox می‌ماند؛ این Gate از `P_category.argmax` یا sender reputation به‌تنهایی ساخته نمی‌شود.
2. **Suspicious actions, with or without URL:** لینک مشکوک، دستور شماره‌گیری USSD، درخواست تماس با شماره، درخواست ارائه OTP/اطلاعات محرمانه یا ناسازگاری معتبر Sender ID/template باید warning برجسته و reason code مشخص ایجاد کند. وجود لینک شرط لازم برای هشدار نیست؛ پیام محافظت‌شده در Inbox می‌ماند.
3. **Service/Transactional conservative handling:** پیام خدماتی/تراکنشی تا وقتی threat evidence بسیار قوی و سیاست صریحاً اعتبارسنجی‌شده وجود ندارد در Inbox باقی می‌ماند.
4. **Message-level quarantine:** هیچ thread یا sender به‌صورت blanket quarantine نمی‌شود؛ پیام‌ها جداگانه تصمیم‌گیری می‌شوند.
5. **Trusted/contact behavior:** Trusted/Contact احتمال auto-quarantine را محدود می‌کند، اما اعتبار لینک یا بی‌خطر بودن محتوا را تضمین نمی‌کند؛ warning فیشینگ همچنان مجاز است.
6. **Fail-open:** نبود مدل، خطای calibrator، داده ناکافی reputation یا parser failure به معنی Inbox/Unknown است، نه quarantine.
7. **MMS exemption:** پیام‌های MMS در v1 هرگز به‌صورت خودکار قرنطینه نمی‌شوند؛ حداکثر برچسب/هشدار (بخش 1).

### 8.4 رفتار تصمیم‌گیری

| خروجی | حالت Advisory | حالت Protective |
|---|---|---|
| Normal / Safe | Inbox و اعلان طبق تنظیم کاربر | همان Advisory |
| Promotion, low risk | دسته Promotions؛ اعلان بی‌صدا/طبق تنظیمات | همان Advisory |
| Suspicious / medium | Inbox + warning و evidence کوتاه | همان Advisory |
| High risk و واجد تمام gateها | Inbox + warning برجسته و reason codeها؛ **بدون قرنطینه خودکار**؛ کاربر می‌تواند دستی قرنطینه کند | قرنطینه فقط همان پیام؛ بدون اعلان عادی |
| پیام Banking/OTP با risk بالا | Inbox + هشدار برجسته؛ بدون auto-quarantine | همان Advisory |
| پیام OTP/بانکی با دستور USSD مشکوک و بدون URL | Inbox + هشدار «درخواست USSD مشکوک»؛ بدون auto-quarantine | همان Advisory |
| پیام OTP/بانکی با درخواست تماس/اعلام کد و بدون URL | Inbox + هشدار «درخواست تماس/اشتراک کد مشکوک»؛ بدون auto-quarantine | همان Advisory |
| متن MMS با سیگنال‌های پرریسک | Inbox + برچسب/هشدار؛ بدون ML و بدون قرنطینه | همان Advisory (MMS در v1 قرنطینه خودکار ندارد) |
| Sender ID شناخته‌شده با محتوای/template ناسازگار | بررسی محتوایی مستقل + warning؛ در صورت OTP-like در Inbox باقی بماند | همان Advisory |
| AI unavailable/error/low evidence | Inbox؛ status تحلیل Unknown | همان Advisory |
| Room/SQLCipher unhealthy هنگام دریافت | Provider insert + اعلان مستقل از DB؛ verdict مؤثر Unknown؛ بدون AI/Room/FTS/quarantine؛ reconcile پس از recovery | همان Advisory |

### 8.5 آستانه‌های اولیه

- آستانه‌های warning و quarantine با نام‌های مستقل مانند `T_warning` و `T_quarantine` تعریف می‌شوند و فقط روی `P_final` اعمال می‌شوند؛ هیچ‌کدام روی `P_category` یا `P_ml_risk` خام تفسیر نمی‌شوند.
- مقدارهای نمونه مثل 0.70 برای warning یا 0.92 برای quarantine صرفاً نقطه شروع آزمایش هستند و تا calibration روی dataset مستقل، confidence interval و تست false-positive نباید production default شوند.
- حتی عبور `P_final` از `T_quarantine` به‌تنهایی کافی نیست؛ تمام safety gateهای بخش 8.3 باید برقرار باشند و حالت فعال باید Protective باشد.
- precision قرنطینه از recall بالاتر اولویت دارد، زیرا false positive در SMS می‌تواند باعث پنهان‌شدن پیام مهم شود.

### 8.6 «چرا اسپم شد؟» — Explainability

هر verdict شامل `reasonCodes[]` و `evidence[]` باشد. UI از این ساختار متن قابل فهم تولید می‌کند. نمونه reason codeها:

- `SHORT_URL_DETECTED`
- `KNOWN_PHISHING_DOMAIN`
- `PROMOTIONAL_OPT_OUT_MARKER`
- `BULK_SENDER_PATTERN`
- `REPEATED_SENDER_BURST`
- `PRIZE_OR_URGENT_MONEY_LANGUAGE`
- `SENDER_REPUTATION_HIGH_RISK`
- `SUSPICIOUS_USSD_ACTION`
- `SUSPICIOUS_CALL_REQUEST`
- `OTP_SHARING_REQUEST`
- `SENDER_ID_CONTENT_MISMATCH`
- `MODEL_HIGH_SPAM_PROBABILITY`

مثال UI: «لینک کوتاه‌شده + الگوی ارسال پرتعداد + عبارت جایزه». دلیل باید دقیقاً evidence واقعی باشد؛ توضیح آزاد یا حدس ساخته‌شده توسط LLM وجود ندارد.

## 9. مدل آفلاین پایه و تکمیل آنلاین

### 9.1 Baseline داخل APK

APK باید شامل یک Base AI Pack باشد:

- مدل پایه سبک.
- tokenizer/vocabulary و normalization vectors.
- مجموعه قوانین ایمن و پایه.
- default thresholds و reason code catalog.
- schema compatibility metadata.
- اعلام `protection.eligible = false` (نسخه پایه تا عبور از گیت، واجد شرایط قرنطینه خودکار نیست).

این بسته برای کار بدون اینترنت کافی است و تا زمانی که AI Core جدید نصب نشده استفاده می‌شود.

### 9.2 AI Core آنلاین

AI Core جدید بسته‌ای مستقل است که می‌تواند شامل این موارد باشد:

- model جدید/بهینه‌شده.
- rule database جدید.
- lexicon و الگوهای جدید زبان/منطقه.
- threat indicators / domain reputation feed.
- اصلاح وزن و آستانه‌ها.
- نتیجه ارزیابی و وضعیت `protection.eligible`.
- changelog و metadata سازگاری.

AI Core باید Base Pack را تکمیل کند، نه اینکه به شبکه برای inference وابسته شود. پس از نصب موفق، مدل و rule database در مسیر فعال محلی load شوند.

### 9.3 Update Settings داخل Settings > AI Core

- Protection Mode: نمایش حالت فعلی (Advisory/Protective)؛ گزینه فعال‌سازی Protective فقط در صورت واجد‌شرایط بودن AI Core فعال نمایش داده می‌شود.
- Auto Updates toggle: روشن پیش‌فرض (پس از رضابت صریح onboarding).
- Network policy: Wi-Fi Only پیش‌فرض، Wi-Fi + Mobile Data، Off.
- `Check for updates` دستی.
- نمایش AI Core Version فعلی.
- تاریخ آخرین بررسی.
- تاریخ آخرین آپدیت موفق.
- changelog نسخه فعال و نسخه جدید پیش از نصب.
- حجم دانلود و وضعیت پیشرفت.
- خطای آخر به زبان قابل فهم، بدون stack trace.
- وقتی Auto Updates خاموش است، بررسی/دانلود دستی همچنان در دسترس بماند؛ خاموش‌کردن auto به معنی غیرفعال‌کردن AI نیست.

## 10. AI Core Release و Versioning

### 10.1 نسخه قابل مشاهده

فقط `AI Core Version` به شکل `MAJOR.MINOR.PATCH` به کاربر نمایش داده شود. Model version، rules version، tokenizer version، schema version و minimum runtime به‌صورت metadata داخلی باقی بمانند.

### 10.2 Tag و Release

- AI Core tag: `ai-v1.2.3` در repository عمومی `PAKAT-AI-Core`.
- Release مستقل در همان repository پروژه.
- Application workflow نباید با tag `ai-v*` اجرا شود.
- AI workflow نباید APK release ایجاد کند.
- `updates/stable/ai-core.json` pointer یا index مستقل دارد؛ اپ نباید از GitHub `/releases/latest` مشترک استفاده کند.
- در فاز نخست فقط stable channel منتشر شود؛ beta/nightly در محدوده v1 نیست.

### 10.3 ساختار repository عمومی AI Core

`PAKAT-AI-Core` یک مخزن مستقل و Public است. فایل‌های Application و APK در آن قرار نمی‌گیرند.

```text
/updates/
  /stable/
    ai-core.json
/ai-core/
  /baseline/
  /training/          # only publishable/licensed/synthetic or consented data
  /rules/
  /schemas/
  /evaluation/
  /tools/             # labeling + evaluation harness (بخش 5.4)
  /model-cards/
/releases/            # metadata/source manifests; large binaries as Release assets
```

- `app.json` در این repository وجود ندارد؛ manifest اپ در repository خصوصی `PAKAT-App` نگهداری می‌شود.
- دارایی حجیم مدل در GitHub Release asset قرار گیرد و از نگهداری artifactهای حجیم در Git history اجتناب شود.
- فایل `ai-core.json` فقط pointer امضاشده به Release asset و metadata لازم باشد.
- داده آموزشی خام یا نمونه پیام دارای هویت واقعی فقط با مجوز قانونی، رضایت معتبر، ناشناس‌سازی قوی و بازبینی ریسک انتشار قابل درج است؛ گزینه امن پیش‌فرض synthetic/controlled evaluation data است.
- Personal AI Profile، feedback شخصی، SMS و reportهای خام هرگز در این مخزن قرار نمی‌گیرند.

### 10.4 Manifest پیشنهادی

نمونه مفهومی؛ ساختار نهایی باید schema رسمی داشته باشد:

```json
{
  "product": "PAKAT_AI_CORE",
  "channel": "stable",
  "version": "1.2.3",
  "minAppVersion": "1.0.0",
  "maxAppVersion": null,
  "runtime": "litert",
  "runtimeCompatibility": "declared-runtime-compat-id",
  "protection": {
    "eligible": false,
    "precision": 0.971,
    "ci95": [0.962, 0.978],
    "evalDatasetRef": "evaluation/datasets/2026-11-fa-v3"
  },
  "packageUrl": "https://github.com/OWNER/REPO/releases/download/ai-v1.2.3/pakat-ai-core-1.2.3.pakat-ai",
  "packageSize": 12345678,
  "sha256": "hex-digest",
  "signature": "detached-signature-reference-or-value",
  "publishedAt": "2026-11-28T00:00:00Z",
  "changelog": [
    "بهبود تشخیص تبلیغات فارسی",
    "افزایش دقت تشخیص لینک‌های مشکوک"
  ]
}
```

این نمونه مقدارهای placeholder دارد و endpoint/URL واقعی نیست. Signature باید detached باشد و روی byte representation canonical manifest محاسبه شود؛ فیلد امضا داخل payload امضاشونده قرار نمی‌گیرد تا چرخه امضای self-referential ایجاد نشود. canonicalization باید در tooling و runtime یکسان باشد. خود index عمومی `updates/stable/ai-core.json` نیز باید جداگانه امضا یا با زنجیره اعتماد معتبر محافظت شود.

فیلد `protection` نتیجه ارزیابی بخش 5.4 همان release است؛ `eligible=false` یعنی این نسخه فقط در حالت Advisory کار می‌کند و اپ گزینه فعال‌سازی Protective را نشان نمی‌دهد.

### 10.5 محتوای بسته

```text
pakat-ai-core-1.2.3.pakat-ai
  manifest.json
  model/
    classifier.tflite
    tokenizer.bin
    labels.json
  rules/
    rules.json
    sender-patterns.json
    url-indicators.json
    lexicon-fa.json
  metadata/
    reason-codes.json
    normalization-vectors.json
    calibrator-params.json
    personalization-limits.json     (شامل D_max)
  signatures/
    manifest.sig        (امضای Ed25519 detached روی canonical manifest)
    digests.sha256      (SHA-256 تمام فایل‌های داخل پکیج؛ فهرست digest، نه امضا)
```

نام و نوع فایل‌ها illustrative هستند؛ ساختار واقعی باید versioned و schema-validated باشد. هیچ فایل اجرایی دلخواه داخل پکیج مجاز نیست. **فرمت امضا تصمیم نهایی شد:** Ed25519 به‌صورت detached signature با شناسه کلید (`key-id`) در metadata امضا؛ ساختار امضا الهام‌گرفته از الگوی minisign و در tooling و runtime یکسان پیاده‌سازی می‌شود.

## 11. امنیت AI Core Update

1. Runtime یک کلید عمومی **Ed25519** ثابت/قابل چرخش امن با `key-id` برای اعتبارسنجی manifest داشته باشد.
2. manifest با امضای دیجیتال Ed25519 (detached، روی canonical form) verify شود.
3. SHA-256 تمام assets قبل از unpack و مطابق `digests.sha256` بررسی شود.
4. package size، file count، path traversal، compression ratio و schema validation محدود شوند.
5. فایل‌ها در staging directory نوشته شوند؛ هیچ فایل نیمه‌دانلودی فعال نشود.
6. مدل قبل از فعال‌سازی load و smoke-test شود.
7. rules قبل از فعال‌سازی از نظر schema، ID، regex safety، size و reason code بررسی شوند.
8. پس از موفقیت، atomic pointer swap به نسخه جدید انجام شود.
9. نسخه قبلی حداقل تا اطمینان از load شدن نسخه جدید حفظ شود؛ rollback در صورت crash/load error ممکن باشد.
10. downgrade یا replay به release قدیمی‌تر طبق policy رد شود، مگر rollback امن و مجاز.
11. ترجیحاً امضای Release از signing service یا محیط آفلاین/محدود انجام شود؛ در صورت استفاده از GitHub Actions، کلید خصوصی فقط در secret محدود و runner/دسترسی کنترل‌شده باشد و هرگز داخل repo یا artifactهای عمومی قرار نگیرد.
12. rotation کلید با key-id و دوره انتقال سازگار طراحی شود؛ اپ قدیمی نباید با کلید جدید بدون راه مهاجرت کور شود.

## 12. GitHub Actions — Pipeline مستقل

### AI Core Release Workflow

در repository عمومی `PAKAT-AI-Core` و فقط روی tag `ai-v*` اجرا شود:

1. checkout در commit دقیق tag.
2. اجرای schema validation برای rules/manifest.
3. اجرای unit tests برای normalization، rule engine، sender reputation و reason codes.
4. اجرای test/evaluation مدل روی corpus version شده و بررسی معیارهای release؛ تولید بلوک `protection` (eligible/precision/CI) از روی نتیجه ارزیابی.
5. بررسی حجم مدل و runtime compatibility.
6. ساخت package قابل انتشار.
7. محاسبه SHA-256 و ساخت manifest.
8. امضای manifest/package metadata با کلید Ed25519 امن.
9. ساخت GitHub Release با tag همان نسخه و upload assetها.
10. بروزرسانی `updates/stable/ai-core.json` با manifest pointer امضاشده.
11. ثبت release notes/changelog.

### جداسازی Workflow

- trigger `ai-v*` نباید build APK ایجاد کند.
- تغییر فقط در AI Core نباید Application Version را تغییر دهد.
- App release ممکن است Base AI Pack قدیمی‌تر و سازگار را در خود داشته باشد؛ اما manifest اپ باید حداقل AI Core سازگار را اعلام کند.
- انتشار/به‌روزرسانی AI Core بدون نیاز به دسترسی به repository خصوصی Application انجام می‌شود؛ قراردادها و schemaهای مشترک versioned و مستند هستند.
- اگر release جدید AI با نسخه برنامه ناسازگار بود، اپ آن را دانلود/فعال نکند و پیام واضح نمایش دهد.

## 13. بازیابی، Rollback و حالت خطا

| وضعیت | رفتار |
|---|---|
| اینترنت قطع | ادامه inference با آخرین AI Core معتبر |
| Auto Update Off | مدل فعال باقی می‌ماند؛ بررسی دستی ممکن است |
| دانلود ناقص | پاک‌سازی staging و حفظ نسخه قبلی |
| signature/hash نامعتبر | رد کامل package و ثبت خطای محلی |
| نسخه ناسازگار با App | عدم نصب و نمایش نیازمندی |
| model load failure | rollback به نسخه سالم قبلی یا Base Pack |
| rules parse failure | رد بسته جدید یا fallback به rule set سالم قبلی |
| فضای ذخیره‌سازی کم | توقف امن دانلود و اعلام فضای موردنیاز |
| crash بعد از activate | recovery marker و rollback در startup بعدی |
| مهاجرت Personal Profile ناموفق | نگهداری profile قبلی و عدم reset خاموش |
| release بدون صلاحیت Protective (`eligible=false`) | نصب عادی در حالت Advisory؛ گزینه Protective نمایش داده نمی‌شود |

## 14. Performance و Battery

- Rule Engine قبل از ML اجرا شود تا موارد واضح با هزینه پایین حل شوند.
- **بودجه‌های عددی:** مسیر سریع (نرمال‌سازی + Rule Engine + OTP Guard) p95 کمتر از ۵۰ms روی دستگاه میان‌رده؛ inference کامل ML برای یک SMS طبق سند 01 بخش 16.1 حداکثر p95 = 300ms؛ اعلان هرگز منتظر ML نمی‌ماند.
- مدل فقط یک بار در process آماده شود و model loading در پیام ورودی اول باعث freeze نشود.
- اگر model cold-start طولانی دارد، warm-up کنترل‌شده پس از شروع برنامه یا زمان idle اجرا شود.
- inference با CPU در background dispatcher اجرا شود.
- batch inference برای پیام‌های تاریخی/اسکن اولیه مجاز است؛ پردازش هر SMS زنده باید latency پایین داشته باشد.
- از اجرای scan کامل تاریخچه در هر startup خودداری شود؛ scan تاریخی یک قابلیت opt-in و قابل توقف باشد.
- مصرف باتری و حافظه با baseline deviceهای میان‌رده سنجیده شود.
- برای update دوره‌ای از WorkManager با network constraints استفاده شود؛ update مدل هر بار که پیام دریافت می‌شود اجرا/چک نشود.

## 15. تست‌های AI و Acceptance Criteria

### Functional

- normalization فارسی/انگلیسی/عربی و ارقام مختلف.
- تشخیص الگوهای لغو و senderهای تبلیغاتی بدون over-block.
- لینک کوتاه‌شده، دامنه مشابه برند، URL معتبر و URL مشکوک.
- تفکیک تبلیغات مشروع از phishing/scam.
- OTP، پیام بانکی، پیام خدماتی و پیام شخصی در تست‌های رگرسیون.
- feedback «اسپم نیست» و «اسپم است» روی Personal Profile اثر بگذارد.
- update عمومی Personal Profile را پاک نکند.
- reputation burst و پرچم reputation پس از threshold ثبت شود، اما هر پیام بعدی همچنان message-level ارزیابی شود.
- **شمارش reputation مستقل از قرنطینه:** در حالت Advisory (بدون هیچ قرنطینه خودکار)، عبور از پنجره‌های burst/sustained باید پرچم reputation ثبت کند؛ این تست ثابت می‌کند شمارش به عملیات قرنطینه گره نخورده است.
- سناریوی sender مختلط (ارسال تبلیغ و OTP/پیام بانکی از یک شناسه) بدون پنهان‌شدن پیام OTP درست عمل کند.
- Banking/OTP بر اساس OTP pattern/context یا sender + template معتبر hard-exempt شود؛ اتکا به `argmax(P_category)` یا Sender ID به‌تنهایی مجاز نیست.
- پیام OTP/بانکی دارای URL مشکوک در Inbox با warning باقی بماند.
- پیام فاقد URL که کاربر را به شماره‌گیری USSD در زمینه بانکی/امنیتی دعوت می‌کند، با reason code مناسب هشدار بگیرد و قرنطینه نشود.
- پیام فاقد URL که در زمینه بانکی/OTP درخواست تماس فوری، اعلام کد یا اطلاعات محرمانه به شماره‌ای را دارد، هشدار بگیرد و قرنطینه نشود.
- تست منفی: وجود تنها یک شماره تلفن یا یک رشته USSD بدون دستور/context حساس نباید به‌تنهایی Critical یا phishing قطعی ایجاد کند.
- تست جعل Sender ID: پیام فیشینگ/USSD/تماس جعلی با شناسه آلفانامریک یا سرشماره شناخته‌شده بانک باید از نظر محتوایی ارزیابی و هشدار بگیرد؛ Sender ID به‌تنهایی exemption ایجاد نکند.
- تست مثبت: OTP معتبر از شناسه و template شناخته‌شده در Inbox باقی بماند و false positive بی‌مورد نگیرد.
- trusted senders auto-quarantine نشوند، اما link warning حفظ شود.
- توضیح هر verdict صرفاً بر اساس evidence موجود ساخته شود.

### Protection Mode

- در Advisory: هیچ پیامی — با هر امتیاز یا evidence — به‌صورت خودکار قرنطینه نمی‌شود؛ همه پیام‌ها در Inbox با برچسب/هشدار می‌مانند.
- قرنطینه دستی کاربر در Advisory در سطح همان پیام کار می‌کند و در Personal Profile ثبت می‌شود.
- گزینه Protective در UI فقط با manifest واجد شرایط (`protection.eligible=true`) ظاهر می‌شود.
- در Protective: قرنطینه خودکار فقط با عبور همه gateهای 8.3؛ بازگشت به Advisory همیشه ممکن است.
- در هر دو حالت، hard exemption مربوط به Banking/OTP رفتار یکسان دارد.

### MMS

- متن MMS با سیگنال‌های پرریسک (لینک مشکوک، USSD، درخواست تماس): برچسب/هشدار در Inbox، بدون ML و بدون قرنطینه خودکار.
- MMS در شمارش reputation وارد نمی‌شود.

### Personalization / Calibrator

- calibrator سراسری بدون `delta_personal` آموزش می‌بیند؛ ورودی‌های شخصی در آموزش آن نقشی ندارند.
- `delta_personal` فقط پس از fusion اعمال می‌شود و `|delta_personal| ≤ D_max` در تمام شرایط برقرار است.
- هیچ مقدار delta شخصی نمی‌تواند hard exemption مربوط به Banking/OTP را دور بزند (تست: پیام محافظت‌شده با feedback شخصی مثبت/منفی شدید همچنان exempt بماند).
- آپدیت AI Core پروفایل شخصی و offsetها را reset نمی‌کند.

### Quality Gates پیشنهادی

- Precision قرنطینه خودکار روی test set مستقل: هدف اولیه ≥ 98% با حداقل ~۷۵۰ نمونه spam مستقل (بخش 5.4).
- false positive دسته Banking/OTP و Service باید جداگانه گزارش و نزدیک صفر هدف‌گذاری شود.
- F1 کلی به‌تنهایی معیار کافی نیست؛ precision/recall هر دسته و calibration گزارش شوند.
- dataset باید data leakage بین sender/template و train/test نداشته باشد.
- هر AI Core release باید model card داخلی، dataset/version، metrics، limitations و changelog داشته باشد.

### Security / Robustness

- فایل package دستکاری‌شده رد شود.
- manifest امضانشده/منقضی/ناسازگار رد شود.
- rules با Regex مخرب یا path traversal رد شوند.
- مدل خراب یا tensor shape ناسازگار فعال نشود.
- اندازه بیش‌ازحد و compression bomb رد شود.
- تست fuzz برای parser manifest و Rule Engine.
- هیچ متن پیام/OTP در log یا request شبکه دیده نشود.

## 16. محدودیت‌ها و هشدارهای محصول

- تشخیص AI احتمالی است و نباید با قطعیت صددرصد معرفی شود.
- Sender ID و shortcodeها ممکن است بین سرویس‌های مشروع مشترک باشند یا تغییر کنند؛ لیست قطعی فرستندگان خطرناک نیازمند نگهداری و اعتبارسنجی است.
- تشخیص لینک مخرب بدون مراجعه به سرور همیشگی می‌تواند محدودیت داشته باشد؛ دیتابیس آفلاین ممکن است از دامنه جدید خبر نداشته باشد.
- در حالت Advisory، «قرنطینه خودکار» وجود ندارد و انتظار کاربر باید از ابتدا با همین فریم تنظیم شود (متن onboarding در سند 03).
- وقتی اینترنت وجود ندارد، AI Core جدید دریافت نمی‌شود اما آخرین نسخه نصب‌شده و Base Pack فعال می‌مانند.
- Personalization فقط تجربه همان کاربر را تنظیم می‌کند و مدل عمومی را به‌صورت جمعی یا ابری آموزش نمی‌دهد.
- پیام‌هایی که پیش از Default SMS شدن PAKAT یا هنگام از دست‌رفتن Role دریافت شده‌اند، ممکن است نیازمند history scan باشند.

## 17. تصمیم‌های باز AI

1. مدل پایه نهایی و معماری classifier پس از benchmark.
2. منبع/مجوز dataset فارسی و خط‌مشی انتشار عمومی آن؛ داده خصوصی کاربر وارد corpus نمی‌شود.
3. آستانه دقیق `T_warning` و `T_quarantine` پس از calibration و confidence interval.
4. مقادیر نهایی پنجره‌های reputation (burst ۵ در ۳۰ دقیقه / sustained ۱۵ در ۲۴ ساعت) پس از تحلیل داده واقعی؛ ساختار چندپنجره‌ای تصمیم نهایی است.
5. سقف حجم package، تعداد ruleها و طول مجاز regexها.
6. retention و پاک‌سازی داده‌های Personal AI Profile.
7. نسخه/مهاجرت feature schema الگوریتم یادگیری شخصی پس از prototype.
8. مقدار نهایی `D_max` پس از نمونه‌سازی و ارزیابی اثر offset شخصی.

(فرمت امضای Ed25519 و ساختار detached در نسخه 1.3.0 تعیین شد و از فهرست تصمیم‌های باز خارج است.)

## منابع فنی

- [LiteRT for Android](https://developers.google.com/edge/litert/android)
- [LiteRT overview](https://developers.google.com/edge/litert)
- [PAKAT reference: GheychiApp](https://github.com/MahdiyarGHD/GheychiApp)
- [Android background work — WorkManager](https://developer.android.com/develop/background-work/background-tasks/persistent)
- [Android 17 behavior changes](https://developer.android.com/about/versions/17/behavior-changes-17)
- [BlockedNumberContract](https://developer.android.com/reference/android/provider/BlockedNumberContract)


---

## Change Log

- **1.3.0:** تعریف صریح دامنه تحلیل MMS (فقط Fast Rule Engine، بدون ML و قرنطینه خودکار) در بخش 1؛ افزودن حالت‌های حفاظت Advisory/Protective در بخش 1.1 و رفتار تفکیک‌شده در جدول 8.4؛ بازطراحی reputation با شمارش مبتنی بر verdict (مستقل از اجرای قرنطینه) و پنجره‌های چندگانه burst/sustained در 7.2؛ جداسازی `delta_personal` از calibrator سراسری و تعریف offset مقید پس از fusion با `D_max` در 8.2 و 6.5؛ افزودن الزام pipeline ابزار labeling/evaluation و محاسبه حجم نمونه گیت precision (~۷۵۰) در 5.4؛ تعیین فرمت امضای Ed25519 detached با key-id و اصلاح ساختار فایل‌های امضا در 10.5 و 11؛ افزودن فیلد `protection` به manifest در 10.4؛ بودجه‌های عددی performance در 14؛ تست‌های جدید Protection Mode، MMS، reputation و personalization در 15؛ هماهنگی System Block با BlockedNumberContract سند 01.
- **1.2.1:** هماهنگ‌سازی fail-open دریافت و fail-closed عملیات مخرب؛ افزودن مسیر DB unhealthy با Provider-first persistence، notification، verdict مؤثر Unknown و recovery reconciliation.
- **1.2:** تعریف عملیاتی `protected_transactional`؛ هشدار مستقل از URL برای USSD/call/OTP-sharing؛ تست‌های Sender ID spoofing و template mismatch؛ جایگزینی App Block در UI/مدل مفهومی با reputation flag بدون ادعای مسدودسازی.
- **1.1:** مدل `P_final` کالیبره‌شده و خروجی‌های مستقل category/risk؛ hard guard برای Banking/OTP؛ قرنطینه پیام‌محور؛ اصلاح sender reputation؛ feature schema مستقل Personal AI Profile؛ AI Core public release repository مستقل.
