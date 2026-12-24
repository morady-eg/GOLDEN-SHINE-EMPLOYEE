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
        // Firebase issues a token on first run and refreshes it later; both arrive here.
        // 22 Dec 2026 — الوركر بقى فيه `POST /push/register`، فالتوكن بيتحفظ على الجهاز ويتسجل
        // على السيرفر لو فيه جلسة. لو مفيش جلسة، بيتسجل أول ما الموظف يدخل.
        PushTokens.save(this, token)
        val app = application as? com.goldenshine.employee.GsApp ?: return
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            runCatching { app.container.repository.registerPushToken(token) }
        }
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
        // 23 Dec 2026 — كانتيكست عربي عشان قالب الإشعار يتعكس (أيقونة يمين، نص يمين).
        val notifyContext = GsNotify.context(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // 22 Dec 2026 — محمد بيقيس الإشعارات بالصوت في شريط التليفون. القناة القديمة `gs_push`
            // اتعملت بأهمية عادية، وأندرويد مابيسمحش بتغيير إعدادات قناة موجودة — فالقناة الجديدة
            // برقم جديد، بأهمية عالية وصوت واهتزاز افتراضي، عشان تطلع في الشريط وتسمع.
            val channel =
                NotificationChannel(
                    CHANNEL,
                    getString(com.goldenshine.employee.R.string.app_name),
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = "إشعارات الحضور والمصاريف والإجازات"
                    enableLights(true)
                    enableVibration(true)
                    setSound(
                        android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION),
                        android.media.AudioAttributes
                            .Builder()
                            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                            .build(),
                    )
                }
            manager.createNotificationChannel(channel)
        }
        // 20 Dec 2026, قرار محمد: الضغط على الإشعار يفتح الشاشة اللي الإشعار عنها. النوع بييجي من
        // `data["kind"]` اللي السيرفر بيحطه، وبيتنقل في الديب لينك لحد GsRoot.
        val kind = (payload["kind"] ?: payload["type"]).orEmpty()
        val intent =
            Intent(notifyContext, MainActivity::class.java).apply {
                data = android.net.Uri.parse(if (kind.isBlank()) "gs://notify" else "gs://notify?kind=" + android.net.Uri.encode(kind))
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        val pending =
            PendingIntent.getActivity(
                notifyContext,
                CHANNEL_REQUEST,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val notification =
            NotificationCompat
                .Builder(notifyContext, CHANNEL)
                .setSmallIcon(GsNotificationIcon.SMALL)
                .setLargeIcon(GsNotificationIcon.large(notifyContext))
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setAutoCancel(true)
                .setContentIntent(pending)
                // 22 Dec 2026 — الأولوية العالية والصوت والاهتزاز: الإشعار لازم يتشاف ويتسمع.
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setSound(
                    android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION),
                )
                .setVibrate(longArrayOf(0, 250, 200, 250))
                .build()
        manager.notify(System.currentTimeMillis().toInt(), notification)
    }

    private companion object {
        const val CHANNEL = "gs_alerts_v2"
        const val CHANNEL_REQUEST = 42
    }
}
