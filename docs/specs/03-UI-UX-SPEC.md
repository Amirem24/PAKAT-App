# PAKAT — UI / UX Specification

**نام فارسی:** پاکت  
**نام انگلیسی:** PAKAT  
**سند:** Interface, Interaction & Visual Design Specification  
**پلتفرم:** Android / Jetpack Compose  
**جهت طراحی:** الهام از Signal، با هویت بصری مستقل PAKAT  
**نسخه سند:** 1.3.0

---

## 1. هدف تجربه کاربری

PAKAT باید حس یک پیام‌رسان امن، سریع، آرام و حرفه‌ای را منتقل کند. Signal مرجع سادگی، خوانایی و وضوح تعامل است؛ اما PAKAT نباید کپی ظاهری Signal باشد. هویت مستقل از طریق رنگ‌بندی، آیکون‌ها، جزئیات مکالمه، طراحی بخش AI، تنظیمات و رفتارهای سازمان‌دهی پیام ساخته می‌شود.

### اصول بصری

- Minimal، مرتب و با فضای تنفس کافی.
- اولویت با متن و گفتگو؛ نه کارت‌های تزئینی و پنل‌های غیرضروری.
- سطوح ساده و تمیز؛ استفاده محدود از blur، gradient و glass effect.
- گوشه‌های گرد کنترل‌شده؛ نه همه‌چیز به شکل pill یا کارت بزرگ.
- انیمیشن کوتاه و کاربردی؛ بدون تأخیر در عملیات روزمره.
- رنگ فقط برای معنی: پیام خوانده‌نشده، هشدار، خطا، اسپم و وضعیت موفق.
- کنترل‌های اصلی در دسترس انگشت شست و مناسب استفاده یک‌دستی باشند.
- جزئیات فنی AI و SIM در UI عادی پنهان، اما از مسیر اطلاعات/تنظیمات قابل مشاهده باشند.

## 2. زبان، جهت نمایش و تقویم

### انتخاب زبان

- زبان پیش‌فرض براساس locale سیستم: `fa` → فارسی، `en` → انگلیسی؛ زبان‌های دیگر در نسخه اول به انگلیسی fallback می‌شوند.
- کاربر بتواند زبان را در Settings به فارسی یا انگلیسی تغییر دهد.
- انتخاب دستی بعد از restart و Application Update حفظ شود.
- زبان برنامه از زبان کیبورد یا زبان متن پیام استنتاج نشود.

### تقویم نمایش (تصمیم نهایی)

- زبان فارسی: نمایش پیش‌فرض تاریخ‌ها با **تقویم جلالی (شمسی)**؛ کاربر می‌تواند در Settings > Language به میلادی تغییر دهد.
- زبان انگلیسی: تقویم میلادی.
- همه زمان‌ها در دیتابیس به‌صورت UTC epoch ذخیره می‌شوند (سند 01، بخش 4.3) و تقویم صرفاً یک لایه نمایش است؛ تغییر تقویم هیچ داده‌ای را تغییر نمی‌دهد.
- پیاده‌سازی با ابزار معتبر پلتفرم (مانند `android.icu.util.PersianCalendar`) یا معادل بررسی‌شده انجام می‌شود؛ فرمت روز هفته، ارقام و جداکننده‌ها مطابق locale نمایشی است.
- در صفحاتی که مرتب‌سازی بر اساس زمان انجام می‌شود، مرتب‌سازی همیشه روی epoch است و فقط برچسب نمایشی تقویمی است.

### RTL / LTR

- فارسی: کل ساختار صفحه RTL، ترتیب عناصر، navigation، toolbar و متن‌ها RTL.
- انگلیسی: LTR کامل.
- آیکون‌های معنایی مانند Back/Forward، فلش‌های پیمایش و ترتیب breadcrumbs باید براساس LayoutDirection mirror شوند؛ آیکون‌های ثابت مثل Search، More و Attachment mirror نمی‌شوند.
- شماره تلفن، OTP، URL، کد USSD و رشته‌های ترکیبی با `BidiFormatter` یا معادل مناسب در container مستقل نمایش داده شوند تا جهت متن به هم نریزد.
- متن پیام با direction مناسب هر رشته نمایش داده شود؛ جهت کل صفحه نباید به‌زور به متن پیام تحمیل شود.
- Persian digits در تاریخ/عددهای UI می‌تواند براساس locale نمایش داده شود؛ شماره تلفن و OTP باید شکل اصلی قابل کپی را حفظ کنند.

## 3. Design System

### 3.1 رنگ‌های معنایی

رنگ‌ها باید به‌صورت semantic token تعریف شوند و کامپوننت‌ها مستقیماً hex ثابت نداشته باشند.

```text
colorScheme.background
colorScheme.surface
colorScheme.surfaceContainer
colorScheme.surfaceElevated
colorScheme.onBackground
colorScheme.onSurface
colorScheme.primary
colorScheme.onPrimary
colorScheme.secondary
colorScheme.outline
colorScheme.outlineVariant
colorScheme.error
colorScheme.warning
colorScheme.success
colorScheme.info
colorScheme.spam
colorScheme.quarantine
```

هر پالت باید Light و Dark کامل داشته باشد. متن، آیکون و کنترل روی رنگ اصلی باید contrast قابل قبول داشته باشند. رنگ قرمز/نارنجی هشدار نباید برای تزئین استفاده شود.

### 3.2 پالت‌های آماده

کاربر فقط از پالت‌های از پیش طراحی‌شده انتخاب می‌کند؛ Color Picker یا ساخت رنگ دلخواه در نسخه اول وجود ندارد.

