package com.goldenshine.employee.notify

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.goldenshine.employee.MainActivity

/** #21: the reminder itself. Tapping it opens the app on الإشعارات through the `gs://notify` link. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action != ACTION_CHECK_IN) return
        // 23 Dec 2026 — كانتيكست عربي عشان قالب الإشعار يتعكس زي باقي إشعارات التطبيق.
        val notifyContext = GsNotify.context(context)
        val open =
            Intent(notifyContext, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                data = android.net.Uri.parse("gs://notify/check-in")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
        // minSdk is 24 (Android 7): FLAG_IMMUTABLE (API 23) is always available.
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val tap = PendingIntent.getActivity(notifyContext, 42, open, flags)
        val notification =
            NotificationCompat
                .Builder(notifyContext, CHANNEL)
                .setSmallIcon(GsNotificationIcon.SMALL)
                .setLargeIcon(GsNotificationIcon.large(notifyContext))
                .setContentTitle("لسه ما سجلتش حضورك")
                .setContentText("افتح التطبيق وسجّل حضورك قبل ما الوردية تبدأ.")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(tap)
                .build()
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        runCatching { manager.notify(NOTIFICATION_ID, notification) }
    }

    companion object {
        const val ACTION_CHECK_IN = "com.goldenshine.employee.CHECK_IN_REMINDER"
        // 22 Dec 2026 — نفس قناة الإشعارات الموحّدة، عشان التذكير كمان يسمع.
        const val CHANNEL = "gs_alerts_v2"
        const val NOTIFICATION_ID = 4101
    }
}
