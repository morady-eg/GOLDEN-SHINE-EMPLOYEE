package com.goldenshine.employee.ui.design

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldenshine.employee.core.GsClock
import com.goldenshine.employee.core.GsText
import com.goldenshine.employee.data.AppState
import com.goldenshine.employee.domain.LogStatus
import com.goldenshine.employee.domain.Objection
import com.goldenshine.employee.domain.Permissions
import com.goldenshine.employee.domain.ReadKey
import com.goldenshine.employee.domain.dayNet
import com.goldenshine.employee.domain.failedLine
import com.goldenshine.employee.ui.components.GsPullRefreshScreen
import com.goldenshine.employee.ui.theme.CairoFamily
import kotlinx.coroutines.launch
import java.time.YearMonth

/**
 * السجل: one feed for the month. Every day he punched, every penalty, every expense and every extra
 * shift is a card with the same shape, and the tabs above it are filters over the same list.
 *
 * Every figure on it is the server's own: `gs_my_month_days` for the days and the movements, and
 * `gs_my_month_pay` for the tab totals. Nothing is added up, priced or counted on the phone, so the
 * log and راتبي can never print two numbers for one day.
 */
private enum class LogTab(
    val label: String,
) {
    ALL("الكل"),
    PRESENT("الحضور"),
    EXTRA("التطبيقات"),
    BONUS("المكافآت"),
    PENALTY("الجزاءات"),
    EXPENSE("المصاريف"),
}

/**
 * What a row is. One row carries exactly one kind, and the tab filter and the tab's total both read
 * this same field, so a row can never show up in a tab it does not belong to, and the green card can
 * never count something the list below it does not show.
 */
private enum class LogKind { DAY, LEAVE, EXTRA, BONUS, PENALTY, EXPENSE, WEEKLY_LEAVE }

private sealed class LogItem(
    val kind: LogKind,
) {
    /** The figure the card prints, always positive. The tab's total is the sum of these. */
    abstract val amount: Double

    /** 22 Dec 2026 — رقم الحركة على السيرفر؛ فاضي على أي كارت مش جاي من صف. */
    open val id: String get() = ""

    data class Penalty(
        override val amount: Double,
        val day: String,
        val reason: String,
        /** 22 Dec 2026 — رقم الحركة على السيرفر: الاعتراض بيتبعت بيه مش بالتاريخ. */
        override val id: String = "",
        /** The site the server reported for this movement, and the punch a late deduction was charged on. */
        val site: String? = null,
        val at: String? = null,
        /** 20 Dec 2026: `status_label` من السيرفر — بيتعرض زي ما هو. */
        val statusLabel: String? = null,
        /** 21 Dec 2026, قرار محمد: الحالة بكلمة ثابتة (معتمد / معلق / ملغي) مش نص السيرفر الحر. */
        val status: LogStatus? = null,
    ) : LogItem(LogKind.PENALTY)

    /**
     * 16 Dec 2026: a money request is «مصاريف», full stop. It used to be split into EXPENSE and
     * ADVANCE, and ADVANCE had no tab — so the technician's own requests showed in «الكل» and the
     * «المصاريف» tab stayed empty at ٠. His words: the name is مصاريف, not سلفة.
     */
    data class Money(
        override val amount: Double,
        val day: String,
        val detail: String,
        /** 22 Dec 2026 — رقم الحركة على السيرفر: الاعتراض بيتبعت بيه مش بالتاريخ. */
        override val id: String = "",
        val open: Boolean,
        /** True when payroll has posted it to `deductions`. Internal: it never reaches the screen. */
        val posted: Boolean = true,
        /** One of the three words he may read, or null while the request is still in the chain. */
        val status: LogStatus? = null,
        val site: String? = null,
        val at: String? = null,
        val statusLabel: String? = null,
    ) : LogItem(LogKind.EXPENSE)

    data class Extra(
        val day: String,
        val count: Int,
        override val amount: Double,
        val site: String? = null,
        val at: String? = null,
        /** 21 Dec 2026, قرار محمد: كارت التطبيق بقى له حالة — معتمد / معلق / مرفوض. */
        val status: LogStatus? = null,
        /** 22 Dec 2026 — رقم الحركة على السيرفر: الاعتراض بيتبعت بيه مش بالتاريخ. */
        override val id: String = "",
    ) : LogItem(LogKind.EXTRA)

    /**
     * 17 Dec 2026, his rule: the day itself is the server's row from `gs_my_month_days` — its status,
     * its first punch, its site, the wage the server priced and the minutes it counted late. Nothing
     * here is worked out on the phone, so the log cannot disagree with راتبي about a day.
     */
    data class ServerDay(
        val day: String,
        val status: String,
        val at: String?,
        val siteName: String?,
        val value: Double?,
        val lateMinutes: Int?,
        val lateCharged: Boolean,
        val lateAmount: Double?,
        /** 18 Dec 2026: صافي اليوم and its note, both straight from the server's day row. */
        val net: Double? = null,
        val notes: String? = null,
        /** 19 Dec 2026: the server's own mark on the day — «محتاج مراجعة» and nothing else. */
        val review: Boolean = false,
        /** 20 Dec 2026: موقع البصمة وورديتها، عشان سطر الوردية يظهر لما الموقع مش موقعه. */
        val siteId: String = "",
        val shiftLabel: String? = null,
        /** 23 Dec 2026 — اسم الوردية اللي السيرفر حسمها على البصمة (`shift.name`)، زي ما اتحفظت. */
        val shiftName: String? = null,
        /** 23 Dec 2026 — بداية الوردية اللي السيرفر حسمها (`shift.start_minute`)، ١٢ ساعة. */
        val shiftStart: String? = null,
        /** 20 Dec 2026: الإجازة الأسبوعية المعتمدة بتاخد نوع لوحدها عشان تظهر في «الكل» بس. */
        val kindOverride: LogKind? = null,
        /** 20 Dec 2026: بصم في موقع غير موقعه (مقارنة بموقع ملفه). */
        val siteDiffers: Boolean = false,
        /** 22 Dec 2026 — نص «الصافي» جاهز من السيرفر (`day_net_egp`). بيتعرض زي ما هو. */
        val netText: String? = null,
        /** 22 Dec 2026 — نص الحالة الجاهز من السيرفر (`status_label`). هو اللي بيتعرض في الشيب. */
        val statusLabel: String? = null,
        /** 22 Dec 2026 — اليوم من شهر قفله السيرفر. */
        val frozen: Boolean = false,
        /** 22 Dec 2026 — رقم صف الحضور على السيرفر: الاعتراض بيتبعت بيه مش بالتاريخ. */
        override val id: String = "",
    ) : LogItem(kindOverride ?: if (status == "present" || status == "rest_paid") LogKind.DAY else LogKind.LEAVE) {
        // 23 Dec 2026 — الصفر هنا للترتيب/الجمع الداخلي فقط. الشاشة مابتطبعش amount: بتحط
        // `value` نفسها، ولو السيرفر مابعتهاش بتطلع «—» (GsText.egpOrDash).
        override val amount: Double get() = value ?: 0.0
    }

    /** A bonus is its own kind; nothing produces one yet, so the tab stays empty until the data has one. */
    data class Bonus(
        override val amount: Double,
        val day: String,
        val reason: String,
        /** 22 Dec 2026 — رقم الحركة على السيرفر: الاعتراض بيتبعت بيه مش بالتاريخ. */
        override val id: String = "",
        val site: String? = null,
        val at: String? = null,
        val statusLabel: String? = null,
        /** 21 Dec 2026, قرار محمد: معتمد / معلق / ملغي — كلمات ثابتة. */
        val status: LogStatus? = null,
    ) : LogItem(LogKind.BONUS)

    val sortKey: String
        get() =
            when (this) {
                is Penalty -> day
                is Money -> day
                is Extra -> day
                is Bonus -> day
                is ServerDay -> day
            }
}

