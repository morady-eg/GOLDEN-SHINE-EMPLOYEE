package com.goldenshine.employee.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldenshine.employee.core.GsClock
import com.goldenshine.employee.core.GsText
import com.goldenshine.employee.data.AppState
import com.goldenshine.employee.domain.WeeklyLeaveRow
import com.goldenshine.employee.ui.theme.CairoFamily
import kotlinx.coroutines.launch

/*
 * «الأجازات» — the screen he approved on 18 Dec 2026 (leave-v2c), drawn exactly as the render:
 * the green counter card with its four dots, «الإجازة الأسبوعية» right-aligned, the seven days as
 * bordered white boxes with the chosen one in dark green, «تأكيد يوم الإجازة» right under them, the
 * softGrey request row, and «سجل الإجازات» with this week's pick on top.
 *
 * Two rules ride on it, both his:
 *  - an employee whose file carries a weekly day off needs no request: his day shows as «راحة» and
 *    nothing here can be picked or sent;
 *  - once a request is approved, the form closes until the approved day has passed, and a line says
 *    why and when it opens. The lock is read from the server's rows, never from phone state.
 *
 * The screen counts nothing: the month's figure, the limit, the week and the history are all the
 * server's own rows.
 */

/** The line shown when the send itself threw — same wording the other screens use for a failed send. */
private const val SEND_FAILED = "تعذر إرسال الطلب، جرّب تاني"

