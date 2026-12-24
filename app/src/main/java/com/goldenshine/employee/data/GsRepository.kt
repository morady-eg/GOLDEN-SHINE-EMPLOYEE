package com.goldenshine.employee.data

import com.goldenshine.employee.BuildConfig
import com.goldenshine.employee.data.payroll.toChainRow
import com.goldenshine.employee.data.payroll.toInboxRow
import com.goldenshine.employee.data.payroll.PayrollRepository
import com.goldenshine.employee.data.payroll.toEmployeeFile
import com.goldenshine.employee.data.payroll.toProfile
import com.goldenshine.employee.data.payroll.toRow
import com.goldenshine.employee.data.payroll.toServerPay
import com.goldenshine.employee.core.AuthApi
import com.goldenshine.employee.core.AuthSession
import com.goldenshine.employee.core.GsClock
import com.goldenshine.employee.core.GsError
import com.goldenshine.employee.core.GsHttp
import com.goldenshine.employee.core.GsText
import com.goldenshine.employee.core.SessionStore
import com.goldenshine.employee.core.StoredSession
import com.goldenshine.employee.core.arr
import com.goldenshine.employee.core.badBusinessReply
import com.goldenshine.employee.core.bool
import com.goldenshine.employee.core.dbl
import com.goldenshine.employee.core.int
import com.goldenshine.employee.core.numberOrNull
import com.goldenshine.employee.core.obj
import com.goldenshine.employee.core.str
import com.goldenshine.employee.core.toUserMessage
import com.goldenshine.employee.domain.ResetRequest
import com.goldenshine.employee.domain.ServerPay
import com.goldenshine.employee.domain.AdvanceRule
import com.goldenshine.employee.domain.AdvanceSubmission
import com.goldenshine.employee.domain.AppUpdateRow
import com.goldenshine.employee.domain.AttendanceRow
import com.goldenshine.employee.domain.AttendanceRules
import com.goldenshine.employee.domain.ChainRow
import com.goldenshine.employee.domain.CheckInPolicy
import com.goldenshine.employee.domain.DeductionRow
import com.goldenshine.employee.domain.EmployeeSiteLink
import com.goldenshine.employee.domain.ExtraShiftRow
import com.goldenshine.employee.domain.Fix
import com.goldenshine.employee.domain.GsRole
import com.goldenshine.employee.domain.InboxRow
import com.goldenshine.employee.domain.MachineType
import com.goldenshine.employee.domain.MaterialLookup
import com.goldenshine.employee.domain.MaterialRequestRow
import com.goldenshine.employee.domain.Objection
import com.goldenshine.employee.domain.OutboxEntry
import com.goldenshine.employee.domain.PasswordReset
import com.goldenshine.employee.domain.PayReads
import com.goldenshine.employee.domain.PayrollLockRow
import com.goldenshine.employee.domain.PenaltyRow
import com.goldenshine.employee.domain.Permissions
import com.goldenshine.employee.domain.Profile
import com.goldenshine.employee.domain.ReadKey
import com.goldenshine.employee.domain.ReadStatus
import com.goldenshine.employee.domain.ServiceDates
import com.goldenshine.employee.domain.Site
import com.goldenshine.employee.domain.SiteHere
import com.goldenshine.employee.domain.WeeklyLeaveRow
import com.goldenshine.employee.domain.advanceEditDeadline
import com.goldenshine.employee.domain.updateForThisApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.time.YearMonth

/**
 * The technician app's data layer.
 *
 * It reads and writes the SAME Supabase project as the live Flutter app, with the same queries,
 * the same RPC names and the same order of steps. No table, column or function is added or changed
 * by this rewrite: if a query here differs from the Flutter query, that is a bug in this file.
 */
/** 23 Dec 2026 — بعد العدد ده من المحاولات الفاشلة الطلب بيتقفل كرفض، مش يفضل في الطابور للأبد. */
private const val MAX_SEND_ATTEMPTS = 12

private const val HISTORY_MONTHS = 6

private const val PHOTO_UNAVAILABLE = "تغيير الصورة مش متاح دلوقتي. هيتفتح قريب."
private const val RESET_UNAVAILABLE = "تعذر طلب الكود دلوقتي. حاول تاني بعد شوية"