پالت‌های پیشنهادی برای نسخه اول:

| شناسه | نام فارسی | نام انگلیسی | Primary / Accent نهایی | onPrimary | نسبت کنتراست سفید روی Primary |
|---|---|---|---|---|---:|
| `ocean` | اقیانوس | Ocean Blue | `#206BF5` | `#FFFFFF` | 4.68:1 |
| `teal` | فیروزه‌ای | Teal | `#0A8183` | `#FFFFFF` | 4.69:1 |
| `emerald` | زمردی | Emerald | `#238460` | `#FFFFFF` | 4.63:1 |
| `violet` | بنفش | Violet | `#7762D7` | `#FFFFFF` | 4.65:1 |
| `rose` | رز | Rose | `#C5496D` | `#FFFFFF` | 4.62:1 |
| `amber` | کهربایی | Amber | `#A26817` | `#FFFFFF` | 4.64:1 |
| `slate` | خاکستری آبی | Slate | `#61758B` | `#FFFFFF` | 4.75:1 |

- پالت پیش‌فرض پیشنهادی: Ocean Blue.
- Accentها عمداً به اندازه کافی تیره انتخاب شده‌اند تا `onPrimary = #FFFFFF` در تمام هفت palette حداقل WCAG AA برای متن معمولی (4.5:1) را پاس کند؛ نسبت‌ها با محاسبه sRGB relative luminance ثبت شده‌اند.
- همان جفت `primary/onPrimary` باید در دکمه‌ها، pillها، selected stateها و هر کنترل filled که متن سفید دارد اعمال شود. تغییر tonal رنگ برای Dark Theme فقط پس از محاسبه مجدد کنتراست مجاز است؛ اگر مقدار primary تغییر کرد، نسبت جدید باید در CI سنجیده شود.
- کنتراست متن عادی در برابر سطح حداقل WCAG AA (نسبت 4.5:1)، متن بزرگ حداقل 3:1 و اجزای UI/آیکون‌های ضروری حداقل 3:1 را پاس کند. نسبت‌ها باید با ابزار خودکار در CI برای تمام ترکیب‌های palette/theme بررسی شوند.
- کنتراست متن/آیکون روی Accent و کنتراست مرز کامپوننت با سطح پس‌زمینه دو آزمون جدا هستند؛ پاس‌شدن سفید روی Accent به‌تنهایی انطباق کل کامپوننت یا کل Theme را تضمین نمی‌کند.
- رنگ وضعیت‌ها (error/warning/success) مستقل از Accent palette و پایدار باقی بمانند.
- تغییر پالت باید بدون restart کامل UI اعمال شود.

### 3.2.1 پالت داینامیک (Material You) — اختیاری

- روی Android 12+ یک گزینه هشتم با نام «داینامیک (پیروی از والپیپر)» وجود دارد؛ **پیش‌فرض خاموش** است و Ocean پیش‌فرض می‌ماند.
- رنگ از `dynamicColorScheme` گرفته می‌شود، اما PAKAT باید `primary` را با **نگاشت tone** طوری تنظیم کند که `onPrimary` سفید حداقل AA را پاس کند؛ اگر با تنظیم tone هم ممکن نشود، بدون خطا به پالت انتخابی قبلی کاربر fallback شود.
- کنتراست رنگ‌های وضعیت (error/warning/success) در حالت داینامیک از توکن‌های ثابت خود PAKAT می‌آید و تابع والپیپر نیست.
- این گزینه در دستگاه‌های پایین‌تر از Android 12 نمایش داده نمی‌شود.

### 3.3 تم

سه حالت:

1. Light.
2. Dark.
3. System Default.

System Default حالت پیش‌فرض پیشنهادی نصب است. تغییر تم نباید به‌طور ناخواسته پالت انتخابی را عوض کند. Theme mode و palette دو preference مستقل‌اند.

### 3.4 تایپوگرافی

- استفاده از typography scale استاندارد Material 3 با تنظیمات اختصاصی برای متن فارسی.
- فونت فارسی باید خوانا، دارای پوشش کامل حروف فارسی/عربی، اعداد و علائم باشد و مجوز بازتوزیع آن بررسی شود.
- انتخاب فونت نهایی در بخش Open Decisions باقی می‌ماند؛ Vazirmatn گزینه پیشنهادی برای ارزیابی است، نه انتخاب قطعی.
- متن پیام‌ها باید از نظر اندازه از metadata (زمان، وضعیت، برچسب) بزرگ‌تر و خواناتر باشد.
- از وزن‌های متعدد و کوچک‌نویسی افراطی اجتناب شود.

### 3.5 اندازه و شکل

- حداقل touch target: 48dp.
- spacing scale پایه: 4dp.
- radius پیشنهادی: 12dp برای input، 16dp برای card/surface، 20dp برای modal sheet؛ bubble radius با توجه به جهت گفتگو قابل تنظیم.
- ارتفاع app bar استاندارد و قابل تطبیق با large screen.
- elevation کم؛ مرزبندی بیشتر با surface tone و outline.

### 3.6 الزامات پلتفرم UI

- **Edge-to-Edge:** محتوا پشت system bars کشیده می‌شود (از targetSdk 35+ اجباری). همه صفحات باید با `WindowInsets` مدیریت شوند: padding مناسب برای status bar، navigation bar (شامل gesture hint) و IME. هیچ عنصر تعاملی نباید زیر نوارها یا کیبورد قرار بگیرد؛ composer باید با `imePadding` بالای کیبورد بماند.
- **Predictive Back:** پیمایش back با انیمیشن پیش‌نمایش سیستم پشتیبانی شود؛ هیچ صفحه‌ای back را به شکل غیراستاندارد قطع یا بازتعریف نکند.
- **SplashScreen:** از SplashScreen API استاندارد استفاده شود؛ ورود سریع و بدون برندینگ چندثانیه‌ای.
- **تغییر اندازه/چرخش:** صفحات باید در foldable، multi-window و چرخش بدون از دست رفتن state (به‌ویژه draft و موقعیت اسکرول) رفتار کنند.

