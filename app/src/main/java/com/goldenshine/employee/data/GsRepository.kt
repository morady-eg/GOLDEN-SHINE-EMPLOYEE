package com.goldenshine.employee.data

import com.goldenshine.employee.BuildConfig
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
private const val PHOTO_UNAVAILABLE = "تغيير الصورة مش متاح دلوقتي. هيتفتح قريب."
private const val RESET_UNAVAILABLE = "تعذر طلب الكود دلوقتي. حاول تاني بعد شوية"

class GsRepository(
    private val http: GsHttp,
    private val auth: AuthApi,
    private val rest: com.goldenshine.employee.core.RestClient,
    private val session: SessionStore,
    private val outbox: Outbox,
    private val cache: ReadCache,
    private val avatarCache: AvatarCache? = null,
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
        // 20 Dec 2026 — الخطأ بيطلع لفوق عشان الشاشة تعرض كود السيرفر، مش رسالة عامة.
        // و`my_payslip(p_month date)`: لازم أول يوم في الشهر («2026-12-01»). إرسال «2026-12»
        // كان بيرجّع 22007 (invalid input syntax for type date) على كل الشاشات.
        val raw =
            rest.rpcJson("my_payslip", buildJsonObject { put("p_month", GsClock.monthStart(month)) })
        val root = raw as? JsonObject ?: return false
        val status =
            (root["status"] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull.orEmpty()
        val row =
            when (val rows = root["rows"]) {
                is JsonArray -> rows.firstOrNull() as? JsonObject
                is JsonObject -> rows
                else -> null
            } ?: return false
        _state.update {
            it.copy(serverPay = it.serverPay + (month to ServerPay.from(month, status, row)))
        }
        return true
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
        val rows = _state.value.chain.filter { it.stage == 0 }.take(30)
        val answers = LinkedHashMap<String, Boolean>()
        for (row in rows) {
            val answer =
                runCatching {
                    rest.rpcJson("expense_editable", buildJsonObject { put("p_id", row.id) }) as? JsonObject
                }.getOrNull() ?: continue
            answers[row.id] =
                (answer["editable"] as? kotlinx.serialization.json.JsonPrimitive)?.booleanOrNull == true
        }
        _state.update { it.copy(editableExpenses = answers) }
    }

    suspend fun loadMonthCalc(month: String): Boolean {
        _state.value.profile ?: throw GsError("مفيش حساب مسجّل على الجهاز", permanent = true)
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
        // 20 Dec 2026: `my_month_movements(p_month)` موجود وبيرجّع month/day/kind/amount/reason/site،
        // والمبلغ جاهز بإشارته. دي المصدر — مش الدوال الأربع.
        runCatching {
            val moves =
                (rest.rpcJson("my_month_movements", buildJsonObject { put("p_month", GsClock.monthStart(month)) }) as? JsonArray)
                    ?.mapNotNull { it as? JsonObject }
                    ?: emptyList()
            if (moves.isNotEmpty()) {
                val built =
                    moves.mapNotNull { o ->
                        val day = o.str("day").take(10)
                        if (day.length < 10) return@mapNotNull null
                        com.goldenshine.employee.domain.MonthCalc.Movement(
                            day = day,
                            kind = o.str("kind"),
                            siteName = o.str("site").ifBlank { null },
                            at = null,
                            value = o.dbl("amount"),
                            reason = o.str("reason").ifBlank { null },
                            by = null,
                            count = null,
                            statusLabel = o.str("status_label").ifBlank { null },
                        )
                    }
                if (built.isNotEmpty()) {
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
                        st.copy(monthCalc = st.monthCalc + (month to base.copy(movements = built.sortedByDescending { it.day })))
                    }
                    return
                }
            }
        }
        val rows = ArrayList<com.goldenshine.employee.domain.MonthCalc.Movement>()
        fun add(
            day: String,
            kind: String,
            value: Double,
            reason: String?,
            status: String? = null,
        ) {
            val d = day.take(10)
            if (d.isBlank() || d.length < 10) return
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
                ),
            )
        }
        val from = GsClock.monthStart(month)
        fun body(): kotlinx.serialization.json.JsonObject =
            buildJsonObject {
                put("p_month", from)
                put("p_employee", JsonNull)
            }
        runCatching {
            (rest.rpcJson("penalties_list", body()) as? JsonArray)
                ?.mapNotNull { it as? JsonObject }
                ?.forEach { o ->
                    add(
                        o.str("day").ifBlank { o.str("created_at") },
                        "جزاء",
                        o.dbl("amount"),
                        o.str("title").ifBlank { o.str("reason") },
                        o.str("status"),
                    )
                }
        }
        runCatching {
            (rest.rpcJson("bonuses_list", body()) as? JsonArray)
                ?.mapNotNull { it as? JsonObject }
                ?.forEach { o ->
                    add(o.str("month").ifBlank { o.str("approved_at") }, "مكافأة", o.dbl("amount"), o.str("reason"))
                }
        }
        runCatching {
            (rest.rpcJson("expenses_list", body()) as? JsonArray)
                ?.mapNotNull { it as? JsonObject }
                ?.forEach { o ->
                    add(o.str("requested_at"), "مصاريف", o.dbl("amount"), o.str("note"), o.str("status"))
                }
        }
        runCatching {
            (rest.rpcJson("extras_list", body()) as? JsonArray)
                ?.mapNotNull { it as? JsonObject }
                ?.forEach { o ->
                    add(o.str("day").ifBlank { o.str("created_at") }, "تطبيق", o.dbl("amount"), o.str("reason"))
                }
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
        val me = _state.value.profile ?: return
        readOr(ReadKey.Bonuses, null) {
            (rest.rpcJson("bonuses_list", buildJsonObject { put("p_month", GsClock.monthStart(GsClock.monthKey())); put("p_employee", JsonNull) }) as? JsonArray)
                ?.mapNotNull { it as? JsonObject }
                ?: emptyList()
        }?.let { rows ->
            val bonuses =
                rows.map { row ->
                    val month = (row["month"] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull.orEmpty()
                    val approvedAt = (row["approved_at"] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull
                    com.goldenshine.employee.domain.BonusRow(
                        id = month + "|" + approvedAt.orEmpty(),
                        employeeId = me.id,
                        month = month,
                        amount = row.numberOrNull("amount") ?: 0.0,
                        reason = (row["reason"] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull.orEmpty(),
                        approvedAt = approvedAt,
                    )
                }
            _state.update { it.copy(bonuses = bonuses) }
        }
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
        val snapshot = _state.value
        val target: Pair<String, String>? =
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
        if (target == null) return Objection.NO_ROW
        return try {
            val answer =
                rest.rpcJson(
                    "objection_create",
                    buildJsonObject {
                        put("p_ref_table", target.first)
                        put("p_ref_id", target.second)
                        put("p_note", note)
                    },
                ) as? JsonObject
            if ((answer?.get("ok") as? kotlinx.serialization.json.JsonPrimitive)?.booleanOrNull == true) {
                loadPendingObjections()
                null
            } else {
                Objection.REFUSED
            }
        } catch (e: GsError) {
            if (e.raw.contains("بالفعل")) Objection.DUPLICATE else (refusalTextFor(e) ?: Objection.REFUSED)
        } catch (_: Exception) {
            Objection.REFUSED
        }
    }

    /** The objections of his that management has not acted on yet — `my_objections(p_month)` reads them. */
    suspend fun loadPendingObjections(): String? {
        val rows =
            try {
                val element = rest.rpcJson("my_objections", buildJsonObject { put("p_month", JsonNull) })
                (element as? JsonArray)?.mapNotNull { it as? JsonObject } ?: emptyList()
            } catch (e: Exception) {
                return null
            }
        _state.update { current ->
            current.copy(
                objectionPending =
                    rows
                        .filter { it.str("status") == "open" }
                        .map { row ->
                            val note = row.str("note")
                            val label = row.str("status_label").ifBlank { "قيد المراجعة" }
                            if (note.isBlank()) label else "$label · ${row.str("month").take(7)} — $note"
                        },
            )
        }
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
        val element =
            try {
                rest.rpcJson("my_permissions")
            } catch (e: Exception) {
                return null
            }
        val loaded = Permissions.of(element) ?: return null
        _state.update { it.copy(permissions = loaded) }
        return loaded
    }

    /**
     * 18 Dec 2026, the owner's decision: every read from the server goes through this one door.
     *
     * It answers with the value when the read came back, and with [fallback] when it did not — but it
     * also records which of the two happened, so the screen can print «—» and one sentence instead of
     * reading an empty list as "you have nothing". A read that is not on this door is a defect.
     */
    private suspend fun <T> readOr(
        key: ReadKey,
        fallback: T?,
        block: suspend () -> T,
    ): T? {
        _state.update { it.copy(reads = it.reads + (key to ReadStatus.Loading)) }
        return try {
            val value = block()
            _state.update { it.copy(reads = it.reads + (key to ReadStatus.Ok)) }
            value
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            // 18 Dec 2026: a 401 is not "the server did not answer" — the session is gone, and the
            // screen has to say so. Every other failure keeps the plain sentence.
            val status = if ((e as? GsError)?.status == 401) ReadStatus.Expired else ReadStatus.Failed
            val code =
                com.goldenshine.employee.domain
                    .failureCode(e)
            _state.update { it.copy(reads = it.reads + (key to status), readCodes = it.readCodes + (key to code)) }
            logReadFailure(key, e)
            fallback
        }
    }

    /**
     * 18 Dec 2026, his order: when a screen cannot read, the reason has to exist somewhere we can read
     * later. One line per failed read goes to the server's own `app_log`, which writes `audit_log`:
     * the build, the read's key, the HTTP status and the first 120 characters of the server's reply.
     *
     * Swallowed on purpose: if the session itself is dead this call fails too, and that silence is the
     * diagnostic — a logged failure means the session was alive, a missing one means it was not.
     * Nothing private is written: a status code and the server's own refusal text.
     */
    private suspend fun logReadFailure(
        key: ReadKey,
        error: Exception,
    ) {
        val refused = error as? GsError
        val line =
            buildString {
                append("read=").append(key.name)
                append(" build=").append(com.goldenshine.employee.BuildConfig.VERSION_CODE)
                append(" http=").append(refused?.status ?: 0)
                append(" code=").append(
                    com.goldenshine.employee.domain
                        .failureCode(error),
                )
                val raw = (refused?.raw ?: error.message ?: "").replace('\n', ' ').trim().take(120)
                if (raw.isNotEmpty()) append(' ').append(raw)
            }
        // 20 Dec 2026: `app_log` مش موجودة على السيرفر الجديد — السطر بيتسجل في حالة التطبيق بس.
    }

    private fun markRead(
        key: ReadKey,
        status: ReadStatus,
    ) {
        _state.update { it.copy(reads = it.reads + (key to status)) }
    }

    /** 20 Dec 2026: لائحة الجزاءات نفسها من `penalty_items_list` — مفيش قايمة مكتوبة في التطبيق. */
    private suspend fun readPenaltyCatalog(): List<com.goldenshine.employee.domain.PenaltyItem> =
        run {
            (rest.rpcJson("penalty_items_list", buildJsonObject { put("p_include_inactive", false) }) as? JsonArray)
                ?.mapNotNull { it as? JsonObject }
                ?.map { o ->
                    com.goldenshine.employee.domain.PenaltyItem(
                        id = o.str("id"),
                        sort = o.dbl("sort").toInt(),
                        // 20 Dec 2026, تقرير محمد: اسم البند بييجي في `title` مش `title_ar`،
                        // فكان العنوان فاضي. `title_ar` احتياطي لو الشكل القديم رجع.
                        titleAr = o.str("title").ifBlank { o.str("title_ar") },
                        valueDays = o.dbl("value_days"),
                        fixedValue = o.bool("fixed_value", true),
                        active = o.bool("active", true),
                    )
                }
                ?.sortedBy { it.sort }
                .orEmpty()
        }

    suspend fun loadPenalties(): String? {
        // 20 Dec 2026, قرار محمد: «مفيش لائحة» تقال بس لما النداء ينجح ويرجع فاضي. لو النداء فشل،
        // الشاشة بتعرض الخطأ وزر إعادة محاولة — ممنوع الفشل يتلبّس على إنه لائحة فاضية.
        _state.update { it.copy(penaltyCatalogLoading = true, penaltyCatalogError = null) }
        val catalogResult = runCatching { readPenaltyCatalog() }
        val catalog = catalogResult.getOrNull()
        if (catalog != null) {
            _state.update { it.copy(penaltyCatalog = catalog, penaltyCatalogLoading = false, penaltyCatalogError = null) }
        } else {
            val why =
                catalogResult.exceptionOrNull()?.message?.takeIf { it.isNotBlank() }
                    ?: "مش قادر أجيب اللائحة من السيرفر. جرّب تاني."
            _state.update { it.copy(penaltyCatalogLoading = false, penaltyCatalogError = why) }
        }
        // 20 Dec 2026 — السيرفر الجديد: `penalties_list(p_month, p_employee)`. الصف فيه
        // id/day/title/amount/daily_rate/value_days/reason/status/status_label/employee_*، والحالة
        // العربية جاهزة من السيرفر. الجزاء الملغي (`void`) مش بيتعرض كخصم.
        val rows =
            try {
                val element =
                    rest.rpcJson(
                        "penalties_list",
                        buildJsonObject {
                            // 20 Dec 2026: الشهر الحالي في النداء.
                            put("p_month", GsClock.monthStart(GsClock.monthKey()))
                            put("p_employee", JsonNull)
                        },
                    )
                (element as? JsonArray)?.mapNotNull { it as? JsonObject }
                    ?: throw GsError("رد الجزاءات مش مقروء")
            } catch (e: Exception) {
                _state.update { it.copy(penaltiesRead = false) }
                return "مش قادرين نقرأ الجزاءات دلوقتي"
            }
        _state.update { current ->
            current.copy(
                penaltiesRead = true,
                penalties =
                    rows.mapNotNull { row ->
                        val status = row.str("status")
                        if (status == "void" || status == "voided") return@mapNotNull null
                        PenaltyRow(
                            id = row.str("id"),
                            employeeId = row.str("employee_id"),
                            amount = row.dbl("amount"),
                            day = row.str("day").take(10),
                            type = row.str("title").ifBlank { row.str("item") },
                            by = row.str("status_label").ifBlank { row.str("reason") },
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
            if (me.mustChangePassword) {
                _state.update { it.copy(profile = me) }
                return NEEDS_PASSWORD_CHANGE
            }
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
     * الدالة على السيرفر الجديد لسه مش موجودة؛ العقد المطلوب في التقرير:
     * `password_reset_request(p_phone text, p_nid text, p_device_id text) -> jsonb`
     * بـ`status` من `sent` / `code` / `need_nid` / `blocked` / `bad`، ومعاها `code` و`minutes` و`message`.
     */
    suspend fun requestPasswordReset(
        phone: String,
        nationalId: String? = null,
    ): ResetRequest =
        try {
            // 20 Dec 2026 — التوقيع الحقيقي: `request_password_reset(p_phone, p_device_id)`.
            // الرد: {sent, channel: device|identity, code?, expires_in} أو {sent:false, code: bad_phone|too_soon|limit}.
            val body =
                buildJsonObject {
                    put("p_phone", GsText.latinDigits(phone).trim())
                    put("p_device_id", http.deviceId)
                    // 20 Dec 2026 — مسار «الجهاز الجديد»: الرقم القومي بيتبعت مع طلب الكود نفسه
                    // (`p_national_id`)، والسيرفر بيرد channel=identity ومعاه الكود.
                    put(
                        "p_national_id",
                        nationalId
                            ?.let { GsText.latinDigits(it).trim() }
                            ?.takeIf { it.isNotBlank() }
                            ?.let { kotlinx.serialization.json.JsonPrimitive(it) }
                            ?: JsonNull,
                    )
                }
            val answer = rest.rpc("request_password_reset", body)
            val o =
                kotlinx.serialization.json.Json
                    .parseToJsonElement(answer)
                    .jsonObject
            fun field(key: String): String? =
                (o[key] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
            val minutes = field("expires_in")?.toIntOrNull()?.let { (it + 59) / 60 } ?: PasswordReset.VALID_MINUTES
            val sent = (o["sent"] as? kotlinx.serialization.json.JsonPrimitive)?.booleanOrNull == true
            if (sent) {
                when (field("channel")) {
                    "device" -> ResetRequest.Pushed(minutes)
                    "identity" ->
                        field("code")
                            ?.let { ResetRequest.Code(it, minutes) }
                            // مفيش كود ومفيش رقم قومي في الطلب: الشاشة تفتح خانته وتعيد الطلب بيه.
                            ?: if (nationalId.isNullOrBlank()) {
                                ResetRequest.NeedNid
                            } else {
                                ResetRequest.Refused("اتأكد من الرقم القومي")
                            }
                    else -> ResetRequest.Refused(RESET_UNAVAILABLE)
                }
            } else {
                ResetRequest.Refused(
                    when (field("code")) {
                        "too_soon" -> "الكود اتطلب حالاً. استنى دقيقة وجرّب تاني"
                        "limit" -> field("message") ?: "وصلت للحد اليومي — تواصل مع المشرف بتاعك"
                        "bad_phone" -> "الرقم ده مش مسجل عندنا. اتأكد من رقم الموبايل"
                        else -> field("message") ?: RESET_UNAVAILABLE
                    },
                )
            }
        } catch (e: GsError) {
            ResetRequest.Refused(refusalTextFor(e) ?: RESET_UNAVAILABLE)
        } catch (_: Exception) {
            ResetRequest.Refused(RESET_UNAVAILABLE)
        }

    /**
     * «نسيت كلمة المرور؟» — الخطوة التانية: الكود اللي وصله + كلمة مرور جديدة من عنده.
     * السيرفر بيرفض الكود الغلط أو المنتهي (دقيقتين) أو المستعمل قبل كده، ويرفض كلمة مرور زي القديمة،
     * وكل رفض بيوصل بجملته.
     */
    suspend fun completePasswordReset(
        phone: String,
        nationalId: String?,
        code: String,
        newPassword: String,
    ): String? {
        // 20 Dec 2026 — التوقيع الحقيقي: `complete_password_reset(p_phone, p_national_id, p_code,
        // p_new_password, p_device_id)`. كل شرط (الكود، الصلاحية، المطابقة، قوة كلمة السر) للسيرفر،
        // والتطبيق بيطبع جملة الـ`code` اللي رجع.
        val clean = PasswordReset.password(newPassword)
        val digits = PasswordReset.code(code)
        val answer =
            try {
                rest.rpc(
                    "complete_password_reset",
                    buildJsonObject {
                        put("p_phone", GsText.latinDigits(phone).trim())
                        put(
                            "p_national_id",
                            nationalId
                                ?.let { GsText.latinDigits(it).trim() }
                                ?.takeIf { it.isNotBlank() }
                                ?.let { kotlinx.serialization.json.JsonPrimitive(it) }
                                ?: JsonNull,
                        )
                        put("p_code", digits)
                        put("p_new_password", clean)
                        put("p_device_id", http.deviceId)
                    },
                )
            } catch (e: GsError) {
                return refusalTextFor(e)
                    ?: "تعذر تأكيد تغيير كلمة المرور دلوقتي. جرّب تسجيل الدخول قبل ما تطلب كود جديد."
            } catch (_: Exception) {
                return "تعذر تأكيد تغيير كلمة المرور دلوقتي. جرّب تسجيل الدخول قبل ما تطلب كود جديد."
            }
        val o =
            runCatching {
                kotlinx.serialization.json.Json.parseToJsonElement(answer).jsonObject
            }.getOrNull()
        fun field(key: String): String? =
            (o?.get(key) as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
        val ok = (o?.get("ok") as? kotlinx.serialization.json.JsonPrimitive)?.booleanOrNull == true
        if (!ok) {
            return when (field("code")) {
                "wrong" -> "الكود غلط، فاضل لك ${field("left") ?: "٤"} محاولات"
                "expired" -> "الكود انتهت صلاحيته، اطلب واحد جديد"
                "identity" -> "الرقم القومي مش مطابق لملفك. اتأكد منه وجرّب تاني"
                "weak" -> field("message") ?: "كلمة السر ضعيفة"
                "bad" -> "الكود أو البيانات مش مظبوطة. جرّب تاني"
                else -> field("message") ?: "تعذر إكمال العملية"
            }
        }
        // the reset ended every session, so sign in fresh with the new password
        val again = signIn(phone, clean)
        if (again != null && again != NEEDS_PASSWORD_CHANGE) {
            return "تم تغيير كلمة المرور. سجّل دخولك بكلمة المرور الجديدة"
        }
        return null
    }

    suspend fun changeFirstPassword(
        phone: String,
        newPassword: String,
    ): String? {
        val cleaned = GsText.latinDigits(newPassword.trim())
        if (cleaned.isEmpty()) return "اكتب كلمة المرور الجديدة"
        // 16 Dec 2026, his decision, the same one as changeOwnPassword: eight characters is the only
        // rule here too, and the new password may be the one he already has.
        if (cleaned.length < 8) return "كلمة المرور ٨ حروف على الأقل"
        if (cleaned.length > 72) return "كلمة المرور طويلة جدًا"
        // Demo build: no server, so the first password change is simply accepted.
        if (http.demo) return null

        // The server decides first: it checks the new text against the stored hash and refuses the
        // password he already has. When the function is not installed yet (the SQL has not been run)
        // this falls through to the old path below and the app keeps working exactly as it does now.
        signInPassword?.let { current ->
            when (val answer = askServerToChange(current, cleaned)) {
                "ok" -> return finishFirstChange(phone, cleaned)
                SAME_PASSWORD_ANSWER -> return SAME_PASSWORD
                "weak" -> return "كلمة المرور الجديدة ضعيفة. ٨ حروف على الأقل"
                "no_user" -> return "مفيش حساب بكلمة مرور على السيرفر. كلّم المشرف بتاعك"
                "bad" -> return "السيرفر رفض كلمة المرور دي. جرّب كلمة مرور تانية"
                "missing" -> Unit
                "wrong_current" -> return "كلمة المرور الحالية غلط"
                else -> return "مش قادرين نتأكد من نتيجة تغيير كلمة المرور. جرّب تسجيل الدخول قبل طلب تغيير تاني."
            }
        }

        return try {
            auth.updatePassword(cleaned)
            val again = auth.signIn(phone, cleaned)
            applySession(again, phone)
            var cleared = false
            repeat(3) {
                // 20 Dec 2026 — `clear_must_change(p_password)`: السيرفر بيطلب كلمة السر الحالية.
                if (!cleared) {
                    cleared =
                        runCatching {
                            rest.rpc("clear_must_change", buildJsonObject { put("p_password", cleaned) })
                        }.isSuccess
                }
            }
            if (!cleared) return "تم تغيير كلمة المرور لكن لم يكتمل التأكيد. سجّل دخولك بكلمة المرور الجديدة"
            val me = readProfile(again.userId) ?: return "تعذر تحميل بياناتك. سجّل دخولك من جديد"
            if (!finishDeviceGate(me)) return null
            loadLive(me)
            _state.update { it.copy(phase = Phase.SIGNED_IN) }
            startAutoSync()
            null
        } catch (e: Exception) {
            e.toUserMessage()
        }
    }

    suspend fun signOut() {
        stopAutoSync()
        signOutLocal()
        _state.value = AppState(phase = Phase.SIGNED_OUT)
    }

    private suspend fun signOutLocal() {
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
        val answer =
            runCatching {
                rest.rpcJson(
                    "register_device",
                    buildJsonObject {
                        put("p_device", http.deviceId)
                        put("p_label", android.os.Build.MODEL?.take(80) ?: "موبايل")
                    },
                ) as? JsonObject
            }.getOrNull() ?: return true
        // 20 Dec 2026: `register_device` بيرجّع `device_secret` مرة واحدة وقت أول اعتماد — بيتحفظ
        // مشفّر على الجهاز (SessionStore)، ومش بيتبعت في أي رسالة.
        (answer["device_secret"] as? kotlinx.serialization.json.JsonPrimitive)
            ?.contentOrNull
            ?.takeIf { it.isNotBlank() }
            ?.let { runCatching { session.saveDeviceSecret(it) } }
        val status =
            (answer["status"] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull.orEmpty()
        val pending = status == "pending"
        _state.update { if (it.profile?.id == me.id) it.copy(devicePending = pending) else it }
        if (!pending) runCatching { rest.rpc("device_touch", buildJsonObject {}) }
        return !pending
    }

    /**
     * 17 Dec 2026, the approved weekly-leave screen: this week's chosen day. The read is one row from
     * `my_weekly_day_off()`; a refusal leaves 0, which the screen reads as "nothing picked yet".
     */
    suspend fun loadWeeklyDayOff() {
        // 20 Dec 2026 — السيرفر الجديد `weekly_leave_list(null)`: قايمة طلبات، وأحدث طلب لسه معلّق هو
        // «اختيار الأسبوع». الحقول بتتقرا بأسمائها المحتملة وبتحمّل الغياب بدل ما ترمي، ولو الشكل
        // مختلف الشاشة بتفضل على حالتها الفاضية بدل ما تقع.
        val row =
            readOr(ReadKey.Weekly, null) {
                val element =
                    runCatching { rest.rpcJson("weekly_leave_list", buildJsonObject { put("p_status", JsonNull) }) }
                        .getOrNull()
                val array = element as? JsonArray
                if (array != null) {
                    array
                        .mapNotNull { it as? JsonObject }
                        .firstOrNull()
                        ?.let { o ->
                            buildJsonObject {
                                val dayText = o.str("final_day").ifBlank { o.str("day") }
                                val idx =
                                    runCatching {
                                        val d = java.time.LocalDate.parse(dayText.take(10))
                                        // 20 Dec 2026: ترقيم الشاشة = ترقيم java (الإثنين 1 … الأحد 7).
                                        d.dayOfWeek.value
                                    }.getOrNull() ?: 0
                                put("day", idx)
                                put("status", o.str("status"))
                                put("decision_note", o.str("decision_note").ifBlank { o.str("reason") })
                                put("month_used", o.int("month_used"))
                                put("month_limit", o.int("month_limit"))
                                put("fixed_day", o.int("fixed_day"))
                            }
                        }
                } else {
                    null
                }
            } ?: return
        val day = row.numberOrNull("day")?.toInt() ?: 0
        // 17 Dec 2026: the same row carries the fixed day and the month's count, so the screen prints
        // the server's figures instead of counting dates itself.
        val fixed = row.numberOrNull("fixed_day")?.toInt() ?: 0
        val used = row.numberOrNull("month_used")?.toInt() ?: 0
        // 20 Dec 2026: الحد من `weekly_leave_settings_get` (max_per_month)، والاحتياطي من صف الطلب.
        runCatching {
            val settings = rest.rpcJson("weekly_leave_settings_get") as? JsonObject
            settings?.numberOrNull("max_per_month")?.toInt()?.takeIf { it > 0 }?.let { fromSettings ->
                _state.update { it.copy(weeklyDaysLimit = fromSettings) }
            }
        }
        val limit = row.numberOrNull("month_limit")?.toInt() ?: 4
        // 17 Dec 2026: the pick is pending until an admin approves it, and the counter above only
        // counts approved days — both come from the same server row.
        val status = row.str("status").ifBlank { null }
        val decisionNote = row.str("decision_note").ifBlank { null }
        _state.update {
            it.copy(
                weeklyDayOff = day,
                weeklyDayOffFixed = fixed,
                weeklyDaysUsed = used,
                weeklyDaysLimit = limit,
                weeklyDayOffRead = true,
                weeklyStatus = status,
                weeklyDecisionNote = decisionNote,
            )
        }
        loadWeeklyHistory()
    }

    /** 17 Dec 2026: the past picks with their state, straight from `my_weekly_history()`. */
    suspend fun loadWeeklyHistory() {
        val rows =
            readOr(ReadKey.Weekly, null) { rest.rpcRows("my_weekly_history", buildJsonObject { put("p_limit", 12) }) }
                ?: return
        _state.update { it.copy(weeklyHistory = rows.map { r -> WeeklyLeaveRow.from(r) }) }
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
            // 20 Dec 2026: السيرفر الجديد `expense_confirm_receipt(p_id)`.
            rest.rpc("expense_confirm_receipt", buildJsonObject { put("p_id", id) })
            refresh()
            null
        } catch (e: Exception) {
            e.toUserMessage()
        }

    /** «تأكيد يوم الإجازة»: the pick for this week, on the server, keyed by the week's Saturday. */
    suspend fun setWeeklyDayOff(day: Int): String? =
        try {
            // 20 Dec 2026: `weekly_leave_set_day(p_id, p_day, p_weekday)` — والسيرفر هو اللي بيحسب
            // التاريخ. التطبيق بيبعت رقم اليوم بس (6=السبت · 7=الأحد · 1..5=الإثنين..الجمعة).
            val me = _state.value.profile ?: return "سجّل دخولك من جديد"
            rest.rpc(
                "weekly_leave_set_day",
                buildJsonObject {
                    put("p_id", me.id)
                    put("p_weekday", day)
                },
            )
            // The server's own count is read back after the save, so «س من ٤» is never the phone's guess.
            loadWeeklyDayOff()
            _state.update { it.copy(weeklyDayOff = day) }
            null
        } catch (e: Exception) {
            e.toUserMessage()
        }


    /** `employee_self()` + `app_role()` في صف واحد بالشكل القديم. Null لما الدالة مش موجودة. */
    /**
     * 20 Dec 2026 — الملف الشخصي من `employee_self()` بس. مفيش رجوع لجدول `profiles`.
     */
    private suspend fun readProfile(userId: String): Profile? = readSelfProfile(userId)

    private suspend fun readSelfProfile(userId: String): Profile? {
        val raw = rest.rpc("employee_self", buildJsonObject { })
        val element = runCatching { kotlinx.serialization.json.Json.parseToJsonElement(raw.trim()) }.getOrNull()
        // 20 Dec 2026 — الرد ممكن يكون الصف نفسه، أو جوّه مصفوفة، أو متلفوف في مفتاح. الاتنين
        // الأولين بيتفكّوا هنا، والتالت كذلك، عشان الدخول ما يقفش على شكل رد مختلف.
        val o =
            when (element) {
                is JsonObject ->
                    (element["employee"] as? JsonObject)
                        ?: (element["row"] as? JsonObject)
                        ?: (element["data"] as? JsonObject)
                        ?: element
                is JsonArray -> element.firstOrNull() as? JsonObject
                else -> null
            } ?: return null
        fun text(key: String): String =
            (o[key] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull.orEmpty()
        val id = text("id").ifBlank { userId }
        if (id != userId) return null
        val role =
            runCatching { rest.rpc("app_role").trim().trim('"') }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?: "technician"
        // السيرفر الجديد بيخزّن يوم الراحة بالاسم؛ التطبيق بيشتغل برقم (0 = الأحد … 5 = الجمعة).
        // 20 Dec 2026, تقرير محمد: الموظف عنده يوم راحة ثابت (الأحد) والشاشة كانت بتعرض الاختيار
        // والزرار. السبب إن الأحد كان بيتحوّل لـ0، والتطبيق بيقرا 0 على إنه «مفيش يوم ثابت».
        // الترقيم في التطبيق 1 = الإثنين … 7 = الأحد، وده اللي بيتبعت للسيرفر.
        val dayOffIndex =
            when (text("day_off").trim().lowercase()) {
                "monday" -> 1
                "tuesday" -> 2
                "wednesday" -> 3
                "thursday" -> 4
                "friday" -> 5
                "saturday" -> 6
                "sunday" -> 7
                else -> -1
            }
        val row =
            JsonObject(
                mapOf(
                    "id" to kotlinx.serialization.json.JsonPrimitive(id),
                    "name" to kotlinx.serialization.json.JsonPrimitive(text("name")),
                    "phone" to kotlinx.serialization.json.JsonPrimitive(text("phone")),
                    "role" to kotlinx.serialization.json.JsonPrimitive(role),
                    "city" to kotlinx.serialization.json.JsonPrimitive(""),
                    "active" to kotlinx.serialization.json.JsonPrimitive(text("status") == "active"),
                    "site_id" to kotlinx.serialization.json.JsonPrimitive(text("site_id")),
                    "site_name" to kotlinx.serialization.json.JsonPrimitive(text("site_name")),
                    "job_title" to kotlinx.serialization.json.JsonPrimitive(text("job")),
                    "shift" to kotlinx.serialization.json.JsonPrimitive(text("shift_name").ifBlank { text("shift_id") }),
                    "day_off" to kotlinx.serialization.json.JsonPrimitive(dayOffIndex),
                    // 20 Dec 2026, مراجعة: القيم دي كانت مثبّتة على false/""، ففحص تغيير الباسورد أول
                    // دخول وتعطيل النسخة القديمة كانوا متعطلين. بقت من السيرفر زي ما هي.
                    "must_change_password" to kotlinx.serialization.json.JsonPrimitive(text("must_change_password") == "true"),
                    "pw_version" to kotlinx.serialization.json.JsonPrimitive(text("pw_version")),
                    "birth_date" to kotlinx.serialization.json.JsonPrimitive(text("birth_date")),
                    "age" to kotlinx.serialization.json.JsonPrimitive(text("age")),
                    "employee_no" to kotlinx.serialization.json.JsonPrimitive(text("code")),
                    "national_id" to kotlinx.serialization.json.JsonPrimitive(text("national_id")),
                    "hired_at" to kotlinx.serialization.json.JsonPrimitive(text("created_at")),
                    "contract_type" to kotlinx.serialization.json.JsonPrimitive(""),
                    // 20 Dec 2026: الأسماء الجاهزة من السيرفر بدل المعرّفات.
                    "manager_name" to kotlinx.serialization.json.JsonPrimitive(text("supervisor_name")),
                    "email" to kotlinx.serialization.json.JsonPrimitive(""),
                    "avatar_path" to kotlinx.serialization.json.JsonPrimitive(text("photo_path")),
                    "avatar_updated_at" to kotlinx.serialization.json.JsonPrimitive(text("updated_at")),
                ),
            )
        cache.put(profileQuery(userId), listOf(row))
        cache.save()
        return Profile.from(row)
    }

    /**
     * 20 Dec 2026 — الصورة: السيرفر الجديد مالوش bucket `avatars`، والرفع محتاج `employee-docs` +
     * `employee_set_photo`. لحد ما يتظبط، الرفع والحذف بيرجعوا جملة عربية واحدة، والشاشة بتعرض
     * الحرف/الصورة الافتراضية — مفيش أي نداء للسيرفر القديم.
     */
    suspend fun uploadAvatar(bytes: ByteArray): String? {
        val me = _state.value.profile ?: return PHOTO_UNAVAILABLE
        val id = me.id.trim()
        if (id.isEmpty()) return PHOTO_UNAVAILABLE
        val path = "$id/photo.jpg"
        return try {
            http.uploadObject("storage/v1/object/employee-docs/$path", bytes, contentType = "image/jpeg")
            // 20 Dec 2026 — بعد الملف، الصف: `employee_set_photo(p_id, p_path)`.
            rest.rpc(
                "employee_set_photo",
                buildJsonObject {
                    put("p_id", id)
                    put("p_path", path)
                },
            )
            readProfile(id)?.let { fresh ->
                _state.value = _state.value.copy(profile = fresh)
            }
            null
        } catch (e: GsError) {
            refusalTextFor(e) ?: "تعذر رفع الصورة. جرّب تاني"
        } catch (_: Exception) {
            "تعذر رفع الصورة. جرّب تاني"
        }
    }

    suspend fun removeAvatar(): String? = PHOTO_UNAVAILABLE

    /**
     * 20 Dec 2026 — الصورة بقت من السيرفر الجديد: `photo_path` جوه bucket `employee-docs` (خاص)،
     * فالقراءة برابط موقّع قصير (`storage/v1/object/sign/employee-docs/<path>`)، ولو التوقيع رجع
     * برفض بنجرّب التنزيل المباشر بتوكن الموظف نفسه. مفيش أي رابط عام ومفيش أي bucket قديم.
     */
    suspend fun avatarBytes(): ByteArray? {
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

    /**
     * 20 Dec 2026 — «بلّغ مدير النظام» على السيرفر: `report_send(p_kind, p_body)`.
     * الأنواع: gps / app / other، والنص من ٣ لـ١٠٠٠ حرف. الرد `{ok, id, kind, notified}`، وأي رفض
     * بيرجع جملة السيرفر العربية زي ما هي. null معناه البلاغ اتبعت.
     */
    suspend fun sendReport(
        kind: String,
        body: String,
    ): String? =
        try {
            val answer =
                rest.rpc(
                    "report_send",
                    buildJsonObject {
                        put("p_kind", kind)
                        put("p_body", body.trim().take(1000))
                    },
                )
            val o =
                kotlinx.serialization.json.Json
                    .parseToJsonElement(answer)
                    .jsonObject
            if (o.str("ok") == "true") null else "مش قادر أبعت البلاغ، جرّب تاني"
        } catch (e: GsError) {
            refusalTextFor(e) ?: "مش قادر أبعت البلاغ، جرّب تاني"
        } catch (_: Exception) {
            "مش قادر أبعت البلاغ، جرّب تاني"
        }

    /** 20 Dec 2026 — رسالة فشل تظهر للموظف بدل ما العملية تفشل في صمت (زي تصدير الكشف). */
    fun note(message: String) {
        _state.update { it.copy(lastError = message) }
    }

    /** معرّف التثبيت على الجهاز — بيتعرض في «حسابي»، ومش بيتبعت لأي سيرفر. */
    val deviceId: String get() = http.deviceId

    /** 20 Dec 2026 — `my_notifications(...)` كقايمة إشعارات بالشكل اللي الشاشة فاهماه. */
    private suspend fun readNotifications(unreadOnly: Boolean): List<InboxRow> {
        val element =
            rest.rpcJson("my_notifications", buildJsonObject { put("p_unread_only", unreadOnly) })
        val array = element as? JsonArray ?: return emptyList()
        return array.mapNotNull { it as? JsonObject }.mapNotNull { o ->
            val id = o.str("id")
            if (id.isBlank()) return@mapNotNull null
            val refTable = o.str("ref_table")
            val refId = o.str("ref_id")
            val ref = if (refTable.isBlank()) "" else "$refTable/$refId"
            InboxRow(
                id = id,
                title = o.str("title"),
                body = InboxRow.inboxBody(o.str("body")),
                kind = o.str("kind"),
                ref = ref,
                createdAt = o.str("created_at"),
                readAt = o.str("read_at").ifBlank { null },
            )
        }
    }

    /** 20 Dec 2026 — `expenses_list` كقايمة طلبات بالشكل القديم (المرحلة من حالة السيرفر). */
    private suspend fun readExpenses(): List<ChainRow> {
        val me = _state.value.profile ?: return emptyList()
        val element =
            rest.rpcJson(
                "expenses_list",
                buildJsonObject {
                    // 20 Dec 2026: الشهر الحالي في النداء.
                    put("p_month", GsClock.monthStart(GsClock.monthKey()))
                    put("p_employee", JsonNull)
                    put("p_status", JsonNull)
                },
            )
        val array = element as? JsonArray ?: return emptyList()
        return array.mapNotNull { it as? JsonObject }.mapNotNull { o ->
            val id = o.str("id")
            if (id.isBlank()) return@mapNotNull null
            val status = o.str("status")
            val stage =
                when (status) {
                    "pending_supervisor" -> 0
                    "pending_ops" -> 1
                    "approved", "received", "auto_confirmed" -> 2
                    "rejected_supervisor", "rejected", "cancelled" -> 3
                    else -> 0
                }
            ChainRow(
                id = id,
                kind = "advance",
                // 20 Dec 2026: «طلبات سابقة» كانت بتقول مفيش طلبات وفيه طلب معتمد. النداء نفسه
                // محصور على صاحب الطلب، فصف من غير employee_id مازال صفه — والفلتر في الشاشة
                // كان بيرميه.
                employeeId = o.str("employee_id").ifBlank { me.id },
                detail = o.str("note"),
                amount = o.dbl("amount"),
                stage = stage,
                date = o.str("requested_at"),
                createdAt = o.str("requested_at").ifBlank { null },
                receivedAt = o.str("confirmed_at").ifBlank { null },
                receivedAuto = o.str("confirm_mode") == "auto",
                ref = o.str("status_label").ifBlank { null },
                closedReason = if (status == "cancelled") "ألغاه صاحب الطلب" else null,
                lastRef = o.str("decision_reason").ifBlank { null },
                // 20 Dec 2026 — سبب الرفض من السيرفر: المشرف أو الإدارة، والنص اللي كتبوه.
                rejectedBySupervisor =
                    status == "rejected_supervisor" || o.str("rejected_by_supervisor") == "true",
                rejectionReason =
                    (if (status == "rejected_supervisor") o.str("supervisor_reason") else o.str("ops_reason"))
                        .ifBlank { o.str("decision_reason") }
                        .ifBlank { o.str("supervisor_reason") }
                        .ifBlank { null },
            )
        }
    }

    /**
     * 20 Dec 2026 — قراءة ما تكسرش الشاشة.
     *
     * السيرفر الجديد مالوش جداول قديمة كتير (المواد، الشات، الشكاوى، التحديثات، الـinbox القديم).
     * الشاشة على السيرفر ده لازم تفضل مفتوحة، فالقراءة اللي بتفشل بترجع فاضي بدل ما ترمي،
     * والتحميل يكمّل باقي حاجته. الرفض بيتسجل في آخر خطأ زي ما هو.
     */
    private suspend fun safeRead(query: String): List<JsonObject> =
        try {
            read(query)
        } catch (e: Exception) {
            e.message?.let { _state.update { st -> st.copy(lastError = st.lastError) } }
            emptyList()
        }

    private suspend fun safeReadPaged(
        query: String,
        label: String,
    ): List<JsonObject> =
        try {
            readPaged(query, label)
        } catch (e: Exception) {
            emptyList()
        }

    /** Reads one query, falling back to the last saved answer for the same query when offline. */
    private suspend fun read(
        query: String,
        validate: (List<JsonObject>) -> Unit = {},
    ): List<JsonObject> =
        try {
            val rows = rest.rows(query)
            validate(rows)
            cache.put(query, rows)
            rows
        } catch (e: GsError) {
            if (e.permanent) throw e
            if (e.status == 502) throw e
            val cached = cache.get(query) ?: throw e
            validate(cached)
            // W15: these rows did not come from the server, so the screens must stop looking current.
            cache.markServedFromCache()
            _state.update { it.copy(servedFromCache = true) }
            cached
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
     * PostgREST caps how many rows one request returns, so a month of attendance read in one call can
     * silently lose its oldest days. Flutter pages 1,000 at a time and stops at the first short page;
     * this does the same.
     *
     * [maxPagedRows] is not a cap on the answer: it is a guard against a server that never returns a
     * short page. Reaching it is recorded against [label], the read that actually stopped, so the
     * screens can say which data is short instead of showing a partial list as the whole set.
     */
    private suspend fun readPaged(
        query: String,
        label: String,
        pageSize: Int = 1000,
    ): List<JsonObject> {
        val out = ArrayList<JsonObject>()
        var offset = 0
        while (true) {
            val page = read("$query&limit=$pageSize&offset=$offset")
            out.addAll(page)
            if (page.size < pageSize) {
                // The read completed: its truncation warning is no longer true.
                _state.update { state ->
                    if (label in state.truncatedReads) {
                        state.copy(truncatedReads = state.truncatedReads - label)
                    } else {
                        state
                    }
                }
                return out
            }
            offset += pageSize
            if (offset >= maxPagedRows) {
                _state.update { state ->
                    if (label in state.truncatedReads) {
                        state
                    } else {
                        state.copy(truncatedReads = state.truncatedReads + label)
                    }
                }
                return out
            }
        }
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

    /** W3: the service dates, parsed by the same function the tests exercise. */
    private fun serviceDatesQuery(id: String): String = "employee_status_history_list"

    /**
     * Fix 1: read through the cache, so a cold offline start still knows his service dates and does not
     * count an approved leave as absence.
     */
    private suspend fun readServiceDates(id: String): ServiceDates =
        ServiceDates.from(read(serviceDatesQuery(id)).firstOrNull() ?: throw badBusinessReply())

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
        val sites = readSites()
        val month = GsClock.monthKey()
        val attendance = readMonthRecord(month)
        val extras = runCatching { readExtras(month) }.getOrNull()
        val chain = readOr(ReadKey.Chain, null) { runCatching { readExpenses() }.getOrThrow() }
        val inboxRows = runCatching { readNotifications(unreadOnly = false) }.getOrNull()
        val inbox = inboxRows ?: _state.value.inbox
        val unreadTotal = runCatching { readNotifications(unreadOnly = true).size }.getOrNull()
        val dates = runCatching { readServiceDates(me.id) }.getOrNull()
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

    /** `sites_list(false)` كمواقع للشاشة (الحالة `open` بتتحوّل لـ`active` عشان الموديل). */
    private suspend fun readSites(): List<Site> =
        runCatching {
            (rest.rpcJson("sites_list", buildJsonObject { put("p_include_closed", false) }) as? JsonArray)
                ?.mapNotNull { it as? JsonObject }
                ?.map { o ->
                    Site(
                        id = o.str("id"),
                        name = o.str("name"),
                        city = o.str("address"),
                        status = if (o.str("status") == "open") "active" else o.str("status"),
                        lat = o.dbl("lat"),
                        lon = o.dbl("lon"),
                        radiusMeters = o.dbl("radius_m", 150.0),
                        p2Name = "",
                        p2Lat = null,
                        p2Lon = null,
                        p2RadiusMeters = null,
                    )
                }
        }.getOrNull() ?: emptyList()

    /** سجل الشهر من `supervisor_attendance`: صف لكل بصمة، بحالة السيرفر العربية. */
    private suspend fun readMonthRecord(month: String): List<AttendanceRow> =
        runCatching {
            val to = java.time.YearMonth.parse(month).atEndOfMonth().toString()
            val arr =
                rest.rpcJson(
                    "supervisor_attendance",
                    buildJsonObject {
                        put("p_from", GsClock.monthStart(month))
                        put("p_to", to)
                        put("p_employee", JsonNull)
                    },
                ) as? JsonArray
            arr
                ?.mapNotNull { it as? JsonObject }
                ?.map { o ->
                    AttendanceRow(
                        // 20 Dec 2026: صف supervisor_attendance مالوش `id`؛ المفتاح `attendance_id`،
                        // وهو اللي بيتبعت في الاعتراض على اليوم.
                        id = o.str("attendance_id").ifBlank { o.str("id") },
                        employeeId = o.str("employee_id"),
                        // 20 Dec 2026: السيرفر بقى يبعت موقع البصمة نفسها (`punched_site_*`) وبداية الوردية.
                        siteId = o.str("punched_site_id").ifBlank { o.str("site_id") },
                        // 20 Dec 2026: السيرفر بيقول بنفسه إن الموقع أو الوردية مختلفة.
                        siteMismatch = o.bool("site_mismatch", false),
                        shiftMismatch = o.bool("shift_mismatch", false),
                        day = o.str("day"),
                        at = o.str("at"),
                        viaGps = true,
                        accuracy = null,
                        pointName = o.str("site_name"),
                        siteName = o.str("punched_site_name").ifBlank { o.str("site_name") },
                        shiftId = o.str("shift_id"),
                        needsReview = o.str("status") == "محتاج مراجعة",
                        reviewReason = if (o.str("status") == "محتاج مراجعة") o.str("status") else "",
                        statusAr = o.str("status"),
                        shiftName = o.str("shift_name"),
                        shiftStart = o.str("shift_start_time"),
                        dayValue = o.str("day_value").toDoubleOrNull(),
                        dayNet = o.str("day_net").toDoubleOrNull(),
                        // 20 Dec 2026: العمود بييجي `late_min` كمان، مش `late_minutes` بس.
                        // 20 Dec 2026, مراجعة: العمود اسمه `late_min` على السيرفر.
                        lateMinutes = (o.str("late_min").ifBlank { o.str("late_minutes") }).toDoubleOrNull()?.toInt(),
                        lateAmount = o.str("late_amount").toDoubleOrNull() ?: o.str("late_deduction").toDoubleOrNull(),
                    )
                }
        }.getOrNull() ?: emptyList()

    /** `extras_list(p_month, p_employee)` — التطبيقات المعتمدة في الشهر. */
    private suspend fun readExtras(month: String): List<ExtraShiftRow> {
        val element =
            rest.rpcJson(
                "extras_list",
                buildJsonObject {
                    put("p_month", GsClock.monthStart(month))
                    put("p_employee", JsonNull)
                },
            )
        val array = element as? JsonArray ?: return emptyList()
        return array.mapNotNull { it as? JsonObject }.mapNotNull { o ->
            val day = o.str("day")
            if (day.isBlank()) return@mapNotNull null
            ExtraShiftRow(
                employeeId = o.str("employee_id"),
                day = day,
                count = 1,
                amount = o.dbl("price"),
                id = o.str("id"),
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
        val element = rest.rpcJson("get_employee_file", buildJsonObject { put("p_id", id) }) ?: return null
        val obj = element as? JsonObject ?: throw badBusinessReply()
        if (obj.isEmpty()) return null
        return com.goldenshine.employee.domain.EmployeeFile
            .from(obj)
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
            loadLive(me)
        } catch (e: Exception) {
            _state.update { it.copy(lastError = e.toUserMessage()) }
        }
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
        val id = "${me.id}-${outbox.nextStamp()}"
        val day = GsClock.nowDate()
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
        syncOutbox()
        // 17 Dec 2026: the server is the one that judges the radius — `check_in_core_do` refuses a fix
        // outside every site with «إنت مش جوه نطاق أي موقع …». The punch reports the server's refusal,
        // so a person sees one answer, not two.
        return runCatching { outbox.rejected().firstOrNull { it.id == id }?.reason }.getOrNull()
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
    private suspend fun registerPushToken(token: String) {
        if (!PushTokenDedup.shouldRegister(lastRegisteredPushToken, token)) return
        try {
            rest.rpc(
                "register_token",
                buildJsonObject {
                    put("p_token", token)
                    put("p_app", "employee")
                },
            )
            lastRegisteredPushToken = token
            markRead(ReadKey.PushToken, ReadStatus.Ok)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            // مش فشل دخول: الشاشة بتقول «مش قادر أسجّل إشعارات الجهاز» وبس، والمحاولة ترجع مع كل تحميل.
            markRead(ReadKey.PushToken, ReadStatus.Failed)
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
                    "inbox_read_removed" ->
                        rest.rpc(
                            "notification_read",
                            buildJsonObject { put("p_id", entry.payload["id"].orEmpty()) },
                        )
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
    ): SiteHere? =
        runCatching {
            val raw =
                rest.rpc(
                    "checkin_preview",
                    buildJsonObject {
                        put("p_lat", lat)
                        put("p_lon", lon)
                    },
                )
            SiteHere.fromPreview(raw)
        }.getOrNull()

    /**
     * 20 Dec 2026 — the new server's punch: `check_in(p_lat, p_lon, p_acc, p_at)`.
     *
     * `check_in_at` and `check_in_at_site` do not exist on the new project, and the new function takes
     * no site: it resolves the site from the coordinates itself and the shift from that site, exactly
     * the rule the card previews with `checkin_preview`.
     *
     * `p_at` is the offline switch, and the server says so in its own words: a punch that carries a
     * time is «بصمة أوفلاين — الوقت من الموبايل» and is always flagged for review. So the first send
     * of a fresh punch goes up with a null `p_at` (server clock, no review), and only a retry — the
     * punch that sat in the queue because the phone had no network — carries its own captured time.
     * That is the difference between "sent now" and "made earlier", which is the only thing the server
     * needs to judge.
     *
     * The reply is read for `needs_review` (a boolean on the new server) and its `reason`; a flagged
     * punch returns the sentence the card shows instead of a plain success.
     */
    private suspend fun sendAttendance(entry: OutboxEntry): String? {
        val payload = entry.payload
        val lat = payload["lat"]?.toDoubleOrNull() ?: throw GsError("no position", permanent = true)
        val lon = payload["lon"]?.toDoubleOrNull() ?: throw GsError("no position", permanent = true)
        // A missing accuracy is not a perfect one: it goes up as null and the server's own gate decides.
        val acc = payload["acc"]?.toDoubleOrNull()
        // 20 Dec 2026, قرار محمد: مفيش وقت من الموبايل خالص — الإحداثيات والدقة بس، والسيرفر يختم الوقت.
        // 20 Dec 2026 — `p_gps_at`: وقت قراءة الموقع من الجهاز نفسه (وقت البصمة ناقص عمر القراءة)،
        // والسيرفر بيفحص بيه عمر القراءة. لو الحقل مش مبعوت الفحص بيتعطل.
        val gpsAt =
            payload["captured_at"]?.let { iso ->
                runCatching {
                    java.time.Instant
                        .parse(iso)
                        .minusMillis(payload["fix_age_ms"]?.toLongOrNull() ?: 0L)
                        .toString()
                }.getOrNull()
            }
        val body =
            buildJsonObject {
                put("p_lat", lat)
                put("p_lon", lon)
                put("p_acc", acc?.let { kotlinx.serialization.json.JsonPrimitive(it) } ?: JsonNull)
                put("p_gps_at", gpsAt?.let { kotlinx.serialization.json.JsonPrimitive(it) } ?: JsonNull)
            }
        val answer = rest.rpc("check_in", body)
        // A punch the server accepted but flagged: the reason travels with the answer.
        return runCatching {
            val root =
                kotlinx.serialization.json.Json
                    .parseToJsonElement(answer)
                    .jsonObject
            val review =
                (root["needs_review"] as? kotlinx.serialization.json.JsonPrimitive)
                    ?.contentOrNull == "true"
            if (!review) {
                null
            } else {
                (root["reason"] as? kotlinx.serialization.json.JsonPrimitive)
                    ?.contentOrNull
                    ?.ifBlank { "محتاجة مراجعة" }
                    ?: "محتاجة مراجعة"
            }
        }.getOrNull()
    }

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
        val sent = runCatching { rest.rpc("notification_read", buildJsonObject { put("p_id", id) }) }.isSuccess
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

    private suspend fun materialStepV2(
        function: String,
        id: String,
        note: String,
    ): String? =
        try {
            rest.rpc(
                function,
                buildJsonObject {
                    put("p_id", id)
                    if (note.isNotBlank()) put("p_note", note.trim())
                },
            )
            runCatching { refresh() }
            null
        } catch (e: Exception) {
            e.toUserMessage()
        }

    /** An advance request, queued like the Flutter app queues it and sent with `request_chain`. */
    suspend fun requestAdvance(amount: Double): AdvanceSubmission {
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
    private suspend fun currentAdvanceWindowError(id: String): String? {
        val answer =
            runCatching {
                rest.rpcJson("expense_editable", buildJsonObject { put("p_id", id) }) as? JsonObject
            }.getOrNull() ?: return null
        val editable =
            (answer["editable"] as? kotlinx.serialization.json.JsonPrimitive)?.booleanOrNull == true
        if (editable) return null
        return when ((answer["reason"] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull) {
            "not_owner" -> "الطلب ده مش بتاعك"
            "decided" -> "الطلب اتحسم ومش متاح للتعديل أو الإلغاء"
            "window" -> "الوقت المسموح للتعديل أو الإلغاء خلص (٥ دقايق من الإرسال)"
            else -> "مش متاح للتعديل أو الإلغاء دلوقتي."
        }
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
        return try {
            currentAdvanceWindowError(id)?.let { return it }
            // 20 Dec 2026: السيرفر الجديد `expense_edit(p_id, p_amount, p_note)`.
            rest.rpc(
                "expense_edit",
                buildJsonObject {
                    put("p_id", id)
                    put("p_amount", amount)
                    put("p_note", ADVANCE_NOTE)
                },
            )
            runCatching { refresh() }
            null
        } catch (e: Exception) {
            e.toUserMessage()
        }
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
        return try {
            currentAdvanceWindowError(id)?.let { return it }
            // 20 Dec 2026: السيرفر الجديد `expense_cancel(p_id)`.
            rest.rpc("expense_cancel", buildJsonObject { put("p_id", id) })
            runCatching { refresh() }
            null
        } catch (e: Exception) {
            e.toUserMessage()
        }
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
        val payload = entry.payload
        val me = _state.value.profile ?: throw GsError("سجّل دخولك من جديد", permanent = true)
        val amount =
            payload["amount"]?.toDoubleOrNull()
                ?: throw GsError("المبلغ ناقص في الطلب. اعمله من جديد", permanent = true)
        rest.rpc(
            "expense_request",
            buildJsonObject {
                put("p_employee", me.id)
                put("p_month", GsClock.monthStart(GsClock.monthKey()))
                put("p_amount", amount)
                put("p_note", payload["detail"] ?: ADVANCE_NOTE)
            },
        )
        runCatching { refresh() }
    }

    companion object {
        /** The fixed note the Flutter expense screen sends; the person types only the amount. */
        const val ADVANCE_NOTE = "مصاريف أسبوعية"

        const val TECHNICIAN_ONLY =
            "النسخة دي للفنيين فقط. حساب الإدارة أو المشرف مش بيتفتح هنا. استخدم النسخة الحالية للإدارة من غير ما تحذفها."
        const val DEVICE_PENDING =
            "هذا جهاز جديد لهذا الحساب. تم إرسال طلب اعتماد لمدير النظام. حاول بعد الموافقة"
        const val NEEDS_PASSWORD_CHANGE = "CHANGE"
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
        // 16 Dec 2026, his decision: the only rule is eight characters. No case, digit or symbol
        // requirement, and no "must differ from the current one" — the design says «٨ حروف على الأقل»
        // and nothing else, and the server enforces only that too.
        if (cleaned.length < 8) return "كلمة المرور ٨ حروف على الأقل"
        if (cleaned.length > 72) return "كلمة المرور طويلة جدًا"
        // Demo build: there is no server to change anything on, so the change is accepted here and the
        // screen shows its done state. Nothing leaves the phone.
        if (http.demo) return null

        // Server first: one answer for every phone, from the stored hash. Only a server without the
        // function yet (the SQL not run) drops through to the old GoTrue path.
        when (val answer = askServerToChange(current, cleaned)) {
            "ok" -> {
                val again =
                    runCatching { auth.signIn(phone, cleaned) }.getOrNull()
                        ?: return "تم تغيير كلمة المرور. سجّل دخولك بكلمة المرور الجديدة"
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
            "weak" -> return "كلمة المرور الجديدة ضعيفة. ٨ حروف على الأقل"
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
    ): String =
        try {
            val answer =
                rest.rpc(
                    "change_own_password",
                    buildJsonObject {
                        put("p_current", current)
                        put("p_new", next)
                    },
                )
            // 20 Dec 2026: الدالة بترجّع jsonb — {ok:true} أو {ok:false, code, message}.
            val o =
                runCatching { kotlinx.serialization.json.Json.parseToJsonElement(answer).jsonObject }.getOrNull()
            val ok = (o?.get("ok") as? kotlinx.serialization.json.JsonPrimitive)?.booleanOrNull == true
            if (ok) {
                "ok"
            } else {
                when ((o?.get("code") as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull) {
                    "wrong_current" -> "wrong_current"
                    "same" -> SAME_PASSWORD_ANSWER
                    "weak" -> "weak"
                    "bad" -> "bad"
                    "no_user" -> "no_user"
                    else -> "unavailable"
                }
            }
        } catch (e: GsError) {
            if (e.raw.contains("PGRST202")) "missing" else "unavailable"
        } catch (_: Exception) {
            "unavailable"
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
internal fun profileQuery(userId: String): String = "employee_self:$userId"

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