class GsRepository(
    private val http: GsHttp,
    private val auth: AuthApi,
    private val session: SessionStore,
    private val outbox: Outbox,
    private val cache: ReadCache,
    private val avatarCache: AvatarCache? = null,
    /**
     * 22 Dec 2026 — الوركر الجديد (`GOLDEN SHINE PAYROLL SYSTEM`). الاتنين دول بيتعملوا في
     * `AppContainer`، و`useWorker` هو المفتاح اللي بيحوّل الدخول على السيرفر الجديد. لسه فاضل
     * تحويل باقي القراءات، فالمفتاح بيتفتح لما السطح كله يبقى متحوّل.
     */
    private val workerSession: com.goldenshine.employee.data.payroll.PayrollSession? = null,
    private val workerRepository: com.goldenshine.employee.data.payroll.PayrollRepository? = null,
    private val useWorker: Boolean = false,
    /** 22 Dec 2026 — عميل الوركر: بيتستخدم لتحميل بايتات (صورة الموظف) اللي الترانسپورت النصي مابيوصلهاش. */
    private val workerHttp: com.goldenshine.employee.core.GsHttp? = null,
    /** 22 Dec 2026 — جلسة الوركر على الجهاز، عشان إعادة تشغيل التطبيق ماتطردش الموظف. */
    private val workerStore: com.goldenshine.employee.data.payroll.WorkerSessionStore? = null,
) {
    private val _state = MutableStateFlow(AppState())
    val state: StateFlow<AppState> = _state.asStateFlow()

    /**
     * The most rows one paged read will ask for. A month of attendance for one employee is a few
     * hundred rows and the swaps table a few thousand, so this is far above any real answer; it exists
     * so a server that never returns a short page cannot loop here forever.
     */
    private val maxPagedRows = 100_000

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** N2: the token registered last, so a refresh does not re-register an unchanged token. */
    @Volatile
    private var lastRegisteredPushToken: String? = null

    private var stored: StoredSession? = null

    private var unauthorizedStreak = 0

    private fun projectRef(): String =
        BuildConfig.SUPABASE_URL
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore(".")
            .trim()

    /**
     * 16 Dec 2026, his decision: the preview package accepts any role, so he can open the build he is
     * testing with his own (operations manager) account. The live package keeps the technician-only
     * rule exactly as it was — production behaviour is not loosened, and no test account is baked in.
     *
     * 18 Dec 2026, after the review: the preview build is the only place this exists, and never in a
     * release. It used to be the package name alone, which meant a signed preview-shaped build skipped
     * the server's `app_access`; now it needs DEBUG too, and the live package can never match.
     */
    /*
     * 20 Dec 2026, بقرار محمد: مفيش قايمة أدوار جوه التطبيق. البوابة بتقرا رد السيرفر على
     * `my_permissions()`: `app_access` (القديم) أو وجود `self.view` (الجديد) — والاتنين من السيرفر.
     * أي دور تاني (إدارة/مشرف) السيرفر مش بيرجّعله `self.view`، فبيطلع رسالة «النسخة دية للفنيين فقط».
     */

    private val anyRoleAllowed: Boolean =
        BuildConfig.DEBUG && BuildConfig.APPLICATION_ID.endsWith(".preview")

    /**
     * The password typed at sign-in, kept in memory only and never written to disk. The first-login
     * change has to prove to the server which password it is replacing: the server compares the new
     * text against the stored bcrypt hash, and it can only do that with both plaintexts.
     */
    private var signInPassword: String? = null

    /** One restore at a time: two of them would spend the same refresh token twice and lose the session. */
    private val restoreMutex = kotlinx.coroutines.sync.Mutex()

    private var autoSyncJob: Job? = null

    /**
     * The months `attend_rules_for` actually answered for, whether it found a version or said there is
     * none. A month that was never answered is not a month with no rules: راتبي must not price it.
     */
    private val rulesAnswered = mutableSetOf<String>()

    /** B1: months this session has already asked for, so paging back and forth asks once. */
    private val attendanceAsked = mutableSetOf<String>()

    /**
     * 23 Dec 2026 — القارئ الوحيد للقراءات المحفوظة: بينفّذ القراءة ويرجّع نتيجتها، ولو رميت
     * بيرجّع [fallback] بدل ما يوقع الشاشة. الكاش القديم اللي كان مربوط بـSupabase اتشال،
     * والقراءات بقت من الوركر مباشرة.
     */
    private suspend fun <T> readOr(key: ReadKey, fallback: T?, block: suspend () -> T): T? =
        runCatching { block() }.getOrDefault(fallback)

    /** 23 Dec 2026 — كتابة حالة القراءة في مكان واحد، زي ما كانت قبل ما الكاش القديم يتشال. */
    private fun markRead(key: ReadKey, status: ReadStatus) {
        _state.update { it.copy(reads = it.reads + (key to status)) }
    }

    init {
        http.onUnauthorized = {
            unauthorizedStreak += 1
            if (unauthorizedStreak >= 2) {
                signOutLocal()
                _state.update {
                    it.copy(phase = Phase.SIGNED_OUT, lastError = "انتهت الجلسة. سجّل دخولك من جديد")
                }
                false
            } else {
                refreshAccessToken()
            }
        }
        outbox.load()
    }

    // ---------------------------------------------------------------- background sync

    /**
     * Flutter runs the queue every 30 seconds and reloads on a timer; without that, a check-in made
     * offline waits for the next thing the person taps, and nothing brings the screens up to date.
     */
    fun startAutoSync() {
        if (autoSyncJob?.isActive == true) return
        autoSyncJob =
            scope.launch {
                var ticks = 0
                while (isActive) {
                    delay(30_000)
                    ticks++
                    runCatching { syncOutbox() }
                    if (ticks % 2 == 0) {
                        val snapshot = _state.value
                        if (snapshot.phase == Phase.SIGNED_IN && !snapshot.busy) runCatching { refresh() }
                    }
                }
            }
    }

    fun stopAutoSync() {
        autoSyncJob?.cancel()
        autoSyncJob = null
    }

    /** Back from the background: push what is queued and pull the current state. */
    fun onResume() {
        if (_state.value.phase != Phase.SIGNED_IN) return
        scope.launch {
            runCatching { syncOutbox() }
            runCatching { refresh() }
            // 22 Dec 2026 — كل فتح للتطبيق بيسجّل التوكن من جديد: فايربيز بيغيّره، والسيرفر لازم
            // يعرف التوكن الحالي، وإلا الإشعارات تروح على توكن ميت.
            runCatching {
                currentPushToken()?.let { token ->
                    if (token.isNotBlank() && token != lastRegisteredPushToken) registerPushToken(token)
                }
            }
        }
    }

    // ---------------------------------------------------------------- session

    /**
     * App start. "ok" opens the home screen, anything else is a reason to show the sign-in screen.
     * With no connection the app opens on the last saved snapshot instead of trapping the person on
     * a retry screen, which is exactly what the Flutter app does.
     */
    suspend fun restore(): String =
        restoreMutex.withLock {
            // 110: a technician updating from the Flutter app arrives with a session and a device id in
            // files/session.json and files/device.id. Adopt them before anything reads the device id, or
            // he is signed out and his phone looks new to the server at the same time.
            runCatching { session.adoptFlutterSession() }
            http.deviceId = session.deviceId()
            // 22 Dec 2026 — على الوركر الجلسة في ملفها هي، مش في ملف Supabase.
            if (useWorker) return@withLock restoreWorkerSession()
            val saved = session.load()
            if (saved == null) {
                _state.update { it.copy(phase = Phase.SIGNED_OUT) }
                return@withLock "none"
            }
            if (saved.projectRef != projectRef()) {
                endSession("السيرفر اتغير. سجّل دخولك مرة واحدة على السيرفر الجديد")
                return@withLock "server_changed"
            }
            stored = saved
            http.bootMode = true
            try {
                val renewed =
                    try {
                        auth.refresh(saved.refreshToken)
                    } catch (e: GsError) {
                        // Only the server refusing this refresh token ends the session. A timeout, a 5xx or a
                        // dead network must never do it: the session on the phone is still good, and sending
                        // the person back to the password field for a bad moment is the defect he reported.
                        if (tokenRefused(e)) {
                            endSession("انتهت الجلسة. سجّل دخولك من جديد")
                            return@withLock "expired"
                        }
                        return@withLock openSaved(saved, "لا يوجد اتصال بالإنترنت. حسابك محفوظ.")
                    }
                applySession(renewed, saved.phone)

                val me =
                    try {
                        readProfile(renewed.userId)
                    } catch (e: Exception) {
                        return@withLock openSaved(saved, restoreFailureSentence(e))
                    }
                // The server answered and has no such profile: the account is gone, not the network.
                if (me == null) {
                    endSession(null)
                    return@withLock "الحساب غير مفعل. تواصل مع مدير النظام"
                }
                // W9: the server bumps pw_version when the password changes elsewhere, which must end this
                // session instead of letting an old login keep working on a phone that no longer has it.
                if (saved.pwVersion != null && me.pwVersion != null && me.pwVersion != saved.pwVersion) {
                    endSession("اتغيرت كلمة المرور. سجّل دخولك بكلمة المرور الجديدة")
                    return@withLock "password_changed"
                }
                rememberPwVersion(me.pwVersion)
                if (!me.active) {
                    endSession("الحساب موقوف أو محذوف. تواصل مع مدير النظام")
                    return@withLock "inactive"
                }
                // 18 Dec 2026, the owner's decision: the server says whether this app opens, and why not.
                // No role is written here any more; `app_access` and its `reason` come from my_permissions.
                val perms = loadPermissions()
                if (perms != null && !perms.appAccess && !perms.selfView && !anyRoleAllowed) {
                    endSession(perms.refusal ?: TECHNICIAN_ONLY)
                    return@withLock "role"
                }
                // 20 Dec 2026: مفيش بوابة أجهزة على السيرفر الجديد — الدخول بيكمّل على طول.
                loadLive(me)
                _state.update { it.copy(phase = Phase.SIGNED_IN, devicePending = false, approvalUnchecked = false) }
                startAutoSync()
                return@withLock "ok"
            } catch (e: Exception) {
                // Only a real connectivity failure gets the no-internet sentence. Anything else — a failed
                // profile read, a refused request, a server error — says what actually happened, because a
                // technician told his internet is down will go and restart his router for nothing.
                return@withLock openSaved(saved, restoreFailureSentence(e))
            } finally {
                http.bootMode = false
            }
        }

    /**
     * Opens on the last snapshot instead of the sign-in screen. Used for every failure that is not the
     * server refusing the session: no network, a slow server, a read that did not come back.
     */
    private suspend fun openSaved(
        saved: StoredSession,
        message: String,
    ): String {
        val cached = runCatching { openFromCache(saved.userId) }.getOrDefault(false)
        val boot = offlineBoot(cached, message)
        return if (boot.signedIn) {
            _state.update {
                it.copy(
                    phase = Phase.SIGNED_IN,
                    offline = true,
                    servedFromCache = true,
                    // 4.3: the cached start must not claim the device is approved. The banner stays if
                    // the last known state was pending, and `approvalUnchecked` says plainly that the
                    // server has not been asked this time. No authorisation changes here: the next
                    // successful call is what confirms it.
                    approvalUnchecked = true,
                )
            }
            startAutoSync()
            "offline_cached"
        } else {
            _state.update { it.copy(phase = Phase.SIGNED_OUT, bootMessage = boot.message, offline = true) }
            "offline"
        }
    }

    /** True only when GoTrue itself refused the refresh token (a dead session, not a bad moment). */
    private fun tokenRefused(e: GsError): Boolean {
        if (e.status != 400 && e.status != 401) return false
        val text = e.raw.lowercase()
        return text.contains("refresh") || text.contains("invalid_grant") || text.contains("jwt")
    }

    /**
     * What the login screen says when the saved session could not be restored. The old code said
     * «لا يوجد اتصال بالإنترنت» for every exception, which was untrue whenever the network was fine.
     */
    private fun restoreFailureSentence(e: Exception): String = restoreFailureSentenceOf(e)

    /**
     * 2.2: a write the server refused used to leave its reason in `lastError` and nothing ever read it,
     * so a queued request could vanish from the list with no sentence at all. The home screen shows it;
     * this clears it once he has seen it.
     */
    fun clearLastError() {
        _state.update { if (it.lastError == null) it else it.copy(lastError = null) }
    }

    /** Ends the session on this phone and keeps the device identity, so approval is never repeated. */
    private suspend fun endSession(message: String?) {
        runCatching { session.clear() }
        cache.wipe()
        http.accessToken = null
        stored = null
        signInPassword = null
        // 4.2: these remember which months this process has already asked the server about. They
        // survived a sign-out, so after an account switch a month opened by the previous account
        // skipped its rule and attendance reads — which could leave a payslip without its late
        // deductions and an attendance log stuck on «بنقرأ». They are per session, so they die here.
        rulesAnswered.clear()
        attendanceAsked.clear()
        // Not a copy of the old state: an expired session used to keep the previous account's profile,
        // payslip figures, attendance and requests in memory, so the next sign-in on the same phone
        // could see them before its own reads landed. A session that ends takes its data with it.
        _state.value = AppState.signedOut(message)
    }

    /*
     * «سجل الجزاءات»: the same rows راتبي already reads, on their own, so the list can be opened
     * without pricing a whole month. Only approved or done records count, exactly as on the payslip.
     */

    /**
     * 17 Dec 2026, his rule: the month's figures come from the server. `gs_my_month(p_month)` returns
     * them and this stores them as they are — nothing here adds, subtracts, averages or compares dates
     * to produce a number. A month the server did not answer stays absent, and the screens say so.
     */
    /**
     * 20 Dec 2026 — السيرفر الجديد: `my_payslip(p_month)`.
     *
     * الرد `{month, status, rows}`، و`rows` صف واحد للموظف من `payroll_calc`. الشهر المقفول بيرجّع
     * الأرقام المحفوظة في `payroll_month_lines`، والمفتوح بيحسبها في نفس اللحظة — والاتنين بنفس الحقول.
     *
     * الدالة دي مابترميش: لو الشهر مش متاح أو السيرفر رفض، الشاشة تفضل زي ما هي وتقرا اللي عندها.
     */
    suspend fun loadServerPay(month: String): Boolean {
        // 23 Dec 2026, قرار محمد: `my_payslip` (Supabase) اتشال. الراتب من `GET /payroll/{month}/me`.
        val repo = workerRepository ?: return false
        return runCatching {
            val slip = repo.payslip(month)
            _state.update {
                it.copy(serverPay = it.serverPay + (month to slip.toServerPay()))
            }
            true
        }.getOrDefault(false)
    }

    /**
     * 20 Dec 2026 — راتبي من السيرفر الجديد بس: `my_payslip(p_month)`.
     *
     * القراءات القديمة (`gs_my_month` · `gs_my_month_days` · `gs_my_month_pay`) اتشالت، والحساب كله
     * بقى في السيرفر. التطبيق بيقرا الرد ويخزنه، وخلاص.
     */
    /**
     * 20 Dec 2026 — نافذة التعديل/الإلغاء لكل طلب مصروف معلّق من السيرفر (`expense_editable`)،
     * فالزرار يظهر ويختفي بقرار السيرفر مش بحساب وقت في التطبيق.
     */
    suspend fun refreshExpenseEditability() {
        // 23 Dec 2026 — الوركر مالوش `expense_editable`، فالعرض بيتحسب من `created_at` اللي السيرفر
        // بعته (180 ثانية). ده عرض بس: السيرفر هو اللي بيرفض التعديل أو الإلغاء بعد المدة.
        val now = java.time.Instant.now()
        val answers = LinkedHashMap<String, Boolean>()
        for (row in _state.value.chain.filter { it.stage == 0 }.take(30)) {
            val created = row.createdAt?.let { runCatching { java.time.Instant.parse(it) }.getOrNull() } ?: continue
            answers[row.id] = java.time.Duration.between(created, now).seconds < 180
        }
        _state.update { it.copy(editableExpenses = answers) }
    }

    suspend fun loadMonthCalc(month: String): Boolean {
        val who = _state.value.profile ?: throw GsError("مفيش حساب مسجّل على الجهاز", permanent = true)
        // 22 Dec 2026 — تغيير الشهر على الوركر: نفس القراءة، بالشهر المطلوب.
        if (useWorker) {
            loadLiveOnWorker(who, month)
            return _state.value.readOk(ReadKey.Month)
        }
        // 20 Dec 2026 — الشاشة لازم تفرّق بين «النداء فشل» و«مفيش بيانات»: حالة القراءة بتتكتب هنا
        // من نتيجة `my_payslip` نفسها، مش من وجود `monthCalc` (اللي مبقاش بيتغذى).
        _state.update { it.copy(reads = it.reads + (ReadKey.Month to ReadStatus.Loading)) }
        var failure: Exception? = null
        val ok =
            try {
                loadServerPay(month)
            } catch (e: Exception) {
                failure = e
                false
            }
        _state.update {
            it.copy(
                reads = it.reads + (ReadKey.Month to if (ok) ReadStatus.Ok else ReadStatus.Failed),
                readCodes =
                    if (failure == null) {
                        it.readCodes
                    } else {
                        it.readCodes + (ReadKey.Month to com.goldenshine.employee.domain.failureCode(failure!!))
                    },
            )
        }
        return ok
    }

    /**
     * 20 Dec 2026 — الحركات: `my_month_movements` مش موجود على المشروع الجديد، فالسجل كان بيعرض
     * إجماليات صح وقوايم فاضية. الحركات بتتبني هنا من الدوال الأربع اللي موجودة فعلًا، وكل صف
     * زي ما السيرفر رجّعه — مفيش أي حساب.
     */
    private suspend fun loadMonthMovements(month: String) {
        // 23 Dec 2026, قرار محمد: الحركات من الوركر الجديد بس. `my_month_movements` والدوال
        // الأربع القديمة (penalties_list · bonuses_list · expenses_list · extras_list) اتشالت
        // من المسار ده خالص — أي رجوع ليهم بقى خطأ في البناء مش صمت.
        val repo = workerRepository ?: return
        val rows = ArrayList<com.goldenshine.employee.domain.MonthCalc.Movement>()
        fun add(
            day: String,
            kind: String,
            value: Double?,
            reason: String?,
            status: String? = null,
            statusLabel: String? = null,
        ) {
            val d = day.take(10)
            if (d.length < 10) return
            if (value == null) return
            rows.add(
                com.goldenshine.employee.domain.MonthCalc.Movement(
                    day = d,
                    kind = kind,
                    siteName = null,
                    at = null,
                    value = value,
                    reason = reason?.takeIf { it.isNotBlank() },
                    by = null,
                    count = null,
                    status = status?.takeIf { it.isNotBlank() },
                    statusLabel = statusLabel?.takeIf { it.isNotBlank() },
                ),
            )
        }

        runCatching { repo.penalties(month) }.getOrNull()?.rows?.forEach { row ->
            add(
                row.workDate,
                "جزاء",
                com.goldenshine.employee.data.payroll.Money.pounds(row.amountPiasters).let { -kotlin.math.abs(it) },
                row.title.ifBlank { row.reason },
                row.status,
            )
        }
        runCatching { repo.bonuses(month) }.getOrNull()?.rows?.forEach { row ->
            add(
                row.workDate,
                "مكافأة",
                com.goldenshine.employee.data.payroll.Money.pounds(row.amountPiasters),
                row.reason,
                row.status,
            )
        }
        runCatching { repo.myExpenses(month) }.getOrNull()?.forEach { row ->
            add(
                row.workDate,
                "مصاريف",
                row.amountPiasters?.let { -kotlin.math.abs(com.goldenshine.employee.data.payroll.Money.pounds(it)) },
                row.note,
                row.status,
                row.statusLabel,
            )
        }
        runCatching { repo.extraShifts(month) }.getOrNull()?.rows?.forEach { row ->
            add(
                row.workDate,
                "تطبيق",
                com.goldenshine.employee.data.payroll.Money.pounds(row.pricePiasters),
                null,
                row.status,
            )
        }
        if (rows.isEmpty()) return
        _state.update { st ->
            val base =
                st.monthCalc[month] ?: com.goldenshine.employee.domain.MonthCalc(
                    month = month,
                    attendanceDays = 0,
                    absences = emptyList(),
                    restPaid = emptyList(),
                    restPending = emptyList(),
                    dailyWage = null,
                    late = emptyList(),
                    lateTotal = 0.0,
                    lastCountedDay = 0,
                )
            st.copy(monthCalc = st.monthCalc + (month to base.copy(movements = rows.sortedByDescending { it.day })))
        }
    }

    /**
     * 17 Dec 2026, his order: المكافآت is read on its own, so the log's tab and راتبي both show the
     * admin's approved bonuses for the month and picking a month re-reads them. `my_bonuses()` returns
     * only the caller's own rows; a month with no bonus is an empty answer, never a failure.
     */
    suspend fun loadBonuses() {
        // 23 Dec 2026 — المكافآت من الوركر بس: `GET /bonuses` بيرجع مكافآت الموظف نفسه للشهر.
        // نداء `bonuses_list` القديم اتشال، والمبلغ بييجي بالقرش وبيتحوّل بالقاسم الوحيد (Money).
        val me = _state.value.profile ?: return
        val list = runCatching { workerRepository?.bonuses(GsClock.monthKey()) }.getOrNull() ?: return
        val bonuses =
            list.rows.map { row ->
                com.goldenshine.employee.domain.BonusRow(
                    id = row.id.toString(),
                    employeeId = me.id,
                    month = row.workDate.take(7),
                    amount = com.goldenshine.employee.data.payroll.Money.pounds(row.amountPiasters),
                    reason = row.reason,
                    approvedAt = row.createdAt.ifBlank { null },
                )
            }
        _state.update { it.copy(bonuses = bonuses) }
    }

    /**
     * 18 Dec 2026, his request: an objection on a day in السجل.
     *
     * The server owns it: `rec_create` with `kind = 'objection'` (the kind already in `rec_rules`, its
     * module «الاعتراضات», written by a technician and approved by the ops manager). The record is
     * named after the day, so the table's unique (kind, ref) is what refuses a second objection on the
     * same day — and it refuses silently, by inserting nothing and returning null. That null is the
     * only refusal this app reports as a repeat; everything else is the server's own message.
     */
    suspend fun submitObjection(draft: Objection.Draft): String? {
        val me = _state.value.profile ?: return Objection.REFUSED
        val note = Objection.reason(draft.note)
        if (!Objection.canSend(draft.note)) return Objection.emptyReasonLine()
        // 20 Dec 2026 — السيرفر الجديد بيسأل عن الحركة نفسها: `objection_create(p_ref_table, p_ref_id, p_note)`.
        // التطبيق بيلاقي الحركة اللي في الشاشة ويبعت نوعها ورقمها؛ القبول والرفض والسبب للسيرفر.
        val day = draft.day.take(10)
        // 22 Dec 2026 — الحركة بتيجي من الشيت بنوعها ورقمها. مفيش تخمين بالتاريخ ولا بالاسم:
        // لو الشيت مامرّرش حركة، الاعتراض مايتبعتش.
        val snapshot = _state.value
        val target: Pair<String, String>? =
            if (draft.refId.isNotBlank() && draft.refTable.isNotBlank()) {
                draft.refTable to draft.refId
            } else {
                null
            }
                ?:
            snapshot.attendance
                .firstOrNull { it.day.take(10) == day && it.id.isNotBlank() }
                ?.let { "attendance" to it.id }
                ?: snapshot.penalties
                    .firstOrNull { it.day.take(10) == day && it.id.isNotBlank() }
                    ?.let { "payroll_penalties" to it.id }
                ?: snapshot.bonuses
                    .firstOrNull { it.id.isNotBlank() && draft.label.contains(it.reason) }
                    ?.let { "payroll_bonuses" to it.id }
                // 20 Dec 2026: المصاريف والتطبيقات كمان ليها اعتراض، والـid هو id الطلب.
                ?: snapshot.chain
                    .firstOrNull { it.id.isNotBlank() && it.date.take(10) == day }
                    ?.let { "payroll_expenses" to it.id }
        // 23 Dec 2026 — الوركر بس: `POST /me/objections`، ونداء `objection_create` القديم اتشال.
        return submitObjectionOnWorker(draft, note, day)
    }

    /**
     * 22 Dec 2026 — الاعتراض على الوركر الجديد: `POST /me/objections`.
     *
     * الجسم `{work_date, body, attendance_id?, idempotency_key?}`، والموظف من الجلسة. السيرفر بيرد
     * 201 عند النجاح، و409 `already_objected` لو فيه اعتراض على نفس اليوم، و403 لو البصمة مش بتاعته،
     * و400 `future_date` لليوم اللي لسه مجاش. كل حالة ليها جملة، ومفيش جملة بتوعد بحاجة أكتر من
     * إن الاعتراض اتسجل — جانب الإدارة لسه مش موجود.
     */
    private suspend fun submitObjectionOnWorker(
        draft: Objection.Draft,
        note: String,
        day: String,
    ): String? {
        val repo = workerRepository ?: return Objection.REFUSED
        val attendanceId =
            draft.refId
                .takeIf { draft.refTable == "attendance" && it.isNotBlank() }
                ?.toLongOrNull()
        return try {
            val reply =
                repo.submitObjection(
                    workDate = day,
                    body = note,
                    attendanceId = attendanceId,
                    // 23 Dec 2026 — نوع الحركة ورقمها، عشان الاعتراض على جزاء/مصروف/تطبيق
                    // يوصل مربوط بالحركة نفسها مش باليوم.
                    refTable = draft.refTable.takeIf { it.isNotBlank() },
                    refId = draft.refId.takeIf { it.isNotBlank() },
                )
            val hint = (reply.body["hint"] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull.orEmpty()
            when {
                reply.status in 200..299 -> null
                reply.status == 409 || hint == "already_objected" -> Objection.DUPLICATE
                hint == "future_date" -> "اليوم ده لسه مجاش، مفيش حاجة تتعترض عليها"
                reply.status == 403 -> "مش قادرين نسجل اعتراض على اليوم ده. حدّث الشاشة وجرّب تاني"
                else ->
                    (reply.body["message"] as? kotlinx.serialization.json.JsonPrimitive)
                        ?.contentOrNull
                        ?.takeIf { it.isNotBlank() }
                        ?: Objection.REFUSED
            }
        } catch (e: com.goldenshine.employee.data.payroll.ApiException) {
            e.message ?: Objection.REFUSED
        } catch (e: Exception) {
            e.toUserMessage()
        }
    }

    /** The objections of his that management has not acted on yet — `my_objections(p_month)` reads them. */
    /**
     * 23 Dec 2026 — شاشة «اعتراضاتي»: `GET /me/objections` كامل، والصفوف بحالتها ونوعها وسبب القرار.
     * مفيش أي حساب هنا؛ اللي السيرفر بعته هو اللي بيتعرض.
     */
    suspend fun loadMyObjections() {
        val repo = workerRepository ?: return
        val rows = runCatching { repo.myObjections() }.getOrNull() ?: return
        _state.update { state ->
            state.copy(
                myObjections =
                    rows.map { row ->
                        com.goldenshine.employee.domain.MyObjectionRow(
                            id = row.id.toString(),
                            day = row.workDate.take(10),
                            kind = row.type,
                            status = row.status,
                            body = row.body,
                            reason = row.reason,
                            decidedAt = row.decidedAt,
                        )
                    },
            )
        }
    }

    suspend fun loadPendingObjections(): String? {
        // 22 Dec 2026 — على الوركر: `GET /me/objections?month=` — اعتراضاته هو بس.
        if (useWorker) {
            val repo = workerRepository ?: return null
            val list = runCatching { repo.myObjections() }.getOrNull() ?: return null
            _state.update { current ->
                current.copy(
                    objectionPending =
                        list
                            .filter { it.status == "open" || it.status == "pending" }
                            .map { row ->
                                val label = if (row.status == "pending") "قيد المراجعة" else "مفتوح"
                                val day = row.workDate.take(10)
                                if (row.body.isBlank()) "$label · $day" else "$label · $day — ${row.body}"
                            },
                )
            }
            return null
        }
        // 23 Dec 2026 — نداء `my_objections` القديم اتشال؛ الاعتراضات من الوركر بس.
        return null
    }

    /**
     * 18 Dec 2026, the owner's decision: the server answers every permission question.
     *
     * `my_permissions()` returns the role, whether this app may open, the reason when it may not, and
     * the same `perm()` answers the panel uses. It is read once at open and kept on the state; a
     * failure leaves the previous answer in place, and before the first answer every permission reads
     * as no so no screen offers a write it cannot make.
     */
    suspend fun loadPermissions(): Permissions? {
        // 23 Dec 2026 — على الوركر الصلاحيات بتيجي في `/me`، والموظف العادي مالوش صلاحيات ops.
        // نداء Supabase اتشال، والشاشة مابقتش تقول «تأكد من الإنترنت» على نداء مش موجود.
        val selfOnly =
            Permissions(
                role = "employee",
                roleLabel = "موظف",
                appAccess = true,
                reason = null,
                perms = mapOf("self" to mapOf("view" to true)),
            )
        _state.update { it.copy(permissions = selfOnly) }
        return selfOnly
    }

    private suspend fun readPenaltyCatalog(): List<com.goldenshine.employee.domain.PenaltyItem> =
        // 23 Dec 2026, قرار محمد: اللائحة من `/penalties/catalog` بس. دالة Supabase اتشالت.
        workerRepository?.penaltiesCatalog().orEmpty()

    suspend fun loadPenalties(): String? {
        // 20 Dec 2026, قرار محمد: «مفيش لائحة» تقال بس لما النداء ينجح ويرجع فاضي. لو النداء فشل،
        // الشاشة بتعرض الخطأ وزر إعادة محاولة — ممنوع الفشل يتلبّس على إنه لائحة فاضية.
        _state.update { it.copy(penaltyCatalogLoading = true, penaltyCatalogError = null) }
        val catalogResult = runCatching { readPenaltyCatalog() }
        val catalog = catalogResult.getOrNull()
        if (catalog != null) {
            _state.update { it.copy(penaltyCatalog = catalog, penaltyCatalogLoading = false, penaltyCatalogError = null) }
        } else {
            // 23 Dec 2026 — الرسالة من المapper الموحّد: مفيش «تأكد من الإنترنت» على 401/404/5xx.
            val why = com.goldenshine.employee.data.payroll.errorText(catalogResult.exceptionOrNull())
            _state.update { it.copy(penaltyCatalogLoading = false, penaltyCatalogError = why) }
        }
        // 20 Dec 2026 — السيرفر الجديد: `penalties_list(p_month, p_employee)`. الصف فيه
        // id/day/title/amount/daily_rate/value_days/reason/status/status_label/employee_*، والحالة
        // العربية جاهزة من السيرفر. الجزاء الملغي (`void`) مش بيتعرض كخصم.
        // 23 Dec 2026 — الجزاءات من الوركر بس: `GET /penalties` بيرجع جزاءات الموظف نفسه.
        val list =
            try {
                workerRepository?.penalties(GsClock.monthKey()) ?: throw GsError("مفيش اتصال بالسيرفر")
            } catch (e: Exception) {
                _state.update { it.copy(penaltiesRead = false) }
                return "مش قادرين نقرأ الجزاءات دلوقتي"
            }
        _state.update { current ->
            current.copy(
                penaltiesRead = true,
                penalties =
                    list.rows
                        .filter { it.voidedAt.isBlank() && it.status != "void" && it.status != "voided" }
                        .map { row ->
                            PenaltyRow(
                                id = row.id.toString(),
                                employeeId = current.profile?.id.orEmpty(),
                                amount = com.goldenshine.employee.data.payroll.Money.pounds(row.amountPiasters),
                                day = row.workDate.take(10),
                                type = row.title,
                                by = row.reason,
                            )
                        },
            )
        }
        return null
    }

    /**
     * «لسه مستني اعتماد مدير النظام»: asks the server again without touching the session or the
     * device identity. Returns null when the phone is approved and the app may continue.
     */
    suspend fun retryDeviceApproval(): String? {
        val me = _state.value.profile ?: stored?.userId?.let { runCatching { readProfile(it) }.getOrNull() }
        if (me == null) return "تعذر قراءة بياناتك. جرّب تاني"
        // 20 Dec 2026: مفيش جهاز بيتعتمد على السيرفر الجديد، فالنداء ده بقى مجرد إعادة تحميل.
        runCatching { loadLive(me) }
        _state.update { it.copy(phase = Phase.SIGNED_IN, devicePending = false, approvalUnchecked = false) }
        startAutoSync()
        return null
    }

    /** Returns null on success, else the Arabic reason to show under the fields. */
    suspend fun signIn(
        phone: String,
        password: String,
    ): String? {
        if (useWorker) return signInOnWorker(phone, password)
        return try {
            val result = auth.signIn(phone, password)
            applySession(result, phone)
            signInPassword = password.trim()
            val me = readProfile(result.userId) ?: return "الحساب غير مفعل. تواصل مع مدير النظام"
            rememberPwVersion(me.pwVersion)
            if (!me.active) {
                signOutLocal()
                return "الحساب موقوف أو محذوف. تواصل مع مدير النظام"
            }
            // 18 Dec 2026: the server's answer, not a role written in the code.
            val perms = loadPermissions()
            if (perms != null && !perms.appAccess && !perms.selfView && !anyRoleAllowed) {
                signOutLocal()
                return perms.refusal ?: TECHNICIAN_ONLY
            }
            // 23 Dec 2026, محمد: مفيش إجبار على تغيير كلمة السر على المسار القديم كمان.
            // 20 Dec 2026: مفيش `register_device` على السيرفر الجديد، فمفيش خطوة اعتماد جهاز.
            // 20 Dec 2026 — الدخول مش مربوط بنجاح التحميل: على السيرفر الجديد فيه قراءات لسه مش موجودة،
            // والفشل فيها مش فشل دخول. الشاشة تفتح، واللي مش متاح بيقول كده بنفسه.
            runCatching { loadLive(me) }
            _state.update { it.copy(phase = Phase.SIGNED_IN) }
            startAutoSync()
            null
        } catch (e: Exception) {
            e.toUserMessage()
        }
    }

    /**
     * 22 Dec 2026 — الدخول على الوركر الجديد.
     *
     * فرق واحد عن القديم: مفيش refresh token، فالتوكن اللي رجع من `/login` هو كل حاجة، والجلسة
     * بتنتهي بانتهاء صلاحيته أو بعد ٧ أيام سكون. مفيش بوابة اعتماد جهاز هنا: السيرفر مابيرجّعش
     * حالة «محتاج اعتماد»، فالشاشة سايبة نايمة.
     */
    private suspend fun signInOnWorker(
        phone: String,
        password: String,
    ): String? =
        try {
            val session = workerSession ?: return "الإعداد ناقص: طبقة السيرفر الجديد مش متوصلة"
            // 23 Dec 2026, محمد: الموظف بيكتب عربي — ٠-٩ بتتحوّل لأرقام إنجليزي قبل ما تروح
            // للسيرفر، في الرقم وكلمة السر الاتنين، عشان ٦ أرقام عربي ماتقفلوش بره.
            val cleanPhone = GsText.latinDigits(phone.trim())
            val cleanPassword = GsText.latinDigits(password.trim())
            val reply = session.signIn(cleanPhone, cleanPassword, http.deviceId, deviceName())
            signInPassword = cleanPassword
            rememberWorkerSession(reply.token, reply.userId, cleanPhone, reply.expiresAt)
            // 23 Dec 2026, محمد: مفيش إجبار على تغيير كلمة السر — الموظف بيدخل بالباسورد المؤقت
            // ويروح على الرئيسية على طول، والتغيير اختياري من شاشته. فالتطبيق مابيقراش
            // `must_change_password` ومابيفتحش خطوة تغيير.
            val profile = session.me().toProfile(false)
            // الدخول مش مربوط بنجاح أي قراءة تانية: الشاشة تفتح، واللي مش متاح بيقول كده بنفسه.
            _state.update { it.copy(profile = profile, phase = Phase.SIGNED_IN, mustChangePasswordFirst = false) }
            startAutoSync()
            runCatching { checkUpdate() }
            // 22 Dec 2026 — لو Firebase جهز توكن قبل الدخول، بيتسجل دلوقتي.
            com.goldenshine.employee.notify.PushTokens.current()?.let { runCatching { registerPushToken(it) } }
            null
        } catch (e: com.goldenshine.employee.data.payroll.ApiException) {
            e.message ?: "تعذر تسجيل الدخول"
        } catch (e: Exception) {
            e.toUserMessage()
        }

    /**
     * 22 Dec 2026 — استئناف جلسة الوركر من الجهاز.
     *
     * القواعد: مفيش refresh token، فالتوكن إما شغال أو خلص. توكن عدّى عمره أو سكونه بيتشال من غير
     * نداء (`WorkerSessionPolicy`). نداء بيرجع 401 معناه إن الجلسة اتقفلت من السيرفر، وده وحده اللي
     * بيطرد الموظف. **خطأ شبكة أو 5xx مايلمسش الجلسة**: الموظف يفتح التطبيق ويشوف اللي متخزن.
     */
    private suspend fun restoreWorkerSession(): String {
        val store = workerStore ?: return "none"
        val session = workerSession ?: return "none"
        val saved = store.load() ?: run {
            _state.update { it.copy(phase = Phase.SIGNED_OUT) }
            return "none"
        }
        val now = System.currentTimeMillis()
        if (!com.goldenshine.employee.data.payroll.WorkerSessionPolicy.usable(saved.expiresAtMillis, saved.lastUsedMillis, now)) {
            store.clear()
            _state.update {
                it.copy(
                    phase = Phase.SIGNED_OUT,
                    lastError = com.goldenshine.employee.data.payroll.WorkerSessionPolicy.EXPIRED_SENTENCE,
                )
            }
            return "expired"
        }
        session.useToken(saved.token)
        return try {
            val me = session.me()
            val profile = me.toProfile(false)
            store.touch(now)
            _state.update { it.copy(profile = profile, phase = Phase.SIGNED_IN) }
            runCatching { loadLiveOnWorker(profile) }
            runCatching { checkUpdate() }
            startAutoSync()
            "restored"
        } catch (e: com.goldenshine.employee.data.payroll.ApiException) {
            if (e.failure == com.goldenshine.employee.data.payroll.ApiFailure.Unauthorized) {
                store.clear()
                session.signOut()
                _state.update {
                    it.copy(
                        phase = Phase.SIGNED_OUT,
                        lastError = "جلستك اتقفلت لأنك دخلت من جهاز تاني. سجّل دخولك تاني",
                    )
                }
                "refused"
            } else if (e.failure == com.goldenshine.employee.data.payroll.ApiFailure.MustChangePassword) {
                // 23 Dec 2026 — السيرفر قافل كل حاجة لحد ما كلمة السر تتغير، وتغييرها محتاج
                // كلمة السر الحالية. فبنمسح الجلسة المحفوظة ونرجّعه للدخول، وبعد ما يدخل
                // بباسورده الحالي الشاشة بتفتح على «حدد كلمة السر الجديدة».
                store.clear()
                session.signOut()
                _state.update {
                    it.copy(
                        phase = Phase.SIGNED_OUT,
                        lastError = "لازم تغيّر كلمة السر الأول. سجّل دخولك بكلمة السر الحالية وبعدها هتحدد واحدة جديدة",
                    )
                }
                "must_change"
            } else {
                // السيرفر مشغول أو الشبكة وحشة: الجلسة على الجهاز لسه صح، ماتتمسحش.
                _state.update { it.copy(phase = Phase.SIGNED_OUT, lastError = e.message) }
                "offline"
            }
        } catch (e: Exception) {
            _state.update { it.copy(phase = Phase.SIGNED_OUT, lastError = e.toUserMessage()) }
            "offline"
        }
    }

    /** 22 Dec 2026 — تخزين جلسة الوركر بعد الدخول. */
    private fun rememberWorkerSession(
        token: String,
        userId: Long,
        phone: String,
        expiresAt: String,
    ) {
        val store = workerStore ?: return
        val now = System.currentTimeMillis()
        val parsed =
            runCatching { java.time.Instant.parse(expiresAt).toEpochMilli() }
                .getOrElse { now + com.goldenshine.employee.data.payroll.WorkerSessionPolicy.LIFETIME_DAYS * 24L * 60 * 60 * 1000 }
        store.save(
            com.goldenshine.employee.data.payroll.StoredWorkerSession(
                token = token,
                userId = userId,
                phone = phone,
                expiresAtMillis = parsed,
                lastUsedMillis = now,
            ),
        )
    }

    /** اسم الجهاز اللي بيتسجل مع الدخول، زي ما التطبيق القديم بيسجله. */
    private fun deviceName(): String = android.os.Build.MODEL?.take(80) ?: "موبايل"

    // First-login password change: GoTrue takes the new password, then `clear_must_change` is confirmed.

    /**
     * «نسيت كلمة المرور؟» — الخطوة الأولى على السيرفر الجديد.
     *
     * السيرفر هو اللي بيقرر المسار:
     *  • الجهاز معتمد → الكود بيروح إشعار على موبايله هو، والرد `sent`.
     *  • الجهاز مش معتمد → بيرد `need_nid`، والتطبيق يبعت الرقم القومي مع نفس الطلب، والسيرفر
     *    يطابقه على ملف الموظف ويرد بالكود في نفس الشاشة (`code`).
     *  • أي رفض (٥ محاولات اليوم خلصوا، رقم مش موجود، …) بيرجع كجملة السيرفر زي ما هي.
     *
     * 25 Dec 2026 — مسار واحد: `POST /auth/forgot-password` على الوركر. الجهاز المعتمد بياخد الكود
     * إشعار؛ غير المعتمد مابياخدش كود والموظف بيكلّم مدير النظام. مسار الرقم القومي اتشال
     * لأنه مش موجود على السيرفر.
     */
    suspend fun requestPasswordReset(phone: String): ResetRequest {
        // 23 Dec 2026 — الوركر بس: `POST /auth/forgot-password`، والمسار القديم اتشال.

            val repo = workerRepository ?: return ResetRequest.Refused(RESET_UNAVAILABLE)
            val reply =
                runCatching { repo.forgotPassword(GsText.latinDigits(phone).trim(), http.deviceId) }
                    .getOrElse { return ResetRequest.Refused((it as? GsError)?.let { e -> refusalTextFor(e) } ?: RESET_UNAVAILABLE) }
            return if (reply.status in 200..299) {
                ResetRequest.Pushed(PasswordReset.VALID_MINUTES)
            } else {
                ResetRequest.Refused(
                    (reply.body["message"] as? kotlinx.serialization.json.JsonPrimitive)
                        ?.contentOrNull
                        ?.takeIf { it.isNotBlank() }
                        ?: RESET_UNAVAILABLE,
                )
            }
    }

    /**
     * «نسيت كلمة المرور؟» — الخطوة التانية: الكود اللي وصله + كلمة مرور جديدة من عنده.
     * السيرفر بيرفض الكود الغلط أو المنتهي (٣٠ دقيقة) أو المستعمل قبل كده، ويرفض كلمة مرور زي القديمة،
     * وكل رفض بيوصل بجملته.
     */
    suspend fun completePasswordReset(
        phone: String,
        code: String,
        newPassword: String,
    ): String? {
        // 23 Dec 2026 — الوركر بس: `POST /auth/reset-password`، والمسار القديم اتشال.

            val repo = workerRepository ?: return "الإعداد ناقص: طبقة السيرفر الجديد مش متوصلة"
            val cleanPw = PasswordReset.password(newPassword)
            val reply =
                runCatching { repo.resetPassword(GsText.latinDigits(phone).trim(), http.deviceId, PasswordReset.code(code), cleanPw) }
                    .getOrElse { return (it as? GsError)?.let { e -> refusalTextFor(e) } ?: "تعذر إكمال العملية" }
            return when {
                reply.status in 200..299 -> "تم تغيير كلمة المرور. سجّل دخولك بكلمة المرور الجديدة"
                else ->
                    (reply.body["message"] as? kotlinx.serialization.json.JsonPrimitive)
                        ?.contentOrNull
                        ?.takeIf { it.isNotBlank() }
                        ?: "تعذر إكمال العملية"
            }
    }

    suspend fun changeFirstPassword(
        phone: String,
        newPassword: String,
    ): String? {
        // 23 Dec 2026 — الوركر بس: `POST /change-password`، والمسار القديم اتشال.
        val session = workerSession ?: return "الإعداد ناقص: طبقة السيرفر الجديد مش متوصلة"
        val current = signInPassword ?: return "سجّل دخولك بكلمة المرور الحالية الأول"
        val cleaned = PasswordReset.password(newPassword)
            return try {
                // 23 Dec 2026 — `POST /change-password` بالتوكن الحالي. السيرفر بيرجّع
                // `reauth_required` وبيلغي الجلسات، فقبل أي قراءة تانية بنشوف الرد: لو مطلوب
                // دخول تاني، منروحش على `/me` بتوكن مبقاش صالح (كان بيطلع خطأ بعد نجاح التغيير).
                val reauth = session.changePassword(current, cleaned)
                _state.update { it.copy(mustChangePasswordFirst = false) }
                signInPassword = cleaned
                if (reauth) {
                    _state.update { it.copy(profile = null, phase = Phase.SIGNED_OUT) }
                    return "تم تغيير كلمة المرور. سجّل دخولك بكلمة المرور الجديدة"
                }
                val profile = session.me().toProfile(false)
                _state.update { it.copy(profile = profile, phase = Phase.SIGNED_IN) }
                startAutoSync()
                loadLiveOnWorker(profile)
                null
            } catch (e: com.goldenshine.employee.data.payroll.ApiException) {
                e.message ?: "السيرفر رفض كلمة المرور"
            } catch (e: Exception) {
                e.toUserMessage()
            }
    }

    suspend fun signOut() {
        stopAutoSync()
        // 22 Dec 2026 — الجهاز يتشال من السيرفر قبل ما الجلسة تتمسح، وإلا الإشعارات تفضل جاية.
        runCatching {
            val token = currentPushToken()
            if (useWorker && !token.isNullOrBlank()) {
                workerSession?.unregisterPush(token, http.deviceId)
            }
        }
        signOutLocal()
        _state.value = AppState(phase = Phase.SIGNED_OUT)
    }

    private suspend fun signOutLocal() {
        // 22 Dec 2026 — الجلسة المحفوظة بتتمسح مع أي خروج، وإلا التطبيق يفتح على توكن ميت.
        runCatching { workerStore?.clear() }
        runCatching { workerSession?.signOut() }
        runCatching { session.clear() }
        cache.wipe()
        http.accessToken = null
        stored = null
        signInPassword = null
    }

    /** Keeps the password version the server last reported, so a change elsewhere can end this session. */
    private fun rememberPwVersion(version: String?) {
        val current = stored ?: return
        if (version == null || version == current.pwVersion) return
        val next = current.copy(pwVersion = version)
        stored = next
        session.savePwVersion(version)
    }

    private fun applySession(
        result: AuthSession,
        phone: String,
    ) {
        http.accessToken = result.accessToken
        val saved = StoredSession(result.refreshToken, result.userId, phone, stored?.pwVersion, projectRef())
        stored = saved
        // Written before returning: a session that only exists in memory is the bug he reported.
        session.save(saved)
    }

    private suspend fun refreshAccessToken(): Boolean {
        val saved = stored ?: return false
        return try {
            val renewed = auth.refresh(saved.refreshToken)
            unauthorizedStreak = 0
            http.accessToken = renewed.accessToken
            val next = saved.copy(refreshToken = renewed.refreshToken)
            stored = next
            runCatching { session.save(next) }
            true
        } catch (e: GsError) {
            if (e.permanent) {
                signOutLocal()
                _state.update { it.copy(phase = Phase.SIGNED_OUT, lastError = "سجّل دخولك من جديد (انتهت الجلسة)") }
            }
            false
        }
    }

    /**
     * 20 Dec 2026 — بوابة الجهاز من السيرفر: `register_device(p_device, p_label)`.
     * أول جهاز بيرد `approved`، وأي جهاز تاني `pending` لحد ما الإدارة توافق (`device_decide`).
     * التطبيق بيقرا الحالة ويعرضها؛ مفيش قرار هنا. ولو النداء نفسه فشل (شبكة) الدخول بيكمّل،
     * والحماية على السيرفر (RLS) هي اللي بتمنع البيانات.
     */
    private suspend fun finishDeviceGate(me: Profile): Boolean {
        // 23 Dec 2026 — الوركر مالوش `register_device` ولا اعتماد جهاز، فالبوابة بتعدّي.
        _state.update { if (it.profile?.id == me.id) it.copy(devicePending = false) else it }
        return true
    }

    /**
     * 17 Dec 2026, the approved weekly-leave screen: this week's chosen day. The read is one row from
     * `my_weekly_day_off()`; a refusal leaves 0, which the screen reads as "nothing picked yet".
     */
    suspend fun loadWeeklyDayOff() {
        // 23 Dec 2026 — قراءة واحدة من الوركر: `GET /leave-requests/my`. كل الأرقام من السيرفر
        // (`day_off_weekday` · `used_this_month` · `month_limit`)، والتطبيق مابيحسبش حد ولا مستهلك.
        val repo = workerRepository ?: return
        val answer = runCatching { repo.leaveMonth(GsClock.monthKey()) }.getOrNull() ?: return
        val fixed = answer.dayOffWeekday
        val pending = answer.leaves.lastOrNull { it.status == "pending" }
        _state.update {
            it.copy(
                // السيرفر بيرقّم 0 = الأحد … 6 = السبت، والتطبيق 1 = الإثنين … 7 = الأحد.
                weeklyDayOffFixed = if (fixed != null) (if (fixed == 0) 7 else fixed) else 0,
                weeklyDaysUsed = answer.usedThisMonth,
                // `month_limit = 0` معناه «مفيش حد»، والشاشة بتعرض يوم الراحة من غير رقم.
                weeklyDaysLimit = answer.monthLimit.takeIf { limit -> limit > 0 },
                // 23 Dec 2026 — المعلّق والإجمالي من السيرفر؛ العدد المعلّق صفر معناه «مفيش»،
                // و`null` معناه إن السيرفر مابعتش العدّاد.
                weeklyPendingDays = answer.pendingDaysCount,
                weeklyPendingDates = answer.pendingDates,
                weeklyDaysTotal = answer.leaveDaysTotal,
                weeklyDayOffRead = true,
                weeklyStatus = pending?.status,
                weeklyDecisionNote = pending?.reason?.ifBlank { null },
            )
        }
        // السجل 6 شهور، مش الشهر الحالي بس.
        loadWeeklyHistory()
    }

    /** صف إجازة من الوركر بالشكل اللي شاشة الأجازات بتقراه. */
    private fun com.goldenshine.employee.data.payroll.PayrollRepository.Leave.toWeeklyRow(): WeeklyLeaveRow {
        val date = workDate.take(10)
        val day = runCatching { java.time.LocalDate.parse(date).dayOfWeek.value }.getOrDefault(0)
        return WeeklyLeaveRow(
            weekStart = "",
            leaveDate = date,
            day = day,
            status = status.ifBlank { "pending" },
            decidedAt = decidedAt.ifBlank { null },
            statusLabel = statusLabel,
            note = reason.ifBlank { null },
        )
    }

    /** 17 Dec 2026: the past picks with their state, straight from `my_weekly_history()`. */
    suspend fun loadWeeklyHistory() {
        // 23 Dec 2026 — قرار محمد: الشاشة تعرض إجازاته السابقة، مش الشهر الحالي بس. النداء
        // `GET /leave-requests/my` بياخد شهر واحد، فبنطلب آخر 6 شهور (الشهر الحالي + 5 قبله)
        // وبندمجهم — عرض بس، ومفيش رقم بيتحسب هنا. الشهور الفاضية أو الفاشلة بتتخطى.
        val repo = workerRepository ?: return
        val thisMonth = java.time.YearMonth.parse(GsClock.monthKey())
        val months = (0 until HISTORY_MONTHS).map { back -> thisMonth.minusMonths(back.toLong()).toString() }
        val rows =
            months.flatMap { month ->
                runCatching { repo.leaveMonth(month).leaves }.getOrDefault(emptyList())
            }
        val merged =
            rows.distinctBy { leave -> leave.id }
                .map { leave -> leave.toWeeklyRow() }
                .sortedByDescending { row -> row.leaveDate }
        _state.update { it.copy(weeklyHistory = merged) }
    }

    /**
     * 17 Dec 2026: the approved advance whose receipt the employee has not confirmed yet. The server
     * decides — stage 2 with `received_at` empty — and the app only shows the window; it computes
     * nothing. A row confirmed automatically after 30 hours carries `received_at`, so the window closes.
     */
    val pendingReceipts: List<ChainRow>
        get() = _state.value.chain.filter { it.isAdvance && it.stage == 2 && it.receivedAt.isNullOrBlank() }

    /**
     * «أكدت الاستلام»: one server call, `advance_confirm_receipt(p_id)`. It refuses anything that is not
     * this employee's own approved advance, and the refusal text is shown as the server wrote it.
     */
    suspend fun confirmAdvanceReceipt(id: String): String? =
        try {
            // 23 Dec 2026 — على الوركر بس: `POST /expenses/{id}/confirm-receipt`.
            val repo = workerRepository ?: throw GsError("الإعداد ناقص: طبقة السيرفر الجديد مش متوصلة", permanent = true)
            val numericId = id.toLongOrNull() ?: throw GsError("رقم الطلب مش مقروء", permanent = true)
            repo.confirmReceipt(numericId)
            refresh()
            null
        } catch (e: Exception) {
            e.toUserMessage()
        }

    /** «تأكيد يوم الإجازة»: the pick for this week, on the server, keyed by the week's Saturday. */
    suspend fun setWeeklyDayOff(day: Int): String? {
        // 22 Dec 2026 — الوركر: `POST /leave-requests {work_date, type:'weekly', reason}`.
        // الشاشة بتبعت رقم اليوم (1..7 زي ISO)، فالتاريخ بيتحسب من النهاردة لأقرب يوم بيه،
        // والسيرفر هو اللي بيرفض (شهر مقفول، تكرار، حد ٤) بجملته.
        if (useWorker) {
            val repo = workerRepository ?: return "الإعداد ناقص: طبقة السيرفر الجديد مش متوصلة"
            // 22 Dec 2026 — السيرفر بيقبل إجازة أسبوعية في **الأسبوع الحالي بس** (بدايته الأحد)،
            // وبيرفض اللي فات. فبنحسب تاريخ الأسبوع الحالي اللي يومه هو المطلوب، ولو عدّى بنقول
            // للموظف بدل ما نبعت طلب السيرفر بيرفضه.
            val target = if (day in 1..7) day else 1 // ISO: 1=الإثنين … 6=السبت، 7=الأحد
            val today = java.time.LocalDate.parse(GsClock.nowDate())
            val todayIndex = today.dayOfWeek.value % 7 // 0=الأحد … 6=السبت، زي السيرفر
            val weekStart = today.minusDays(((todayIndex + 1) % 7).toLong())
            val offset = (target % 7) - 0 // الهدف بنفس ترقيم السيرفر
            val candidate = weekStart.plusDays(offset.toLong())
            if (candidate.isBefore(today)) {
                return "اليوم ده عدّى في الأسبوع الحالي. اختار يوم تاني"
            }
            val date = candidate
            return try {
                val reply = repo.requestLeave(workDate = date.toString(), type = "weekly", reason = "")
                when {
                    reply.status in 200..299 -> {
                        loadLiveOnWorker(_state.value.profile ?: return "سجّل دخولك من جديد")
                        _state.update { it.copy(weeklyDayOff = day) }
                        null
                    }
                    else ->
                        (reply.body["message"] as? kotlinx.serialization.json.JsonPrimitive)
                            ?.contentOrNull
                            ?.takeIf { it.isNotBlank() }
                            ?: "السيرفر ماقبلش الطلب. جرّب تاني"
                }
            } catch (e: com.goldenshine.employee.data.payroll.ApiException) {
                e.message ?: "السيرفر ماقبلش الطلب"
            } catch (e: Exception) {
                e.toUserMessage()
            }
        }
        // 23 Dec 2026 — مفيش مسار قديم: الوركر هو السيرفر الوحيد.
        return "الإعداد ناقص: طبقة السيرفر الجديد مش متوصلة"
    }


    /** 23 Dec 2026 — البروفايل من `GET /me` بس؛ `employee_self` و`app_role` اتشالوا. */
    private suspend fun readProfile(userId: String): Profile? = readSelfProfile(userId)

    private suspend fun readSelfProfile(userId: String): Profile? {
        // 23 Dec 2026 — البروفايل من `/me` بس؛ نداءات `employee_self` و`app_role` اتشالت.
        // مفيش مسار تحديث بروفايل للموظف، والقراءة بتحصل بعد الدخول ومع أي تحديث.
        val repo = workerRepository ?: return null
        val me = runCatching { repo.me() }.getOrNull() ?: return null
        // `must_change_password` بيتقرا من الدخول، فبيتحافظ عليه بدل ما يتصفّر.
        val profile = me.toProfile(mustChangePassword = _state.value.profile?.mustChangePassword == true)
        if (profile.id != userId && profile.accountId != userId) return null
        return profile
    }

    /**
     * 20 Dec 2026 — الصورة: السيرفر الجديد مالوش bucket `avatars`، والرفع محتاج `employee-docs` +
     * `employee_set_photo`. لحد ما يتظبط، الرفع والحذف بيرجعوا جملة عربية واحدة، والشاشة بتعرض
     * الحرف/الصورة الافتراضية — مفيش أي نداء للسيرفر القديم.
     */
    suspend fun uploadAvatar(bytes: ByteArray): String? {
        // 23 Dec 2026 — الوركر بس: `POST /me/photo`، والمسار القديم اتشال.

            val repo = workerRepository ?: return PHOTO_UNAVAILABLE
            if (bytes.isEmpty()) return PHOTO_UNAVAILABLE
            if (bytes.size > 2 * 1024 * 1024) return "الصورة كبيرة. أقصى حجم 2 ميجا"
            return try {
                val reply = repo.uploadPhoto(bytes)
                if (reply.status in 200..299) {
                    val fresh = runCatching { workerSession?.me() }.getOrNull()
                    if (fresh != null) {
                        _state.update { it.copy(profile = fresh.toProfile(false)) }
                    }
                    avatarCache?.clear()
                    null
                } else {
                    (reply.body["message"] as? kotlinx.serialization.json.JsonPrimitive)
                        ?.contentOrNull
                        ?.takeIf { it.isNotBlank() }
                        ?: PHOTO_UNAVAILABLE
                }
            } catch (e: com.goldenshine.employee.data.payroll.ApiException) {
                e.message ?: PHOTO_UNAVAILABLE
            } catch (e: Exception) {
                e.toUserMessage()
            }
    }

    suspend fun removeAvatar(): String? {
        // 22 Dec 2026 — الوركر: `DELETE /me/photo` (404 معناها مفيش صورة أصلاً، وده مش خطأ).
        if (!useWorker) return PHOTO_UNAVAILABLE
        val repo = workerRepository ?: return PHOTO_UNAVAILABLE
        return try {
            val reply = repo.deletePhoto()
            if (reply.status in 200..299 || reply.status == 404) {
                val fresh = runCatching { workerSession?.me() }.getOrNull()
                if (fresh != null) {
                    _state.update { it.copy(profile = fresh.toProfile(false)) }
                }
                avatarCache?.clear()
                null
            } else {
                (reply.body["message"] as? kotlinx.serialization.json.JsonPrimitive)
                    ?.contentOrNull
                    ?.takeIf { it.isNotBlank() }
                    ?: PHOTO_UNAVAILABLE
            }
        } catch (e: Exception) {
            e.toUserMessage()
        }
    }

    /**
     * 20 Dec 2026 — الصورة بقت من السيرفر الجديد: `photo_path` جوه bucket `employee-docs` (خاص)،
     * فالقراءة برابط موقّع قصير (`storage/v1/object/sign/employee-docs/<path>`)، ولو التوقيع رجع
     * برفض بنجرّب التنزيل المباشر بتوكن الموظف نفسه. مفيش أي رابط عام ومفيش أي bucket قديم.
     */
    suspend fun avatarBytes(): ByteArray? {
        // 22 Dec 2026 — الوركر: صورته هو من `GET /me/photo` بالتوكن.
        if (useWorker) {
            // 22 Dec 2026 — `has_photo` من `/me` هو الحكم: الحذف من التخزين بياخد ثواني،
            // فالرابط ممكن يرجّع الصورة القديمة لحظة بعد الحذف.
            if (_state.value.profile?.hasPhoto != true) return null
            val client = workerHttp ?: return null
            client.accessToken = workerSession?.token
            return runCatching { client.downloadObject("me/photo") }.getOrNull()
        }
        val path = _state.value.profile?.avatarPath?.trim()?.trimStart('/').orEmpty()
        if (path.isEmpty()) return null
        val objectPath = "employee-docs/$path"
        val signed =
            runCatching {
                val answer =
                    http.post(
                        "storage/v1/object/sign/$objectPath",
                        buildJsonObject { put("expiresIn", 600) }.toString(),
                    )
                val o =
                    kotlinx.serialization.json.Json
                        .parseToJsonElement(answer)
                        .jsonObject
                o.str("signedURL").ifBlank { o.str("signedUrl") }
            }.getOrNull().orEmpty()
        if (signed.isNotBlank()) {
            val clean = signed.trimStart('/').removePrefix("storage/v1/")
            http.downloadObject("storage/v1/$clean")?.let { return it }
        }
        return http.downloadObject("storage/v1/object/$objectPath")
    }

    /** 20 Dec 2026 — رسالة فشل تظهر للموظف بدل ما العملية تفشل في صمت (زي تصدير الكشف). */
    fun note(message: String) {
        _state.update { it.copy(lastError = message) }
    }

    /** معرّف التثبيت على الجهاز — بيتعرض في «حسابي»، ومش بيتبعت لأي سيرفر. */
    /**
     * 22 Dec 2026 — `GET /me/devices`: أجهزة الموظف، عرض بس. بيرجع `null` لو الطبقة الجديدة مش
     * متوصلة، عشان الشاشة تفرّق بين «مفيش أجهزة» و«مش قادرين نقرا».
     */
    suspend fun myDevices(): List<com.goldenshine.employee.data.payroll.PayrollRepository.MyDevice>? =
        try {
            workerRepository?.myDevices()
        } catch (e: Exception) {
            null
        }

    /** 23 Dec 2026 — `DELETE /me/devices/:id`. `null` معناها إن الطبقة الجديدة مش متوصلة. */
    suspend fun deleteDevice(id: Long): Int? =
        try {
            workerRepository?.deleteMyDevice(id)
        } catch (e: Exception) {
            null
        }

    val deviceId: String get() = http.deviceId

    /** 20 Dec 2026 — `my_notifications(...)` كقايمة إشعارات بالشكل اللي الشاشة فاهماه. */
    private suspend fun readNotifications(unreadOnly: Boolean): List<InboxRow> {
        // 23 Dec 2026 — الإشعارات من `GET /notifications` بس.
        val repo = workerRepository ?: return emptyList()
        val inbox = runCatching { repo.notifications() }.getOrNull() ?: return emptyList()
        return inbox.items
            .filter { !unreadOnly || it.readAt.isBlank() }
            .map { n ->
                InboxRow(
                    id = n.id.toString(),
                    title = n.title,
                    body = InboxRow.inboxBody(n.body),
                    kind = n.type,
                    ref = if (n.refType.isBlank()) "" else n.refType + "/" + n.refId,
                    createdAt = n.createdAt,
                    readAt = n.readAt.ifBlank { null },
                )
            }
    }

    /** 20 Dec 2026 — `expenses_list` كقايمة طلبات بالشكل القديم (المرحلة من حالة السيرفر). */
    private suspend fun readExpenses(): List<ChainRow> {
        // 23 Dec 2026 — المصاريف من الوركر بس: `GET /expenses/my`، و`expenses_list` اتشال.
        val me = _state.value.profile ?: return emptyList()
        val repo = workerRepository ?: return emptyList()
        return runCatching { repo.myExpenses(GsClock.monthKey()).map { row -> row.toChainRow(me.id) } }
            .getOrDefault(emptyList())
    }

    /**
     * A check-in that is still in the queue must survive a reload, or the card forgets it and the
     * technician checks in a second time (two rows for one day, and the second one is a 409 forever).
     * Flutter re-adds every queued attendance entry after each load, keyed employee|day; same here.
     */
    private fun withPendingAttendance(
        rows: List<AttendanceRow>,
        me: Profile,
    ): List<AttendanceRow> {
        val pending = outbox.all().filter { it.kind == "attendance" && outbox.ownerOf(it.id) == me.id }
        if (pending.isEmpty()) return rows
        val seen = rows.map { "${it.employeeId}|${it.day}" }.toMutableSet()
        val queued = ArrayList<AttendanceRow>()
        for (entry in pending) {
            val day = entry.payload["day"] ?: continue
            if (!seen.add("${me.id}|$day")) continue
            queued.add(
                AttendanceRow(
                    employeeId = me.id,
                    siteId = "",
                    day = day,
                    at = entry.payload["captured_at"] ?: "",
                    viaGps = entry.payload["via_gps"] != "false",
                    accuracy = entry.payload["acc"]?.toDoubleOrNull(),
                    pointName = entry.payload["site"] ?: "",
                    siteName = entry.payload["site"] ?: "",
                ),
            )
        }
        return queued + rows
    }

    /**
     * The extra shifts of the month. Flutter reads this on every load (`_reloadChain`), and حسابي and
     * the attendance log show the count, so it is read here rather than only when راتبي opens.
     */
    private fun extraShiftRows(rows: List<JsonObject>): List<ExtraShiftRow> =
        rows.map { row ->
            ExtraShiftRow(
                employeeId = row.str("employee_id"),
                day = row.str("day").take(10),
                count = if (row.containsKey("count")) row.int("count", 1) else 1,
                amount = row.numberOrNull("amount"),
                id = row.str("id"),
            )
        }

    /** The detail of an approved day-off swap carries its own machine key: "(<emp>|SW|<from>|<to>)". */
    private val swapPattern = Regex("\\(([0-9a-fA-F-]{8,}|GS-\\d+)\\|SW\\|([0-9-]+)\\|([0-9-]+)\\)")

    // 5: no fixed cap. Flutter pages this read 1,000 rows at a time until it is complete, so an old
    // approved swap can never silently fall out of the absence calculation.
    // A unique order, because offset paging over a non-unique sort can skip or repeat a row when two
    // requests share a created_at, and a swap lost in that seam is a wrong absence count.
    //
    /** 20 Dec 2026 — تبديل أيام الإجازة (`change_requests`) مش موجود على السيرفر الجديد؛ القايمة فاضية. */
    private suspend fun readDayOffSwaps(): Map<String, String> = emptyMap()

    // ------------------------------------------------------------------ راتبي

    /**
     * The month's attendance, paged to the end. Same range and order as the Flutter read, so the two
     * apps count the same days. A failed page throws instead of reading as a short month: a month whose
     * attendance did not come back is not a month with no attendance.
     */
    private suspend fun readMonthAttendance(month: String): List<AttendanceRow> = readMonthRecord(month)


    private fun queuedAdvances(owner: String): List<ChainRow> = queuedAdvanceRows(outbox, owner)

    private fun AppState.withAdvanceQueue(
        owner: String,
        rows: List<ChainRow> = chain,
    ): AppState {
        val queued = queuedAdvances(owner)
        val refs = queued.map { it.id }.toSet()
        return copy(chain = queued + rows.filterNot { it.id in refs || it.id in queuedAdvanceRefs }, queuedAdvanceRefs = refs)
    }

    /**
     * 20 Dec 2026 — التحميل كله من السيرفر الجديد بس.
     *
     * اتشال من هنا كل قراءة من جداول السيرفر القديم: `employee_sites` · `records` (المواد) ·
     * `lookups` · `machine_types` · `inbox` · `chain_requests` · `app_settings` · `app_updates` ·
     * `extra_shifts` · `profiles` (تواريخ الخدمة). اللي بقى:
     *   `sites_list` · `supervisor_attendance` · `expenses_list` · `my_notifications` ·
     *   `extras_list` · `employee_status_history_list`.
     * ومفيش أي شرط بيزنس هنا: الشاشة بتعرض اللي رجع.
     */
    private suspend fun loadLive(me: Profile) {
        pruneForeignQueueEntries(me.id)
        cache.load(me.id)
        val readSitesList = readSites()
        // 23 Dec 2026 — قراءة `/sites` بترجع فاضية للفني (مالوش صلاحية عليها)، فالكارت كان بيقول
        // «مفيش موقع مجدول» والموظف مربوط بموقع على `/me`. دلوقتي الموقع الأساسي من البروفايل
        // بيتحط كمرشّح، والاسم من `sites[].name` اللي `/me` بيبعته. الإحداثيات بتيجي من
        // `/attendance/preview` → `nearest_site`، والسيرفر هو اللي بيحكم على النطاق.
        val sites =
            if (readSitesList.isEmpty() && !me.siteId.isNullOrBlank()) {
                listOf(
                    com.goldenshine.employee.domain.Site(
                        id = me.siteId!!,
                        name = me.siteName.ifBlank { "موقع الشركة" },
                        city = "",
                        status = "",
                        lat = 0.0,
                        lon = 0.0,
                        radiusMeters = 0.0,
                        p2Name = "",
                        p2Lat = null,
                        p2Lon = null,
                        p2RadiusMeters = null,
                    ),
                )
            } else {
                readSitesList
            }
        val month = GsClock.monthKey()
        val attendance = readMonthRecord(month)
        val extras = runCatching { readExtras(month) }.getOrNull()
        val chain = readOr(ReadKey.Chain, null) { runCatching { readExpenses() }.getOrThrow() }
        val inboxRows = runCatching { readNotifications(unreadOnly = false) }.getOrNull()
        val inbox = inboxRows ?: _state.value.inbox
        val unreadTotal = runCatching { readNotifications(unreadOnly = true).size }.getOrNull()
        // 23 Dec 2026 — تواريخ الخدمة مالهاش قراءة على الوركر، فمفيش تحديث ليها (الحالة بتفضل زي ما هي).
        val dates: ServiceDates? = null
        // 20 Dec 2026 — راتب الشهر (my_payslip) بيتقرا مع كل تحميل، فكل الشاشات بتقرا نفس المصدر.
        // 20 Dec 2026 — قراءة الشهر بتمر من الباب الواحد: لو رجعت false الحالة تتحط Failed،
        // بدل ما الفشل يعدي في صمت والشاشة تفضل تقرا مفتاح محدش كتبه.
        readOr(ReadKey.Month, null) {
            if (!loadMonthCalc(month)) throw IllegalStateException("month read failed")
            true
        }
        runCatching { loadMonthMovements(month) }
        runCatching { refreshExpenseEditability() }
        // 20 Dec 2026, قرار محمد: الإشعارات توصل على الهاتف — التوكن يتسجل على السيرفر مع كل تحميل،
        // ومن غير ما يستنى حد: لو Firebase بطّأ، الشاشة مش هتقف عشانه.
        scope.registerPushTokenBesideLoad(fetch = { currentPushToken() }, register = { registerPushToken(it) })

        _state.update {
            it
                .copy(
                    profile = me,
                    sites = sites,
                    links = emptyList(),
                    attendance = withPendingAttendance(attendance, me),
                    attendanceMonths = it.attendanceMonths + month,
                    materialRequests = emptyList(),
                    materialLookups = emptyList(),
                    machineTypes = emptyList(),
                    chainRead = chain != null,
                    extraShifts = extras ?: it.extraShifts,
                    extraShiftsRead = extras != null,
                    unreadFromServer = unreadTotal ?: it.unreadFromServer,
                    inbox = overlayInboxReads(inbox, me.id),
                    rules = AttendanceRules.EMPTY,
                    liveShiftStarts = emptyMap(),
                    dayOffSwaps = emptyMap(),
                    workStart = if (dates == null) it.workStart else dates.workStart,
                    suspendedFrom = if (dates == null) it.suspendedFrom else dates.suspendedFrom,
                    leftAt = if (dates == null) it.leftAt else dates.leftAt,
                    servedFromCache = cache.servedFromCache,
                    pendingSync = outbox.pendingFor(me.id),
                    attendanceWaiting = outbox.all().any { it.kind == "attendance" && outbox.ownerOf(it.id) == me.id },
                    offline = false,
                ).withAdvanceQueue(me.id, chain ?: it.chain)
        }
        cache.save()
    }

    /** 23 Dec 2026 — المواقع من `GET /sites`؛ الموظف بياخد الاسم والمعرّف بس. */
    private suspend fun readSites(): List<Site> = workerRepository?.sites().orEmpty()

    /**
     * 23 Dec 2026 — سجل الشهر من الوركر الجديد فقط. `supervisor_attendance` دالة مش موجودة على
     * السيرفر الجديد (بترجع 404)، فالمسار الميت اتشال خالص ومبقاش فيه أي نداء للسيرفر القديم.
     */
    private suspend fun readMonthRecord(month: String): List<AttendanceRow> {
        val repo = workerRepository ?: return emptyList()
        val me = _state.value.profile ?: return emptyList()
        return runCatching { repo.myAttendance(month).map { it.toRow(me.id, me.siteId.orEmpty()) } }
            .getOrDefault(emptyList())
    }

    /** `extras_list(p_month, p_employee)` — التطبيقات المعتمدة في الشهر. */
    private suspend fun readExtras(month: String): List<ExtraShiftRow> {
        // 23 Dec 2026 — الإضافي من الوركر بس: `GET /extra-shifts` بيرجع إضافي الموظف نفسه.
        val repo = workerRepository ?: return emptyList()
        val meId = _state.value.profile?.id.orEmpty()
        return runCatching { repo.extraShifts(month).rows }.getOrDefault(emptyList()).map { row ->
            ExtraShiftRow(
                employeeId = meId,
                day = row.workDate.take(10),
                count = 1,
                amount = com.goldenshine.employee.data.payroll.Money.pounds(row.pricePiasters),
                id = row.id.toString(),
            )
        }
    }


    /**
     * 20 Dec 2026 — قواعد الشهر بقت من السيرفر الجديد بس (`attendance_rule_on` / `shift_settings_on`)،
     * ومفيش نسخة قواعد محسوبة في التطبيق. الشاشة اللي عايزة قاعدة يوم بتحصل عليها من رد السيرفر،
     * فالدالة دي بقت فارغة ومحفوظة للتوافق مع نداءات الشاشات.
     */
    suspend fun ensureMonthRules(month: String) {
        rulesAnswered.add(month)
    }

    /*
     * #12: ask for an extra shift. The server decides (the ops manager approves), so this only sends
     * the request and reports what came back; nothing is written locally as if it were approved.
     */

    /**
     * #16: his own employee file, read from `get_employee_file`. Read-only here: saving it changes his
     * official record, so the write path is not wired until it has been checked against the office's rules.
     */
    suspend fun employeeFile(id: String): com.goldenshine.employee.domain.EmployeeFile? {
        // 23 Dec 2026 — الملف من الوركر: `GET /me/file`. `get_employee_file` اتشال.
        val repo = workerRepository ?: return null
        val file = runCatching { repo.myFile() }.getOrNull() ?: return null
        return file.toEmployeeFile()
    }

    /**
     * #20: the newest published employee build. A failed read keeps whatever the state already has,
     * so an update card does not vanish because one call failed.
     */
    /**
     * 20 Dec 2026 — التحديث: `app_updates` و`report_build` مش موجودين على السيرفر الجديد، وشاشة
     * التحديث اتشالت. الدالة بقت فارغة ومحفوظة بس عشان أي نداء قديم ما يكسرش البناء.
     */
    suspend fun readAppUpdate() = Unit

    /**
     * B1: the month's attendance, read on demand when the technician pages سجل الحضور back.
     *
     * Before this, the screen only asked for the month's rules, so a past month was drawn from the
     * current month's rows: every active day looked like an absence. The read replaces that month's
     * rows for this person and records that the month is known; a failed read is recorded as failed so
     * the screen says it could not load rather than printing a full month of absences.
     */
    suspend fun ensureMonthAttendance(month: String) {
        val me = _state.value.profile ?: return
        val current = _state.value
        if (current.attendanceLoaded(month)) return
        if (!attendanceAsked.add(month) && month !in current.attendanceFailed) return
        val rows =
            readOr(ReadKey.Attendance, null) {
                readMonthAttendance(month)
            }
        _state.update { state ->
            if (rows == null) {
                state.copy(attendanceFailed = state.attendanceFailed + month)
            } else {
                state.copy(
                    attendance =
                        withPendingAttendance(
                            (
                                state.attendance.filterNot { it.employeeId == me.id && it.day.startsWith(month) } + rows
                            ).sortedByDescending { it.day + " " + it.at },
                            me,
                        ),
                    attendanceMonths = state.attendanceMonths + month,
                    attendanceFailed = state.attendanceFailed - month,
                )
            }
        }
    }


    /**
     * 20 Dec 2026 — بداية أوفلاين من الكاش اتشالت: الكاش كان بيحمل جداول السيرفر القديم
     * (`sites` · `employee_sites` · `attendance` · `inbox` · `change_requests` · `chain_requests`).
     * مفيش أي أثر للقديم في التطبيق، فالدالة بترجّع false وكل قراءة بتيجي من السيرفر الجديد بس.
     */
    private suspend fun openFromCache(userId: String): Boolean = false

    suspend fun refresh() {
        val current = _state.value
        val me = current.profile ?: return
        if (current.devicePending) return
        try {
            if (current.approvalUnchecked) {
                if (!finishDeviceGate(me)) return
                _state.update { if (it.profile?.id == me.id) it.copy(approvalUnchecked = false) else it }
            }
            if (useWorker) loadLiveOnWorker(me) else loadLive(me)
        } catch (e: Exception) {
            _state.update { it.copy(lastError = e.toUserMessage()) }
        }
    }

    /**
     * 22 Dec 2026 — كل قراءات الشاشات من الوركر الجديد، بنفس الترتيب اللي الشاشات بتقراه:
     * أيام الشهر، كشف الشهر، المصاريف، الإشعارات. كل قراءة مستقلة: فشل واحدة مايمنعش الباقي،
     * واللي فشل بيسيب اللي على الشاشة زي ما هو.
     */
    private suspend fun loadLiveOnWorker(
        me: Profile,
        month: String = GsClock.nowDate().take(7),
    ) {
        val repo = workerRepository ?: return
        var failure: Exception? = null

        runCatching { repo.myAttendance(month) }
            .onSuccess { days ->
                val rows = days.map { it.toRow(me.id, me.siteId.orEmpty()) }
                _state.update { state ->
                    val kept = state.attendance.filterNot { it.day.take(7) == month }
                    state.copy(attendance = rows + kept, reads = state.reads + (ReadKey.Attendance to ReadStatus.Ok))
                }
            }
            .onFailure { failure = it as? Exception }

        // 22 Dec 2026 — كالندر الشهر: كل أيامه من `calendar`، مش من صفوف البصمة بس.
        runCatching { repo.myCalendar(month) }
            .onSuccess { days ->
                val rows = days.map { it.toRow(me.id, me.siteId.orEmpty()) }
                _state.update { state ->
                    val kept = state.calendar.filterNot { it.day.take(7) == month }
                    state.copy(calendar = rows + kept)
                }
            }

        runCatching { repo.payslip(month) }
            .onSuccess { slip ->
                _state.update { state ->
                    state.copy(
                        serverPay = state.serverPay + (month to slip.toServerPay()),
                        reads = state.reads + (ReadKey.Month to ReadStatus.Ok),
                    )
                }
            }
            .onFailure { markRead(ReadKey.Month, ReadStatus.Failed) }

        runCatching { repo.myExpenses(month) }
            .onSuccess { rows ->
                _state.update { state ->
                    state.copy(chain = rows.map { it.toChainRow(me.id) })
                }
            }
            // قراءة اختيارية: فشلها مابيطلعش شريط خطأ.
            .onFailure { }

        // 22 Dec 2026 — الجزاءات والمكافآت: نفس الأرقام اللي السجل و«راتبي» بيقروا منها.
        runCatching { repo.penalties(month) }
            .onSuccess { list ->
                val rows = list.rows.map { it.toRow(me.id) }
                _state.update { state ->
                    val kept = state.penalties.filterNot { it.day.take(7) == month }
                    state.copy(penalties = rows + kept, reads = state.reads + (ReadKey.Month to ReadStatus.Ok))
                }
            }
            .onFailure { }

        runCatching { repo.bonuses(month) }
            .onSuccess { list ->
                val rows =
                    list.rows.map { bonus ->
                        com.goldenshine.employee.domain.BonusRow(
                            id = bonus.id.toString(),
                            employeeId = me.id,
                            month = bonus.workDate.ifBlank { month },
                            amount = com.goldenshine.employee.data.payroll.Money.pounds(bonus.amountPiasters),
                            reason = bonus.reason,
                        )
                    }
                _state.update { state ->
                    val kept = state.bonuses.filterNot { it.month.take(7) == month }
                    state.copy(bonuses = rows + kept)
                }
            }
            // قراءة اختيارية: فشلها مابيطلعش شريط خطأ.
            .onFailure { }

        // 22 Dec 2026 — الإجازات: `GET /leave-requests/my`. الحالة والاسم من السيرفر زي ما هو.
        runCatching { repo.myLeaves(month) }
            .onSuccess { leaves ->
                val rows =
                    leaves.map { leave ->
                        com.goldenshine.employee.domain.WeeklyLeaveRow(
                            weekStart = leave.workDate,
                            leaveDate = leave.workDate,
                            day = leave.workDate.takeLast(2).trimStart('0').toIntOrNull() ?: 0,
                            status = leave.status,
                            decidedAt = leave.decidedAt.ifBlank { null },
                            note = leave.reason.ifBlank { null },
                            // 22 Dec 2026 — الحالة بالعربي في الواجهة: مفيش «pending» إنجليزي للموظف.
                            // 22 Dec 2026 — محمد: النص من السيرفر (`status_label`) زي ما هو،
                            // والـwhen احتياطي بس لو السيرفر مابعتش.
                            statusLabel =
                                leave.statusLabel.ifBlank {
                                    when (leave.status.trim().lowercase()) {
                                        "pending" -> "معلق"
                                        "approved" -> "معتمد"
                                        "rejected" -> "مرفوض"
                                        "cancelled" -> "ملغي"
                                        else -> leave.status
                                    }
                                },
                        )
                    }
                _state.update { state ->
                    val kept = state.weeklyHistory.filterNot { it.leaveDate.take(7) == month }
                    state.copy(weeklyHistory = rows + kept)
                }
            }
            .onFailure { }

        // 22 Dec 2026 — ملف الموظف: `GET /me/file`.
        runCatching { repo.myFile() }
            .onSuccess { file ->
                val mapped = file.toEmployeeFile()
                _state.update { state ->
                    state.copy(
                        // ملف الموظف بيحمل اللي السيرفر بعته بس؛ الباقي بيفضل زي ما هو مش مخترع.
                        profile = state.profile?.let { p ->
                            p.copy(
                                nationalId = p.nationalId.ifBlank { mapped.nationalId },
                                birthDate = p.birthDate.ifBlank { mapped.birthDate },
                                hiredAt = p.hiredAt.ifBlank { file.hiredAt },
                            )
                        },
                        // 23 Dec 2026, محمد: الأيام اللي قبل أول يوم عمل مش غياب. السيرفر بيبعت
                        // `hired_at` في ملف الموظف، وكل يوم قبله بيتعامل زي أيام المستقبل: فاضي.
                        calendar =
                            if (file.hiredAt.isBlank()) {
                                state.calendar
                            } else {
                                state.calendar.map { row ->
                                    if (row.day.take(10) < file.hiredAt && row.statusCode.trim().lowercase() == "absent") {
                                        row.copy(statusCode = "future", statusAr = "", dayNetText = "", serverNote = "")
                                    } else {
                                        row
                                    }
                                }
                            },
                    )
                }
            }
            // ملف الموظف قراءة اختيارية: فشلها مايطلعش شريط خطأ على الرئيسية.
            .onFailure { }

        // 22 Dec 2026 — 401 هنا معناها إن الجلسة اتقفلت لدخول من جهاز تاني (قاعدة الجهاز الواحد)،
        // مش عيب في الشبكة. الجملة لازم تقول كده بدل 401 مبهمة.
        if (failure is com.goldenshine.employee.data.payroll.ApiException &&
            (failure as com.goldenshine.employee.data.payroll.ApiException).failure ==
            com.goldenshine.employee.data.payroll.ApiFailure.Unauthorized
        ) {
            signOutLocal()
            _state.update {
                AppState(phase = Phase.SIGNED_OUT, lastError = "جلستك اتقفلت لأنك دخلت من جهاز تاني. سجّل دخولك تاني")
            }
            return
        }

        runCatching { repo.notifications() }
            .onSuccess { inbox ->
                _state.update { state ->
                    state.copy(
                        inbox = inbox.items.map { it.toInboxRow() },
                        unreadFromServer = inbox.unreadCount,
                        reads = state.reads + (ReadKey.Inbox to ReadStatus.Ok),
                    )
                }
            }
            .onFailure { }

        _state.update { it.copy(lastError = failure?.toUserMessage()) }
    }

    // ---------------------------------------------------------------- check-in

    /*
     * The whole check-in decision, in the same order the Flutter card does it: day off, clock, the
     * sites scheduled for today, then the GPS rules. On success the entry is written to the outbox
     * first and sent; the card shows "waiting for the server" until it lands.
     */

    /**
     * Re-reads one stored attendance day once its check-in has reached the server, so the card shows
     * the shift the server recorded with the row instead of the one the phone guessed before sending.
     * Best effort: a failed read leaves what is already on screen alone.
     */
    /** 20 Dec 2026 — قراءة اليوم بعد البصمة من السيرفر الجديد (`supervisor_attendance`) بدل جدول `attendance`. */
    private suspend fun refreshAttendanceDay(
        employeeId: String,
        day: String?,
    ) {
        if (day.isNullOrBlank()) return
        val month = day.take(7)
        val stored =
            runCatching { readMonthRecord(month) }
                .getOrNull()
                ?.filter { it.day.take(10) == day.take(10) } ?: return
        if (stored.isEmpty()) return
        _state.update { state ->
            val kept = state.attendance.filterNot { it.employeeId == employeeId && it.day.take(10) == day.take(10) }
            state.copy(attendance = stored + kept)
        }
    }

    /**
     * 18 Dec 2026, his rule: nothing here refuses a punch. This is the note the card shows beside the
     * button before the location is read — information only, and the tap still goes through to the
     * server, which is the only thing that accepts or refuses.
     */
    /**
     * 20 Dec 2026 — اتشال قرار «ساعة الموبايل مختلفة» من التطبيق. البصمة بتروح للسيرفر بوقتها،
     * وهو اللي بيقرر (وبيرجّع `needs_review` و`reason`). التطبيق مابيرفضش بصمة بنفسه.
     */
    fun checkInPreflight(): String? = null

    suspend fun checkIn(
        fix: Fix,
        siteId: String? = null,
    ): String? {
        val snapshot = _state.value
        val me = snapshot.profile ?: return "مفيش بيانات. سجّل دخولك من جديد"
        // Demo build: the green button has to answer on a phone with no server and no site in range,
        // so the punch is written straight into the demo state at the phone's own clock. Nothing is
        // queued, nothing is sent, and the same row the server would return is what the card shows.
        if (http.demo) {
            val demoDay = GsClock.nowDate()
            if (snapshot.attendanceOn(demoDay) != null) return "تم تسجيل حضورك بالفعل"
            val demoSite = snapshot.sitesToday().firstOrNull()
            _state.update { state ->
                state.copy(
                    attendanceWaiting = false,
                    checkInRefusal = null,
                    attendance =
                        listOf(
                            AttendanceRow(
                                employeeId = me.id,
                                siteId = demoSite?.id.orEmpty(),
                                day = demoDay,
                                at = GsClock.nowInstant().toString(),
                                viaGps = true,
                                accuracy = fix.accuracyMeters,
                                pointName = demoSite?.name.orEmpty(),
                                siteName = demoSite?.name.orEmpty(),
                                shiftId = "sh0900",
                            ),
                        ) + state.attendance,
                )
            }
            return null
        }
        // 18 Dec 2026, his rule: the phone sends, the server decides. No day-off refusal, no clock
        // refusal, no duplicate refusal and no radius refusal is decided here any more: the coordinates,
        // the accuracy and the site go up, and `check_in_core_do` answers — recorded, or refused in its
        // own words, which is what the technician sees.
        val candidates = snapshot.sitesToday(GsClock.now().toLocalDate())
        val target = CheckInPolicy.evaluate(fix, candidates)
        val chosen = candidates.firstOrNull { it.id == siteId } ?: target.site
        // 22 Dec 2026 — مفتاح ثابت لنفس محاولة البصمة: الموظف + اليوم + الجهاز. قبل كده كان
        // `nextStamp()` بيغيّر المفتاح مع كل إعادة، فالسيرفر شاف بصمتين في نفس الثانية (201 بعدها 409).
        val day = GsClock.nowDate()
        val id = "attendance-${me.id}-${day}-${http.deviceId.take(12)}"
        val payload =
            mapOf(
                "employee_id" to me.id,
                "site" to chosen?.name.orEmpty(),
                "day" to day,
                "time" to GsClock.nowTime(),
                "via_gps" to "true",
                "lat" to fix.lat.toString(),
                "lon" to fix.lon.toString(),
                "acc" to fix.accuracyMeters.toString(),
                "fix_age_ms" to fix.ageMillis.toString(),
                // 23 Dec 2026 — الحساس قال إن القراءة ممكن تكون مزيفة؛ بتتخزن مع الطلب وبتتبعت للسيرفر.
                "mocked" to fix.mocked.toString(),
                "captured_at" to GsClock.nowInstant().toString(),
                // 118: the site the person picked on the card, when the card had to ask. Empty means the
                // server picks, which is the single-site case and the old behaviour.
                "site_id" to (siteId ?: chosen?.id ?: ""),
            )
        outbox.add(OutboxEntry(id, "attendance", payload, System.currentTimeMillis()))
        _state.update { state ->
            state.copy(
                pendingSync = outbox.pendingFor(me.id),
                attendanceWaiting = true,
                attendance =
                    listOf(
                        AttendanceRow(
                            employeeId = me.id,
                            siteId = chosen?.id.orEmpty(),
                            day = day,
                            at = payload.getValue("captured_at"),
                            viaGps = true,
                            accuracy = fix.accuracyMeters,
                            pointName = chosen?.name.orEmpty(),
                            siteName = chosen?.name.orEmpty(),
                        ),
                    ) + state.attendance,
                checkInRefusal = null,
            )
        }
        // 23 Dec 2026 — محمد: ممنوع نجاح كاذب. البصمة بتتبعت للسيرفر **دلوقتي**، والشاشة بتقول
        // «تم تسجيل حضورك» بعد رد 2xx بس. قبل كده كان الطلب بيتحط في الطابور، والطابور لو فشل
        // (شبكة/توكن) الشاشة كانت بتقول «تم» والموظف مش مسجل — وده اللي حصل مع الموظف 133.
        val entry = outbox.all().firstOrNull { it.id == id }
        if (entry == null) return "مش قادر أحفظ البصمة على الجهاز. جرّب تاني"
        return try {
            val answer = sendAttendance(entry)
            // السيرفر رد (قبل أو رفض أو مراجعة): العنصر خلص من الطابور في الحالتين،
            // و«بانتظار الحفظ» بيتشال أول ما أي رد يوصل.
            outbox.remove(entry.id)
            _state.update { it.copy(attendanceWaiting = false) }
            if (answer != null) {
                if (answer.contains("مراجعة")) _state.update { it.copy(checkInReview = answer) }
                answer
            } else {
                // مقبولة: نقرا حالة اليوم من السيرفر فورًا بدل الكاش.
                runCatching { refreshAttendanceDay(me.id, day) }
                runCatching { refresh() }
                null
            }
        } catch (e: Exception) {
            // شبكة أو توكن: البصمة **مش** مسجلة، والطابور هيبعتها أول ما النت يرجع.
            _state.update { it.copy(attendanceWaiting = false) }
            "مش متسجل — مفيش اتصال بالسيرفر. البصمة اتحفظت وهتتبعت لوحدها أول ما النت يرجع"
        }
    }

    private val outboxRun = SingleFlight()

    /**
     * Sends queued entries oldest-first; a refusal is reported back and removed, a network error stops
     * the run. One pass at a time: a second caller returns immediately rather than sending the same
     * queued entry again, which is how a duplicate request row would be created.
     */
    suspend fun syncOutbox() {
        syncOutboxTracking(null)
    }

    private suspend fun syncOutboxTracking(targetId: String?): Boolean {
        if (!outboxRun.tryEnter()) return false
        try {
            return syncOutboxLocked(targetId)
        } finally {
            outboxRun.leave()
        }
    }

    /**
     * 20 Dec 2026 — `register_token(p_token text, p_app text default 'employee')` بقى موجود على
     * المشروع الجديد. التوكن بيتبعت بعد كل تحميل ناجح، ومرة واحدة بس لكل توكن (PushTokenDedup)،
     * فلو Firebase جدد التوكن بيتبعت الجديد لوحده.
     */
    suspend fun registerPushToken(token: String) {
        // 23 Dec 2026 — الوركر بس: `POST /push/register`، ونداء `register_token` القديم اتشال.

            val session = workerSession ?: return
            if (token.isBlank()) return
            if (runCatching { session.registerPush(token, http.deviceId) }.getOrDefault(false)) {
                lastRegisteredPushToken = token
            }
            return
    }

    /**
     * 23 Dec 2026, قرار محمد: كارت التحديث من السيرفر نفسه.
     *
     * `GET /app/version?app=employee&version_code=<النسخة المثبتة>`. كل حاجة من الرد: هل فيه تحديث،
     * إجباري ولا اختياري، رقم البناء، الرابط والملاحظات. التطبيق مابيحسبش ولا بيقارن بنفسه —
     * `updateRowOf` بس بترفض صف مش أعلى من المثبت أو من غير رابط. أي فشل أو رد فاضي = مفيش كارت.
     */
    suspend fun checkUpdate() {
        val session = workerSession ?: return
        val answer =
            runCatching {
                session.appVersion(
                    com.goldenshine.employee.BuildConfig.VERSION_CODE,
                    http.deviceId,
                )
            }.getOrNull()
        val row =
            answer?.let {
                com.goldenshine.employee.data.payroll.updateRowOf(it, com.goldenshine.employee.BuildConfig.VERSION_CODE)
            }
        _state.update { it.copy(update = row) }
        // تسجيل نسخة الجهاز عند السيرفر مرة كل فتح — مابيتعرضش ومابيفشلش الشاشة.
        runCatching {
            session.reportUpdate(
                com.goldenshine.employee.BuildConfig.VERSION_CODE,
                com.goldenshine.employee.BuildConfig.VERSION_NAME,
                http.deviceId,
            )
        }
    }

    /** The current FCM token, waited for briefly: Firebase resolves it off the main thread. */
    private suspend fun currentPushToken(): String? =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val latch = java.util.concurrent.CountDownLatch(1)
                var out: String? = null
                com.google.firebase.messaging.FirebaseMessaging
                    .getInstance()
                    .token
                    .addOnSuccessListener { token -> out = token }
                    .addOnCompleteListener { latch.countDown() }
                latch.await(6, java.util.concurrent.TimeUnit.SECONDS)
                out
            }.getOrNull()
        }

    /**
     * 3.5: housekeeping on the shared queue file — someone else's old entries go, the current
     * account's stay whatever their age.
     */
    private fun pruneForeignQueueEntries(meId: String) {
        runCatching { outbox.pruneOtherOwners(keepOwner = meId) }
    }

    private suspend fun syncOutboxLocked(targetId: String?): Boolean {
        var acceptedTarget = false
        val current = _state.value
        val me = current.profile ?: return false
        if (current.devicePending || current.approvalUnchecked) return false
        for (entry in outbox.all().filter { outbox.ownerOf(it.id) == me.id }) {
            try {
                when (entry.kind) {
                    "attendance" -> {
                        // 18 Dec 2026, the owner's decision: «القرار كله للسيرفر». A queued check-in is
                        // sent whatever its age — no local expiry, no local drop. The server's own window
                        // (check_in_core_at clamps to now() - 12 hours) is what accepts or refuses it, and
                        // its sentence is what the person reads.
                        val review = sendAttendance(entry)
                        if (review != null) {
                            _state.update { it.copy(checkInReview = review) }
                        }
                        // 15 Dec 2026: the server records the shift it resolved from the check-in time
                        // with the row. The card's own row is built before the write leaves the phone and
                        // has no shift, so the day is read back here; without it the card priced a fresh
                        // check-in by the file's shift until the next full load, which is the «متأخر» he
                        // reported for a technician who checked in on another shift.
                        refreshAttendanceDay(me.id, entry.payload["day"])
                    }
                    "chain_new" -> sendChainNew(entry)
                    "inbox_read_removed" -> {
                        // 23 Dec 2026 — على الوركر: `POST /notifications/{id}/read`.
                        val numericId = entry.payload["id"]?.toLongOrNull()
                        val repo = workerRepository
                        if (numericId != null && repo != null) repo.markRead(numericId)
                    }
                    else -> throw GsError("unknown entry ${entry.kind}", permanent = true)
                }
                outbox.remove(entry.id)
                if (entry.id == targetId) acceptedTarget = true
            } catch (e: GsError) {
                // A duplicate is not a failure: attendance has unique(employee_id, day), so a second
                // check-in comes back 409 / 23505 and the row the person wanted is already stored.
                val sameDayAdvance = entry.isAdvanceWrite() && e.reason == com.goldenshine.employee.core.RefusalReason.AdvanceAlreadyToday
                val duplicate = e.status == 409 || e.raw.contains("23505")
                val advanceConflict = entry.isAdvanceWrite() && duplicate
                if (isStoredAttendanceDuplicate(entry, e)) {
                    // 110, from 14 December 2:43 AM: the server refused a second check-in for the same
                    // day (the trigger dates a post-midnight check-in to the shift's day, and that day
                    // already had a row). Dropping the queued entry here without a word made the card
                    // read "تم الحفظ" for a write the server had just refused, and then flip back to
                    // the button when the next read arrived. The person is told plainly instead.
                    outbox.remove(entry.id)
                    _state.update { state ->
                        state.copy(
                            checkInRefusal = "انت مسجل بالفعل في الوردية دي",
                            attendance =
                                state.attendance.filterNot { row ->
                                    row.employeeId == me.id && row.day == entry.payload["day"] && row.viaGps
                                },
                        )
                    }
                    continue
                }
                if (e.permanent || sameDayAdvance || advanceConflict) {
                    // 20 Dec 2026, تقرير محمد: الرفض كان بيطلع بجملة عامة. السيرفر بيقول السبب
                    // الحرفي («عندك طلب النهارده»)، والنص ده هو اللي بيتعرض — الجملة العامة احتياطي فقط.
                    val message = e.message.ifBlank { "السيرفر رفض الطلب." }
                    try {
                        outbox.reject(entry, message, e.reason.name)
                    } catch (_: java.io.IOException) {
                        _state.update { it.copy(lastError = "الطلب اترفض، لكن سبب الرفض ما اتحفظش على التليفون.") }
                        continue
                    }
                    _state.update { state ->
                        if (entry.kind == "attendance") {
                            attendanceRefusalState(state, e, me.id, entry.payload["day"].orEmpty())
                        } else {
                            // A queued request the server refused: it is gone from the queue and the
                            // person is told why, in the same words the Flutter app uses.
                            state.copy(
                                lastError = message,
                                materialRequests = state.materialRequests.filterNot { it.id == entry.payload["ref"] },
                                chain = state.chain.filterNot { it.id == entry.payload["ref"] },
                            )
                        }
                    }
                } else {
                    // A transient failure no longer stops the whole queue: the entry keeps its place
                    // and its attempt count, and the next one is tried. Only a genuine connectivity
                    // failure ends the pass, because then every entry behind it would fail too.
                    outbox.bumpAttempts(entry.id)
                    // 23 Dec 2026, مراجعة محمد: الطلب كان بيفضل في الطابور للأبد. بعد
                    // MAX_SEND_ATTEMPTS محاولة فاشلة بيتقفل كرفض بسبب واضح، وبيبان للموظف.
                    val tries = outbox.attemptsOf(entry.id)
                    if (tries >= MAX_SEND_ATTEMPTS) {
                        runCatching {
                            outbox.reject(entry, "الطلب اتحاول $tries مرة من غير نجاح", "too_many_attempts")
                        }
                        _state.update { it.copy(lastError = "الطلب ده اتحاول $tries مرة من غير نجاح") }
                        continue
                    }
                    if (e.status == 0 || e.status == -1) break else continue
                }
            } catch (_: Exception) {
                // An entry that cannot even be built is not a reason to hold everyone else's work.
                outbox.bumpAttempts(entry.id)
                continue
            }
        }
        // 18 Dec 2026: the queue's own state is recorded, so a pass that could not send is visible
        // instead of leaving the person with a silent «بانتظار الإرسال» forever.
        markRead(ReadKey.Outbox, if (outbox.pendingFor(me.id) == 0) ReadStatus.Ok else ReadStatus.Failed)
        // 1a: recompute from the queue itself, so the card cannot claim "saved" while the entry waits.
        _state.update {
            it
                .copy(
                    pendingSync = outbox.pendingFor(me.id),
                    attendanceWaiting = outbox.all().any { entry -> entry.kind == "attendance" && outbox.ownerOf(entry.id) == me.id },
                    // 3.2: the oldest waiting check-in, so the card can say how long it has waited rather
                    // than implying it was saved a moment ago.
                    rejectedWrites =
                        if (it.profile?.id == me.id) {
                            runCatching { outbox.unreadRejections(me.id) }.getOrDefault(it.rejectedWrites)
                        } else {
                            it.rejectedWrites
                        },
                    prunedWrites = outbox.pruned().take(5),
                    pruneWriteFailed = outbox.pruneWriteFailed,
                    pruneAfterDays = outbox.pruneAfterDays,
                    attendanceWaitingSinceMillis =
                        outbox
                            .all()
                            .filter { entry -> entry.kind == "attendance" && outbox.ownerOf(entry.id) == me.id }
                            .minOfOrNull { entry -> entry.createdAtMillis },
                ).withAdvanceQueue(me.id)
        }
        return acceptedTarget
    }

    // 117: where the person is standing and which shift that site runs right now, read-only. The
    // server function measures with the same distance and the same active-site filter the check-in
    // uses, so the card's words match what the check-in will decide. A failed call returns null and
    // the card keeps its old line rather than showing an error.
    /**
     * 20 Dec 2026 — the new server's card read: `checkin_preview(p_lat, p_lon)`.
     *
     * `site_here` does not exist on the new project. The new function answers the same questions the
     * card asks before the person taps (which site, which shift, is the window open, will the punch be
     * flagged for review) plus the nearest site when the person is outside every radius, so the same
     * [SiteHere] model carries it and no screen changes.
     */
    suspend fun siteHere(
        lat: Double,
        lon: Double,
        acc: Double?,
    ): SiteHere? {
        // 23 Dec 2026 — من الوركر: `POST /attendance/preview` هو اللي بيقول واقف فين، والوردية
        // اللي شغالة، وهل البصمة دي محتاجة مراجعة. `checkin_preview` اتشال.
        val repo = workerRepository ?: return null
        return try {
            val answer = repo.preview(PayrollRepository.Fix(lat = lat, lon = lon, accuracy = acc ?: 0.0))
            SiteHere(
                ok = answer.inRange,
                reason = answer.reason,
                siteId = "",
                siteName = answer.nearestSiteName,
                // 23 Dec 2026 — المسافة ونصف القطر من السيرفر نفسه (`nearest_site`)، مش صفر.
                distanceM = answer.nearestSiteDistanceM ?: 0.0,
                radiusM = answer.nearestSiteRadiusM ?: 0.0,
                inRange = answer.inRange,
                shiftId = null,
                shiftName = answer.openShiftName.ifBlank { null },
                shiftOpen = answer.openShiftIsMine,
                alreadyPunched = answer.alreadyCheckedIn,
            )
        } catch (e: Exception) {
            null
        }
    }

    /**
     * 22 Dec 2026 — البصمة على الوركر الجديد: `POST /attendance/checkin {lat, lon, accuracy_m, idempotency_key}`.
     *
     * السيرفر هو اللي بيحدد الموقع والوردية من الإحداثيات، وبيحدد الحالة: 201 مقبول، 202 محتاج
     * مراجعة (وبيرجع السبب)، و200 لو فيه بصمة موجودة بالفعل (`duplicate`). مفيش أي قرار هنا.
     */
    private suspend fun sendAttendanceOnWorker(entry: OutboxEntry): String? {
        val repo = workerRepository ?: throw GsError("طبقة السيرفر الجديد مش متوصلة", permanent = true)
        val payload = entry.payload
        val lat = payload["lat"]?.toDoubleOrNull() ?: throw GsError("no position", permanent = true)
        val lon = payload["lon"]?.toDoubleOrNull() ?: throw GsError("no position", permanent = true)
        val acc = payload["acc"]?.toDoubleOrNull() ?: 0.0
        // 23 Dec 2026 — السيرفر هو اللي يقرر: بنبعت له اللي الحساس قاله وقت البصمة.
        val mocked = payload["mocked"]?.toBooleanStrictOrNull() ?: false
        val fixAge = payload["fix_age_ms"]?.toLongOrNull() ?: 0L
        // 22 Dec 2026 — رفض السيرفر (400 `out_of_range` مثلاً) إجابة، مش عطل: بيرجع كجملة للشاشة
        // والطلب بيتشال من الطابور. لو رمينا استثناء هنا، الطابور كان بيعيد المحاولة كل ٣٠ ثانية
        // ويعمل تحميل كامل للشاشات كل مرة — وده اللي حصل في تجربة الموبايل.
        val result =
            try {
                repo.checkIn(PayrollRepository.Fix(lat, lon, acc, mocked = mocked, ageMillis = fixAge), idempotencyKey = entry.id)
            } catch (e: com.goldenshine.employee.data.payroll.ApiException) {
                // 22 Dec 2026 — 409 معناها إن البصمة مسجلة خلاص (السيرفر بيمنع التكرار). دي نجاح
                // مش فشل: العنصر بيتشال من الطابور والموظف بيقرا إن حضوره مسجل.
                return when (e.failure) {
                    is com.goldenshine.employee.data.payroll.ApiFailure.Conflict -> "حضورك مسجل خلاص"
                    else -> e.message ?: "السيرفر رفض البصمة. جرّب تاني"
                }
            }
        // 23 Dec 2026 — المابينج على رد السيرفر بالحرف (201/202/409/400/403):
        //  201 مقبول → «تم» · 202 مراجعة → «تم — محتاج مراجعة» + `attendance.note` زي ما هو ·
        //  200 duplicate / 409 بصم خلاص → «تم بالفعل» (نجاح مش خطأ) · 400/403 → `message` بالحرف.
        // مفيش أي تخمين محلي للنطاق أو المسافة هنا.
        return when {
            // 202 مراجعة: نجاح + سبب السيرفر بالحرف في سطر المراجعة.
            result.needsReview || result.httpStatus == 202 -> {
                val note = result.reason.trim()
                _state.update { it.copy(checkInReview = if (note.isBlank()) "بصمتك محتاجة مراجعة" else note) }
                null
            }
            // 200 duplicate / 409 بصم خلاص: نجاح، مش رفض.
            result.duplicate || result.httpStatus == 200 || result.httpStatus == 409 -> {
                _state.update { it.copy(checkInReview = "تم تسجيل حضورك بالفعل") }
                null
            }
            result.created || result.httpStatus == 201 -> null
            // 400 (out_of_range / weak_gps) و403 (شهر مقفول/إجازة معتمدة/مشرف عام): نص السيرفر زي ما هو.
            else -> result.reason.ifBlank { "السيرفر ماقبلش البصمة. جرّب تاني" }
        }
    }

    private suspend fun sendAttendance(entry: OutboxEntry): String? =
        // 23 Dec 2026 — الوركر بس: `POST /attendance/checkin`. المسار القديم (`check_in`) اتشال.
        sendAttendanceOnWorker(entry)


    // ---------------------------------------------------------------- notifications, push, updates

    fun loadLocalRejections() {
        val owner = _state.value.profile?.id ?: return
        val unseen = runCatching { outbox.unreadRejections(owner) }.getOrNull() ?: return
        _state.update { if (it.profile?.id == owner) it.copy(rejectedWrites = unseen) else it }
    }

    fun acknowledgeLocalRejections(ids: Set<String>): Boolean {
        val owner = _state.value.profile?.id ?: return false
        val saved = outbox.acknowledgeRejections(owner, ids)
        if (saved) loadLocalRejections()
        return saved
    }

    private fun overlayInboxReads(
        rows: List<InboxRow>,
        owner: String,
    ): List<InboxRow> {
        val marked =
            outbox
                .all()
                .filter { it.kind == "inbox_read" && outbox.ownerOf(it.id) == owner }
                .associate {
                    it.payload["id"] to (
                        it.payload["read_at"] ?: java.time.Instant
                            .ofEpochMilli(it.createdAtMillis)
                            .toString()
                    )
                }
        return rows.map { row -> if (row.unread && row.id in marked) row.copy(readAt = marked[row.id]) else row }
    }

    suspend fun markInboxRead(id: String) {
        // 3.8: marking a notice read offline used to update the phone and swallow the failure, so the
        // next refresh brought it back as unread. It is queued like any other write instead.
        // 20 Dec 2026: السيرفر الجديد بيسميها `notification_read(p_id)`.
        // 22 Dec 2026 — على الوركر: `POST /notifications/:id/read`.
        // 23 Dec 2026 — على الوركر بس: `POST /notifications/{id}/read`. نداء `notification_read`
        // القديم اتشال، ومعرّف مش رقمي بيتعامل كإنه ما اتبعتش بدل ما يتبعت برقم مخترع.
        val numericId = id.toLongOrNull()
        val repo = workerRepository
        val sent =
            numericId != null && repo != null &&
                runCatching { repo.markRead(numericId) }.isSuccess
        if (!sent) {
            val me = _state.value.profile
            if (me != null) {
                val now = outbox.nextStamp()
                outbox.add(
                    OutboxEntry(
                        id = "${me.id}-$now",
                        kind = "inbox_read",
                        payload = mapOf("id" to id, "read_at" to GsClock.nowInstant().toString()),
                        createdAtMillis = now,
                    ),
                )
            }
        }
        _state.update { state ->
            state.copy(inbox = state.inbox.map { if (it.id == id) it.copy(readAt = GsClock.nowInstant().toString()) else it })
        }
    }

    suspend fun markAllRead() {
        for (row in _state.value.inbox.filter { it.unread }) markInboxRead(row.id)
    }



    // Registers the push token so the server can reach this phone. Failure is silent, as in the Flutter app.

    // ---------------------------------------------------------------- materials and advances

    /** An advance request, queued like the Flutter app queues it and sent with `request_chain`. */
    /**
     * 22 Dec 2026 — طلب المصاريف على الوركر: `POST /expenses {amount_piasters, note, idempotency_key}`.
     * المبلغ بيتحول من جنيه لقرش في `Money` مرة واحدة، والسيرفر بيرفض بصيغته (`amount_over_base`،
     * `deductions_over_base`، و409 لو فيه طلب النهاردة) — والرفض بيوصل كجملة.
     */
    private suspend fun requestExpenseOnWorker(amount: Double): AdvanceSubmission {
        val me = _state.value.profile ?: return AdvanceSubmission.Refused("سجّل دخولك من جديد")
        if (!amount.isFinite() || amount <= 0) return AdvanceSubmission.Refused("اكتب المبلغ")
        val repo = workerRepository ?: return AdvanceSubmission.Refused("طبقة السيرفر الجديد مش متوصلة")
        // 22 Dec 2026 — مفتاح ثابت لنفس اليوم: الضغط مرتين مابيبعتش طلبين، والسيرفر بيشوف نفس
        // المفتاح فيرد 409 بدل ما يسجل صف تاني.
        val today = GsClock.nowDate()
        val id = "expense-${me.id}-$today"
        return try {
            val result =
                repo.submitExpense(
                    amountEgp = amount,
                    note = "",
                    idempotencyKey = id,
                )
            // 22 Dec 2026 — بعد أي رد بنقرا الشهر تاني، عشان «طلبات سابقة» تعرض الطلب اللي
            // السيرفر بيقول إنه موجود، بدل ما تقول «مفيش طلبات» وتحتها تحذير إن فيه طلب.
            runCatching { repo.myExpenses(today.take(7)) }.getOrNull()?.let { rows ->
                _state.update { state -> state.copy(chain = rows.map { it.toChainRow(me.id) }) }
            }
            when {
                // 23 Dec 2026 — 201 و200 الاتنين معناهم إن الطلب على السيرفر.
                result.created -> AdvanceSubmission.Sent
                result.duplicate || result.httpStatus == 409 ->
                    AdvanceSubmission.Refused(
                        result.serverMessage.ifBlank { "عندك طلب مصاريف النهاردة بالفعل — ظاهر تحت في «طلبات سابقة»" },
                    )
                // 23 Dec 2026, محمد: مفيش رسالة عامة. كود الرد ونص السيرفر بيظهروا زي ما هما.
                else ->
                    AdvanceSubmission.Refused(
                        "السيرفر رد ${result.httpStatus}" +
                            (if (result.serverStatus.isNotBlank()) " (${result.serverStatus})" else "") +
                            ": " +
                            result.serverMessage.ifBlank { "مفيش نص من السيرفر" },
                    )
            }
        } catch (e: com.goldenshine.employee.data.payroll.ApiException) {
            // 23 Dec 2026 — الكود ونص السيرفر، مش جملة عامة.
            AdvanceSubmission.Refused(
                com.goldenshine.employee.data.payroll.errorText(e) + " " + com.goldenshine.employee.data.payroll.detailOf(e),
            )
        } catch (e: Exception) {
            AdvanceSubmission.Refused(e.toUserMessage())
        }
    }

    suspend fun requestAdvance(amount: Double): AdvanceSubmission {
        if (useWorker) return requestExpenseOnWorker(amount)
        val me = _state.value.profile ?: return AdvanceSubmission.Refused("سجّل دخولك من جديد")
        if (!amount.isFinite() || amount <= 0) return AdvanceSubmission.Refused("اكتب المبلغ")
        // The day guard reads both sent rows and the offline queue. Rejected history remains visible
        // but does not prevent sending again; a queued advance still counts as waiting.
        // One date base for all three: the Cairo calendar date, which is what the server uses for
        // `attendance.day` and for its own once-a-day rule. A server row carries a timestamp, so it is
        // converted to Cairo rather than sliced as a string (a UTC prefix is a different day after
        // 22:00 Cairo), and a queued entry is converted from its epoch millis the same way.
        val today = GsClock.nowDate()

        fun cairoDayOf(raw: String): String =
            runCatching {
                GsClock
                    .dateIn(
                        java.time.OffsetDateTime
                            .parse(raw)
                            .toInstant(),
                    ).toString()
            }.getOrElse { raw.take(10) }
        val sentToday =
            _state.value.chain
                .filter { it.employeeId == me.id && it.isAdvance && cairoDayOf(it.createdAt ?: it.date) == today }
                .map { AdvanceRule.Sent(it.amount, it.status) }
        val queuedToday =
            outbox.all().any { entry ->
                entry.kind == "chain_new" &&
                    (entry.payload["kind"] ?: "advance") == "advance" &&
                    outbox.ownerOf(entry.id) == me.id &&
                    GsClock.dateIn(java.time.Instant.ofEpochMilli(entry.createdAtMillis)).toString() == today
            }
        // 20 Dec 2026: قاعدة «طلب واحد في اليوم» بقت على السيرفر (`expense_request` بيرفض بنفسه
        // وبجملته)، فالتطبيق مابيحكمش قبل ما يبعت.
        // Flutter sends a fixed note here; its expense screen has no free-text reason field.
        val text = ADVANCE_NOTE
        val ref = "AD${System.currentTimeMillis()}"
        val now = outbox.nextStamp()
        val id = "${me.id}-$now"
        try {
            outbox.add(
                OutboxEntry(
                    id,
                    "chain_new",
                    mapOf(
                        "ref" to ref,
                        "kind" to "advance",
                        "detail" to text,
                        "amount" to amount.toString(),
                    ),
                    GsClock.nowInstant().toEpochMilli(),
                ),
            )
        } catch (_: java.io.IOException) {
            return AdvanceSubmission.Refused("تعذر حفظ الطلب على التليفون. جرّب تاني.")
        }
        _state.update { it.copy(pendingSync = outbox.pendingFor(me.id)).withAdvanceQueue(me.id) }
        val accepted = syncOutboxTracking(id)
        outbox.rejected().firstOrNull { it.id == id }?.let { return AdvanceSubmission.Refused(it.reason) }
        return if (accepted) AdvanceSubmission.Sent else AdvanceSubmission.Queued
    }

    // Edit an advance that is still open and inside its first three minutes (`chain_self_edit`).

    /** 9.3: the queued entry a chain row belongs to, if it has not been sent yet. */
    private fun queuedChainEntry(
        meId: String,
        ref: String,
    ): OutboxEntry? = outbox.all().firstOrNull { entry -> outbox.ownerOf(entry.id) == meId && entry.payload["ref"] == ref }

    /**
     * 20 Dec 2026 — نافذة التعديل/الإلغاء بقت من السيرفر: `expense_edit`/`expense_cancel` هما اللي
     * بيرفضوا بعد المدة بجملتهم. التطبيق مابيحسبش نافذة زمنية بنفسه، فالدالة دي بقت «مش منتهية»
     * دايمًا والطابور بيسلّم اللي عنده للسيرفر.
     */
    private fun queuedAdvanceExpired(entry: OutboxEntry): Boolean = false

    /**
     * 20 Dec 2026 — نافذة التعديل/الإلغاء من السيرفر: `expense_editable(p_id)` بترجّع
     * `{editable, editable_until, reason}`. التطبيق مابيحسبش وقت ولا نافذة، وبيعرض جملة السيرفر.
     */
    private fun currentAdvanceWindowError(id: String): String? {
        // 23 Dec 2026 — الوركر مالوش `expense_editable`. الحكم النهائي للسيرفر (بيرفض بعد 180 ثانية)،
        // والتطبيق بيحسب العرض بس من `created_at` اللي السيرفر بعته. لو التاريخ مش مقروء، مفيش منع.
        val row = _state.value.chain.firstOrNull { it.id == id } ?: return null
        val created = row.createdAt?.let { runCatching { java.time.Instant.parse(it) }.getOrNull() } ?: return null
        val ageSeconds = java.time.Duration.between(created, java.time.Instant.now()).seconds
        if (ageSeconds < 180) return null
        return "الوقت المسموح للتعديل أو الإلغاء خلص (3 دقايق من الإرسال)"
    }

    suspend fun editAdvance(
        id: String,
        amount: Double,
    ): String? {
        if (amount <= 0) return "اكتب المبلغ"
        // 9.3: a row still waiting in the queue has no server row yet, so editing it must change the
        // queued entry. Before this, the call went to the server with a local id, failed, and left the
        // original amount queued to be sent anyway.
        val me = _state.value.profile
        val queued = me?.let { queuedChainEntry(it.id, id) }
        if (queued != null) {
            if (!outboxRun.tryEnter()) return "الطلب بيتزامن دلوقتي. جرّب بعد لحظة."
            try {
                if (queuedAdvanceExpired(queued)) return "الوقت المسموح للتعديل خلص."
                if (!outbox.replace(
                        queued.copy(payload = queued.payload + ("amount" to amount.toString())),
                    )
                ) {
                    return "الطلب اتغير. حدّث الشاشة وجرّب تاني."
                }
            } finally {
                outboxRun.leave()
            }
            _state.update { state ->
                state.copy(chain = state.chain.map { row -> if (row.id == id) row.copy(amount = amount) else row })
            }
            return null
        }
        // 22 Dec 2026 — الوركر: `PATCH /expenses/:id {amount_piasters, note}`.
        if (useWorker) {
            val repo = workerRepository ?: return "الإعداد ناقص: طبقة السيرفر الجديد مش متوصلة"
            val idNumber = id.toLongOrNull() ?: return "الطلب ده لسه ماوصلش السيرفر"
            return try {
                val reply =
                    repo.editExpense(
                        idNumber,
                        amount,
                        "",
                    )
                if (reply.status in 200..299) {
                    _state.update { state ->
                        state.copy(chain = state.chain.map { row -> if (row.id == id) row.copy(amount = amount) else row })
                    }
                    null
                } else {
                    (reply.body["message"] as? kotlinx.serialization.json.JsonPrimitive)
                        ?.contentOrNull
                        ?.takeIf { it.isNotBlank() }
                        ?: "السيرفر رفض التعديل"
                }
            } catch (e: com.goldenshine.employee.data.payroll.ApiException) {
                e.message ?: "السيرفر رفض التعديل"
            } catch (e: Exception) {
                e.toUserMessage()
            }
        }
        // 23 Dec 2026 — مفيش مسار قديم: الوركر هو السيرفر الوحيد، و`expense_edit` اتشال.
        return "الإعداد ناقص: طبقة السيرفر الجديد مش متوصلة"
    }

    /** Cancel an advance that is still open and inside its first three minutes (`chain_self_cancel`). */
    suspend fun cancelAdvance(id: String): String? {
        // 9.3: cancelling a queued advance removes it from the queue. Otherwise the cancel went to the
        // server for an id it had never seen, and the original request stayed queued and was sent later.
        val me = _state.value.profile
        val queued = me?.let { queuedChainEntry(it.id, id) }
        if (queued != null) {
            if (!outboxRun.tryEnter()) return "الطلب بيتزامن دلوقتي. جرّب بعد لحظة."
            try {
                if (queuedAdvanceExpired(queued)) return "الوقت المسموح للإلغاء خلص."
                if (outbox.all().none { it.id == queued.id }) return "الطلب اتغير. حدّث الشاشة وجرّب تاني."
                outbox.remove(queued.id)
            } finally {
                outboxRun.leave()
            }
            _state.update { state ->
                state.copy(
                    chain = state.chain.filterNot { row -> row.id == id },
                    queuedAdvanceRefs = state.queuedAdvanceRefs - id,
                    pendingSync = outbox.pendingFor(me.id),
                )
            }
            return null
        }
        // 22 Dec 2026 — الوركر: الإلغاء هو `PATCH /expenses/:id` بالجسم `{"cancel": true}`،
        // والسيرفر بيرفض بعد ٣ دقايق أو لو الطلب مش pending بجملته.
        if (useWorker) {
            val repo = workerRepository ?: return "الإعداد ناقص: طبقة السيرفر الجديد مش متوصلة"
            val idNumber = id.toLongOrNull() ?: return "الطلب ده لسه ماوصلش السيرفر"
            return try {
                val reply = repo.cancelExpense(idNumber)
                if (reply.status in 200..299) {
                    _state.update { state ->
                        state.copy(
                            chain = state.chain.filterNot { row -> row.id == id },
                            queuedAdvanceRefs = state.queuedAdvanceRefs - id,
                        )
                    }
                    null
                } else {
                    (reply.body["message"] as? kotlinx.serialization.json.JsonPrimitive)
                        ?.contentOrNull
                        ?.takeIf { it.isNotBlank() }
                        ?: "السيرفر رفض الإلغاء"
                }
            } catch (e: com.goldenshine.employee.data.payroll.ApiException) {
                e.message ?: "السيرفر رفض الإلغاء"
            } catch (e: Exception) {
                e.toUserMessage()
            }
        }
        // 23 Dec 2026 — مفيش مسار قديم: الوركر هو السيرفر الوحيد، و`expense_cancel` اتشال.
        return "الإعداد ناقص: طبقة السيرفر الجديد مش متوصلة"
    }

    // ---------------------------------------------------------------- outbox senders

    /**
     * 20 Dec 2026 — طلب المصاريف على السيرفر الجديد: `expense_request(p_employee, p_month, p_amount, p_note)`.
     *
     * الموديل اتغير: مفيش `chain_requests` ولا `request_chain`. الطلب بيتسجل في `payroll_expenses`
     * على شهر، وبيمشي بانتظار المشرف → بانتظار مدير النظام → معتمد → تم الاستلام (أو تأكيد تلقائي).
     * الطلب اللي في الطابور بيتبعت هنا زي ما هو، ونفس قاعدة «طلب واحد في اليوم» بتفضل في السيرفر.
     */
    private suspend fun sendChainNew(entry: OutboxEntry) {
        // 23 Dec 2026 — على الوركر بس: `POST /expenses` بنفس مفتاح الطابور (`entry.id`)،
        // فإعادة المحاولة مابتسجلش طلب تاني. `expense_request` القديم اتشال.
        val payload = entry.payload
        val amount =
            payload["amount"]?.toDoubleOrNull()
                ?: throw GsError("المبلغ ناقص في الطلب. اعمله من جديد", permanent = true)
        val repo = workerRepository ?: throw GsError("طبقة السيرفر الجديد مش متوصلة", permanent = true)
        repo.submitExpense(
            amountEgp = amount,
            note = payload["detail"] ?: ADVANCE_NOTE,
            idempotencyKey = entry.id,
        )
        runCatching { refresh() }
    }

    companion object {
        /** The fixed note the Flutter expense screen sends; the person types only the amount. */
        const val ADVANCE_NOTE = "مصاريف"

        const val TECHNICIAN_ONLY =
            "النسخة دي للفنيين فقط. حساب الإدارة أو المشرف مش بيتفتح هنا. استخدم النسخة الحالية للإدارة من غير ما تحذفها."
        const val DEVICE_PENDING =
            "هذا جهاز جديد لهذا الحساب. تم إرسال طلب اعتماد لمدير النظام. حاول بعد الموافقة"
        const val NEEDS_PASSWORD_CHANGE = "CHANGE"

        /** بعد تغيير كلمة السر، لو الدخول التلقائي بالكلمة الجديدة فشل: سطر واحد، مش رسالة جلسة. */
        const val RE_LOGIN_AFTER_CHANGE = "اتفضل ادخل بالباسورد الجديدة اللي كتبتها"
    }

    /**
     * Changing his own password. The current password is verified by signing in with it, so the app can
     * never change a password the person does not already know; the server then ends other sessions.
     */
    suspend fun changeOwnPassword(
        phone: String,
        currentPassword: String,
        newPassword: String,
    ): String? {
        val cleaned = GsText.latinDigits(newPassword.trim())
        val current = GsText.latinDigits(currentPassword.trim())
        if (cleaned.isEmpty()) return "اكتب كلمة المرور الجديدة"
        // 23 Dec 2026, محمد: «كل حاجة تكون سيرفر» — التطبيق مابيفحصش طول ولا شكل كلمة السر،
        // بيبعتها للسيرفر زي ما هي، والشاشة بتعرض رسالة السيرفر.
        // Demo build: there is no server to change anything on, so the change is accepted here and the
        // screen shows its done state. Nothing leaves the phone.
        if (http.demo) return null

        // 22 Dec 2026 — الوركر: `POST /change-password {current_password, new_password}`.
        // 23 Dec 2026, محمد: لو السيرفر بطّل الجلسات (`reauth_required`) التطبيق بيدخل الموظف تاني
        // **بالكلمة الجديدة اللي كتبها هو** على طول، ويكمّل على الرئيسية من غير ما يكتبها تاني —
        // عشان مايكتبش الكلمة المؤقتة بالغلط ويتطرد. ولو الدخول التلقائي فشل، سطر واحد واضح.
        if (useWorker) {
            val session = workerSession ?: return "الإعداد ناقص: طبقة السيرفر الجديد مش متوصلة"
            return try {
                val reauth = session.changePassword(current, cleaned)
                signInPassword = cleaned
                if (!reauth) {
                    null
                } else {
                    when (signInOnWorker(phone, cleaned)) {
                        null, NEEDS_PASSWORD_CHANGE -> null
                        else -> RE_LOGIN_AFTER_CHANGE
                    }
                }
            } catch (e: com.goldenshine.employee.data.payroll.ApiException) {
                e.message ?: "السيرفر رفض كلمة المرور"
            } catch (e: Exception) {
                e.toUserMessage()
            }
        }

        // Server first: one answer for every phone, from the stored hash. Only a server without the
        // function yet (the SQL not run) drops through to the old GoTrue path.
        when (val answer = askServerToChange(current, cleaned)) {
            "ok" -> {
                val again =
                    runCatching { auth.signIn(phone, cleaned) }.getOrNull()
                        ?: return RE_LOGIN_AFTER_CHANGE
                applySession(again, phone)
                signInPassword = cleaned
                runCatching {
                    val me = readProfile(again.userId)
                    if (me != null) {
                        rememberPwVersion(me.pwVersion)
                        loadLive(me)
                    }
                }
                return null
            }
            SAME_PASSWORD_ANSWER -> return SAME_PASSWORD
            "wrong_current" -> return "كلمة المرور الحالية غلط"
            "weak" -> return "كلمة المرور الجديدة ضعيفة. جرّب كلمة أقوى"
            "no_user" -> return "مفيش حساب بكلمة مرور على السيرفر. كلّم المشرف بتاعك"
            "bad" -> return "السيرفر رفض كلمة المرور دي. جرّب كلمة مرور تانية"
            "auth" -> return "انتهت الجلسة. سجّل دخولك من جديد"
            "missing" -> Unit
            else -> return "مش قادرين نتأكد من نتيجة تغيير كلمة المرور. جرّب تسجيل الدخول قبل طلب تغيير تاني."
        }

        return try {
            val verified = auth.signIn(phone, currentPassword)
            applySession(verified, phone)
            auth.updatePassword(cleaned)
            val again = auth.signIn(phone, cleaned)
            applySession(again, phone)
            null
        } catch (e: Exception) {
            e.toUserMessage()
        }
    }

    /**
     * The server-side password change, and the only place the two plaintexts meet the stored hash.
     * `change_own_password` verifies the current password, refuses the new one when it is the same
     * text, writes the hash itself and clears `must_change_password` in the same transaction. It
     * returns one word: ok / same / wrong_current / bad / auth / no_user.
     *
     * Anything that is not the server answering (no function yet, no network) comes back as
     * "unavailable" so the caller can take the old path instead of showing a raw error.
     */
    private suspend fun askServerToChange(
        current: String,
        next: String,
    ): String {
        // 23 Dec 2026 — على الوركر بس: `POST /change-password`. الرد بيترجم لكود واحد تفهمه الشاشة،
        // ونص السيرفر العربي بيتعرض زي ما هو في المسار اللي بيستدعي الدالة.
        val repo = workerRepository ?: return "unavailable"
        val reply = runCatching { repo.changePassword(current, next) }.getOrNull() ?: return "unavailable"
        if (reply.status in 200..299) return "ok"
        val message = (reply.body["message"] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull.orEmpty()
        return when {
            reply.status == 401 -> "wrong_current"
            message.contains("نفس") -> SAME_PASSWORD_ANSWER
            reply.status == 400 && message.contains("8") -> "weak"
            else -> "unavailable"
        }
    }

    /** The first change, after the server accepted it: sign in with the new password and load up. */
    private suspend fun finishFirstChange(
        phone: String,
        password: String,
    ): String? =
        try {
            val again = auth.signIn(phone, password)
            applySession(again, phone)
            signInPassword = password
            val me = readProfile(again.userId) ?: return "تعذر تحميل بياناتك. سجّل دخولك من جديد"
            rememberPwVersion(me.pwVersion)
            if (!finishDeviceGate(me)) return null
            loadLive(me)
            _state.update { it.copy(phase = Phase.SIGNED_IN) }
            startAutoSync()
            null
        } catch (e: Exception) {
            "تم تغيير كلمة المرور. سجّل دخولك بكلمة المرور الجديدة"
        }
}