## 4. ناوبری اصلی

### 4.1 ساختار پیشنهادی

Bottom Navigation سه مقصد اصلی داشته باشد:

1. **پیام‌ها / Messages** — Inbox و ابزارهای سازمان‌دهی.
2. **مخاطبان / Contacts** — فهرست و Favorites.
3. **تنظیمات / Settings** — ظاهر، اعلان، سیم‌کارت، AI Core، بکاپ و درباره برنامه.

در نوار بالایی صفحات اصلی:

- عنوان فعلی یا wordmark کوچک PAKAT.
- Search در صفحه پیام‌ها و مخاطبان.
- More / overflow برای مسیرهای فرعی.

Compose به شکل Floating Action Button یا دکمه اصلی واضح در Inbox قرار می‌گیرد. FAB نباید روی آخرین row گفتگو قرار بگیرد؛ content inset باید رعایت شود.

### 4.2 مقصدهای فرعی

از Inbox یا ابزارهای آن دسترسی به موارد زیر وجود داشته باشد:

- Spam / Quarantine
- Archived
- Pinned
- Folders
- Drafts
- Scheduled
- Trash
- Flagged Senders
- Blocked Senders
- Trusted Senders
- Search Results
- Analytics

این موارد لازم نیست همگی bottom navigation مستقل داشته باشند؛ مسیر اصلی خلوت باقی بماند.

### 4.3 Lifecycle شورتکات‌های گفتگو

- Conversation Shortcut هر گفتگو با اولین تعامل یا اولین اعلان ساخته می‌شود؛ ساخت eager برای همه گفتگوها ممنوع است.
- سقف تعداد شورتکات مطابق محدودیت سیستم با سیاست LRU مدیریت می‌شود.
- با Archive/Mute وضعیت شورتکات به‌روز و با حذف گفتگو حذف می‌شود.

## 5. سه چیدمان صفحه خانه

کاربر از Settings > Appearance > Home Layout بین سه گزینه انتخاب می‌کند. Classic پیش‌فرض است.

### 5.1 Classic — پیش‌فرض

- یک لیست پیوسته گفتگوها.
- ترتیب پیش‌فرض بر اساس آخرین فعالیت، با بخش pinned در بالا.
- ردیف هر گفتگو: avatar/initial، نام مخاطب یا شماره، آخرین پیام، زمان، unread badge، mute marker و SIM indicator (برچسب سفارشی در صورت وجود) در صورت نیاز.
- Search در Top App Bar.
- Compose action مشخص.
- دسترسی به folders، archive و quarantine از صفحه Inbox؛ وقتی quarantine پیام دارد، آیکون/ردیف قابل مشاهده همراه با شمارنده در نمای اصلی Classic قرار بگیرد و تنها در overflow پنهان نشود.
- تبلیغات یا اسپم قرنطینه‌شده وارد لیست اصلی نشوند.

### 5.2 Categorized

- دسته‌ها در TabRow یا segmented category control.
- دسته‌های پیشنهادی: Personal، Banking/OTP، Service، Promotions، Spam.
- Spam/Quarantine به‌عنوان مقصد مجزا و با شمارنده نمایش داده شود؛ محتوا تا وقتی کاربر بازش نکرده وارد inbox اصلی نمی‌شود.
- category نامشخص باید در All/Other قابل مشاهده بماند؛ پیام نباید گم شود.
- دسته‌بندی AI قابلیت اصلاح دستی داشته باشد.

### 5.3 Combined

- لیست گفتگوها مشابه Classic.
- quick filter chips: All، Unread، Personal، Service، Promotions، Pinned.
- smart summary row یا section برای Unread و Quarantine count (بدون نمایش محتوای quarantine در Inbox).
- امکان ورود سریع به folders و Scheduled.
- summary sectionها باید collapse شوند تا فضای لیست را بیش از حد اشغال نکنند.

### 5.4 حفظ state

- تغییر layout نباید sort، pin order، read state، archive state یا folder membership را تغییر دهد.
- آخرین tab/filter انتخابی هر layout می‌تواند جداگانه حفظ شود.
- پس از update، انتخاب کاربر حفظ شود.

### 5.5 حالت Advisory و نمایش قرنطینه

- در حالت Advisory، شمارنده قرنطینه فقط پیام‌هایی را می‌شمارد که کاربر دستی «اسپم است» زده است.
- صفحه قرنطینه در حالت خالی باید حالت فعال را توضیح دهد: «بررسی خودکار فعلاً فقط هشدار می‌دهد؛ پیام مشکوک مخفی نمی‌شود.»
- در حالت Protective، همان صفحه پیام‌های قرنطینه‌شده خودکار را هم با نشانگر تمایز (دستی/خودکار) نشان می‌دهد.

## 6. مشخصات صفحات

### 6.1 Onboarding / First Run

مراحل پیشنهادی:

