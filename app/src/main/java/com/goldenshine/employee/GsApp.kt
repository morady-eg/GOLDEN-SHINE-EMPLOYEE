package com.goldenshine.employee

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.goldenshine.employee.core.AuthApi
import com.goldenshine.employee.core.GsHttp
import com.goldenshine.employee.core.SessionStore
import com.goldenshine.employee.data.AvatarCache
import com.goldenshine.employee.data.GsRepository
import com.goldenshine.employee.data.Outbox
import com.goldenshine.employee.data.ReadCache
import com.goldenshine.employee.data.payroll.GsHttpTransport
import com.goldenshine.employee.data.payroll.PayrollApi
import com.goldenshine.employee.data.payroll.PayrollRepository
import com.goldenshine.employee.data.payroll.PayrollSession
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
    val session = SessionStore(context)
    val outbox = Outbox(File(context.filesDir, "outbox.json"))
    val cache = ReadCache(cacheDir)

    val avatarCache = AvatarCache(avatarDir)

    // 22 Dec 2026 — الوركر الجديد (GOLDEN SHINE PAYROLL SYSTEM). لسه مش موصّل بالشاشات:
    // دي الطبقة اللي `GsRepository` هيتحول عليها، والاتنين شغالين جنب بعض لحد ما التحويل يخلص.
    val workerHttp = GsHttp(BuildConfig.WORKER_URL, "", demo = BuildConfig.DEMO)
    val workerApi = PayrollApi(GsHttpTransport(workerHttp) { workerApiToken })
    val workerSession = PayrollSession(workerApi)
    val workerStore = com.goldenshine.employee.data.payroll.WorkerSessionStore(context)

    /** التوكن اللي `PayrollApi` بيحتفظ بيه بعد الدخول؛ الترانسپورت بيقراه في كل نداء. */
    val workerApiToken: String? get() = workerApi.token
    val workerRepository = PayrollRepository(workerApi)

    val repository =
        GsRepository(
            http, auth, session, outbox, cache, avatarCache,
            workerSession = workerSession,
            workerRepository = workerRepository,
            useWorker = BuildConfig.WORKER_MODE,
            workerHttp = workerHttp,
            workerStore = workerStore,
        )

}

/** 22 Dec 2026 — القناة الوحيدة اللي الإشعارات بتروح عليها. */
const val CHANNEL_ALERTS = "gs_alerts_v2"

class GsApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        createChannel()
        installCrashRecorder()
    }

    /**
     * 22 Dec 2026 — آخر كراش بيتكتب على الجهاز، وأول ما التطبيق يفتح تاني بيتعرض على الشاشة.
     * السبب: كراش على رد السيرفر من غير أي أثر كان بيخلينا نخمّن. الملف ده بيقول السطر بالحرف.
     */
    private fun installCrashRecorder() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                java.io.File(filesDir, CRASH_FILE).writeText(
                    buildString {
                        appendLine("at: " + java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).format(java.util.Date()))
                        appendLine("build: " + BuildConfig.VERSION_CODE)
                        appendLine(error.stackTraceToString())
                    },
                )
            }
            previous?.uncaughtException(thread, error)
        }
    }

    companion object {
        const val CRASH_FILE = "last-crash.txt"
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        // 22 Dec 2026 — قناة جديدة برقم جديد: أندرويد مابيسمحش بتغيير أهمية قناة اتعملت قبل كده،
        // وتليفون محمد عليه `gs_main` قديمة، فالصوت كان مش هيتغير عليها. `gs_alerts_v2` بتتعمل
        // هنا بأهمية عالية وصوت واهتزاز، ونفس الاسم في المانيفست وفي `GsMessagingService`.
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ALERTS, getString(R.string.channel_name), NotificationManager.IMPORTANCE_HIGH).apply {
                description = "إشعارات الحضور والمصاريف والإجازات"
                enableVibration(true)
                setSound(
                    android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION),
                    android.media.AudioAttributes
                        .Builder()
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                        .build(),
                )
            },
        )
    }
}