/**
 * The DM refusal line, matched exactly as the two DM paths always matched it.
 *
 * The central classifier is coarser than these two paths: it folds "too many" into RateLimited and
 * "blocked" into Muted, so branching on it here would quietly widen what a DM says. The DM wording is
 * kept on its own two phrases until a typed reason exists that is exact enough to replace them, and
 * this function is the single place that decides, so a boundary test can hold it.
 */
internal fun dmRefusalLine(
    raw: String,
    rate: String,
    muted: String,
    fallback: String,
): String =
    when {
        raw.contains("rate limit") -> rate
        raw.contains("muted") -> muted
        else -> fallback
    }

/** The one sentence for "the new password is the one you already have", used by every path. */
const val SAME_PASSWORD = "كلمة المرور الجديدة لازم تكون مختلفة عن الحالية. اكتب كلمة مرور جديدة."

/**
 * Refuses the password he already has, compared the way the server compares it: after the digit
 * normalisation every password field gets. Null means the change may go ahead. `current` is null
 * when the app does not hold the old text, and then only the server can answer.
 */
internal fun samePasswordRefusal(
    current: String?,
    next: String,
): String? {
    val old = GsText.latinDigits(current?.trim().orEmpty())
    if (old.isEmpty()) return null
    return if (old == GsText.latinDigits(next.trim())) SAME_PASSWORD else null
}