/**
 * 20 Dec 2026 — الوقت بيتعرض قصير وبالتوقيت المحلي: «4:18 ص». السيرفر بيبعت
 * `2026-12-20T02:18:15.184178+00:00`، والكارت بيعرض التاريخ أصلاً، فمفيش تاريخ ولا ثواني هنا.
 */
internal fun shortClock(raw: String?): String? = com.goldenshine.employee.core.GsClock.clockText(raw)

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun DsLogScreen(
    state: AppState,
    unread: Int,
    onBell: () -> Unit,
    onMenu: () -> Unit,
    onLoadMonth: suspend (String) -> Unit,
    /** 16 Dec 2026: the download icon exports this month's statement; it never opens another screen. */
    // 20 Dec 2026 — التصدير بياخد التاب كمان: كل تاب له تقريره.
    onExport: (String, Int) -> Unit,
    initialTab: Int = 0,
    onRefresh: suspend () -> Unit = {},
    /** 18 Dec 2026, his request: an objection on a day. Returns the server's refusal, or null. */
    onObjection: suspend (Objection.Draft) -> String? = { null },
    /**
     * 21 Dec 2026, قرار محمد: «مدفوع / لم يدفع» على مستوى الشهر مش الكارت — كل كروت الشهر ليها نفس
     * الإجابة. `null` = السيرفر لسه مبعش حالة الشهر، والشيب ما يظهرش خالص (مفيش كلمة مخترعة).
     * السيرفر هو اللي هيبعت الحالة دي في رد السجل.
     */
    monthClosed: Boolean? = null,
) {
    val today = GsClock.now().toLocalDate()
    var month by remember { mutableStateOf(YearMonth.from(today)) }
    var tab by remember { mutableStateOf(LogTab.entries[initialTab.coerceIn(0, LogTab.entries.lastIndex)]) }
    var pickMonth by remember { mutableStateOf(false) }
    // 18 Dec 2026: the card held down, and the sheet it opens.
    var objectionItem by remember { mutableStateOf<LogItem?>(null) }
    var objectionNote by remember { mutableStateOf("") }
    var objectionBusy by remember { mutableStateOf(false) }
    var objectionError by remember { mutableStateOf<String?>(null) }
    var objectionSent by remember { mutableStateOf(false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    // The server took it; the line stays a moment and goes. Nothing else on the screen moves.
    androidx.compose.runtime.LaunchedEffect(objectionSent) {
        if (objectionSent) {
            kotlinx.coroutines.delay(4000)
            objectionSent = false
        }
    }

    LaunchedEffect(month) { onLoadMonth(month.toString()) }

    val monthKey = month.toString()
    // 23 Dec 2026 — شيب «مدفوع / لم يدفع» ماكانش بيظهر خالص: الشاشة كانت مستنية `monthClosed`
    // من الخارج ومحدش كان بيبعته. دلوقتي بتقراه من رد الشهر نفسه (`month_status`): closed = مدفوع،
    // وأي حالة تانية = لم يدفع. مفيش رد = مفيش شيب (مش كلمة مخترعة).
    val closedMonth: Boolean? =
        monthClosed
            ?: state.serverPay[monthKey]?.status?.trim()?.lowercase()?.let { status ->
                when {
                    status.isBlank() -> null
                    status == "closed" || status == "paid" -> true
                    else -> false
                }
            }
    val loaded = state.attendanceLoaded(monthKey)

    // 17 Dec 2026, his order: the month's days and movements are the server's (`gs_my_month_days`).
    // When it answers, the log prints those rows and computes nothing at all. The local path below
    // stays only for a build talking to a server that does not carry the function yet.
    val calc = state.monthCalc[monthKey]
    val serverDays = calc?.days.orEmpty()
    val serverMoves = calc?.movements.orEmpty()
    val fromServer = serverDays.isNotEmpty()

    // A late deduction already priced by the server for its day; read, never added up here.
    val lateByDay: Map<String, Double> =
        buildMap {
            serverMoves.filter { isMoveKind(it.kind, "تأخير") }.forEach { move -> putIfAbsent(move.day, kotlin.math.abs(move.value)) }
        }

    val dayItems: List<LogItem> =
        if (fromServer) {
            serverDays.map { d ->
                LogItem.ServerDay(
                    day = d.day,
                    status = d.status,
                    at = d.at,
                    siteName = d.siteName,
                    value = d.value,
                    lateMinutes = d.lateMinutes,
                    lateCharged = d.lateCharged == true,
                    lateAmount = lateByDay[d.day],
                    net = d.net,
                    notes = d.notes,
                    review = d.review,
                )
            }
        } else {
            // 20 Dec 2026 — السيرفر الجديد مالوش دالة واحدة لأيام الشهر (`gs_my_month_days` اتشالت).
            // الأيام بتيجي من `supervisor_attendance` اللي الشاشة محمّلة صفوفه بالفعل، والحالة
            // والوقت والملاحظة من الصف زي ما هو. مفيش أي حساب في التطبيق.
            state.attendance
                .filter { it.day.take(7) == monthKey }
                // 20 Dec 2026, تقرير محمد: أي يوم قبل تاريخ تعيينه ميبانش في السجل خالص.
                .filter { row ->
                    val hired = state.profile?.hiredAt?.take(10).orEmpty()
                    hired.isBlank() || row.day.take(10) >= hired
                }
                .sortedByDescending { it.day }
                .map { row ->
                    LogItem.ServerDay(
                        day = row.day,
                        // 20 Dec 2026 — الحالة زي ما السيرفر كتبها: حاضر · راحة · محتاج مراجعة · غياب.
                        // 22 Dec 2026 — الحالة من **قيمة السيرفر الإنجليزية** (`accepted`/`review`/
                        // `absent`)، مش من النص العربي. العربي بيتعرض بس. والسقوط «محتاج مراجعة» مش
                        // «غياب»: يوم فيه بصمة مايتحولش خصم لمجرد إن النص مش من الكلمات المعروفة.
                        status =
                            when (row.statusCode.trim().lowercase()) {
                                "accepted" -> "present"
                                "review" -> "review"
                                "absent" -> "absent"
                                "rest_paid", "leave_paid", "leave" -> "leave_paid"
                                "rest_pending" -> "review"
                                else ->
                                    when {
                                        row.needsReview -> "review"
                                        row.statusAr.startsWith("راحة") -> "rest_paid"
                                        row.statusAr.startsWith("إجازة") -> "leave_paid"
                                        row.statusAr.startsWith("حاضر") -> "present"
                                        row.statusAr.startsWith("غائب") || row.statusAr.startsWith("غياب") -> "absent"
                                        else -> "review"
                                    }
                            },
                        at = row.time,
                        siteName = row.siteName.ifBlank { null },
                        siteId = row.siteId,
                        // 20 Dec 2026: العلامة من السيرفر نفسه (site_mismatch / shift_mismatch).
                        siteDiffers = row.siteMismatch || row.shiftMismatch,
                        shiftLabel =
                            com.goldenshine.employee.core.GsText
                                .t12(row.shiftStart)
                                .takeIf { row.shiftStart.isNotBlank() }
                                ?: row.shiftName.trim().ifBlank { null },
                        shiftName = row.shiftName.trim().ifBlank { null },
                        shiftStart = com.goldenshine.employee.core.GsText.t12(row.shiftStart).takeIf { row.shiftStart.isNotBlank() },
                        value = row.dayValue,
                        lateMinutes = row.lateMinutes,
                        lateCharged = (row.lateAmount ?: 0.0) > 0.0,
                        lateAmount = row.lateAmount,
                        net = row.dayNet,
                        // 22 Dec 2026 — v14: الصافي نص جاهز، والملاحظة نصها من السيرفر.
                        netText = row.dayNetText.ifBlank { null },
                        statusLabel = row.statusAr.ifBlank { null },
                        frozen = row.frozen,
                        notes = row.serverNote.ifBlank { row.reviewReason }.ifBlank { null },
                        review = row.needsReview,
                        // 22 Dec 2026 — رقم صف الحضور: الاعتراض بيتبعت بيه، مش بالتاريخ.
                        id = row.id,
                    )
                }
        }
    // 17 Dec 2026, his rule: the row must be his own, by id — never by the month alone.
    // 20 Dec 2026: الحركات بقت بتيجي من الدوال الأربع، مش من `my_month_movements`. التاب بيعرض
    // الحركات لما تكون موجودة، ويرجع لقايمة الشاشة لو مفيش.
    val hasMoves = serverMoves.isNotEmpty()
    val penalties: List<LogItem> =
        if (hasMoves) {
            serverMoves
                .filter { isMoveKind(it.kind, "جزاء") }
                .map { LogItem.Penalty(it.value, it.day, it.reason ?: "جزاء", site = it.siteName, at = it.at, statusLabel = it.statusLabel, status = LogStatus.ofLabel(it.statusLabel) ?: logStatusOf(it.status)) }
        } else {
            state.penalties
                    .filter { it.day.take(7) == monthKey }
                    .map { LogItem.Penalty(it.amount, it.day, it.type.ifBlank { "جزاء" }, id = it.id) }
        }
    // 16 Dec 2026, his rule: a late deduction is part of «الجزاءات», so it is a row in that tab with
    // the day it happened — one number in راتبي and in السجل. The day card already takes it off its
    // own net, so these rows are shown and totalled in the tab but never subtracted a second time.
    val lateRows =
        if (hasMoves) {
            serverMoves
                .filter { isMoveKind(it.kind, "تأخير") }
                .map { LogItem.Penalty(kotlin.math.abs(it.value), it.day, it.reason ?: "خصم تأخير", site = it.siteName, at = it.at, statusLabel = it.statusLabel, status = LogStatus.ofLabel(it.statusLabel) ?: logStatusOf(it.status)) }
        } else {
            emptyList()
        }
    val penaltyRows = penalties + lateRows
    // 16 Dec 2026, his decision: the log and راتبي read the same source — `deductions`, what payroll
    // has actually posted. A request that is approved but not posted still shows, named as such, and
    // stays out of every total so the two screens can never print two numbers for one month.
    val chain =
        if (hasMoves) {
            serverMoves.filter { isMoveKind(it.kind, "مصاريف") }.map { move ->
                LogItem.Money(
                    amount = move.value,
                    day = move.day,
                    detail = move.reason ?: "مصاريف",
                    open = false,
                    posted = true,
                    // 20 Dec 2026: حالة الطلب زي ما السيرفر كتبها، مش null.
                    // 23 Dec 2026 — الكلمة من السيرفر الأول، والكود الإنجليزي احتياطي.
                    status = LogStatus.ofLabel(move.statusLabel) ?: logStatusOf(move.status),
                    site = move.siteName,
                    at = move.at,
                    statusLabel = move.statusLabel,
                )
            }
        } else {
            state.chain
                .filter { it.employeeId == state.profile?.id }
                .map { row ->
                    LogItem.Money(
                        amount = row.amount,
                        day = row.date.take(10),
                        detail = row.detail.ifBlank { row.kind },
                        open = row.stage == 0,
                        posted = row.stage > 0,
                        // 23 Dec 2026 — الحالة من الصف نفسه: طلب لسه في السلسلة معلق، ومقفول
                        // بيقول كيف انتهى. قبل كده كانت null فالكارت ماكانش بيقول أي حاجة.
                        // 23 Dec 2026 — كلمة السيرفر الأول. المرحلة احتياطي لما مفيش كلمة.
                        status =
                            LogStatus.ofLabel(row.statusLabel) ?: row.ended ?: when {
                                row.stage <= 1 -> LogStatus.PENDING
                                row.stage == 2 -> LogStatus.COMPLETE
                                else -> null
                            },
                        statusLabel = row.statusLabel,
                        // 22 Dec 2026 — رقم الطلب على السيرفر: الاعتراض بيتبعت بيه.
                        id = row.id,
                    )
                }
        }
    // 17 Dec 2026, his order: المكافآت reads the `bonuses` table (approved rows only) through the same
    // state the payslip reads, so the tab and the money can never disagree.
    val bonusRows =
        if (hasMoves) {
            serverMoves
                .filter { isMoveKind(it.kind, "مكافأة") }
                .map { LogItem.Bonus(it.value, it.day, it.reason ?: "مكافأة", site = it.siteName, at = it.at, statusLabel = it.statusLabel, status = LogStatus.ofLabel(it.statusLabel) ?: logStatusOf(it.status)) }
        } else {
            state.bonuses
                .filter { it.approved && it.month.take(7) == monthKey }
                .map { LogItem.Bonus(it.amount, it.month.take(10), it.reason.ifBlank { "مكافأة" }, id = it.id) }
        }
    val extras =
        if (fromServer) {
            serverMoves
                .filter { it.kind == "تطبيق" }
                .map { LogItem.Extra(it.day, it.count ?: 1, it.value, site = it.siteName, at = it.at, status = LogStatus.ofLabel(it.statusLabel) ?: logStatusOf(it.status)) }
        } else {
            state.extraShifts
                .filter { it.day.take(7) == monthKey }
                .mapNotNull { row -> row.amount?.let { LogItem.Extra(row.day, row.count, it) } }
        }

    // 20 Dec 2026, قرار محمد: الإجازة الأسبوعية المعتمدة تظهر كصف في «الكل» بس، ومابتدخلش في
    // «الحضور». اليومية من `my_payslip` (`daily_rate_used`) — مفيش أي حساب هنا.
    val weeklyLeaves: List<LogItem> =
        state.weeklyHistory
            .filter { it.status == "approved" && it.leaveDate.take(7) == monthKey }
            .filter { leave -> dayItems.none { it.sortKey == leave.leaveDate.take(10) } }
            .map { leave ->
                LogItem.ServerDay(
                    day = leave.leaveDate.take(10),
                    status = "leave_paid",
                    at = null,
                    siteName = null,
                    // 20 Dec 2026: مفيش مبلغ من اليومية — اللي بيوصل من السيرفر بيتعرض، وإلا «—».
                    value = null,
                    lateMinutes = null,
                    lateCharged = false,
                    lateAmount = null,
                    net = null,
                    notes = null,
                    review = false,
                    kindOverride = LogKind.WEEKLY_LEAVE,
                )
            }

    val all: List<LogItem> =
        buildList {
            addAll(dayItems)
            addAll(weeklyLeaves)
            addAll(penaltyRows)
            addAll(chain)
            addAll(extras)
            addAll(bonusRows)
        }.sortedByDescending { it.sortKey }

    // Strict filtering: each tab shows its own kind and nothing else. الكل is the only tab that
    // gathers every kind, so no row appears in two of the other tabs.
    val visible =
        when (tab) {
            LogTab.ALL -> all
            LogTab.PRESENT -> all.filter { it.kind == LogKind.DAY || it.kind == LogKind.LEAVE }
            LogTab.EXTRA -> all.filter { it.kind == LogKind.EXTRA }
            LogTab.BONUS -> all.filter { it.kind == LogKind.BONUS }
            LogTab.PENALTY -> all.filter { it.kind == LogKind.PENALTY }
            LogTab.EXPENSE -> all.filter { it.kind == LogKind.EXPENSE }
        }

    // 17 Dec 2026, his rule: one number for the month, and it is the server's. `net` used to be
    // summed here and summed differently in راتبي; now both screens print `money.net` from
    // gs_my_month_pay, so the two can never tell a technician two stories about one month.
    // 18 Dec 2026, his rule: a figure is printed only when its read came back. A failed month read
    // prints «—» and one sentence, never a zero that reads as «you earned nothing».
    val monthReadOk = state.readOk(ReadKey.Month)
    // 20 Dec 2026 — السيرفر الجديد: `my_payslip` هو مصدر أرقام الشهر (مفيش `gs_my_month_pay`).
    val pay = state.serverPay[monthKey]
    val money = if (monthReadOk) state.monthCalc[monthKey]?.money else null
    val net = pay?.net ?: money?.net

    // The green card follows the open tab. الكل is the month's net; every other tab is the sum of the
    // very rows it is showing, taken from the same list, so the number and the list always agree.
    // Every tab's total is the server's figure for that tab; a tab the server did not price shows «—».
    val total: Double? =
        if (!monthReadOk) {
            null
        } else {
            when (tab) {
                LogTab.ALL -> pay?.net ?: money?.logAllTotal
                LogTab.PRESENT -> pay?.amountPresent ?: money?.logPresentTotal
                LogTab.EXTRA -> pay?.extras ?: money?.logExtraTotal
                LogTab.BONUS -> pay?.bonuses ?: money?.logBonusTotal
                LogTab.PENALTY -> pay?.penalties ?: money?.logPenaltyTotal
                LogTab.EXPENSE -> pay?.expenses ?: money?.logExpenseTotal
            }
        }

    GsPullRefreshScreen(
        // A pull re-reads the month on screen, then the rest of the snapshot.
        onRefresh = {
            onLoadMonth(monthKey)
            onRefresh()
        },
        // 20 Dec 2026 — فشل قراءة الشهر ليه سطره الواحد جوّه الشاشة، فمايتكررش في البانر الأحمر فوق.
        failure = {
            if ((state.reads[ReadKey.Month] == com.goldenshine.employee.domain.ReadStatus.Failed || state.reads[ReadKey.Month] == com.goldenshine.employee.domain.ReadStatus.Expired)) null else state.lastError
        },
    ) {
        Column(modifier = Modifier.fillMaxSize().background(D.page)) {
            DsTopBar(onBell = onBell, onMenu = onMenu, unread = unread)
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(D.appBar)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // RTL: الكل sits on the right, which is the first child of the row.
                LogTab.entries.forEach { entry ->
                    val on = tab == entry
                    Column(
                        modifier = Modifier.clickable { tab = entry },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = entry.label,
                            color = if (on) D.purpleDeep else D.muted,
                            fontFamily = CairoFamily,
                            fontSize = 15.sp,
                            fontWeight = if (on) FontWeight.Normal else FontWeight.Medium,
                        )
                        Spacer(Modifier.height(5.dp))
                        Box(
                            modifier =
                                Modifier
                                    .height(2.5.dp)
                                    .width(if (on) 40.dp else 0.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (on) D.purpleDeep else Color.Transparent),
                        )
                    }
                }
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(D.line))

            Box(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    // 23 Dec 2026, محمد: الزرار الدائري مكانه ما اتغيّرش، بس القايمة بقت بتخلص فوقه.
                    // مساحة محجوزة بارتفاع الزرار + مسافته من تحت، فأي كارت — آخر واحد أو اللي في
                    // النص — مابيتحطش تحت الزرار خالص، مهما اتزحلق.
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 12.dp),
                ) {
                    if (state.readFailed(ReadKey.Outbox) && state.pendingSync > 0) {
                        item {
                            Text(
                                text = "آخر محاولة إرسال فشلت — جرّب تاني",
                                color = D.amberInk,
                                fontFamily = CairoFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    // 18 Dec 2026: the same plain sentence the expenses screen shows. No new block, no new
                    // colour, no change to the design — one line that only exists while the read is failed.
                    // 20 Dec 2026 — سطر واحد بس للحالة: تحميل أو فشل، مش الاتنين مع بعض.
                    if ((state.reads[ReadKey.Month] == com.goldenshine.employee.domain.ReadStatus.Failed || state.reads[ReadKey.Month] == com.goldenshine.employee.domain.ReadStatus.Expired)) {
                        item {
                            Text(
                                text = state.reads.failedLine(ReadKey.Month, state.readCodes[ReadKey.Month]),
                                color = D.redInk,
                                fontFamily = CairoFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    if (objectionSent) {
                        item {
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(D.okBg)
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = com.goldenshine.employee.domain.Objection.SENT,
                                    color = D.okInk,
                                    fontFamily = CairoFamily,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Normal,
                                )
                            }
                        }
                    }
                    item {
                        Spacer(Modifier.height(10.dp))
                        DsGreenCard(
                            // 20 Dec 2026 — تاب الحضور عنوانه «إجمالي الشهر» زي ما محمد طلب.
                            label = if (tab == LogTab.PRESENT) "إجمالي الشهر" else "المبلغ الكلي",
                            value = total?.let { GsText.egp(it) } ?: "—",
                            // The approved card: a bare white icon, no tinted square around it.
                            trailing = {
                                Icon(
                                    Icons.Outlined.FileDownload,
                                    contentDescription = "تصدير كشف الشهر",
                                    tint = Color.White,
                                    modifier = Modifier.size(26.dp).clickable { onExport(monthKey, tab.ordinal) },
                                )
                            },
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            DsSection("السجل (${GsText.num(visible.size)})", Modifier.weight(1f))
                            if (closedMonth != null) {
                                LogChip(
                                    if (closedMonth) Icons.Filled.Check else Icons.Outlined.AccessTime,
                                    if (closedMonth) "مدفوع" else "لم يدفع",
                                    if (closedMonth) ChipKind.OK else ChipKind.AMBER,
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                        }
                    }
                    if (state.reads[ReadKey.Month] == null ||
                        state.reads[ReadKey.Month] == com.goldenshine.employee.domain.ReadStatus.Loading
                    ) {
                    }
                    // 18 Dec 2026, his rule: no reply from the server is «—» and one clear line, never a
                    // number the phone worked out for itself.
                    // 20 Dec 2026 — الجملة دي كانت بتظهر لأن `monthCalc` مبقاش بيتغذى، مش لأن النداء فشل.
                    // دلوقتي بتظهر بس لما قراءة الشهر ترجع Failed فعلاً.
                    if (loaded && visible.isEmpty() && monthReadOk) {
                        item { DsNotice(emptyText(tab)) }
                    }
                    // 17 Dec 2026, his shape: one card per day, with the tabs above and the month's total
                    // in the green card. Every figure inside the card is the server's row from
                    // `gs_my_month_days`; the table shape was rejected and belongs to the statement only.
                    items(visible.size) { index ->
                        val item = visible[index]
                        // 18 Dec 2026, the owner's decision: holding a day card opens the objection sheet
                        // only when the server says this account may create one (الاعتراضات | create).
                        ObjectionTarget(
                            item = item,
                            // 20 Dec 2026 — السيرفر مالوش موديول «الاعتراضات»، والاعتراض معتمد ومطلوب
                            // (قرار محمد 20 ديسمبر) وبيتنفذ بـ`objection_create`. الشيت بيفتح دايماً،
                            // والسيرفر هو اللي بيرفض بجملته لو مش مسموح.
                            // 23 Dec 2026, محمد: الضغط المطوّل على الكارت بيفتح شيت الاعتراض دايماً،
                            // ومعاه يوم الكارت نفسه. الحكم إن اليوم ده يتعترض عليه ولا لأ للسيرفر،
                            // وردّه بيتعرض زي ما هو. قبل كده كان الباب مربوط بصلاحية مش موجودة على
                            // الوركر، فالضغط المطوّل ما كانش بيعمل أي حاجة.
                            onLongPress = { pressed ->
                                objectionNote = ""
                                objectionError = null
                                objectionSent = false
                                objectionItem = pressed
                            },
                        ) {
                            when (item) {
                                is LogItem.Penalty -> PenaltyCard(item)
                                is LogItem.Money -> MoneyCard(item)
                                is LogItem.Extra -> ExtraCard(item)
                                is LogItem.Bonus -> BonusCard(item)
                                is LogItem.ServerDay -> ServerDayCard(item, pay?.dailyRate)
                            }
                        }
                    }
                }
                    // المساحة المحجوزة للزرار: القايمة بتخلص فوقها، والزرار نفسه فوق القايمة.
                    Spacer(Modifier.height(72.dp))
                }

                // 23 Dec 2026, محمد: زرار اختيار الشهر عائم تحت على الشمال زي الأول، بنفس حجمه
                // ونفس مكانه بالظبط.
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 16.dp, bottom = 20.dp)
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(D.purple)
                            .clickable { pickMonth = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.CalendarMonth,
                        contentDescription = "اختار الشهر",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }

        // 18 Dec 2026, his approved month picker: a sheet from the bottom — a title, the year with two
        // arrows, and the twelve months as a 4x3 grid. Tapping a month closes it and filters at once; there
        // is no cancel button. The floating button above stays exactly as it was.
        if (pickMonth) {
            androidx.compose.material3.ModalBottomSheet(
                onDismissRequest = { pickMonth = false },
                sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = D.card,
                dragHandle = {
                    androidx.compose.material3.BottomSheetDefaults
                        .DragHandle(color = D.line)
                },
            ) {
                DsMonthSheet(
                    month = month,
                    onPick = { picked ->
                        month = picked
                        pickMonth = false
                    },
                )
            }
        }

        // 18 Dec 2026, his approved render (نسخة أ): the objection sheet, opened by holding a day card.
        objectionItem?.let { item ->
            androidx.compose.material3.ModalBottomSheet(
                onDismissRequest = { if (!objectionBusy) objectionItem = null },
                sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = D.card,
                dragHandle = {
                    androidx.compose.material3.BottomSheetDefaults
                        .DragHandle(color = D.line)
                },
            ) {
                val sheetTitle = objectionTitleFor(item)
                DsObjectionSheet(
                    title = sheetTitle,
                    lines = objectionLines(item, calc?.dailyWage),
                    note = objectionNote,
                    onNote = {
                        objectionNote = it
                        objectionError = null
                    },
                    busy = objectionBusy,
                    error = objectionError,
                    onSubmit = {
                        if (!objectionBusy) {
                            objectionBusy = true
                            objectionError = null
                            scope.launch {
                                val refusal = onObjection(objectionDraft(item, objectionNote))
                                objectionBusy = false
                                if (refusal == null) {
                                    objectionItem = null
                                    objectionSent = true
                                } else {
                                    objectionError = refusal
                                }
                            }
                        }
                    },
                    onCancel = { objectionItem = null },
                )
            }
        }
    }
}

// A chip with a small icon in front of its word, the way the log's cards head each other.

/** What an empty tab says, in the tab's own words. */
private fun emptyText(tab: LogTab): String =
    when (tab) {
        LogTab.ALL -> "مفيش حاجة في الشهر ده"
        LogTab.PRESENT -> "مفيش أيام حضور في الشهر ده"
        LogTab.EXTRA -> "مفيش تطبيقات في الشهر ده"
        LogTab.BONUS -> "مفيش مكافآت في الشهر ده"
        LogTab.PENALTY -> "مفيش جزاءات في الشهر ده"
        LogTab.EXPENSE -> "مفيش مصاريف في الشهر ده"
    }

@Composable
private fun LogChip(
    icon: ImageVector,
    text: String,
    kind: ChipKind,
) {
    val fg =
        when (kind) {
            ChipKind.OK -> D.okInk
            ChipKind.RED -> D.redInk
            ChipKind.AMBER -> D.amberInk
            else -> D.pillInk
        }
    val bg =
        when (kind) {
            ChipKind.OK -> D.okBg
            ChipKind.RED -> D.redBg
            ChipKind.AMBER -> D.amberBg
            else -> D.pill
        }
    Row(
        // 23 Dec 2026 — نفس تصغير الشيبات: حشو أقل وخط أصغر درجة، والألوان زي ما هي.
        modifier = Modifier.clip(RoundedCornerShape(9.dp)).background(bg).padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(12.dp))
        Spacer(Modifier.width(3.dp))
        Text(text, color = fg, fontFamily = CairoFamily, fontSize = 10.5.sp, fontWeight = FontWeight.Normal)
    }
}

@Composable
private fun CardHeader(
    day: String,
    chips: @Composable () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = D.muted, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = dayLabelAr(day),
            color = D.ink,
            fontFamily = CairoFamily,
            fontSize = GsType.dayNumber,
            fontWeight = FontWeight.Normal,
        )
        Spacer(Modifier.weight(1f))
        chips()
    }
    Spacer(Modifier.height(10.dp))
    DsHairline()
}

@Composable
/**
 * 21 Dec 2026, قرار محمد: حالة الصف بكلمة واحدة من أربع — معتمد / معلق / مرفوض / ملغي من الموظف.
 * نفس الكلمة ونفس اللون في كل الكروت، عشان شيب الجزاء ما يقولش «ساري» وشيب المصروف يقول «معتمد».
 */
internal fun logStatusOf(raw: String?): LogStatus? =
    when (raw?.lowercase()) {
        null -> null
        "approved", "received", "auto_confirmed", "complete", "active" -> LogStatus.COMPLETE
        "rejected", "rejected_supervisor" -> LogStatus.REJECTED
        "cancelled", "canceled", "void" -> LogStatus.CANCELLED
        else -> LogStatus.PENDING
    }

/**
 * سطر «الحالة» الموحّد: الكلمة واللون زي كارت المصروف بالحرف.
 * 21 Dec 2026, قرار محمد: المصروف يقول «ملغي من الموظف»، والمكافأة والجزاء يقولوا «ملغي» بس.
 */
@Composable
private fun StatusRow(
    status: LogStatus,
    cancelledWord: String = "ملغي من الموظف",
) {
    val colour =
        when (status) {
            LogStatus.COMPLETE -> D.okInk
            LogStatus.CANCELLED -> D.muted
            LogStatus.REJECTED -> D.redInk
            LogStatus.PENDING -> D.amberInk
        }
    val word = if (status == LogStatus.CANCELLED) cancelledWord else status.label
    DsRow(Icons.Outlined.Info, "الحالة", word, valueColor = colour, tileTint = colour, tileBg = D.card)
}

@Composable
private fun PenaltyCard(item: LogItem.Penalty) {
    DsCard(padding = 14.dp) {
        CardHeader(item.day) {
            LogChip(Icons.Filled.Close, "جزاء", ChipKind.RED)
        }
        Spacer(Modifier.height(2.dp))
        DsRow(
            Icons.Outlined.Payments,
            "المبلغ",
            GsText.signedMoney(-item.amount),
            valueColor = D.redInk,
            tileTint = D.redInk,
            tileBg = D.redBg,
        )
        DsRow(Icons.Outlined.Info, "السبب", item.reason, tileTint = D.purpleDeep)
        item.status?.let { StatusRow(it, cancelledWord = "ملغي") }
    }
}

@Composable
private fun MoneyCard(item: LogItem.Money) {
    // 23 Dec 2026, تقرير محمد: الطلب المعلّق والمرفوض والملغي مايتقروش خصم. المبلغ بالسالب
    // وبالأحمر على الطلب المعتمد بس؛ الباقي رقمه زي ما هو، بلون حالته.
    val counts = item.status == LogStatus.COMPLETE
    val amountColour =
        when (item.status) {
            LogStatus.COMPLETE -> D.redInk
            LogStatus.PENDING -> D.amberInk
            else -> D.muted
        }
    DsCard(padding = 14.dp) {
        CardHeader(item.day) {
            // 16 Dec 2026: one chip, one name. The split between an expense and an advance used to
            // print «سلفة» here; his rule is that the name is مصاريف everywhere.
            LogChip(Icons.Outlined.ShoppingBag, "مصاريف", ChipKind.AMBER)
        }
        Spacer(Modifier.height(2.dp))
        DsRow(
            Icons.Outlined.Payments,
            "المبلغ",
            if (counts) GsText.signedMoney(-item.amount) else GsText.egp(item.amount),
            valueColor = amountColour,
            tileTint = amountColour,
            tileBg = if (counts) D.redBg else D.card,
        )
        DsRow(Icons.Outlined.Info, "التوضيح", item.detail, tileTint = D.purpleDeep)
        // 16 Dec 2026: one status line, and it is one of three words. «معتمد — لسه مش مرحّل للمرتب»
        // was internal bookkeeping and is gone from the screen; a request still in the chain shows no
        // status yet, because it has not finished.
        item.status?.let { StatusRow(it) }
    }
}

/** 17 Dec 2026, his order: the admin's bonus for the month, read from the `bonuses` table. */
@Composable
private fun BonusCard(item: LogItem.Bonus) {
    DsCard(padding = 14.dp) {
        CardHeader(item.day) {
            LogChip(Icons.Filled.Check, "مكافأة", ChipKind.OK)
        }
        Spacer(Modifier.height(2.dp))
        DsRow(
            Icons.Outlined.Payments,
            "المبلغ",
            GsText.signedMoney(item.amount, plusWhenPositive = true),
            valueColor = D.okInk,
            tileTint = D.okInk,
            tileBg = D.okBg,
        )
        DsRow(Icons.Outlined.Info, "السبب", item.reason, tileTint = D.purpleDeep)
        item.status?.let { StatusRow(it, cancelledWord = "ملغي") }
    }
}

/** «١٢ ديسمبر» — the day as the rest of the design writes it, never 12/12/2026. */
private fun dayLabelAr(day: String): String {
    val parts = day.split("-")
    if (parts.size != 3) return day
    val months =
        listOf(
            "يناير",
            "فبراير",
            "مارس",
            "أبريل",
            "مايو",
            "يونيو",
            "يوليو",
            "أغسطس",
            "سبتمبر",
            "أكتوبر",
            "نوفمبر",
            "ديسمبر",
        )
    val month = parts[1].toIntOrNull()?.takeIf { it in 1..12 } ?: return day
    val number = parts[2].toIntOrNull() ?: return day
    // 22 Dec 2026 — محمد: كل الأرقام لاتينية، فمفيش تحويل لأرقام عربية هنا.
    val arabic = number.toString()
    return "$arabic ${months[month - 1]}"
}

/**
 * 17 Dec 2026, his shape: the day the server sent, printed as it came — the status in one chip, the
 * punch and its site, the wage it priced, and the minutes it counted late. A day with no punch and no
 * wage prints no figure at all instead of a zero.
 */
/** سطر «الموقع» مع pill الوردية الذهبي (اعتماد 20 Dec 2026). */
@Composable
private fun SiteRow(
    siteName: String,
    shiftName: String?,
    shiftStart: String?,
    review: Boolean = false,
    differs: Boolean = false,
) {
    // 23 Dec 2026, محمد: «يتكتب توقيت الوردية وليس اسمها» — الصف بيعرض اسم الموقع ووقت بداية
    // الوردية بس، من غير اسم الوردية (الاسم الطويل كان بيقصّ الصف).
    // لو السيرفر ماحفظش وردية محسومة، الصف بيقولها بالنص بدل ما يسيب المكان فاضي.
    val hasShift = shiftStart != null || shiftName != null
    val shiftText =
        when {
            hasShift -> shiftStart ?: "الوردية قيد المراجعة"
            review -> "الوردية قيد المراجعة"
            else -> "مفيش وردية محددة"
        }
    val shiftColor = if (shiftStart != null) D.okInk else D.amberInk
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DsIconTile(Icons.Outlined.Place, D.purpleDeep, D.tile)
        Spacer(Modifier.width(9.dp))
        // 23 Dec 2026, محمد: «الموقع يفضل في المنتصف التوقيت يكون جهة اليسار» — الكلمة على اليمين،
        // اسم الموقع في نص الصف، ووقت الوردية في آخره على الشمال.
        Text(
            text = "الموقع",
            color = if (D.dark) D.ink else Color(0xFF3C3C44),
            fontFamily = CairoFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = siteName,
            color = D.ink,
            fontFamily = CairoFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.Normal,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Icon(
            Icons.Outlined.AccessTime,
            contentDescription = null,
            tint = shiftColor,
            modifier = Modifier.size(13.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = shiftText,
            color = shiftColor,
            fontFamily = CairoFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

/**
 * 20 Dec 2026: تاب الجزاءات وتاب المكافآت كانوا بيوروا الإجمالي صح وقايمة فاضية، لأن الفلتر كان
 * بيقارن اسم النوع بالحرف. النوع بييجي من `my_month_movements` وممكن يتكتب عربي أو إنجليزي،
 * فالمطابقة بقت على الكلمة نفسها في أي مكان في الاسم.
 */
/**
 * 23 Dec 2026 — «تأخير ١٨ د» / «تأخير 18 دقيقة»: نص كله كلام تأخير. الشيب بيغطيه، والسطر بيتشال
 * عشان رقم التأخير يبقى واحد على الكارت. أي كلام تاني معاه بيفضل في سطر الملاحظات.
 */
private fun isLatenessOnlyNote(note: String): Boolean {
    if (!note.contains("تأخير") && !note.contains("تأخر")) return false
    val stripped =
        note
            .replace("تأخير", "")
            .replace("تأخر", "")
            .replace("دقيقة", "")
            .replace("دقايق", "")
            .replace("دقائق", "")
            .replace("د", "")
            .replace(Regex("\\p{Nd}+"), "")
            .replace(Regex("[\\s\\.،,:؛;\\(\\)\\-]"), "")
    return stripped.isBlank()
}

private fun isMoveKind(
    kind: String,
    vararg words: String,
): Boolean {
    val k = kind.trim().lowercase()
    if (k.isBlank()) return false
    return words.any { k.contains(it.lowercase()) }
}

@Composable
private fun ServerDayCard(
    item: LogItem.ServerDay,
    /** 19 Dec 2026: the month's own wage from `gs_my_month_pay`, the only figure an absence is priced with. */
    dailyWage: Double?,
) {
    val rawLabel =
        // 22 Dec 2026 — v14: نص الحالة جاهز من السيرفر (`status_label`)، والتطبيق مايخترعش كلام.
        item.statusLabel?.takeIf { it.isNotBlank() } ?: when (item.status) {
            "present" -> "حضور"
            // 21 Dec 2026, قرار محمد: «إجازة مدفوعة» هي الحالة الوحيدة للراحة — الأسبوعية والإجازة،
            // ومعاها الراحة اللي صافيها صفر. مفيش «راحة» ولا «إجازة بدون أجر» كحالة تانية.
            "rest_paid", "leave", "leave_paid" -> "راحة"
            "rest_pending", "review" -> "مراجعة"
            "absent" -> "غياب"
            // 22 Dec 2026 — السقوط حذر: «محتاج مراجعة» مش «غياب».
            else -> "مراجعة"
        }
    // 23 Dec 2026, محمد: «مراجعة» و«محتاج مراجعة» كانوا بيطلعوا شيبين على نفس الكارت.
    // الكلمة واحدة في التطبيق كله: «مراجعة».
    val label = if (rawLabel.contains("مراجعة")) "مراجعة" else rawLabel
    val chipKind =
        when (item.status) {
            "present", "rest_paid", "leave", "leave_paid" -> ChipKind.OK
            "absent" -> ChipKind.RED
            else -> ChipKind.AMBER
        }
    val chipIcon =
        when (item.status) {
            "present" -> Icons.Filled.Check
            "absent" -> Icons.Filled.Close
            else -> Icons.Outlined.Info
        }
    DsCard(padding = 14.dp) {
        CardHeader(item.day) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LogChip(chipIcon, label, chipKind)
                // 20 Dec 2026, قواعد محمد النهائية: «محتاج مراجعة» مرة واحدة على الكارت، وتظهر لما
                // السيرفر يعلّم اليوم للمراجعة أو لما البصمة تكون في موقع غير الموقع المسجل في ملفه.
                if ((item.review || item.siteDiffers) && !label.contains("مراجعة")) {
                    LogChip(Icons.Outlined.Info, "مراجعة", ChipKind.AMBER)
                }
                if ((item.lateMinutes ?: 0) > 0) {
                    // 23 Dec 2026 — محمد: الشيب يفضل فيه التأخير، بس من غير وقت الوردية
                    // («تأخير 18 د»). التفصيل الكامل في صف «ملاحظات».
                    LogChip(
                        Icons.Outlined.AccessTime,
                        "تأخير ${item.lateMinutes} د",
                        if (item.lateCharged) ChipKind.RED else ChipKind.AMBER,
                    )
                }
                // 20 Dec 2026 — شيب «في المعاد» مش في اللائحة المعتمدة، فاتشال.
            }
        }
        Spacer(Modifier.height(6.dp))
        // 18 Dec 2026, his order, exactly as the reference: البصمة → الموقع → أجر اليوم → خصم تأخير →
        // ملاحظات → فاصل → الصافي. Every value is the server's; nothing is worked out here.
        shortClock(item.at)?.let {
            // 18 Dec 2026, his rule: the punch time wears the day's punctuality — green on time, amber late.
            val late = (item.lateMinutes ?: 0) > 0
            DsRow(
                Icons.Outlined.AccessTime,
                "حضور",
                it,
                valueColor = if (late) D.amberInk else D.okInk,
                tileTint = D.purpleDeep,
            )
        }
        // 20 Dec 2026 — اعتماد محمد: اسم موقع البصمة، وجنبه على الشمال pill ذهبي صغير فيه ساعة
        // ووقت بداية الوردية. بيظهر بس لما الموقع مش موقع الموظف والسيرفر راجع بداية وردية.
        // 23 Dec 2026, محمد: الموقع والوردية اللي النظام اختارها للموظف مع بعض على الكارت.
        // الاسم والبداية زي ما السيرفر حفظهم على صف البصمة — التطبيق مابيحسمش وردية بنفسه.
        if (!item.at.isNullOrBlank() || !item.siteName.isNullOrBlank()) {
            SiteRow(
                siteName = item.siteName?.takeIf { it.isNotBlank() } ?: "—",
                shiftName = item.shiftName,
                shiftStart = item.shiftStart ?: item.shiftLabel,
                review = item.review,
                differs = item.siteDiffers,
            )
        }
        // 20 Dec 2026 — يوم «محتاج مراجعة» معلّق: مفيش أجر ولا صافي لحد ما الإدارة تقرر.
        if (!item.review) {
            // 20 Dec 2026, مراجعة: `day_value` مش بييجي من السيرفر، فمفيش أجر مخترع هنا — اللي
            // بيوصل بيتعرض، واللي مش بيوصل مابيتعرضش.
            val wage = item.value
            wage?.let {
                DsRow(Icons.Outlined.Payments, "أجر اليوم", GsText.egp(it), tileTint = D.purpleDeep)
            }
        }
        item.lateAmount?.let {
            DsRow(
                Icons.Outlined.RemoveCircleOutline,
                "خصم تأخير",
                GsText.signedMoney(-it),
                valueColor = D.redInk,
                tileTint = D.redInk,
                tileBg = D.tileRed,
            )
        }
        // 23 Dec 2026, محمد: رقم التأخير واحد على الكارت. الشيب بياخد `late_minutes` من السيرفر،
        // وسطر الملاحظات لو كان كله كلام تأخير بيتشال — عشان مايطلعش رقمين مختلفين لنفس اليوم.
        item.notes?.takeIf { it.isNotBlank() }?.takeIf { note ->
            !((item.lateMinutes ?: 0) > 0 && isLatenessOnlyNote(note))
        }?.let {
            // 18 Dec 2026, his render: a late note is amber, and «في الموعد» is green.
            val late = (item.lateMinutes ?: 0) > 0
            DsRow(
                Icons.Outlined.Info,
                "ملاحظات",
                it,
                valueColor = if (late) D.amberInk else D.okInk,
                tileTint = if (late) D.amberInk else D.okInk,
                tileBg = if (late) D.amberBg else D.okBg,
            )
        }
        // 18 Dec 2026, his order: الصافي sits at the end of EVERY day card, whatever the day type —
        // a present day, a paid rest, and an absence alike. The figure is the server's own net for the
        // day; where the server sent no net for a day that still carries its wage (a paid rest), the
        // wage the server sent is that day's net. 19 Dec 2026, his decision: an absence is not «0 EGP»
        // — it costs the day's wage the server returned for the month, so the line reads «-200 EGP».
        // Where the server sent no figure at all, the line is «—», never a zero of ours. Nothing is
        // added up here and no total is touched.
        // 20 Dec 2026, مراجعة: الصافي هو `day_net` من السيرفر زي ما هو. مفيش صفر بنحسبه بنفسنا.
        val net =
            if (item.review) {
                null
            } else {
                item.net ?: dayNet(item.status, item.value, item.net, dailyWage)
            }
        // 19 Dec 2026, his second condition: an absence card carries ONE divider. The day has no punch,
        // no site, no wage and no note, so a rule above the net would sit right under the header's own
        // line and read as two. The divider is drawn only when there are rows for it to close.
        val rowsAbove =
            item.at != null ||
                !item.siteName.isNullOrBlank() ||
                item.value != null ||
                item.lateAmount != null ||
                !item.notes.isNullOrBlank()
        if (rowsAbove) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .height(1.dp)
                        .background(D.line),
            )
        }
        // 22 Dec 2026 — النص الجاهز من السيرفر («300 EGP») بيتلوّن من إشارته، مش من رقم بنحسبه.
        val ready = item.netText?.takeIf { it.isNotBlank() }
        val positive = if (ready != null) !ready.trimStart().startsWith("-") else net != null && net > 0.0
        val negative = if (ready != null) ready.trimStart().startsWith("-") else net != null && net < 0.0
        DsRow(
            Icons.Outlined.RemoveCircleOutline,
            "الصافي",
            item.netText?.takeIf { it.isNotBlank() }?.let { GsText.ready(it) } ?: net?.let { GsText.signedMoney(it) } ?: "—",
            valueColor =
                when {
                    positive -> D.okInk
                    negative -> D.redInk
                    else -> D.muted
                },
            tileTint = D.muted,
            tileBg = D.pill,
        )
    }
}

@Composable
private fun ExtraCard(item: LogItem.Extra) {
    DsCard(padding = 14.dp) {
        CardHeader(item.day) { LogChip(Icons.Filled.Check, "تطبيق", ChipKind.OK) }
        Spacer(Modifier.height(2.dp))
        DsRow(Icons.Outlined.PlayArrow, "العدد", if (item.count > 1) "${GsText.num(item.count)} تطبيقات" else "تطبيق", tileTint = D.purpleDeep)
        DsRow(
            Icons.Outlined.Payments,
            "السعر",
            GsText.signedMoney(item.amount, plusWhenPositive = true),
            valueColor = D.okInk,
            tileTint = D.okInk,
            tileBg = D.okBg,
        )
        item.status?.let { StatusRow(it) }
    }
}

/**
 * The month sheet's body — 18 Dec 2026, his approved design: «اختار الشهر», the year with an arrow on
 * each side, and the twelve months as a 4x3 grid in Arabic order. Picking a month closes the sheet and
 * filters at once; there is no cancel button. Nothing here reads or writes a figure.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun DsMonthSheet(
    month: java.time.YearMonth,
    onPick: (java.time.YearMonth) -> Unit,
) {
    var pickYear by remember(month) { mutableStateOf(month.year) }
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
    ) {
        Text(
            text = "اختار الشهر",
            color = D.ink,
            fontFamily = CairoFamily,
            fontSize = 16.sp,
            fontWeight = FontWeight.Normal,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            // RTL: the right-hand arrow is the first child and goes back a year.
            YearArrow("‹") { pickYear -= 1 }
            Text(
                text = pickYear.toString(),
                color = D.ink,
                fontFamily = CairoFamily,
                fontSize = 17.sp,
                fontWeight = FontWeight.Normal,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(96.dp),
            )
            YearArrow("›") { pickYear += 1 }
        }
        Spacer(Modifier.height(12.dp))
        MONTH_NAMES_AR.chunked(4).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { name ->
                    val number = MONTH_NAMES_AR.indexOf(name) + 1
                    MonthCell(
                        name = name,
                        selected = pickYear == month.year && number == month.monthValue,
                        modifier = Modifier.weight(1f),
                    ) {
                        onPick(java.time.YearMonth.of(pickYear, number))
                    }
                }
            }
        }
    }
}

/** The twelve months in Arabic, in the order the sheet shows them (January first, right to left). */
private val MONTH_NAMES_AR =
    listOf(
        "يناير",
        "فبراير",
        "مارس",
        "أبريل",
        "مايو",
        "يونيو",
        "يوليو",
        "أغسطس",
        "سبتمبر",
        "أكتوبر",
        "نوفمبر",
        "ديسمبر",
    )

/** One arrow of the year row: a thin circle around a chevron, as the approved sheet draws it. */
@Composable
private fun YearArrow(
    glyph: String,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .size(34.dp)
                .clip(CircleShape)
                .border(1.dp, D.line, CircleShape)
                .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Text(text = glyph, color = D.ink, fontFamily = CairoFamily, fontSize = 18.sp, fontWeight = FontWeight.Normal)
    }
}

