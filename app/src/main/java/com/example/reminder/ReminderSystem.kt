package com.example.reminder

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.core.DateUtil
import com.example.data.db.AppDatabase
import com.example.data.db.ReminderEntity
import com.example.data.prefs.SettingsRepository
import com.example.data.prefs.UserSettings
import com.example.data.repo.FinanceRepository
import com.example.core.StorageManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.abs

object NotificationSoundHelper {
    fun resolveUri(soundUriStr: String?): Uri {
        return if (!soundUriStr.isNullOrBlank()) {
            runCatching { Uri.parse(soundUriStr) }.getOrNull()
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        } else {
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        }
    }

    fun channelSuffix(soundEnabled: Boolean, soundUriStr: String?, vibrate: Boolean): String {
        val raw = "${soundEnabled}|${soundUriStr ?: "default"}|${vibrate}"
        return abs(raw.hashCode()).toString(36)
    }

    fun playPreview(context: Context, soundUriStr: String?) {
        runCatching {
            val uri = resolveUri(soundUriStr)
            RingtoneManager.getRingtone(context, uri)?.play()
        }
    }
}

object ReminderScheduler {
    const val BASE_CHANNEL_ID = "notebook_mini_reminders"
    const val EXTRA_ID = "reminder_id"
    const val EXTRA_TITLE = "reminder_title"
    const val EXTRA_MESSAGE = "reminder_message"
    const val EXTRA_REPEAT = "reminder_repeat"
    const val EXTRA_IS_RECURRING_CHECK = "is_recurring_check"
    private const val DAILY_CHECK_REQUEST_CODE = 884422

    fun channelIdFor(settings: UserSettings): String {
        return "${BASE_CHANNEL_ID}_${NotificationSoundHelper.channelSuffix(settings.notificationSoundEnabled, settings.notificationSoundUri, settings.notificationVibrate)}"
    }