@Composable
fun DsWeeklyLeaveScreen(
    state: AppState,
    unread: Int,
    onBell: () -> Unit,
    onMenu: () -> Unit,
    // 18 Dec 2026 (pre-release review): no default. A screen that shows «تم الإرسال» must have a real
    // send behind it, so every caller has to pass one.
    onConfirm: suspend (Int) -> String?,
) {
    val dark = D.dark
    // 18 Dec 2026, the owner's note on build 139: this screen's cream was darker than every other
    // screen. Page, card, ink, muted and border now come from the one palette the rest of the app uses
    // (DsLog, DsExpense, DsProfile), so the background is identical to theirs.
    val page = D.page
    val card = D.card
    val ink = D.ink
    val muted = D.muted
    val line = D.line
    // 20 Dec 2026, محمد: مفيش كريمي في التطبيق خالص. اللي كان كريمي بقى رمادي فاتح محايد،
    // وشيب الحالة بقى بلونه: معتمد أخضر فاتح، معلق أمبر فاتح، مرفوض أحمر، ملغي من الموظف أحمر فاتح.
    val softGrey = if (dark) Color(0xFF262630) else Color(0xFFF2F4F7)
    val softGreyInk = if (dark) Color(0xFFB9BDC7) else Color(0xFF6B7280)
    // 23 Dec 2026, محمد: «ملغي» رمادي — الأحمر للمرفوض بس.
    val cancelBg = softGrey
    val cancelInk = softGreyInk
    val softGreen = if (dark) Color(0xFF13301E) else Color(0xFFE3F4E9)
    val deepGreen = Color(0xFF0B6B46)
    val green = Color(0xFF2DB35C)

    val scope = rememberCoroutineScope()
    val today = GsClock.now().toLocalDate()

    // The file's fixed day wins over any pick: a fixed day means no request at all.
    val fileDay = if (state.weeklyDayOffFixed in 1..7) state.weeklyDayOffFixed else (state.profile?.dayOff ?: 0)
    val fixed = fileDay in 1..7

    var picked by remember { mutableStateOf(if (state.weeklyDayOff in 1..7) state.weeklyDayOff else 0) }
    androidx.compose.runtime.LaunchedEffect(state.weeklyDayOff) {
        // 18 Dec 2026 (pre-release review): the server's value is the only truth. A pick the server no
        // longer has (0 after a cancellation) clears the screen's own choice instead of leaving the old
        // day selected and sendable.
        picked = if (state.weeklyDayOff in 1..7) state.weeklyDayOff else 0
    }
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    var sentDay by remember { mutableStateOf<String?>(null) }

    // 18 Dec 2026, his lock: an approved request closes the form until its own day has passed. Read
    // from the server's rows — the newest approved pick whose date is today or later.
    // 20 Dec 2026, قاعدة محمد: المنع على نفس الأسبوع بس (السبت → الجمعة). إجازة معتمدة في
    // أسبوع تاني مابتقفلش الفورم، والسيرفر هو اللي بيرفض لو اليوم في نفس الأسبوع.
    fun weekStart(d: java.time.LocalDate): java.time.LocalDate {
        val sinceSaturday = (d.dayOfWeek.value - java.time.DayOfWeek.SATURDAY.value + 7) % 7
        return d.minusDays(sinceSaturday.toLong())
    }
    val currentWeek = weekStart(today)
    val locking: WeeklyLeaveRow? =
        state.weeklyHistory
            .filter { it.status == "approved" && it.leaveDate.isNotBlank() }
            .filter { row ->
                runCatching { weekStart(java.time.LocalDate.parse(row.leaveDate.take(10))) == currentWeek }
                    .getOrDefault(false)
            }
            .minByOrNull { it.leaveDate }
    val locked = locking != null
    // 18 Dec 2026, the approved leave-v2d-rest: a file day off is drawn as a softGrey «راحة» cell — it is
    // not a pick, so nothing is ever selected on that screen.
    val selected =
        if (fixed) {
            0
        } else if (locked) {
            locking!!.day
        } else {
            picked
        }

    val weekdays =
        listOf(
            6 to "السبت",
            7 to "الأحد",
            1 to "الإثنين",
            2 to "الثلاثاء",
            3 to "الأربعاء",
            4 to "الخميس",
            5 to "الجمعة",
        )

    fun dayName(d: Int): String = weekdays.firstOrNull { it.first == d }?.second.orEmpty()

    fun confirm() {
        if (busy || fixed || locked || selected !in 1..7) return
        busy = true
        note = null
        scope.launch {
            // 18 Dec 2026 (pre-release review): a send that throws must not leave the button disabled
            // with no reason on screen. Anything the server does not answer as a message is a failure.
            val failure = runCatching { onConfirm(selected) }.getOrElse { SEND_FAILED }
            busy = false
            note = failure
            if (failure == null) sentDay = dayName(selected)
        }
    }

    // 22 Dec 2026 — عدّاد واحد للشاشة كلها، ورقم السيرفر الأول. العدّ المحلي بقى احتياطي بس
    // (السيرفر القديم مابيبعتش الرقم في قراءة الإجازات)، ومفيش عدّادين بأرقام مختلفة.
    // 23 Dec 2026 — الرقم من السيرفر بس: إجمالي أيام الشهر (`leave_days_total_count`) لو بعته،
    // وإلا المسجّل (`used_this_month`). مفيش عدّ محلي.
    val usedThisMonth: Int = state.weeklyDaysTotal ?: state.weeklyDaysUsed

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().background(page)) {
            DsTopBar(title = "الأجازات", onBell = onBell, onMenu = onMenu, unread = unread)
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp),
            ) {
                Spacer(Modifier.height(12.dp))
                // The counter card: the month's registered leaves, the limit, and one dot per leave.
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xFF0C6B47))
                            .padding(horizontal = 18.dp, vertical = 22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "إجازات الشهر المسجلة",
                        color = Color.White,
                        fontFamily = CairoFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.weight(1f))
                    // 23 Dec 2026 — مفيش رقم من السيرفر: الشاشة تعرض المسجّل بس من غير «من ٤».
                    Text(
                        text =
                            state.weeklyDaysLimit
                                ?.let { "${GsText.num(usedThisMonth)} من ${GsText.num(it)}" }
                                ?: GsText.num(usedThisMonth),
                        color = Color.White,
                        fontFamily = CairoFamily,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Normal,
                    )
                    Spacer(Modifier.width(10.dp))
                    repeat(state.weeklyDaysLimit?.coerceAtLeast(0) ?: 0) { i ->
                        Box(
                            modifier =
                                Modifier
                                    .padding(horizontal = 2.dp)
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .border(1.2.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                                    .background(if (i < state.weeklyDaysUsed) Color.White else Color.Transparent),
                        )
                    }
                }
                // 23 Dec 2026 — الأيام المعلّقة من السيرفر (`pending_leave_days_count` وتواريخها).
                // العدّاد كان بيقول ٠ والمعلّق مش ظاهر خالص.
                val pendingDays = state.weeklyPendingDays ?: 0
                if (pendingDays > 0) {
                    val pendingDates = state.weeklyPendingDates.joinToString("، ") { it.takeLast(2) }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text =
                            "معلّق: " + GsText.num(pendingDays) + " يوم" +
                                (if (pendingDates.isBlank()) "" else " ($pendingDates)"),
                        color = softGreyInk,
                        fontFamily = CairoFamily,
                        fontSize = 12.5.sp,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.End,
                    )
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "الإجازة الأسبوعية",
                    color = ink,
                    fontFamily = CairoFamily,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Normal,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Right,
                )
                // 22 Dec 2026 — محمد: العدّاد ظاهر **مرة واحدة** بس، في الكارت الأخضر فوق.
                // السطر التاني («استهلكت 0 من 4») اتشال.
                Spacer(Modifier.height(10.dp))
                // The seven days: white boxes with a thin border, the chosen one in dark green.
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(card)
                            .padding(horizontal = 8.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    weekdays.forEach { (dow, label) ->
                        val rest = fixed && dow == fileDay
                        val on = !fixed && selected == dow
                        val clickable = !fixed && !locked
                        Box(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .height(56.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (on) {
                                            deepGreen
                                        } else if (rest) {
                                            softGrey
                                        } else {
                                            card
                                        },
                                    ).border(
                                        1.dp,
                                        if (on) {
                                            deepGreen
                                        } else if (rest) {
                                            softGrey
                                        } else {
                                            line
                                        },
                                        RoundedCornerShape(12.dp),
                                    ).then(
                                        if (clickable) {
                                            Modifier.clickable {
                                                picked = dow
                                                note = null
                                            }
                                        } else {
                                            Modifier
                                        },
                                    ),
                            contentAlignment = Alignment.Center,
                        ) {
                            // 18 Dec 2026 (parent's review of build 138): the rest cell keeps the
                            // day's name and carries «راحة» smaller underneath it, in the same box.
                            if (rest) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = label,
                                        color = softGreyInk,
                                        fontFamily = CairoFamily,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Normal,
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = "راحة",
                                        color = softGreyInk.copy(alpha = 0.8f),
                                        fontFamily = CairoFamily,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                    )
                                }
                            } else {
                                Text(
                                    text = label,
                                    color = if (on) Color.White else ink,
                                    fontFamily = CairoFamily,
                                    fontSize = 12.sp,
                                    fontWeight = if (on) FontWeight.Normal else FontWeight.Normal,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                // The confirm button sits right under the days, and the lock line under it when the
                // form is closed — his rule: the screen says why, and when it opens.
                if (!fixed) {
                    DsPrimaryButton(
                        text = if (busy) "بنرسل..." else "تأكيد يوم الإجازة",
                        enabled = !busy && !locked && selected in 1..7,
                        height = 56.dp,
                        fontSize = 17.sp,
                        radius = 16.dp,
                        onClick = { confirm() },
                    )
                }
                // 22 Dec 2026 — محمد: لو الزرار مقفول، الشاشة تقول **ليه**.
                if (!fixed && !locked && !busy && selected !in 1..7) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "اختار اليوم اللي عايزه من الأيام السبعة فوق الأول.",
                        color = softGreyInk,
                        fontFamily = CairoFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(softGrey)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
                if (locked) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "طلبك معتمد — الفورم هيفتح بعد ما ${dayName(locking!!.day)} ${dayLabel(locking.leaveDate)} يعدّي.",
                        color = softGreyInk,
                        fontFamily = CairoFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(softGrey)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
                if (note != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = note!!,
                        color = softGreyInk,
                        fontFamily = CairoFamily,
                        fontSize = 12.sp,
                    )
                }
                // The request bar: this week's request and where it stands. 20 Dec 2026, محمد:
                // «طلب إجازة مش زي المعتمد» — البار نفسه بياخد لون حالة الطلب، مش لون ثابت.
                val latest = state.weeklyHistory.firstOrNull()
                if (latest != null) {
                    val barBg =
                        when {
                            latest.label.contains("معتمد") || latest.label.contains("مكتمل") -> D.okBg
                            latest.label.contains("مرفوض") -> D.redBg
                            latest.label.contains("ملغي") -> cancelBg
                            else -> D.amberBg
                        }
                    val barInk =
                        when {
                            latest.label.contains("معتمد") || latest.label.contains("مكتمل") -> D.okInk
                            latest.label.contains("مرفوض") -> D.redInk
                            latest.label.contains("ملغي") -> cancelInk
                            else -> D.amberInk
                        }
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(barBg)
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "طلب ${dayName(latest.day)} ${dayLabel(latest.leaveDate)}",
                            color = ink,
                            fontFamily = CairoFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Normal,
                        )
                        Spacer(Modifier.weight(1f))
                        Row(
                            modifier =
                                Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(card)
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Outlined.AccessTime,
                                contentDescription = null,
                                tint = barInk,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = latest.label,
                                color = barInk,
                                fontFamily = CairoFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Normal,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    text = "سجل الإجازات",
                    color = ink,
                    fontFamily = CairoFamily,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Normal,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Right,
                )
                Spacer(Modifier.height(10.dp))
                // 22 Dec 2026 — الطلب اللي البار فوق بيعرضه مايتكررش في السجل تحته.
                val latestId = state.weeklyHistory.firstOrNull()?.let { it.leaveDate + "|" + it.status }
                val history =
                    state.weeklyHistory.filterNot { it.leaveDate + "|" + it.status == latestId }
                if (history.isEmpty()) {
                    // 18 Dec 2026, his rule: no purple anywhere — the empty state is a plain card.
                    Text(
                        text = "مفيش إجازات مسجلة لسه.",
                        color = muted,
                        fontFamily = CairoFamily,
                        fontSize = 12.5.sp,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(card)
                                .border(1.dp, line, RoundedCornerShape(14.dp))
                                .padding(horizontal = 14.dp, vertical = 16.dp),
                        textAlign = TextAlign.Right,
                    )
                } else {
                    history.forEach { row ->
                        // This week's pick is on top and marked while its day has not passed; once it
                        // has, the mark goes and the row reads like the ones before it.
                        // 23 Dec 2026 — العلامة الخضرا للمعتمد بس: الطلب المعلّق ماياخدش شكل
                        // الطلب اللي اتوافق عليه.
                        val approved = row.label.contains("معتمد") || row.label.contains("مكتمل")
                        val current = approved && row.leaveDate >= today.toString()
                        val rowBg =
                            when {
                                row.label.contains("معتمد") || row.label.contains("مكتمل") -> D.okBg
                                row.label.contains("مرفوض") -> D.redBg
                                row.label.contains("ملغي") -> cancelBg
                                else -> D.amberBg
                            }
                        val rowInk =
                            when {
                                row.label.contains("معتمد") || row.label.contains("مكتمل") -> D.okInk
                                row.label.contains("مرفوض") -> D.redInk
                                row.label.contains("ملغي") -> cancelInk
                                else -> D.amberInk
                            }
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (current) softGreen else card)
                                    .border(
                                        1.dp,
                                        if (current) green else line,
                                        RoundedCornerShape(14.dp),
                                    ).padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // 23 Dec 2026, محمد: التاريخ على اليمين والشيب على الشمال — نفس ترتيب
                            // صف المصاريف بالحرف. قبل كده كان الشيب على اليمين والتاريخ على الشمال.
                            Text(
                                text = fullDate(row.leaveDate),
                                color = if (current) deepGreen else ink,
                                fontFamily = CairoFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Normal,
                            )
                            Spacer(Modifier.weight(1f))
                            Row(
                                modifier =
                                    Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(rowBg)
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.Outlined.AccessTime,
                                    contentDescription = null,
                                    tint = rowInk,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = row.label,
                                    color = rowInk,
                                    fontFamily = CairoFamily,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Normal,
                                    // 23 Dec 2026 — الشيب في مساحته، ميتداخلش مع أي نص جنبه.
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(90.dp))
            }
        }
        sentDay?.let { day ->
            DsLeaveSentDialog(day = day, onDone = { sentDay = null })
        }
    }
}