1. معرفی کوتاه PAKAT و قابلیت‌های اصلی.
2. انتخاب زبان در صورت نیاز؛ انتخاب خودکار locale از ابتدا اعمال شده باشد.
3. توضیح شفاف نقش Default SMS و نمایش CTA برای انتخاب PAKAT.
4. درخواست permissionها در زمان نیاز و همراه rationale.
5. بررسی و import/sync پیام‌های موجود از Telephony Provider پس از اعطای Role؛ ساخت ایندکس جست‌وجو در پس‌زمینه با **نمایش پیشرفت، امکان لغو و ادامه از محل توقف** (سند 01 بخش 8)؛ کاربر می‌تواند بدون تکمیل ایندکس وارد Inbox شود.
6. شناسایی SIMهای فعال و نمایش SIM 1/2 (یا برچسب سفارشی) بدون نمایش اپراتور.
7. **صفحه رضایت آپدیت AI Core:** توضیح اینکه به‌روزرسانی قوانین/مدل AI از مخزن عمومی GitHub دانلود می‌شود، متن پیام‌ها هرگز ارسال نمی‌شود و سیاست پیش‌فرض Wi-Fi Only است؛ کاربر با رضایت صریح این گزینه را فعال می‌کند. **هیچ درخواست شبکه‌ای پیش از این رضایت انجام نمی‌شود.**
8. پایان و ورود به Inbox.

Onboarding نباید در یک صفحه همه permissionها را هم‌زمان درخواست کند. رد permission باید با توضیح پیامد و امکان ادامه محدود مدیریت شود.

### 6.2 Inbox

**Header:** عنوان «پیام‌ها»، Search، More.  
**Content:** یکی از سه layout.  
**Primary Action:** Compose.  
**Empty State:** توضیح کوتاه و دکمه شروع گفتگو؛ illustration سبک و غیرمزاحم.

ردیف گفتگو باید موارد زیر را نشان دهد:

- avatar یا initials.
- نام contact یا شماره sender.
- preview آخرین پیام با حداکثر دو خط.
- زمان آخرین پیام (تقویم مطابق بخش 2).
- unread count یا نقطه خوانده‌نشده.
- icon برای muted/pinned/archived در محل مناسب.
- SIM label فقط اگر به فهم کاربر کمک کند؛ برچسب سفارشی یا SIM 1، بدون نام اپراتور.
- label کوچک category در Categorized/Combined؛ در Classic فقط برای موارد مهم.

Swipe action می‌تواند Archive، Mark Read/Unread یا Delete باشد؛ destructive action باید undo snackbar داشته باشد.

### 6.3 Conversation Detail

**Top Bar:** Back، avatar/name، شماره/اطلاعات contact، تماس مستقیم به dialer در صورت انتخاب کاربر و More.

**Reactions:** واکنش‌های بومی PAKAT به‌شکل reaction chip/icon در کنار پیام اصلی نمایش داده می‌شوند و محلی‌اند. ارسال Tapback-compatible SMS فقط با فعال‌سازی setting جداگانه و با توضیح عدم تضمین سازگاری انجام می‌شود. واکنش دریافتی فقط بعد از تشخیص قالب و association مطمئن به شکل reaction نشان داده می‌شود؛ متن نامطمئن هرگز بی‌صدا از پیام‌ها حذف نمی‌شود.

**Message Timeline:**

- bubble دریافتی/ارسالی با تمایز رنگی ملایم.
- timestamp grouping برای پیام‌های نزدیک.
- day separators (تقویم مطابق بخش 2).
- وضعیت sending/sent/delivered/failed فقط با داده معتبر.
- SIM indicator برای هر پیام در multi-SIM (برچسب سفارشی یا SIM 1/2).
- نمایش attachment preview برای MMS.
- tap روی URL/شماره/مکان با action contextual.
- long press برای انتخاب پیام، Copy، Forward، Delete، Pin، Details، Mark Spam/Not Spam و React.
- پیام مشکوک دارای warning banner/chip و «چرا مشکوک است؟».
- پیام قرنطینه‌شده در گفتگو عادی نباید بی‌صدا نمایش داده شود؛ در مقصد Spam باز شود و وضعیت آن مشخص باشد.

**به‌روزرسانی زنده و سرکوب اعلان:**

- وقتی کاربر در همان گفتگو است و در انتهای timeline قرار دارد، پیام جدید بدون اعلان و به‌صورت زنده (با انیمیشن کوتاه) به انتهای لیست اضافه می‌شود.
- اگر کاربر در تاریخچه بالاتر اسکرول کرده باشد، پیام جدید اعلان می‌گیرد و یک affordance شناور «پرش به آخر» با شمارنده پیام‌های جدید نمایش داده می‌شود.
- suppression فقط اعلان است (سند 01 بخش 11.5) و قابل خاموش‌کردن از تنظیمات است.

**Composer:**

- text input چندخطی.
- Attachment button.
- Emoji action.
- SIM selector در صورت چند سیم (نمایش برچسب سفارشی).
- Send action با تبدیل به وضعیت MMS در صورت پیوست.
- نمایش counter/segment count هنگام نیاز.
- schedule send از منوی Send یا long-press action.
- auto-save draft.

در landscape/tablet composer و timeline باید بدون overlap تغییر اندازه دهند (بخش 3.6).

### 6.4 New Message / Compose

- انتخاب یک یا چند گیرنده از Contacts یا ورود دستی شماره.
- تشخیص شماره و امکان normalize قبل از ارسال.
- نمایش SIM پیش‌فرض و selector.
- پشتیبانی از چندگیرنده و ساخت group MMS/SMS طبق رفتار انتخابی.
- اگر شماره معتبر نیست، خطا inline نمایش داده شود.
- خروج از صفحه با draft persistence.

### 6.5 Contacts

