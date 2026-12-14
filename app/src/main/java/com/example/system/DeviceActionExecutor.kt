package com.example.system

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.model.AegisLanguage
import com.example.model.ParsedActionDirective
import com.example.model.TacticalActionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object DeviceActionExecutor {

    fun executeSystemIntent(
        context: Context,
        directive: ParsedActionDirective,
        language: AegisLanguage,
    ): String {
        val isBn = language == AegisLanguage.BN
        return when (directive.type) {
            TacticalActionType.ALARM -> launchAlarm(context, directive.title, directive.detail, isBn)
            TacticalActionType.TIMER -> launchTimer(context, directive.title, directive.detail, isBn)
            TacticalActionType.SEARCH -> launchWebSearch(context, directive.detail.ifBlank { directive.title }, isBn)
            TacticalActionType.EMAIL -> launchEmailDraft(context, directive.extra, directive.title, directive.detail, isBn)
            TacticalActionType.OPEN_SETTINGS -> openSettings(context, directive.detail, isBn)
            TacticalActionType.OPEN_MAPS -> openMaps(context, directive.detail.ifBlank { directive.title }, isBn)
            TacticalActionType.OPEN_CALCULATOR -> openCalculator(context, isBn)
            TacticalActionType.OPEN_BROWSER -> openBrowser(context, directive.detail, isBn)
            TacticalActionType.CALL -> dialPhoneNumber(context, directive.detail.ifBlank { directive.title }, isBn)
            TacticalActionType.SMS -> composeSms(context, directive.extra.ifBlank { directive.title }, directive.detail, isBn)
            TacticalActionType.CALENDAR -> insertCalendarEvent(
                context = context,
                title = directive.title,
                description = directive.detail,
                startMillis = System.currentTimeMillis() + 3_600_000L,
                isBn = isBn,
            )
            else -> if (isBn) "নির্দেশ প্রস্তুত।" else "Directive ready."
        }
    }

    fun copyToClipboard(context: Context, text: String, label: String = "Aegis AI") {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun shareText(context: Context, text: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(sendIntent, "Aegis AI").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }

    suspend fun saveAndShareBitmap(
        context: Context,
        bitmap: Bitmap,
        isBn: Boolean,
    ): String = withContext(Dispatchers.IO) {
        try {
            val outDir = File(context.cacheDir, "shared_images").apply { mkdirs() }
            val outFile = File(outDir, "aegis_image_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(intent, "Aegis AI").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            if (isBn) "ছবিটি শেয়ার মেনুতে খোলা হয়েছে।" else "Image ready to share."
        } catch (e: Exception) {
            if (isBn) "ছবি শেয়ার করা যায়নি: ${e.localizedMessage.orEmpty()}"
            else "Could not share image: ${e.localizedMessage.orEmpty()}"
        }
    }

    fun launchAlarm(context: Context, label: String, timeStr: String, isBn: Boolean): String {
        val parts = Regex("(\\d{1,2})[:.](\\d{2})").find(timeStr)
        val hasExplicit = parts != null
        val hour = parts?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 23) ?: 7
        val minute = parts?.groupValues?.getOrNull(2)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            if (hasExplicit) {
                putExtra(AlarmClock.EXTRA_HOUR, hour)
                putExtra(AlarmClock.EXTRA_MINUTES, minute)
            }
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Aegis AI" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            if (hasExplicit) {
                if (isBn) "অ্যালার্ম অ্যাপ খোলা হয়েছে (%02d:%02d)".format(hour, minute)
                else "Clock opened for alarm (%02d:%02d)".format(hour, minute)
            } else {
                if (isBn) "অ্যালার্ম অ্যাপ খোলা হয়েছে।" else "Clock app opened."
            }
        } catch (_: ActivityNotFoundException) {
            if (isBn) "এই ডিভাইসে অ্যালার্ম অ্যাপ পাওয়া যায়নি।" else "No clock app available on this device."
        }
    }

    fun launchTimer(context: Context, label: String, minutesStr: String, isBn: Boolean): String {
        val minutes = Regex("(\\d+)").find(minutesStr)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?.coerceIn(1, 720) ?: 10
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, minutes * 60)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Aegis Focus" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            if (isBn) "${minutes} মিনিটের টাইমার চালু করা হচ্ছে।" else "Opening $minutes-minute timer."
        } catch (_: ActivityNotFoundException) {
            if (isBn) "এই ডিভাইসে টাইমার অ্যাপ পাওয়া যায়নি।" else "No timer app available on this device."
        }
    }

    fun launchWebSearch(context: Context, query: String, isBn: Boolean): String {
        val trimmed = query.trim()
        val uri = if (trimmed.isEmpty()) {
            Uri.parse("https://www.google.com")
        } else {
            Uri.parse("https://www.google.com/search?q=${Uri.encode(trimmed)}")
        }
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            if (isBn) "ওয়েব সার্চ খোলা হয়েছে।" else "Web search opened."
        } catch (_: ActivityNotFoundException) {
            if (isBn) "কোনো ব্রাউজার পাওয়া যায়নি।" else "No browser app found."
        }
    }

    fun openBrowser(context: Context, rawUrl: String, isBn: Boolean): String {
        val trimmed = rawUrl.trim()
        val safeUri = when {
            trimmed.isEmpty() -> Uri.parse("https://www.google.com")
            trimmed.startsWith("https://", ignoreCase = true) ||
                trimmed.startsWith("http://", ignoreCase = true) -> Uri.parse(trimmed)
            "." in trimmed && " " !in trimmed -> Uri.parse("https://$trimmed")
            else -> Uri.parse("https://www.google.com/search?q=${Uri.encode(trimmed)}")
        }
        val intent = Intent(Intent.ACTION_VIEW, safeUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            if (isBn) "ব্রাউজার খোলা হয়েছে।" else "Browser opened."
        } catch (_: ActivityNotFoundException) {
            if (isBn) "কোনো ব্রাউজার পাওয়া যায়নি।" else "No browser app found."
        }
    }

    fun openSettings(context: Context, section: String, isBn: Boolean): String {
        val normalized = section.lowercase().trim()
        val action = when {
            "wifi" in normalized || "wi-fi" in normalized -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" in normalized -> Settings.ACTION_BLUETOOTH_SETTINGS
            "display" in normalized || "brightness" in normalized -> Settings.ACTION_DISPLAY_SETTINGS
            "sound" in normalized || "volume" in normalized -> Settings.ACTION_SOUND_SETTINGS
            "battery" in normalized -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            "location" in normalized || "gps" in normalized -> Settings.ACTION_LOCATION_SOURCE_SETTINGS
            "notif" in normalized -> Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS
            "app" in normalized -> Settings.ACTION_APPLICATION_DETAILS_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        val intent = Intent(action).apply {
            if (action == Settings.ACTION_APPLICATION_DETAILS_SETTINGS) {
                data = Uri.fromParts("package", context.packageName, null)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            if (isBn) "ফোন সেটিংস খোলা হয়েছে।" else "Phone settings opened."
        } catch (_: ActivityNotFoundException) {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            if (isBn) "মূল সেটিংস খোলা হয়েছে।" else "Opened main system settings."
        }
    }

    fun openWifiSettings(context: Context, isBn: Boolean): String = openSettings(context, "wifi", isBn)

    fun openBluetoothSettings(context: Context, isBn: Boolean): String = openSettings(context, "bluetooth", isBn)

    fun openNotificationAccessSettings(context: Context, isBn: Boolean): String =
        openSettings(context, "notification", isBn)

    fun openAccessibilitySettings(context: Context, isBn: Boolean): String {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            if (isBn) "অ্যাক্সেসিবিলিটি সেটিংস খোলা হয়েছে।" else "Accessibility settings opened."
        } catch (_: ActivityNotFoundException) {
            openSettings(context, "", isBn)
        }
    }

    fun openAppSettings(context: Context, isBn: Boolean): String = openSettings(context, "app", isBn)

    fun dialPhoneNumber(context: Context, rawNumber: String, isBn: Boolean): String {
        val cleaned = rawNumber.trim().replace(Regex("[^0-9+*#]"), "")
        val uri = if (cleaned.isNotEmpty()) Uri.parse("tel:${Uri.encode(cleaned)}") else Uri.parse("tel:")
        val intent = Intent(Intent.ACTION_DIAL, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            if (isBn) "ডায়ালার খোলা হয়েছে।" else "Phone dialer opened."
        } catch (_: ActivityNotFoundException) {
            if (isBn) "এই ডিভাইসে ডায়ালার অ্যাপ পাওয়া যায়নি।" else "No phone dialer found on this device."
        }
    }

    fun composeSms(context: Context, rawNumber: String, messageBody: String, isBn: Boolean): String {
        val cleaned = rawNumber.trim().replace(Regex("[^0-9+*#]"), "")
        val uri = Uri.parse("smsto:${Uri.encode(cleaned)}")
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            if (messageBody.isNotBlank()) {
                putExtra("sms_body", messageBody.trim().take(1000))
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            if (isBn) "মেসেজ ড্রাফট খোলা হয়েছে।" else "SMS composer opened."
        } catch (_: ActivityNotFoundException) {
            if (isBn) "এই ডিভাইসে SMS অ্যাপ পাওয়া যায়নি।" else "No messaging app found on this device."
        }
    }

    fun insertCalendarEvent(
        context: Context,
        title: String,
        description: String,
        startMillis: Long,
        isBn: Boolean,
    ): String {
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, title.trim().ifBlank { "Aegis AI Event" }.take(140))
            if (description.isNotBlank()) {
                putExtra(CalendarContract.Events.DESCRIPTION, description.trim().take(800))
            }
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, startMillis + 3_600_000L)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            if (isBn) "ক্যালেন্ডার ইভেন্ট ড্রাফট খোলা হয়েছে।" else "Calendar event composer opened."
        } catch (_: ActivityNotFoundException) {
            if (isBn) "কোনো ক্যালেন্ডার অ্যাপ পাওয়া যায়নি।" else "No calendar app found on this device."
        }
    }

    fun openCalculator(context: Context, isBn: Boolean): String {
        val categoryIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_APP_CALCULATOR)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(categoryIntent)
            if (isBn) "ক্যালকুলেটর খোলা হয়েছে।" else "Calculator opened."
        } catch (_: ActivityNotFoundException) {
            val fallbackPackages = listOf(
                "com.google.android.calculator",
                "com.sec.android.app.popupcalculator",
                "com.miui.calculator",
                "com.android.calculator2",
            )
            val launched = fallbackPackages.any { pkg ->
                val launch = context.packageManager.getLaunchIntentForPackage(pkg)
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(launch) }.isSuccess
                } else false
            }
            if (launched) {
                if (isBn) "ক্যালকুলেটর খোলা হয়েছে।" else "Calculator opened."
            } else {
                if (isBn) "এই ডিভাইসে ক্যালকুলেটর অ্যাপ পাওয়া যায়নি।" else "No calculator app found on this device."
            }
        }
    }

    fun openMaps(context: Context, query: String, isBn: Boolean): String {
        val trimmed = query.trim()
        val geoUri = if (trimmed.isEmpty()) {
            Uri.parse("geo:0,0")
        } else {
            Uri.parse("geo:0,0?q=${Uri.encode(trimmed)}")
        }
        val intent = Intent(Intent.ACTION_VIEW, geoUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            if (isBn) "ম্যাপস খোলা হয়েছে।" else "Maps opened."
        } catch (_: ActivityNotFoundException) {
            openBrowser(
                context,
                if (trimmed.isEmpty()) "https://maps.google.com" else "https://maps.google.com/?q=${Uri.encode(trimmed)}",
                isBn,
            )
        }
    }

    fun openCameraApp(context: Context, isBn: Boolean): String {
        val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            if (isBn) "সিস্টেম ক্যামেরা খোলা হয়েছে।" else "Camera app opened."
        } catch (_: ActivityNotFoundException) {
            if (isBn) "ক্যামেরা অ্যাপ পাওয়া যায়নি।" else "No system camera app found."
        }
    }

    fun launchApp(context: Context, packageName: String, isBn: Boolean): String {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return if (isBn) "অ্যাপটি চালু করা যায়নি।" else "Unable to launch app."
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            if (isBn) "অ্যাপ খোলা হয়েছে।" else "App launched."
        } catch (_: Exception) {
            if (isBn) "অ্যাপটি খুলতে ব্যর্থ হয়েছে।" else "Failed to open app."
        }
    }

    private fun launchEmailDraft(
        context: Context,
        recipient: String,
        subject: String,
        body: String,
        isBn: Boolean,
    ): String {
        val mailto = Uri.parse(
            "mailto:${Uri.encode(recipient)}?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}",
        )
        val intent = Intent(Intent.ACTION_SENDTO, mailto).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            if (isBn) "ইমেইল ড্রাফট খোলা হয়েছে।" else "Email draft opened."
        } catch (_: ActivityNotFoundException) {
            if (isBn) "কোনো ইমেইল অ্যাপ পাওয়া যায়নি।" else "No email app available on this device."
        }
    }
}
