package com.fernandoyz.lottie.reminders

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.StringRes
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.fernandoyz.lottie.MainActivity
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.domain.ContraceptionReminder
import com.fernandoyz.lottie.domain.ContraceptiveEvent
import com.fernandoyz.lottie.domain.Reminder
import com.fernandoyz.lottie.domain.ReminderSettings

/** Shows the reminders (REMINDERS §1, §3). On the lock screen only the neutral public version is shown. */
object ReminderNotifier {

    const val EXTRA_OPEN_DAILY_LOG = "com.fernandoyz.lottie.OPEN_DAILY_LOG"
    private const val CHANNEL_ID = "reminders"

    /** [contraception] is the event the Pill reminder announces (contraception S2). */
    fun show(context: Context, reminders: Set<Reminder>, settings: ReminderSettings, contraception: ContraceptionReminder? = null) {
        if (reminders.isEmpty() || !canNotify(context)) return
        val manager = NotificationManagerCompat.from(context)
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName(context.getString(R.string.reminders_channel_name))
                .build(),
        )
        reminders.forEach { reminder ->
            try {
                val original = contraception?.takeIf { reminder == Reminder.Pill }?.let { text(context, it) }
                    ?: context.getString(reminder.textRes())
                val event = contraception?.takeIf { reminder == Reminder.Pill }?.event
                manager.notify(reminder.ordinal + 1, build(context, reminder, settings.textOf(reminder) ?: original, event))
            } catch (e: SecurityException) {
                // The permission was revoked between the check and the call.
            }
        }
    }

    fun canNotify(context: Context): Boolean {
        val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        return granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /**
     * [text] is the custom text or the original one, only in the private version (REMINDERS §6.3); the public
     * version stays neutral. [event] adds the button that logs the day, or only dismisses a notice (home-actions S3).
     */
    private fun build(context: Context, reminder: Reminder, text: String, event: ContraceptiveEvent? = null): Notification {
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_lottie)
            // app-icon: the brand mauve tints the small icon where the system allows it.
            .setColor(ContextCompat.getColor(context, R.color.lottie_malva))
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openApp(context, reminder))
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(
                NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_stat_lottie)
                    .setContentTitle(context.getString(R.string.app_name))
                    .setContentText(context.getString(R.string.reminder_public_text))
                    .build(),
            )
        if (event != null) {
            val label = context.getString(ContraceptionDoneAction.labelRes(event))
            builder.addAction(0, label, ContraceptionDoneAction.pendingIntent(context, event))
        }
        return builder.build()
    }

    /** The daily log reminder opens today's log; the others open Home (REMINDERS §1). */
    private fun openApp(context: Context, reminder: Reminder): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            .putExtra(EXTRA_OPEN_DAILY_LOG, reminder == Reminder.DailyLog)
        return PendingIntent.getActivity(
            context,
            reminder.ordinal,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    @StringRes
    private fun Reminder.textRes(): Int = when (this) {
        Reminder.PeriodSoon -> R.string.reminder_period_soon
        Reminder.FertileWindow -> R.string.reminder_fertile_window
        Reminder.DailyLog -> R.string.reminder_daily_log
        Reminder.PeriodStart -> R.string.reminder_period_start
        Reminder.PeriodEnd -> R.string.reminder_period_end
        Reminder.Pill -> R.string.reminder_pill
    }

    /** contraception S2: the original text of the Pill reminder for the day's event. */
    fun text(context: Context, reminder: ContraceptionReminder): String = when (reminder.event) {
        ContraceptiveEvent.InjectionSoon ->
            context.resources.getQuantityString(R.plurals.reminder_contraception_injection_soon, reminder.days, reminder.days)
        else -> context.getString(reminder.event.textRes())
    }

    @StringRes
    private fun ContraceptiveEvent.textRes(): Int = when (this) {
        ContraceptiveEvent.TakePill -> R.string.reminder_pill
        ContraceptiveEvent.StartNewPack -> R.string.reminder_contraception_start_new_pack
        ContraceptiveEvent.NewPatch -> R.string.reminder_contraception_new_patch
        ContraceptiveEvent.ChangePatch -> R.string.reminder_contraception_change_patch
        ContraceptiveEvent.RemovePatch -> R.string.reminder_contraception_remove_patch
        ContraceptiveEvent.InsertRing -> R.string.reminder_contraception_insert_ring
        ContraceptiveEvent.RemoveRing -> R.string.reminder_contraception_remove_ring
        // Plural, see text(); this is only its fallback.
        ContraceptiveEvent.InjectionSoon -> R.string.reminder_contraception_injection
        ContraceptiveEvent.Injection -> R.string.reminder_contraception_injection
        ContraceptiveEvent.ReplacementSoon -> R.string.reminder_contraception_replacement_soon
        ContraceptiveEvent.Replacement -> R.string.reminder_contraception_replacement
        ContraceptiveEvent.Custom -> R.string.reminder_contraception_custom
    }

    /** The original text, shown as the hint of the editable text in Settings. */
    @StringRes
    fun originalTextRes(reminder: Reminder): Int = reminder.textRes()
}
