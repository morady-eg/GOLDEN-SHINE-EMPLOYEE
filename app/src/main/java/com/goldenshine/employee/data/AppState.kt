package com.goldenshine.employee.data

import com.goldenshine.employee.core.GsClock
import com.goldenshine.employee.domain.AppUpdateRow
import com.goldenshine.employee.domain.AttendanceRow
import com.goldenshine.employee.domain.AttendanceRules
import com.goldenshine.employee.domain.BonusRow
import com.goldenshine.employee.domain.ChainRow
import com.goldenshine.employee.domain.CheckInPolicy
import com.goldenshine.employee.domain.DeductionRow
import com.goldenshine.employee.domain.EmployeeSiteLink
import com.goldenshine.employee.domain.ExtraShiftRow
import com.goldenshine.employee.domain.InboxRow
import com.goldenshine.employee.domain.MachineType
import com.goldenshine.employee.domain.MaterialLookup
import com.goldenshine.employee.domain.MaterialRequestRow
import com.goldenshine.employee.domain.PayReads
import com.goldenshine.employee.domain.PayrollLockRow
import com.goldenshine.employee.domain.PenaltyRow
import com.goldenshine.employee.domain.Permissions
import com.goldenshine.employee.domain.Profile
import com.goldenshine.employee.domain.ReadKey
import com.goldenshine.employee.domain.ReadStatus
import com.goldenshine.employee.domain.ShiftCoverage
import com.goldenshine.employee.domain.Site
import java.time.LocalDate

enum class Phase { BOOTING, SIGNED_OUT, SIGNED_IN }

/**
 * Everything the technician app shows, in one immutable snapshot.
 *
 * One state object for the whole app rather than one per screen: the Flutter app works the same way
 * (one repository that notifies every screen), and keeping that shape is what lets a screen be
 * compared between the two builds line by line.
 */
