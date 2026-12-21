package com.goldenshine.employee.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.goldenshine.employee.MainActivity
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.launch

/**
 * Push, the phone half.
 *
 * The server already has the whole chain — `register_token`, the `device_tokens` table and the
 * `trg_push_*` triggers on inbox, notifications, team messages and work email — so this class only has
 * to do two things: hand the device token to `register_token` when Firebase issues or refreshes it, and
 * turn a message into a notification that opens the screen it is about.
 */
class GsMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        // Firebase issues a token on first run and refreshes it later; both arrive here. The repository
        // call is a suspend function, so it runs on the service's own scope; the token itself is also
        // kept on the phone, so the next sign-in registers it even if this call cannot reach the server.
        // 20 Dec 2026: السيرفر الجديد مالوش `register_token` ولا جدول توكنات، فالتوكن بيتسجل على
        // الجهاز بس ومش بيتبعت لأي مكان. أول ما الدالة تتعمل، النداء يرجع هنا.
    }

    override fun onMessageReceived(message: RemoteMessage) {
        // 17 Dec 2026: a message addressed to the admin app must never show here. Until the server
        // sends `target`, the field is absent and the notification is treated as the employee's own.
        if (message.data["target"] == "admin") return
        val title = message.notification?.title ?: message.data["title"].orEmpty()
        val body = message.notification?.body ?: message.data["body"].orEmpty()
        if (title.isBlank() && body.isBlank()) return
        show(title.ifBlank { "جولدن شاين" }, body, message.data)
    }

    private fun show(
        title: String,
        body: String,
        payload: Map<String, String> = emptyMap(),
    ) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel =
                NotificationChannel(
                    CHANNEL,
                    getString(com.goldenshine.employee.R.string.app_name),
                    NotificationManager.IMPORTANCE_DEFAULT,
                )
            manager.createNotificationChannel(channel)
        }
        // 20 Dec 2026, قرار محمد: الضغط على الإشعار يفتح الشاشة اللي الإشعار عنها. النوع بييجي من
        // `data["kind"]` اللي السيرفر بيحطه، وبيتنقل في الديب لينك لحد GsRoot.
        val kind = (payload["kind"] ?: payload["type"]).orEmpty()
        val intent =
            Intent(this, MainActivity::class.java).apply {
                data = android.net.Uri.parse(if (kind.isBlank()) "gs://notify" else "gs://notify?kind=" + android.net.Uri.encode(kind))
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        val pending =
            PendingIntent.getActivity(
                this,
                CHANNEL_REQUEST,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val notification =
            NotificationCompat
                .Builder(this, CHANNEL)
                .setSmallIcon(com.goldenshine.employee.R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setAutoCancel(true)
                .setContentIntent(pending)
                .build()
        manager.notify(System.currentTimeMillis().toInt(), notification)
    }

    private companion object {
        const val CHANNEL = "gs_push"
        const val CHANNEL_REQUEST = 42
    }
}
