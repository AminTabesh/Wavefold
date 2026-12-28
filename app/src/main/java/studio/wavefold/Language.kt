package studio.wavefold

import androidx.compose.runtime.*
import androidx.compose.ui.text.font.*

val Dana = FontFamily(Font(R.font.dana),Font(R.font.dana_bold,FontWeight.SemiBold))
val Persian = compositionLocalOf {false}

private val strings=mapOf(
    "Smart Local Matching" to "تطبیق خودکار فایل‌های محلی","Locate file" to "انتخاب فایل",
    "Linked file" to "فایل متصل","Unlink file" to "قطع اتصال فایل","Choose folder" to "انتخاب پوشه",
    "Scan now" to "بررسی پوشه","Stop scanning" to "توقف بررسی","Scanning…" to "در حال بررسی…",
    "Save Telegram audio over 20 MB in a folder and select it here." to "آهنگ‌های تلگرام بالای ۲۰ مگابایت را در یک پوشه ذخیره و آن را اینجا انتخاب کنید.",
    "Save the song from Telegram, then locate the file or choose its folder." to "آهنگ را از تلگرام ذخیره کنید و سپس فایل یا پوشه‌اش را انتخاب کنید.",
    "Choose a match" to "فایل منطبق را انتخاب کنید","Use Locate file for songs over 20 MB" to "برای آهنگ‌های بالای ۲۰ مگابایت فایل را انتخاب کنید",
    "Folder unavailable" to "پوشه در دسترس نیست","File unavailable" to "فایل در دسترس نیست",
    "Scan complete" to "بررسی کامل شد","Find automatically" to "جستجوی خودکار",

    "Sort songs" to "مرتب‌سازی آهنگ‌ها","Sort playlists" to "مرتب‌سازی فهرست‌ها",
    "Original order" to "ترتیب اصلی","Title A–Z" to "عنوان الف تا ی","Title Z–A" to "عنوان ی تا الف",
    "Artist A–Z" to "خواننده الف تا ی","Artist Z–A" to "خواننده ی تا الف",
    "Shortest first" to "کوتاه‌ترین اول","Longest first" to "طولانی‌ترین اول",
    "Name A–Z" to "نام الف تا ی","Name Z–A" to "نام ی تا الف",
    "Most songs" to "بیشترین آهنگ","Fewest songs" to "کمترین آهنگ",
    "Play selected" to "پخش انتخاب‌ها","Play next" to "پخش بعدی",
    "Remove from favorites" to "حذف از علاقه‌مندی‌ها","Add to favorites" to "افزودن به علاقه‌مندی‌ها",

    "Select" to "انتخاب","Select all" to "انتخاب همه","Deselect all" to "لغو انتخاب همه",
    "Add to playlist" to "افزودن به فهرست","Search results" to "نتایج جستجو",
    "Entire library" to "کل کتابخانه","Selected songs" to "آهنگ‌های انتخابی",
    "Clear queue" to "پاک کردن صف","Clear queue?" to "صف پخش پاک شود؟",
    "Add songs" to "افزودن آهنگ","Drag to reorder" to "برای جابه‌جایی بکشید",
    "Added to queue" to "به صف اضافه شد","Added to playlist" to "به فهرست اضافه شد",
    "Move to top" to "انتقال به ابتدا","Move to end" to "انتقال به انتها",

    "Settings" to "تنظیمات",
    "This link does not identify a channel." to "این لینک مربوط به کانال نیست.",
    "This channel restricts forwarding." to "ارسال مجدد پیام در این کانال محدود است.",
    "The bot needs channel admin access." to "ربات باید مدیر کانال باشد.",
    "The paired account needs channel admin access." to "حساب متصل باید مدیر کانال باشد.",
    "Post a song or import older posts in Sources." to "آهنگ جدید بفرستید یا از بخش منابع پست‌های قبلی را اضافه کنید.",
    "Check the link and administrator access for you and the bot. Protected channels are unavailable." to "لینک و دسترسی مدیریت خود و ربات را بررسی کنید. کانال‌های محافظت‌شده پشتیبانی نمی‌شوند.",
    "Enter a channel username or a Telegram post link" to "نام کاربری کانال یا لینک پست تلگرام را وارد کنید",
    "Library" to "کتابخانه","Playlists" to "فهرست‌ها","Sources" to "منابع",
    "Play queue" to "صف پخش","Favorites" to "علاقه‌مندی‌ها","Back" to "بازگشت",
    "Search" to "جستجو","Delete playlist" to "حذف فهرست","Import audio" to "افزودن آهنگ",
    "New playlist" to "فهرست جدید","+  New playlist" to "＋ فهرست جدید",
    "Search songs and artists" to "جستجوی آهنگ و خواننده","Close search" to "بستن جستجو",
    "Reading audio…" to "در حال خواندن آهنگ‌ها…","Demo collection" to "مجموعهٔ نمونه",
    "On this device" to "روی دستگاه","Connect Telegram" to "اتصال به تلگرام",
    "Shuffle all" to "پخش تصادفی","Playing" to "در حال پخش","Selected" to "انتخاب شده",
    "No matching songs" to "آهنگی پیدا نشد","No tracks yet" to "هنوز آهنگی نیست",
    "Start your library" to "کتابخانه را بسازید","Try a different title or artist." to "نام دیگری را جستجو کنید.",
    "Choose a song’s menu in Library to add it here." to "از منوی آهنگ در کتابخانه آن را به این فهرست اضافه کنید.",
    "Refresh your sources to scan for audio." to "منابع را تازه‌سازی کنید.",
    "Select Telegram chats or import audio from your device." to "ربات تلگرام را وصل کنید یا از دستگاه آهنگ اضافه کنید.",
    "Browse library" to "نمایش کتابخانه","Open sources" to "نمایش منابع",
    "Demo" to "نمونه","Device" to "دستگاه","Add to queue" to "افزودن به صف",
    "Remove from queue" to "حذف از صف","Remove from library" to "حذف از کتابخانه",
    "Done" to "انجام شد","Playlist name" to "نام فهرست","Create" to "ساخت",
    "Delete playlist?" to "فهرست حذف شود؟","Your songs will stay in the library." to "آهنگ‌ها در کتابخانه باقی می‌مانند.",
    "Delete" to "حذف","Cancel" to "لغو","Now playing" to "در حال پخش",
    "Minimize" to "کوچک کردن","Options" to "گزینه‌ها","Favorite" to "علاقه‌مندی",
    "Preparing audio…" to "در حال آماده‌سازی…","Repeat off" to "تکرار خاموش","Repeat queue" to "تکرار صف",
    "Repeat song" to "تکرار آهنگ","Show demo collection" to "نمایش آهنگ‌های نمونه",
    "Telegram" to "تلگرام","Refresh" to "تازه‌سازی","Sign out" to "خروج",
    "Select chats to sync. Deselecting removes their songs and playlist entries." to "گفتگوها را انتخاب کنید. با لغو انتخاب، آهنگ‌های آن‌ها از کتابخانه و فهرست‌ها حذف می‌شوند.",
    "Find chats" to "جستجوی گفتگوها","Phone with country code" to "شماره با کد کشور",
    "Login code" to "کد ورود","Email" to "ایمیل","Email code" to "کد ایمیل",
    "Two-step password" to "رمز دوم","Continue" to "ادامه","Connecting…" to "در حال اتصال…",
    "Disconnecting…" to "در حال قطع اتصال…","View" to "نمایش","Sign out?" to "خارج می‌شوید؟",
    "Telegram tracks will be removed from this library and your playlists." to "آهنگ‌های تلگرام از کتابخانه و فهرست‌ها حذف می‌شوند.",
    "Cloud" to "ابری","Downloaded" to "دانلود شده","Downloading…" to "در حال دانلود…",
    "Queued" to "در صف دانلود","Cached" to "در حافظهٔ موقت","Download" to "دانلود",
    "Download all" to "دانلود همه","Remove download" to "حذف دانلود","Cancel download" to "لغو دانلود",
    "Check the bot token" to "توکن ربات را بررسی کنید","Another app is using this bot" to "برنامهٔ دیگری از این ربات استفاده می‌کند",
    "Telegram rate limit reached. Try later" to "درخواست‌های زیادی ارسال شده است. بعداً امتحان کنید",
    "Over the 20 MB bot limit" to "بیش از سقف ۲۰ مگابایتی ربات","Waiting for Wi-Fi" to "در انتظار وای‌فای",
    "Offline mode is on" to "حالت آفلاین روشن است","Transfer failed. Check connection and storage" to "اتصال و فضای ذخیره‌سازی را بررسی کنید",
    "Telegram rejected this file or request" to "تلگرام این فایل یا درخواست را رد کرد",
    "Use a dedicated bot without a webhook" to "از یک ربات اختصاصی بدون وب‌هوک استفاده کنید",
    "Cache cleared" to "حافظهٔ موقت پاک شد","Open Telegram" to "باز کردن تلگرام",
    "Audio unavailable" to "آهنگ در دسترس نیست","Some files could not be opened" to "برخی فایل‌ها باز نشدند",
    "Can't play this audio file" to "پخش فایل ممکن نیست","Another app has audio focus" to "صدای برنامهٔ دیگری در حال پخش است",
    "Seek" to "موقعیت پخش","Shuffle" to "تصادفی","Previous" to "قبلی","Next" to "بعدی",
    "Repeat" to "تکرار","Play" to "پخش","Pause" to "مکث",
    "Wavefold • Soundscapes" to "ویوفولد • صدای طبیعت","Offline" to "آفلاین"
)
fun translate(text:String,fa:Boolean):String {
    if(!fa)return text
    return strings[text] ?: when {
        text.endsWith(" imported tracks")->text.substringBefore(' ')+" آهنگ وارد شده"
        text.endsWith(" tracks") || text=="1 track"->text.substringBefore(' ')+" آهنگ"
        text.startsWith("  Queue · ")->"  صف پخش · "+text.substringAfterLast(' ')
        text.startsWith("Options for ")->"گزینه‌های "+text.removePrefix("Options for ")
        else->text
    }
}
@Composable fun localized(text:String)=translate(text,Persian.current)
