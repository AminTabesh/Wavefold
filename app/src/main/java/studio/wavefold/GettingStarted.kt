package studio.wavefold

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun GettingStarted(app: Wave, close: () -> Unit) {
    val context = LocalContext.current
    val botFatherUnavailable = tr("Find @BotFather in Telegram","در تلگرام @BotFather را پیدا کنید")
    var telegram by remember { mutableStateOf(true) }
    ContextPanel(
        onDismissRequest = close,
        title = { Text(tr("Getting started","شروع کار")) },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(telegram, { telegram = true }, { Text(tr("Connect a bot","اتصال ربات")) })
                    FilterChip(!telegram, { telegram = false }, { Text(tr("Use Wavefold","کار با ویوفولد")) })
                }
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (telegram) {
                        GuideStep(
                            "1", tr("Create your bot","ربات خود را بسازید"),
                            tr("Open the verified @BotFather in Telegram. Send /newbot, choose a display name and a username ending in bot, then copy the full token.",
                                "در تلگرام @BotFather تأییدشده را باز کنید. /newbot را بفرستید، نام نمایشی و نام کاربری با پایان bot انتخاب کنید و توکن کامل را کپی کنید."),
                        ) {
                            OutlinedButton({
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/BotFather"))) }
                                    .onFailure { app.notifyUser(botFatherUnavailable) }
                            }) { Text(tr("Open BotFather","باز کردن BotFather")) }
                        }
                        GuideStep(
                            "2", tr("Connect in Sources","اتصال در منابع"),
                            tr("Paste the token into Bot token and select Connect bot. Keep the token private and use a separate bot for each Wavefold installation.",
                                "توکن را در کادر توکن ربات وارد کنید و اتصال ربات را بزنید. توکن را خصوصی نگه دارید و برای هر نصب از ربات جداگانه استفاده کنید."),
                        )
                        GuideStep(
                            "3", tr("Pair your Telegram account","حساب تلگرام را جفت کنید"),
                            tr("In Sources, select Open Telegram, then press Start in your bot’s chat. If Start already ran, use Copy pairing command and send the exact command to your bot. Return to Wavefold and check pairing.",
                                "در منابع، باز کردن تلگرام را بزنید و در گفتگوی ربات Start را بزنید. اگر قبلاً شروع کرده‌اید، دستور اتصال را کپی کنید و همان دستور را برای ربات بفرستید. سپس در ویوفولد اتصال را بررسی کنید."),
                        )
                        GuideStep(
                            "4", tr("Send your first song","اولین آهنگ را بفرستید"),
                            tr("Forward or send an audio track to your bot from the paired account. Return within 24 hours and select Sync now. Your tracks will appear in Library.",
                                "از حساب متصل یک آهنگ برای ربات بفرستید یا ارسال مجدد کنید. تا ۲۴ ساعت به ویوفولد برگردید و همگام‌سازی را بزنید. آهنگ‌ها در کتابخانه ظاهر می‌شوند."),
                        )
                        Text(tr("If pairing is unavailable, turn off Offline mode in Settings.",
                            "اگر اتصال در دسترس نیست، حالت آفلاین را در تنظیمات خاموش کنید."), color = Fog)
                    } else {
                        GuideStep(
                            "1", tr("Add music","افزودن موسیقی"),
                            tr("For local files, use Sources → Import audio. You can also try the built-in demos straight from Library.",
                                "برای فایل‌های محلی، از منابع ← افزودن آهنگ استفاده کنید. نمونه‌های داخلی نیز در کتابخانه در دسترس‌اند."),
                        )
                        GuideStep(
                            "2", tr("Play and skip","پخش و رد کردن"),
                            tr("Tap a track or press Play on the Library card. Tap the bottom player to open Now Playing and seek. Swipe it left for the next song or right for the previous one.",
                                "آهنگ یا دکمهٔ پخش کارت کتابخانه را بزنید. برای باز کردن پخش‌کننده و جابه‌جایی در آهنگ، نوار پایین را لمس کنید. برای آهنگ بعدی به چپ و برای قبلی به راست بکشید."),
                        )
                        GuideStep(
                            "3", tr("Make it yours","مجموعه را شخصی کنید"),
                            tr("Open a track’s three-dot menu to change its artwork, add it to a playlist, or manage its place in the queue.",
                                "از منوی سه‌نقطهٔ آهنگ می‌توانید تصویر آن را تغییر دهید، به فهرست اضافه کنید یا جایگاهش را در صف تغییر دهید."),
                        )
                        GuideStep(
                            "4", tr("Listen offline","گوش دادن آفلاین"),
                            tr("Download Telegram tracks to keep them offline. For tracks over 20 MB, save the file in Telegram and use Locate file or Smart Local Matching in Wavefold.",
                                "آهنگ‌های تلگرام را برای پخش آفلاین دانلود کنید. برای آهنگ‌های بالای ۲۰ مگابایت، فایل را در تلگرام ذخیره کرده و در ویوفولد آن را انتخاب کنید یا از تطبیق خودکار استفاده کنید."),
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(close) { Text(tr("Back to Sources","بازگشت به منابع")) } },
    )
}

@Composable
private fun GuideStep(number: String, title: String, body: String, action: (@Composable () -> Unit)? = null) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(number, color = Green, fontWeight = FontWeight.Bold)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(body, color = Fog)
            action?.invoke()
        }
    }
}
