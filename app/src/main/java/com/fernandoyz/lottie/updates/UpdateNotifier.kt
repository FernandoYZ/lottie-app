package com.fernandoyz.lottie.updates

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.fernandoyz.lottie.R
import com.fernandoyz.lottie.data.updates.releasePage
import com.fernandoyz.lottie.domain.AppVersion
import com.fernandoyz.lottie.reminders.ReminderNotifier

/** app-updates: tells that a version is out, in its own quiet channel. A tap opens its download page. */
object UpdateNotifier {

    private const val CHANNEL_ID = "updates"

    /** After the ids of the reminders, which start at 1. */
    private const val NOTIFICATION_ID = 100

    /** False when it could not be shown, so it can be tried again; Settings offers the version anyway. */
    fun show(context: Context, version: AppVersion): Boolean {
        if (!ReminderNotifier.canNotify(context)) return false
        val manager = NotificationManagerCompat.from(context)
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_LOW)
                .setName(context.getString(R.string.updates_channel_name))
                .build(),
        )
        val open = PendingIntent.getActivity(
            context, NOTIFICATION_ID, downloadIntent(version), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_lottie)
            .setColor(ContextCompat.getColor(context, R.color.lottie_malva))
            .setContentTitle(context.getString(R.string.updates_available))
            .setContentText(context.getString(R.string.updates_available_detail, version.toString()))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        return try {
            manager.notify(NOTIFICATION_ID, notification)
            true
        } catch (e: SecurityException) {
            // The permission was revoked between the check and the call.
            false
        }
    }

    /** Opens the browser: the download and the install stay in the person's hands. */
    fun downloadIntent(version: AppVersion): Intent =
        Intent(Intent.ACTION_VIEW, Uri.parse(releasePage(version))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