- فهرست مخاطبان سیستم با search و alphabet/section index در صورت نیاز.
- فیلتر Favorites.
- فیلتر دسته‌بندی‌های اختصاصی PAKAT.
- شماره‌های چندگانه هر contact در profile.
- action شروع گفتگو.
- permission denied screen با توضیح اینکه دفترچه تلفن فقط خوانده می‌شود.

### 6.6 Contact Profile

- عکس و نام سیستم؛ alias اختصاصی در صورت وجود.
- شماره‌ها و گفتگوهای مرتبط.
- Favorites toggle.
- category tags.
- Trusted Sender toggle.
- تنظیمات notification: sound, vibration, preview, mute.
- خلاصه آمار محلی و زمان آخرین پیام.
- هیچ دکمه Edit Contact/Delete Contact سیستم وجود نداشته باشد.

### 6.7 Search

- Search bar واضز با clear button و action جست‌وجوی صوتی.
- جست‌وجوی صوتی فقط در صورت وجود سرویس تشخیص گفتار روی دستگاه فعال است؛ در نبود سرویس، action با توضیح کوتاه غیرفعال/مخفی می‌شود و هیچ خطا نمایش داده نمی‌شود.
- نتایج گروه‌بندی‌شده بر اساس conversation و تاریخ.
- فیلترهای تاریخ، sender, category, SMS/MMS, link, attachment, SIM, unread و مکان‌های استخراج‌شده از متن پیام؛ این فیلتر نباید برای خواندن GPS/مکان کاربر permission درخواست کند.
- Highlight عبارت جست‌وجو بدون تغییر متن اصلی.
- پشتیبانی از Persian/Arabic/Latin digits و `ی/ي`, `ک/ك`.
- empty state و no-results state مستقل.
- تا تکمیل ایندکس اولیه، نتیجه‌ها از ترکیب ایندکس موجود + fallback روی Provider می‌آیند و وضعیت «در حال ایندکس‌سازی» به‌صورت غیرمزاحم نشان داده می‌شود.

### 6.8 Spam / Quarantine

- عنوان واضح «هرزنامه و قرنطینه».
- نمایش حالت حفاظت فعلی (Advisory/Protective) در بالای صفحه با توضیح یک‌خطی.
- هر ردیف sender، snippet، تاریخ، risk chip و دلیل خلاصه.
- پیام از نظر UI در قرنطینه است؛ حذف فیزیکی از Provider اتفاق نیفتاده.
- action: «اسپم نیست» (Restore/Release)، «حذف»، «علامت‌گذاری فرستنده به‌عنوان مزاحم»، «جزئیات تشخیص».
- توضیح کنار این action: «این علامت فقط در تصمیم‌گیری PAKAT درباره پیام‌های بعدی اثر محدود دارد؛ به معنی مسدودسازی یا پنهان‌کردن همه پیام‌ها نیست.»
- گزینه System Block با label مستقل «مسدودسازی در سطح اندروید» و با dialog تأیید جدا اعمال می‌شود؛ اعمال و لغو آن درون‌برنامه‌ای است (سند 01 بخش 7.5).
- فهرست «فرستندگان مسدود» از همین صفحه در دسترس است.
- نمایش اعلان‌های قرنطینه به‌صورت silent/off پیش‌فرض؛ تنظیمات دسته‌ای اجازه تغییر می‌دهد.
- اگر false positive رخ دهد، کاربر بتواند یک مرحله‌ای Release کند.

### 6.9 Message Classification Details — Why Spam?

Bottom sheet یا detail page سبک شامل:

- category و risk level.
- نوار confidence با wording غیرقطعی.
- evidence واقعی مانند Short URL، sender burst، promotional phrase، known phishing domain، دستور شماره‌گیری USSD، درخواست تماس با شماره، درخواست ارائه OTP و ناسازگاری sender/template. هشدار USSD/تماس حتی بدون URL هم قابل نمایش است.
- متن هشدار باید رفتار را دقیق توصیف کند: «درخواست شماره‌گیری کد USSD» یا «درخواست تماس/اعلام کد»؛ صرف وجود شماره تلفن نباید به‌عنوان اثبات کلاهبرداری نمایش داده شود.
- مدل/AI Core version فقط در بخش Advanced details، نه در نمای عادی.
- دکمه‌های «اسپم است» و «اسپم نیست».
- توضیح کوتاه: «این پیام بر اساس چند نشانه تشخیص داده شده؛ نتیجه ممکن است اشتباه باشد.»

### 6.10 Scheduled / Drafts / Trash / Folders

**Scheduled:** زمان، گیرنده، SIM و preview؛ Edit، Cancel، Send Now.  
**Drafts:** گیرنده، آخرین ذخیره، پیش‌نمایش متن؛ ادامه و حذف.  
**Trash:** زمان حذف، زمان حذف دائمی احتمالی، Restore و Delete Forever.  
**Folders:** فهرست پوشه‌ها، تعداد گفتگو، ساخت/ویرایش rule پوشه هوشمند و امکان مرتب‌سازی.

### 6.11 Analytics

- کارت‌های خلاصه: پیام دریافتی، ارسالی، spam quarantined، released as false positive.
- chart ساده با بازه روز/هفته/ماه.
- breakdown دسته‌ها.
- تمام آمار محلی و بدون upload.
- رنگ‌ها باید وضعیت را منتقل کنند و با palette انتخابی سازگار باشند.

## 7. Settings Information Architecture

تنظیمات در گروه‌های مشخص و قابل جست‌وجو باشند:

### Appearance

- Theme: System / Light / Dark.
- Color Palette: Ocean، Teal، Emerald، Violet، Rose، Amber، Slate، Dynamic (Android 12+).
- Home Layout: Classic / Categorized / Combined.
- Message density / text size در صورت نیاز به‌عنوان گزینه Accessibility.