    fun ensureChannel(context: Context, settings: UserSettings? = null): String {
        val soundEnabled = settings?.notificationSoundEnabled ?: true
        val soundUriStr = settings?.notificationSoundUri
        val vibrate = settings?.notificationVibrate ?: true
        val chId = if (settings != null) channelIdFor(settings) else BASE_CHANNEL_ID

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(chId) == null) {
                val ch = NotificationChannel(
                    chId,
                    context.getString(R.string.notification_channel_reminders),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.notification_channel_reminders_desc)
                    enableVibration(vibrate)
                    if (soundEnabled) {
                        val attrs = AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                        setSound(NotificationSoundHelper.resolveUri(soundUriStr), attrs)
                    } else {
                        setSound(null, null)
                    }
                }
                nm.createNotificationChannel(ch)
            }
        }
        return chId
    }

    fun schedule(context: Context, reminder: ReminderEntity) {
        if (!reminder.isEnabled) {
            cancel(context, reminder.id)
            return
        }
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_ID, reminder.id)
            putExtra(EXTRA_TITLE, reminder.title)
            putExtra(EXTRA_MESSAGE, reminder.message)
            putExtra(EXTRA_REPEAT, reminder.repeatRule)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            reminder.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val trigger = if (reminder.triggerAtMs < System.currentTimeMillis()) {
            computeNextTrigger(reminder.triggerAtMs, reminder.repeatRule) ?: return
        } else reminder.triggerAtMs

        try {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
        } catch (_: SecurityException) {
            am.set(AlarmManager.RTC_WAKEUP, trigger, pi)
        }
    }

    /**
     * Play-safe background daily check (works even when the app is closed or swiped away).
     * Automatically checks for due recurring monthly expenses and posts a push notification with sound.
     */
    fun scheduleDailyRecurringCheck(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_IS_RECURRING_CHECK, true)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            DAILY_CHECK_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        try {
            am.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                cal.timeInMillis,
                AlarmManager.INTERVAL_DAY,
                pi
            )
        } catch (_: SecurityException) {
            // Safe fallback
        }
    }

    fun cancel(context: Context, id: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.cancel(pi)
    }

    fun computeNextTrigger(currentMs: Long, repeatRule: String): Long? {
        if (repeatRule == "NONE") return null
        val cal = Calendar.getInstance().apply { timeInMillis = currentMs }
        val now = System.currentTimeMillis()
        var guard = 0
        while (cal.timeInMillis <= now && guard < 120) {
            when (repeatRule) {
                "DAILY" -> cal.add(Calendar.DAY_OF_YEAR, 1)
                "WEEKLY" -> cal.add(Calendar.WEEK_OF_YEAR, 1)
                "MONTHLY" -> cal.add(Calendar.MONTH, 1)
                "YEARLY" -> cal.add(Calendar.YEAR, 1)
                else -> return null
            }
            guard++
        }
        return cal.timeInMillis
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val isRecurringCheck = intent.getBooleanExtra(ReminderScheduler.EXTRA_IS_RECURRING_CHECK, false)
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settingsRepo = SettingsRepository(context)
                val settings = settingsRepo.settingsFlow.first()
                if (!settings.remindersEnabled) return@launch

                if (isRecurringCheck) {
                    val db = AppDatabase.getInstance(context)
                    val repo = FinanceRepository(context, db, StorageManager(context))
                    val (cy, cm) = DateUtil.currentYearMonth()
                    val monthKey = DateUtil.yearMonthKey(cy, cm)
                    val created = repo.generateDueRecurringEntries(monthKey, settings.baseCurrency)
                    if (created > 0) {
                        val isBn = settings.language == "bn"
                        val title = if (isBn) "পুনরাবৃত্ত মাসিক এন্ট্রি তৈরি" else "Recurring Monthly Entries"
                        val msg = if (isBn) "$monthKey মাসের জন্য $created টি খরচ/ভাড়া/বিল স্বয়ংক্রিয়ভাবে যোগ হয়েছে।"
                        else "Auto-generated $created recurring entry/entries for $monthKey."
                        BudgetAlertNotifier.sendBudgetWarning(context, 90200 + monthKey.hashCode(), title, msg, settings)
                    }
                    return@launch
                }

                val chId = ReminderScheduler.ensureChannel(context, settings)
                val id = intent.getLongExtra(ReminderScheduler.EXTRA_ID, 0L)
                val title = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE) ?: "NoteBook Mini"
                val message = intent.getStringExtra(ReminderScheduler.EXTRA_MESSAGE) ?: ""
                val repeat = intent.getStringExtra(ReminderScheduler.EXTRA_REPEAT) ?: "NONE"

                val launchIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val pi = PendingIntent.getActivity(
                    context,
                    id.toInt(),
                    launchIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val builder = NotificationCompat.Builder(context, chId)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle(title)
                    .setContentText(message.ifBlank { "হিসাব ও পেমেন্ট রিমাইন্ডার" })
                    .setStyle(NotificationCompat.BigTextStyle().bigText(message.ifBlank { "হিসাব ও পেমেন্ট রিমাইন্ডার" }))
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setContentIntent(pi)
                    .setAutoCancel(true)

                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                    if (settings.notificationSoundEnabled) {
                        builder.setSound(NotificationSoundHelper.resolveUri(settings.notificationSoundUri))
                    } else {
                        builder.setSound(null)
                    }
                    if (!settings.notificationVibrate) builder.setVibrate(longArrayOf(0L))
                }

                runCatching {
                    NotificationManagerCompat.from(context).notify(id.toInt(), builder.build())
                }

                if (repeat != "NONE" && id > 0L) {
                    val db = AppDatabase.getInstance(context)
                    val rem = db.reminderDao().getById(id)
                    if (rem != null && rem.isEnabled) {
                        val next = ReminderScheduler.computeNextTrigger(rem.triggerAtMs, repeat)
                        if (next != null) {
                            val updated = rem.copy(triggerAtMs = next)
                            db.reminderDao().update(updated)
                            ReminderScheduler.schedule(context, updated)
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AppDatabase.getInstance(context)
                db.reminderDao().getEnabledOnce().forEach {
                    ReminderScheduler.schedule(context, it)
                }
                ReminderScheduler.scheduleDailyRecurringCheck(context)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

object BudgetAlertNotifier {
    const val BASE_CHANNEL_ID = "notebook_mini_budget_alerts"

    fun channelIdFor(settings: UserSettings): String {
        return "${BASE_CHANNEL_ID}_${NotificationSoundHelper.channelSuffix(settings.notificationSoundEnabled, settings.notificationSoundUri, settings.notificationVibrate)}"
    }

    fun ensureChannel(context: Context, settings: UserSettings? = null): String {
        val soundEnabled = settings?.notificationSoundEnabled ?: true
        val soundUriStr = settings?.notificationSoundUri
        val vibrate = settings?.notificationVibrate ?: true
        val chId = if (settings != null) channelIdFor(settings) else BASE_CHANNEL_ID

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(chId) == null) {
                val ch = NotificationChannel(
                    chId,
                    "Budget & Smart Alerts",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Alerts when monthly expenses approach or exceed budget limits and recurring entries generate"
                    enableVibration(vibrate)
                    if (soundEnabled) {
                        val attrs = AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                        setSound(NotificationSoundHelper.resolveUri(soundUriStr), attrs)
                    } else {
                        setSound(null, null)
                    }
                }
                nm.createNotificationChannel(ch)
            }
        }
        return chId
    }

    fun sendBudgetWarning(
        context: Context,
        notifId: Int,
        title: String,
        message: String,
        settings: UserSettings? = null
    ) {
        val sendWith: (UserSettings?) -> Unit = { resolved ->
            val chId = ensureChannel(context, resolved)
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pi = PendingIntent.getActivity(
                context,
                notifId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val builder = NotificationCompat.Builder(context, chId)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pi)
                .setAutoCancel(true)

            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O && resolved != null) {
                if (resolved.notificationSoundEnabled) {
                    builder.setSound(NotificationSoundHelper.resolveUri(resolved.notificationSoundUri))
                } else {
                    builder.setSound(null)
                }
                if (!resolved.notificationVibrate) builder.setVibrate(longArrayOf(0L))
            }

            runCatching {
                NotificationManagerCompat.from(context).notify(notifId, builder.build())
            }
        }

        if (settings != null) {
            sendWith(settings)
        } else {
            CoroutineScope(Dispatchers.IO).launch {
                val resolved = runCatching {
                    SettingsRepository(context).settingsFlow.first()
                }.getOrNull()
                sendWith(resolved)
            }
        }
    }
}