/** «13/12» from the server's own yyyy-mm-dd, so the screen never formats a date into a different day. */
private fun dayLabel(iso: String): String = if (iso.length >= 10) iso.substring(8, 10) + "/" + iso.substring(5, 7) else iso

/** 23 Dec 2026 — نفس شكل التاريخ في شاشة المصاريف: 25/12/2026. */
private fun fullDate(iso: String): String =
    if (iso.length >= 10) iso.substring(8, 10) + "/" + iso.substring(5, 7) + "/" + iso.substring(0, 4) else iso

/**
 * «تم إرسال طلب الإجازة بنجاح» — the same window as the expense confirmation: a green check, the
 * title, the day, and «تمام». No line about the admin: his call.
 */
@Composable
fun DsLeaveSentDialog(
    day: String,
    onDone: () -> Unit,
) {
    val dark = D.dark
    val card = if (dark) Color(0xFF1B1B1B) else Color.White
    val ink = if (dark) Color(0xFFF2F2F2) else Color(0xFF14110C)
    val green = Color(0xFF2DB35C)
    val softGreen = if (dark) Color(0xFF13301E) else Color(0xFFE3F4E9)

    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.62f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 26.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(card)
                    .padding(horizontal = 22.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.size(64.dp).clip(CircleShape).background(softGreen),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = green,
                    modifier = Modifier.size(32.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "تم إرسال طلب الإجازة بنجاح",
                color = ink,
                fontFamily = CairoFamily,
                fontSize = 17.sp,
                fontWeight = FontWeight.Normal,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = day,
                color = ink,
                fontFamily = CairoFamily,
                fontSize = 28.sp,
                fontWeight = FontWeight.Normal,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(18.dp))
            DsPrimaryButton(text = "تمام", enabled = true, onClick = onDone)
        }
    }
}