### Language

- System Default.
- فارسی.
- English.
- تقویم نمایش: **شمسی (پیش‌فرض برای فارسی)** / میلادی.

### Notifications

- Global notification enable/disable.
- Category policies: Personal، Banking/OTP، Service، Promotions، Quarantine.
- Preview on lock screen.
- Sound and vibration.
- Conversation-specific overrides.
- In-conversation suppression (سرکوب اعلان گفتگوی باز) — پیش‌فرض روشن.
- Quarantine notifications (off by default).
- Quick Reply (`RemoteInput`) و Mark as Read action؛ تنظیم قابل کنترل در صورت پشتیبانی نسخه سیستم.
- نمایش MessagingStyle، نام/تصویر Person و Conversation Shortcut در اعلان‌های واجد شرایط.
- Android Auto و Wear OS notification compatibility؛ اعلان‌ها باید از استاندارد Android استفاده کنند و محتوای حساس تابع lock-screen privacy باشد.

### SIM & Messaging

- Default SIM.
- Per-conversation SIM behavior.
- برچسب سفارشی هر سیم‌کارت (به‌جای SIM 1/2).
- Group messaging behavior.
- Delivery report preference if supported.
- SMS segment counter.
- Local Reactions: روشن به‌صورت پیش‌فرض.
- Send Compatible Reactions (Tapback text over SMS): خاموش به‌صورت پیش‌فرض؛ توضیح اینکه این قالب‌ها پروتکل استاندارد SMS نیستند و در همه کلاینت‌ها یکسان نمایش داده نمی‌شوند.

### AI Core

- AI enabled/disabled (اگر خاموش شود، message delivery ادامه دارد و AI status واضح باشد).
- **Protection Mode:** نمایش حالت فعلی (Advisory/Protective) با توضیح یک‌خطی؛ گزینه فعال‌سازی Protective فقط در صورتی نمایش داده می‌شود که AI Core فعال واجد شرایط باشد.
- Auto Updates toggle (default on؛ فعال از پس از رضابت onboarding).
- Network: Wi-Fi Only (default)، Wi-Fi + Mobile Data، Off.
- Check for updates.
- Current AI Core Version.
- Last checked date.
- Last successful update date.
- Changelog.
- Download progress/size/error.
- Personal AI Profile backup/import information باید در Backup باشد؛ در AI Core Update UI با AI Core عمومی اشتباه نشود.

### Backup & Restore

- Create Backup.
- Select data sections.
- Personal AI Profile checkbox مستقل.
- Encryption password.
- Export location through system file picker.
- Restore preview, Merge / Replace (Replace با هشدار و تأیید دو مرحله‌ای؛ سند 01 بخش 12.4).
- Export CSV/JSON.
- Backup history فقط metadata محلی (تاریخ، نام فایل و بخش‌های شامل‌شده)؛ فایل در فضای انتخابی کاربر می‌ماند.

### Contacts

- Sync/refresh read-only.
- Favorites management.
- Categories management.
- Trusted senders.

### Flagged Senders / Reputation

- عنوان فارسی صفحه: «فرستندگان علامت‌گذاری‌شده»؛ فهرست senderهای دارای reputation flag و امکان مشاهده علت، زمان، پنجره فعال (burst/sustained) و تعداد eventها.
- action کاربر: «علامت‌گذاری فرستنده به‌عنوان مزاحم» و برای لغو آن «پاک‌کردن علامت». از واژه «بلاک» برای این state استفاده نشود.
- متن توضیحی روشن: «این علامت فقط یک نشانه برای تحلیل پیام‌های بعدی در پاکت است؛ پیام‌های جدید همچنان جداگانه بررسی می‌شوند و این قابلیت آن‌ها را مسدود یا خودکار پنهان نمی‌کند.»
- System Block status / «مسدودسازی در سطح اندروید» در کنترل جدا از reputation flag؛ اعمال و لغو درون‌برنامه‌ای با تأیید صریح.
- Reason, date and event count for reputation flag.

### About & App Updates

- Application Version.
- در دوره‌ای که `PAKAT-App` خصوصی است، action بررسی/دریافت نسخه باید کاربر را به صفحه Release در مرورگر/کلاینت GitHub هدایت کند تا با حساب مجاز فایل APK را دستی دریافت کند؛ دانلود ناشناس in-app وعده داده نشود.
- پس از Public شدن مخزن Application، in-app check/download از manifest عمومی می‌تواند فعال شود.
- Last checked date (فقط در صورت امکان check معتبر)، changelog و status نصب.
- Open-source licenses / privacy.
- لینک مخزن GitHub متناسب با visibility فعلی.

**UI نباید شماره نسخه داخلی مدل، rule database و tokenizer را در صفحه عمومی نشان دهد. فقط Application Version و AI Core Version.**

## 8. تنظیمات AI Core — طراحی نمونه محتوایی

ترتیب صفحه:

1. Header «AI Core» + status chip (Advisory / Protective / Disabled).
2. توضیح کوتاه «تحلیل پیام‌ها روی دستگاه انجام می‌شود؛ متن پیام‌ها برای تشخیص به سرور ارسال نمی‌شود.»
3. AI protection toggle.
4. Protection Mode: وضعیت فعلی + توضیح «در حالت هشداردهی، پیام مشکوک مخفی نمی‌شود و فقط برچسب/هشدار می‌گیرد» + (در صورت صلاحیت) گزینه فعال‌سازی حالت محافظت.
5. Automatic updates toggle.
6. Download network segmented control:
   - Wi-Fi Only (default)
   - Wi-Fi + Mobile Data
   - Off
