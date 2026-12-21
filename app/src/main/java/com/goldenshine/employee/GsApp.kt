package com.goldenshine.employee

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.goldenshine.employee.core.AuthApi
import com.goldenshine.employee.core.GsHttp
import com.goldenshine.employee.core.Postgrest
import com.goldenshine.employee.core.SessionStore
import com.goldenshine.employee.data.AvatarCache
import com.goldenshine.employee.data.GsRepository
import com.goldenshine.employee.data.Outbox
import com.goldenshine.employee.data.ReadCache
import java.io.File

/**
 * Wiring, kept deliberately plain: one container, no reflection, no annotation processor. The app is
 * small enough that a hand-written container is easier to verify than a DI graph, and it removes a
 * whole class of build failures from a project that cannot be compiled on the machine that writes it.
 */
class AppContainer(
    context: Context,
) {
    private val cacheDir = File(context.filesDir, "read_cache").apply { mkdirs() }
    private val avatarDir = File(context.filesDir, "avatars").apply { mkdirs() }

    val http = GsHttp(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_ANON_KEY, demo = BuildConfig.DEMO)
    val auth = AuthApi(http)
    val rest = Postgrest(http)
    val session = SessionStore(context)
    val outbox = Outbox(File(context.filesDir, "outbox.json"))
    val cache = ReadCache(cacheDir)

    val avatarCache = AvatarCache(avatarDir)

    val repository = GsRepository(http, auth, rest, session, outbox, cache, avatarCache)
}

class GsApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        createChannel()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel("gs_main", getString(R.string.channel_name), NotificationManager.IMPORTANCE_HIGH),
        )
    }
}