data class AppState(
    val phase: Phase = Phase.BOOTING,
    val bootMessage: String? = null,
    val offline: Boolean = false,
    val servedFromCache: Boolean = false,
    /** The phone is signed in but the operations manager has not approved it yet. */
    val devicePending: Boolean = false,
    /**
     * 23 Dec 2026 — السيرفر رد `must_change_password`: كل مسار مقفول (403) لحد ما كلمة السر تتغير،
     * فشاشة الدخول بتفتح على «حدد كلمة السر الجديدة» بدل ما تفضل تقول «لازم تغيّر كلمة السر».
     */
    val mustChangePasswordFirst: Boolean = false,
    val profile: Profile? = null,
    /** 23 Dec 2026 — اعتراضاته هو، من `GET /me/objections`، بحالتها وسبب القرار. */
    val myObjections: List<com.goldenshine.employee.domain.MyObjectionRow> = emptyList(),
    /**
     * 18 Dec 2026, the owner's decision: the server's own answers, read once at open. Null means the
     * reply has not arrived — the screens still draw, and every write button that depends on a
     * permission stays hidden until it does.
     */
    val permissions: Permissions? = null,
    /**
     * 18 Dec 2026: one entry per read from the server, set by the repository and read by every screen
     * that prints a figure. A key that is absent was never asked; a key at [ReadStatus.Failed] means the
     * screen must print «—» and one sentence instead of the number it still holds.
     */
    val reads: Map<ReadKey, ReadStatus> = emptyMap(),
    /** The short code of the last failure for each read, printed beside the sentence (S401, N, P). */
    val readCodes: Map<ReadKey, String> = emptyMap(),
    val sites: List<Site> = emptyList(),
    val links: List<EmployeeSiteLink> = emptyList(),
    val attendance: List<AttendanceRow> = emptyList(),
    /** 22 Dec 2026 — كل أيام الشهر من `calendar` بتاع السيرفر، للكالندر. */
    val calendar: List<AttendanceRow> = emptyList(),
    val rules: AttendanceRules = AttendanceRules.EMPTY,
    /**
     * 112: the live shift starts, read from `app_settings.attend_rules`'s `shifts` list, keyed by both
     * the shift's name and its id.
     *
     * The rules version in force carries only «صباحي» and «مسائي», and not one technician is on either
     * name, so every start resolved from the version alone came back null: the card could never close
     * and the fifteen minutes before the next shift never arrived. This is display and gating only —
     * the server still decides which shift a check-in belongs to.
     */
    val liveShiftStarts: Map<String, String> = emptyMap(),
    /** The rules version of each month that has been loaded, so a past month is priced by its own version. */
    val monthRules: Map<String, AttendanceRules> = emptyMap(),
    val materialRequests: List<MaterialRequestRow> = emptyList(),
    val materialLookups: List<MaterialLookup> = emptyList(),
    /** Approved one-time day-off swaps for this person: "empId|originalDate" -> the new day off. */
    val dayOffSwaps: Map<String, String> = emptyMap(),
    val workStart: String? = null,
    val suspendedFrom: String? = null,
    val leftAt: String? = null,
    val machineTypes: List<MachineType> = emptyList(),
    val chain: List<ChainRow> = emptyList(),
    /** 18 Dec 2026: his objections on days that management has not acted on yet, newest first. */
    val objectionPending: List<String> = emptyList(),
    val chainRead: Boolean = false,
    /** 20 Dec 2026 — لكل طلب مصروف معلّق: هل السيرفر بيسمح بتعديله/إلغائه دلوقتي (`expense_editable`). */
    val editableExpenses: Map<String, Boolean> = emptyMap(),
    val queuedAdvanceRefs: Set<String> = emptySet(),
    val inbox: List<InboxRow> = emptyList(),
    val update: AppUpdateRow? = null,
    val pendingSync: Int = 0,
    /** B4: a queued check-in is waiting, as opposed to any queued write. */
    val attendanceWaiting: Boolean = false,
    /** 3.2: when the oldest queued check-in was made, so the screen can say how long it has waited. */
    val attendanceWaitingSinceMillis: Long? = null,
    /** 3.3: writes the server refused, newest first. Kept on the phone and never shown before. */
    val rejectedWrites: List<RejectedEntry> = emptyList(),
    /** Item N5: queue entries housekeeping removed for other accounts, so they are not just gone. */
    val prunedWrites: List<PrunedEntry> = emptyList(),
    /** True when the pruned history could not be written — shown, never swallowed. */
    val pruneWriteFailed: Boolean = false,
    /** The age housekeeping uses, so the sentence on screen is the value that was applied. */
    val pruneAfterDays: Long = 3L,
    /**
     * 4.3: true when the app opened on the cached snapshot without asking the server whether this
     * device is still approved. It changes no authorisation — nothing is sent and nothing is allowed
     * that the server would refuse — it only stops the app from implying an approval it has not got.
     */
    val approvalUnchecked: Boolean = false,
    val checkInRefusal: String? = null,
    val lastError: String? = null,
    val busy: Boolean = false,
    /** The base salary from `my_pay`; null until it has been read. */
    val payBase: Double? = null,
    /** The per-shift price inputs from `my_pay`: a fixed price wins over the multiplier. */
    val payExtraMult: Double? = null,
    val payExtraFixed: Double? = null,
    /** The server returned no pay row: management hid the salary from this account. */
    val payHidden: Boolean = false,
    /** `deductions`: approved advances and expenses. A voided row never subtracts. */
    val deductions: List<DeductionRow> = emptyList(),
    val extraShifts: List<ExtraShiftRow> = emptyList(),
    /**
     * 17 Dec 2026: the server accepted this punch but flagged it (a site or a shift that is not his,
     * a weak GPS signal). The card says «في انتظار مراجعة مدير النظام» with this reason, never a
     * plain success, and never a refusal.
     */
    val checkInReview: String? = null,
    /**
     * 17 Dec 2026, the approved weekly-leave screen: the day this person picked for the current week,
     * 1 = Monday … 7 = Sunday (the same numbering `profiles.day_off` uses), 0 when nothing is picked.
     * An employee whose file carries a fixed day off never reads this.
     */
    val weeklyDayOff: Int = 0,
    /**
     * 17 Dec 2026: the same read also answers the two figures the screen prints — the day fixed in the
     * person's file (0 when there is none) and how many days this month already hold a pick. Both come
     * from `my_weekly_day_off()` so the screen and the server can never print two different numbers.
     */
    val weeklyDayOffFixed: Int = 0,
    val weeklyDaysUsed: Int = 0,
    /** 23 Dec 2026 — الحد من رد السيرفر (`month_limit`). null = السيرفر مابعتش رقم، والشاشة تعرض اليوم الثابت بس. */
    val weeklyDaysLimit: Int? = null,
    /** 23 Dec 2026 — الأيام المعلّقة من السيرفر (`pending_leave_days_count` + تواريخها). */
    val weeklyPendingDays: Int? = null,
    val weeklyPendingDates: List<String> = emptyList(),
    /** 23 Dec 2026 — إجمالي أيام الإجازة في الشهر (`leave_days_total_count`). */
    val weeklyDaysTotal: Int? = null,
    /** True once `my_weekly_day_off()` has answered, so the screen never prints a figure it has not read. */
    val weeklyDayOffRead: Boolean = false,
    /** 17 Dec 2026: this week's pick is pending until an admin decides; the word comes from the server. */
    val weeklyStatus: String? = null,
    val weeklyDecisionNote: String? = null,
    /** Every pick so far, newest week first, from `my_weekly_history()`. */
    val weeklyHistory: List<com.goldenshine.employee.domain.WeeklyLeaveRow> = emptyList(),
    /** The admin's bonuses, read from the server once that table exists. */
    val bonuses: List<BonusRow> = emptyList(),
    /**
     * 17 Dec 2026, his rule: every figure of a month comes from the server (`gs_my_month`), keyed by
     * "YYYY-MM". A month that is missing here is a month whose numbers are not known yet — the screens
     * say that, and never compute one themselves.
     */
    val monthCalc: Map<String, com.goldenshine.employee.domain.MonthCalc> = emptyMap(),

    /** 20 Dec 2026: راتب الشهر من السيرفر الجديد (`my_payslip`)، شهر بشهر. */
    val serverPay: Map<String, com.goldenshine.employee.domain.ServerPay> = emptyMap(),
    /**
     * 17 Dec 2026, the review's note: the badge must not be counted from the notices the screen happened
     * to load (that read is capped). This is the server's own count of every unread notice for this
     * account, read as ids only; the loaded list is the fallback until the first answer arrives.
     */
    val unreadFromServer: Int? = null,
    /** Approved penalties from `records`. A pending one is not part of the net. */
    val penalties: List<PenaltyRow> = emptyList(),
    /** 20 Dec 2026: لائحة الجزاءات من السيرفر (`penalty_items_list`) — الشاشة بتعرضها زي ما هي. */
    val penaltyCatalog: List<com.goldenshine.employee.domain.PenaltyItem> = emptyList(),
    /** 20 Dec 2026: بنجيب اللائحة دلوقتي. */
    val penaltyCatalogLoading: Boolean = false,
    /** 20 Dec 2026: النداء فشل — الشاشة بتقول كده وتدّي زر إعادة محاولة، مش «مفيش لائحة». */
    val penaltyCatalogError: String? = null,
    /** Locked months by "empId|month", when the server lets this account read them. */
    val payLocks: List<PayrollLockRow> = emptyList(),
    /**
     * Which of راتبي's reads came back, per month. A month only prints figures when every one did;
     * anything less withholds the numbers instead of printing a net from half a month.
     */
    val payReads: Map<String, PayReads> = emptyMap(),
    val confirmedPayAttendance: Map<String, Set<String>> = emptyMap(),
    /**
     * Months whose lock row this session's read actually returned, and months where it could not be
     * confirmed: an empty answer is not proof of an open month (the table can be role-filtered), and a
     * failed read leaves an older row looking current. The screen says which of the two it is.
     */
    val lockConfirmed: Set<String> = emptySet(),
    val lockUnconfirmed: Set<String> = emptySet(),
    /** The latest `extra_shifts` read came back, so حسابي and the log can show its count. */
    val extraShiftsRead: Boolean = false,
    /** False until `deductions` has been read for this session: the money tiles dash rather than print a guess. */
    val deductionsRead: Boolean = false,
    val penaltiesRead: Boolean = false,
    /**
     * Paged reads that reached their documented maximum, by name. The rows in hand for that read are
     * not the whole set, and the banner names which data is short instead of saying "something is".
     */
    val truncatedReads: List<String> = emptyList(),
    /**
     * B1: months whose attendance this session has actually read. سجل الحضور pages through months, and a
     * month that was never read is not a month with no attendance: its absence count is unknown, and the
     * screen says so instead of printing a whole month of absences.
     */
    val attendanceMonths: Set<String> = emptySet(),
    /** B1: months whose attendance read was tried and did not come back. */
    val attendanceFailed: Set<String> = emptySet(),
) {
    companion object {
        /**
         * The state a session leaves behind (B4). A fresh object, never a copy: a signed-out app holds
         * nothing of the account that just left, so the next sign-in on the same phone cannot show the
         * previous person's attendance, money or requests before its own reads land.
         */
        fun signedOut(message: String? = null): AppState = AppState(phase = Phase.SIGNED_OUT, lastError = message, devicePending = false)
    }

    /** W2: the rules in force for a month, falling back to the live rules only when it was never loaded. */
    fun rulesFor(month: String): AttendanceRules = monthRules[month] ?: rules

    /** Did this read come back? Only then may a screen print its figure. */
    fun readOk(key: ReadKey): Boolean = reads[key] == ReadStatus.Ok

    fun readFailed(key: ReadKey): Boolean = reads[key] == ReadStatus.Failed

    /** The server's answer for one permission; no reply, no permission. */
    fun allows(
        module: String,
        action: String,
    ): Boolean = permissions?.allows(module, action) == true

    /** 20 Dec 2026 — هل الحساب مسموح له يكتب طلب (الاعتراض / البلاغ)؟ */
    fun canCreateRequest(): Boolean = permissions?.canCreateRequest() == true

    /** True only once the server has said this app may open at all. */
    val appAccessGranted: Boolean get() = permissions?.appAccess == true

    /**
     * 22 Dec 2026 — العدّاد رقم السيرفر بس. القايمة المحمّلة محدودة (آخر صفحة)، فالعدّ عليها كان
     * بيدي رقم أقل من الحقيقة؛ ولو السيرفر لسه ماردش يبقى صفر بدل رقم مخترع.
     */
    val unreadCount: Int get() = unreadFromServer ?: 0

    val myMaterialRequests: List<MaterialRequestRow>
        get() = materialRequests.filter { it.createdBy == profile?.id }

    val activeMaterialRequests: Int
        get() = myMaterialRequests.count { it.status != "rejected" && it.status != "received" }

    /** Delivered materials waiting for this technician to confirm he got them. */
    val awaitingMyConfirm: List<MaterialRequestRow>
        get() {
            val me = profile?.id ?: return emptyList()
            return myMaterialRequests.filter { it.createdBy == me && it.isDelivered && it.sendOk && !it.notArrived }
        }

    /** Approved advances the technician has not confirmed receiving yet. */
    val awaitingAdvanceReceipt: List<ChainRow>
        get() =
            chain.filter {
                it.isAdvance && it.stage == 2 && it.receivedAt == null && (it.employeeId.isBlank() || it.employeeId == profile?.id)
            }

    val awaitingConfirmCount: Int get() = awaitingAdvanceReceipt.size

    /** The day offs this person was moved away from, and the dates he was moved to. */
    fun movedAwayFromDays(): Set<String> {
        val id = profile?.id ?: return emptySet()
        return dayOffSwaps
            .filterKeys { it.startsWith("$id|") }
            .keys
            .map { it.substringAfter('|') }
            .toSet()
    }

    fun movedToDays(): Set<String> {
        val id = profile?.id ?: return emptySet()
        return dayOffSwaps.filterKeys { it.startsWith("$id|") }.values.toSet()
    }

    /**
     * 112: the start time of a shift, from the live config first and the month's version second.
     *
     * Null means genuinely unreadable: no entry for that name or id in the live row and none in the
     * version. Callers must treat null as "unknown", never as "no shift".
     */
    fun shiftStartOf(shift: String?): String? {
        val key = shift?.trim().orEmpty()
        if (key.isEmpty()) return null
        return liveShiftStarts[key] ?: rules.startOf(key)
    }

    /**
     * W7: the check-in that still covers the shift running now, including a night shift that started
     * yesterday, so the button does not come back in the middle of the same shift.
     */
    fun currentShiftCoversNow(): Boolean {
        val me = profile ?: return false
        val last =
            attendance
                .filter { (it.employeeId.isBlank() || it.employeeId == me.id) && it.day.isNotBlank() && it.time.isNotBlank() }
                .maxByOrNull { it.day + " " + it.time } ?: return false
        return ShiftCoverage.covers(
            lastDate = last.day,
            lastTime = last.time,
            shiftStart = shiftStartOf(me.shift),
            now = GsClock.now(),
            dayOff = me.dayOff,
            swappedTo = movedToDays(),
            movedAwayFrom = movedAwayFromDays(),
        )
    }

    fun attendanceOn(day: String): AttendanceRow? = attendance.firstOrNull { (it.employeeId.isBlank() || it.employeeId == profile?.id) && it.day == day }

    /**
     * 23 Dec 2026 — الموظف إسلام شريف (كود 7006): الزرار كان بيقول «مسجّل» والسيرفر مفيهوش صف حضور
     * لليوم، و`attendance_attempts` صفر — يعني الطلب ماوصلش أصلاً.
     *
     * السبب: كان فيه فرع تاني هنا بيرجّع **آخر صف حضور من أي يوم** طالما «الوردية الحالية شغالة»،
     * فصفّ أمس كان بيقفل زرار النهاردة. القاعدة دلوقتي: كارت «حضور اليوم» بيقرا **صف النهاردة** بس،
     * والحكم النهائي للسيرفر في [checkInDoneToday].
     */
    fun checkInRowForCard(): AttendanceRow? = attendanceOn(GsClock.nowDate())

    /**
     * 23 Dec 2026 — «النهاردة متبصم عليه؟» — السيرفر هو اللي بيقرر:
     *  • `today_status = present` → آه، مهما كان اللي متخزن على الجهاز.
     *  • `today_status = not_checked_in` → لأ، وده اللي بينضّف أي حالة محلية قديمة.
     *  • غير كده (السيرفر لسه ماردّش) → صف النهاردة أو رد `checkin_preview` (`already_punched`).
     */
    fun checkInDoneToday(
        row: AttendanceRow? = checkInRowForCard(),
        alreadyPunchedNow: Boolean = false,
    ): Boolean =
        when (profile?.todayStatus?.trim()?.lowercase().orEmpty()) {
            "present" -> true
            "not_checked_in" -> false
            else -> row != null || alreadyPunchedNow
        }

    /** True only when this month's attendance read came back: before that, its days are unknown. */
    fun attendanceLoaded(month: String): Boolean = month in attendanceMonths

    fun attendanceOf(month: String): List<AttendanceRow> {
        val id = profile?.id ?: return emptyList()
        return attendance.filter { it.employeeId == id && it.day.startsWith(month) }
    }

    /** The sites this person may check in at today: his links for today, else his profile site. */
    fun sitesToday(today: LocalDate = GsClock.now().toLocalDate()): List<Site> {
        val me = profile ?: return emptyList()
        val linked =
            links
                .filter { it.covers(today) }
                .mapNotNull { link ->
                    sites.firstOrNull { it.id == link.siteId }
                }.distinctBy { it.id }
        if (linked.isNotEmpty()) return linked
        // By id only: a site is never matched by its name, which the admin can rename.
        val own = sites.firstOrNull { it.id == me.siteId }
        return listOfNotNull(own)
    }

    fun siteNameOf(id: String): String = sites.firstOrNull { it.id == id }?.name ?: ""

    // ------------------------------------------------------------------ راتبي

    /**
     * A fixed-salary role was paid the whole month; attendance did not change his pay.
     *
     * The only such role was «أمين المخازن» (storekeeper), and he retired it on 12 December 2026 and
     * had its last two profiles deleted. Nothing in the app is fixed-salary now, so this is false and
     * no code reads a role to decide pay. The payslip plumbing that consumes this flag stays: the
     * database's `decide_extra_shift` still names the role in its own check, and changing that is a
     * separate statement that needs his word.
     */
    val fixedSalaryRole: Boolean get() = false

    /** What came back for راتبي in this month; nothing has until it is asked for. */
    fun readsFor(month: String): PayReads = payReads[month] ?: PayReads()

    fun lockOf(month: String): PayrollLockRow? {
        val id = profile?.id ?: return null
        return payLocks.firstOrNull { it.employeeId == id && it.month == month }
    }

    val myAttendanceDays: Set<String>
        get() = profile?.let { me -> attendance.filter { (it.employeeId.isBlank() || it.employeeId == me.id) }.map { it.day }.toSet() } ?: emptySet()
}