7. Current AI Core Version.
8. Last checked / Last successful update.
9. Primary CTA «بررسی به‌روزرسانی».
10. در صورت وجود نسخه جدید: changelog، حجم، Download/Install.
11. Changelog نسخه فعلی و تاریخ انتشار.
12. Advanced details فقط برای runtime/schema compatibility در صورت نیاز عیب‌یابی.
13. AI Core از repository عمومی جداگانه دانلود می‌شود؛ این وضعیت مستقل از خصوصی‌بودن مخزن APK است و برای دریافت AI Core نیازی به ورود GitHub نیست.

خاموش‌کردن Auto Update نباید Offline AI را خاموش کند. وضعیت‌های «AI active»، «Advisory»، «Protective»، «update available»، «downloading»، «installed»، «update failed» از هم متمایز باشند.

## 9. تعاملات و motion

- transition بین صفحه‌ها کوتاه، قابل پیش‌بینی و مطابق Material motion.
- swipe برای عملیات پرتکرار؛ destructive operation باید undo داشته باشد.
- bottom sheet برای actionهای contextual و جزئیات سریع.
- haptic feedback محدود برای action مهم، نه هر tap.
- ارسال پیام باید فوراً feedback محلی بدهد و وضعیت واقعی callback بعداً تکمیل شود.
- هیچ انیمیشنی نباید دریافت یا ارسال پیام را مسدود کند.
- هنگام باز شدن keyboard، composer و آخرین پیام باید بدون overlap باقی بمانند (بخش 3.6).
- skeleton فقط برای بارگذاری واقعی؛ از shimmer دائمی استفاده نشود.

## 10. Empty, Loading, Error و Permission States

برای هر صفحه حالت‌های زیر تعریف شوند:

- Loading: spinner/skeleton سبک با حفظ فضای layout.
- Empty: توضیح کوتاه + action مناسب.
- Error: پیام قابل فهم، retry و diagnostic code فقط در جزئیات.
- Permission denied: علت و مسیر بازکردن System Settings.
- Offline: برنامه اصلی کار می‌کند؛ فقط update actionها unavailable/paused نشان داده می‌شوند.
- Default SMS role missing: بنر واضح و CTA برای گرفتن نقش.
- SIM unavailable: انتخاب مجدد؛ ارسال خودکار از SIM دیگر ممنوع.
- AI unavailable: پیامک‌ها همچنان قابل استفاده‌اند و وضعیت AI Unknown/Disabled نشان داده شود.

## 11. Accessibility و Adaptive UI

- حداقل touch target برابر 48dp.
- پشتیبانی از font scale سیستم، حداقل تا 200% بدون clipping.
- content description برای تمام آیکون‌های action.
- رنگ تنها راه تشخیص وضعیت نباشد؛ label/icon هم استفاده شود.
- contrast حداقل مطابق WCAG AA برای متن‌های عادی در پالت‌های تأییدده بررسی شود (شامل نگاشت tone در پالت داینامیک).
- TalkBack semantics و traversal order در RTL/LTR تست شود.
- dynamic layout برای عرض‌های Compact/Medium/Expanded.
- در صفحه بزرگ، conversation list و conversation detail می‌توانند master-detail باشند.
- برای Android 17 و نمایشگرهای بزرگ، Activity باید resize شود؛ به orientation ثابت یا اندازه ثابت تکیه نشود.
- رفتار edge-to-edge، insetها و predictive back در همه صفحات جدید به‌عنوان معیار پذیرش همان milestone تست شود (سند 04).
- تست foldable، multi-window و keyboard navigation در scope responsive قرار گیرد.

## 12. متن‌ها و Microcopy

لحن محصول:

- کوتاه، روشن، دوستانه و بدون ترساندن بی‌دلیل.
- برای هشدار امنیتی دقیق و مستند؛ از عبارت «قطعاً کلاهبرداری» پرهیز شود مگر threat قطعی/تأییدشده.
- به‌جای اصطلاحات داخلی مثل Model Manifest از عبارت قابل فهم استفاده شود.

نمونه فارسی:

- «این پیام مشکوک به نظر می‌رسد»
- «به‌دلیل لینک کوتاه‌شده و الگوی ارسال پرتعداد علامت‌گذاری شد»
- «اسپم نیست»
- «به صندوق پیام‌ها برگردان»
- «این فرستنده فقط در پاکت مسدود می‌شود»
- «مسدودسازی در سطح اندروید»
- «به‌روزرسانی AI Core فقط از اینترنت دانلود می‌شود؛ تحلیل پیام‌ها همچنان روی گوشی انجام می‌شود»
- «بررسی خودکار فعلاً در حالت هشداردهی است؛ پیام مشکوک مخفی نمی‌شود»
- «این فرستنده در سطح اندروید مسدود شد؛ از همان فهرست می‌توانی آزادش کنی»
- «در حال آماده‌سازی جست‌وجو برای پیام‌های قبلی — می‌توانی همین حالا ادامه بدهی»

English equivalents must be natural and context-specific, not literal word-for-word translations.

## 13. UI Acceptance Checklist