/** One month of the grid: white with a thin border, dark green with white type when it is the month on screen. */
@Composable
private fun MonthCell(
    name: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            modifier
                .height(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (selected) Color(0xFF0B6B46) else D.card)
                .border(1.dp, if (selected) Color(0xFF0B6B46) else D.line, RoundedCornerShape(12.dp))
                .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name,
            color = if (selected) Color.White else D.ink,
            fontFamily = CairoFamily,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Normal else FontWeight.Normal,
            maxLines = 1,
        )
    }
}

/**
 * 18 Dec 2026, his words: a long press on any day card opens the objection sheet, and while the finger
 * is down the card wears a light green wash and a green edge — nothing else, no line of explanation.
 * An ordinary tap does nothing here: the card's own behaviour is unchanged.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ObjectionTarget(
    item: LogItem,
    onLongPress: ((LogItem) -> Unit)?,
    content: @Composable () -> Unit,
) {
    val green = Color(0xFF2DB35C)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier =
            Modifier
                .clip(shape)
                .background(if (pressed) green.copy(alpha = 0.10f) else Color.Transparent)
                .then(if (pressed) Modifier.border(1.5.dp, green, shape) else Modifier)
                .combinedClickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = {},
                    // No permission, no long press: the card keeps its ordinary behaviour and nothing else.
                    onLongClick = onLongPress?.let { { it(item) } },
                ),
    ) {
        content()
    }
}

/**
 * The day's figures for the sheet, taken from the card that was pressed and nothing else: the punch,
 * the minutes late when there are any, the day's wage, the late deduction and the net. A day that
 * carries none of them shows the one line it does carry, so the sheet is never an empty box.
 */