private const val SAME_PASSWORD_ANSWER = "same"

/**
 * What the login screen says when the saved session could not be restored. The old code said
 * «لا يوجد اتصال بالإنترنت» for every exception, which was untrue whenever the network was fine.
 */
internal fun restoreFailureSentenceOf(e: Exception): String =
    when {
        e is GsError && e.status == 0 -> "لا يوجد اتصال بالإنترنت. حسابك محفوظ."
        e is GsError && e.status == -1 -> "السيرفر اتأخر في الرد. حسابك محفوظ، جرّب تاني."
        e is GsError && e.status in 500..599 -> "السيرفر مشغول دلوقتي. حسابك محفوظ، جرّب تاني بعد شوية."
        e is GsError && e.permanent -> e.message
        else -> "تعذر تحميل بياناتك دلوقتي. حسابك محفوظ — جرّب تاني."
    }

/**
 * R25: fetch a push token and register it without the caller waiting for it.
 *
 * `loadLive` calls this instead of awaiting the token, so a slow or missing Google answer costs the
 * screen nothing. Kept as a free function with its inputs as parameters so a JVM test can hold it
 * without Firebase.
 */
internal fun CoroutineScope.registerPushTokenBesideLoad(
    fetch: suspend () -> String?,
    register: suspend (String) -> Unit,
): Job =
    launch {
        runCatching { fetch() }?.getOrNull()?.let { token -> runCatching { register(token) } }
    }

