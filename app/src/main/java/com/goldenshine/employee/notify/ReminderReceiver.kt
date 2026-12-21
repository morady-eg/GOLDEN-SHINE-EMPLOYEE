package com.goldenshine.employee.notify

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.goldenshine.employee.MainActivity
import com.goldenshine.employee.R

/** #21: the reminder itself. Tapping it opens the app on الإشعارات through the `gs://notify` link. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action != ACTION_CHECK_IN) return
        val open =
            Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                data = android.net.Uri.parse("gs://notify/check-in")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
        // minSdk is 24 (Android 7): FLAG_IMMUTABLE (API 23) is always available.
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val tap = PendingIntent.getActivity(context, 42, open, flags)
        val notification =
            NotificationCompat
                .Builder(context, CHANNEL)
                .setSmallIcon(R.mipmap.ic_launcher)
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
        const val CHANNEL = "gs_main"
        const val NOTIFICATION_ID = 4101
    }
}