@Composable
private fun objectionLines(
    item: LogItem,
    dailyWage: Double?,
): List<ObjectionLine> =
    when (item) {
        is LogItem.ServerDay ->
            buildList {
                shortClock(item.at)?.let {
                    add(ObjectionLine(Icons.Outlined.AccessTime, "حضور", it, if ((item.lateMinutes ?: 0) > 0) D.amberInk else D.okInk))
                }
                (item.lateMinutes ?: 0).takeIf { it > 0 }?.let {
                    add(ObjectionLine(Icons.Outlined.Info, "تأخير", "$it د", D.amberInk))
                }
                item.siteName?.takeIf { it.isNotBlank() }?.let {
                    add(ObjectionLine(Icons.Outlined.Place, "الموقع", it, D.ink))
                }
                item.value?.let { add(ObjectionLine(Icons.Outlined.Payments, "أجر اليوم", GsText.egp(it), D.ink)) }
                item.lateAmount?.let {
                    add(ObjectionLine(Icons.Outlined.RemoveCircleOutline, "خصم التأخير", GsText.signedMoney(-it), D.redInk))
                }
                // 19 Dec 2026, the same figure the card prints, from the same rule: an absence is the
                // day's wage with its sign, and a day with no figure at all shows no line here.
                // 20 Dec 2026: صافي اليوم من السيرفر زي ما هو — مفيش صفر بنحسبه.
                val net =
            if (item.review) {
                null
            } else {
                item.net ?: dayNet(item.status, item.value, item.net, dailyWage)
            }
                net?.let {
                    val untouched = item.value != null && it >= item.value!!
                    add(
                        ObjectionLine(
                            Icons.Outlined.RemoveCircleOutline,
                            "الصافي",
                            GsText.signedMoney(it),
                            if (untouched) D.okInk else D.redInk,
                        ),
                    )
                }
            }
        is LogItem.Penalty ->
            listOf(
                ObjectionLine(Icons.Outlined.Info, "السبب", item.reason, D.ink),
                ObjectionLine(Icons.Outlined.RemoveCircleOutline, "القيمة", GsText.signedMoney(-item.amount), D.redInk),
            )
        is LogItem.Bonus ->
            listOf(
                ObjectionLine(Icons.Outlined.Info, "السبب", item.reason, D.ink),
                ObjectionLine(Icons.Outlined.Payments, "القيمة", GsText.signedMoney(item.amount, plusWhenPositive = true), D.okInk),
            )
        is LogItem.Money ->
            listOf(
                ObjectionLine(Icons.Outlined.Info, "التوضيح", item.detail, D.ink),
                ObjectionLine(Icons.Outlined.Payments, "المبلغ", GsText.signedMoney(-item.amount), D.redInk),
            )
        is LogItem.Extra ->
            listOf(
                ObjectionLine(Icons.Outlined.Payments, "العدد", if (item.count > 1) "${GsText.num(item.count)} تطبيقات" else "تطبيق", D.ink),
                ObjectionLine(Icons.Outlined.Payments, "السعر", GsText.signedMoney(item.amount, plusWhenPositive = true), D.okInk),
            )
    }