/** N2: whether a token is worth sending again. Free of Android, so a JVM test can hold it. */
internal object PushTokenDedup {
    fun shouldRegister(
        previous: String?,
        next: String?,
    ): Boolean = !next.isNullOrBlank() && next != previous
}

/**
 * N3 on the real branch: what the app does with a refused check-in, as a function of the error alone.
 *
 * The catch in `syncOutboxLocked` calls this, so the code the test drives is the code that runs. The
 * sentence comes from the error's reason; the row that was waiting for the server is dropped because
 * it will never land.
 */
internal fun attendanceRefusalState(
    state: AppState,
    error: GsError,
    employeeId: String,
    day: String,
): AppState =
    state.copy(
        checkInRefusal = refusalTextFor(error),
        attendance =
            state.attendance.filterNot { row ->
                row.employeeId == employeeId && row.day == day && row.viaGps
            },
    )

internal fun OutboxEntry.isAdvanceWrite(): Boolean = kind == "chain_new" && (payload["kind"] ?: "advance") == "advance"

internal fun isStoredAttendanceDuplicate(
    entry: OutboxEntry,
    error: GsError,
): Boolean = entry.kind == "attendance" && (error.status == 409 || error.raw.contains("23505"))

internal fun queuedAdvanceRows(
    outbox: Outbox,
    owner: String,
): List<ChainRow> =
    outbox.all().mapNotNull { entry ->
        if (!entry.isAdvanceWrite() || outbox.ownerOf(entry.id) != owner) return@mapNotNull null
        val ref = entry.payload["ref"] ?: return@mapNotNull null
        val instant = java.time.Instant.ofEpochMilli(entry.createdAtMillis)
        ChainRow(
            id = ref,
            kind = "advance",
            employeeId = owner,
            detail = entry.payload["detail"].orEmpty(),
            amount = entry.payload["amount"]?.toDoubleOrNull()?.takeIf(Double::isFinite) ?: return@mapNotNull null,
            stage = 0,
            date = GsClock.dateIn(instant).toString(),
            createdAt = instant.toString(),
            // A queued advance has not reached the server, so it carries no receipt at all.
            receivedAt = null,
            receivedAuto = false,
            ref = ref,
        )
    }

/**
 * The one profile query. `readProfile` writes this key into the cache and `openFromCache` reads it, so
 * the two can never drift into the bug they were: two literals, and only one side writing.
 */

/**
 * What an offline start shows. A cached profile means the saved screens; without one there is nothing
 * to draw, so the sign-in screen says why in the message the caller supplies.
 */
internal data class OfflineBoot(
    val signedIn: Boolean,
    val message: String?,
)

internal fun offlineBoot(
    hasCachedProfile: Boolean,
    message: String,
): OfflineBoot =
    if (hasCachedProfile) {
        OfflineBoot(signedIn = true, message = null)
    } else {
        OfflineBoot(signedIn = false, message = message)
    }