- [ ] تمام صفحات اصلی فارسی RTL و انگلیسی LTR درست نمایش داده شوند.
- [ ] تغییر زبان بدون restart کامل و با حفظ navigation state انجام شود یا در صورت نیاز با پیام روشن refresh شود.
- [ ] تاریخ‌ها در فارسی با تقویم جلالی و در انگلیسی با میلادی نمایش داده شوند؛ تغییر گزینه تقویم بدون restart داده‌ها را تغییر ندهد.
- [ ] هر 7 palette در Light و Dark تست contrast شوند؛ پالت داینامیک با نگاشت tone بدون شکست کنتراست و با fallback امن تست شود.
- [ ] تغییر palette و theme بدون از دست‌رفتن layout preference اعمال شود.
- [ ] Classic پیش‌فرض باشد و هر سه layout قابل انتخاب باشند.
- [ ] Home layout switching باعث تغییر داده‌ها نشود.
- [ ] Inbox، Conversation، Compose و Search در Compact/Medium/Expanded درست باشند.
- [ ] Keyboard در composer پیام‌ها را نپوشاند؛ رفتار edge-to-edge در همه صفحات اصلی درست باشد.
- [ ] Predictive back و SplashScreen استاندارد روی نسخه‌های هدف کار کنند.
- [ ] قرنطینه با Inbox معمولی اشتباه نشود؛ صفحه قرنطینه حالت Advisory/Protective را توضیح دهد.
- [ ] سرکوب اعلان گفتگوی باز (در انتهای timeline) و اعلان در صورت اسکرول به بالا تست شود؛ toggle آن کار کند.
- [ ] grouping اعلان چندگفتگو با summary درست نمایش داده شود.
- [ ] صفحه Why Spam فقط evidence واقعی را نمایش دهد.
- [ ] AI Core Version و Application Version در محل جداگانه نمایش داده شوند.
- [ ] تاریخ آخرین بررسی، آخرین update موفق و changelog قابل مشاهده باشند.
- [ ] Wi-Fi Only پیش‌فرض باشد و حالت Mobile Data/Off واضح باشد.
- [ ] هیچ درخواست شبکه‌ای پیش از صفحه رضابت آپدیت AI Core در onboarding انجام نشود.
- [ ] notification preview/sound/vibration در سطح category و conversation کار کند.
- [ ] هیچ نام اپراتوری برای SIM نمایش داده نشود؛ برچسب سفارشی به‌جای SIM 1/2 در همه صفحات (گفتگو، اعلان، تنظیمات، ارسال) اعمال شود.
- [ ] پیشرفت ایندکس‌سازی اولیه با امکان لغو/ادامه نمایش داده شود و مسیر بدون تکمیل آن باز باشد.
- [ ] جست‌وجوی صوتی روی دستگاه بدون سرویس تشخیص گفتار، غیرفعالِ توضیح‌دار باشد نه خطا.
- [ ] touch targetها، TalkBack، contrast و font scaling تست شوند.

## 14. موارد باز طراحی

1. فونت فارسی قطعی و license.
2. paletteهای نهایی و tonal mapping Light/Dark (شامل نگاشت tone پالت داینامیک)؛ رنگ‌های جدول پیشنهاد طراحی‌اند.
3. طراحی نهایی icon و لوگوی PAKAT.
4. تصمیم نهایی Bottom Navigation در برابر navigation rail روی tablet.
5. تعداد و نام دقیق دسته‌های Categorized پس از تست usability.
6. نمونه نهایی copywriting انگلیسی.

(تصمیم تقویم جلالی/میلادی در نسخه 1.3.0 نهایی شد و به بخش 2 منتقل شد.)

---

## منابع طراحی و پلتفرم

- [Material Design 3](https://m3.material.io/)
- [Jetpack Compose](https://developer.android.com/compose)
- [Compose adaptive layouts](https://developer.android.com/develop/ui/compose/layouts/adaptive)
- [Dynamic color (Material You)](https://m3.material.io/styles/color/system/overview)
- [Edge-to-edge enforcement](https://developer.android.com/develop/ui/views/layout/edge-to-edge)
- [Predictive back](https://developer.android.com/develop/ui/views/touch-and-input/gestures/predictive-back)
- [Splash screen](https://developer.android.com/develop/ui/views/launch/splash-screen)
- [Android 17 release notes](https://developer.android.com/about/versions/17/release-notes)


---

## Change Log

- **1.3.0:** تقویم جلالی به تصمیم نهایی تبدیل و به بخش 2 اضافه شد؛ پالت داینامیک (Android 12+) با نگاشت tone و fallback کنتراست در 3.2.1؛ الزامات پلتفرم UI (edge-to-edge/Insets، predictive back، SplashScreen، resize) در 3.6؛ lifecycle شورتکات‌ها در 4.3؛ حالت Advisory و رفتار شمارنده قرنطینه در 5.5؛ onboarding با صفحه رضابت آپدیت AI Core و پیشرفت ایندکس‌سازی در 6.1؛ به‌روزرسانی زنده و سرکوب اعلان گفتگوی باز در 6.3؛ fallback جست‌وجوی صوتی در 6.7؛ بازطراحی System Block و نمایش حالت حفاظت در 6.8؛ تنظیمات جدید (تقویم، Dynamic، suppression، برچسب SIM، Protection Mode) در 7 و 8؛ microcopy و چک‌لیست پذیرش به‌روز شد؛ بند نیمه‌انگلیسی تقویم از موارد باز حذف و نهایی شد.
- **1.2:** تغییر paletteهای Accent به رنگ‌های تیره‌تر با `onPrimary` سفید و AA؛ اصلاح action بلاک داخلی به «علامت‌گذاری فرستنده به‌عنوان مزاحم»؛ افزودن copy هشدارهای USSD/تماس/اشتراک OTP بدون نیاز به URL.
- **1.1:** قرنطینه قابل مشاهده در Classic؛ reaction settings؛ اعلان‌های MessagingStyle/RemoteInput و سازگاری خودرو/ساعت؛ مسیر دانلود APK در دوره Private؛ کنترل WCAG AA و مکان‌یابی مبتنی بر متن پیام.