/**
 * The objection as the server takes it: the day, the day's own key («A|2026-12-10»), the label the
 * panel reads («غياب 2026-12-10») and the reason. The kind letter follows the card that was held.
 */
private fun objectionDraft(
    item: LogItem,
    note: String,
): Objection.Draft {
    val day = item.sortKey
    val (letter, kindAr) =
        when (item) {
            is LogItem.ServerDay ->
                Objection.letterFor(item.status) to
                    when (item.status) {
                        "present" -> "حضور"
                        "rest_paid", "rest_pending" -> "راحة"
                        else -> "غياب"
                    }
            is LogItem.Penalty -> 'P' to "جزاء"
            is LogItem.Bonus -> 'B' to "مكافأة"
            is LogItem.Money -> 'E' to "مصروف"
            is LogItem.Extra -> 'E' to "تطبيق"
        }
    // 22 Dec 2026 — الحركة نفسها، بنوعها ورقمها، مش اليوم: الاعتراض بيتبعتها على السيرفر.
    val (refTable, refId) =
        when (item) {
            is LogItem.ServerDay -> Objection.RefTable.ATTENDANCE to item.id
            is LogItem.Penalty -> Objection.RefTable.PENALTIES to item.id
            is LogItem.Bonus -> Objection.RefTable.BONUSES to item.id
            is LogItem.Money -> Objection.RefTable.EXPENSES to item.id
            is LogItem.Extra -> Objection.RefTable.EXTRA_SHIFTS to item.id
        }
    return Objection.Draft(
        day = day,
        dayRef = Objection.dayRef(letter, day),
        label = Objection.label(kindAr, day),
        note = note,
        refTable = refTable,
        refId = refId,
    )
}

/** The sheet's title line for any card: the day it belongs to, in the design's words. */
@Composable
private fun objectionTitleFor(item: LogItem): String = Objection.title(objectionDayLabel(item.sortKey))
