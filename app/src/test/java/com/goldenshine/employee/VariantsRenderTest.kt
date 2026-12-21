package com.goldenshine.employee

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldenshine.employee.core.GsClock
import com.goldenshine.employee.core.GsText
import com.goldenshine.employee.data.AppState
import com.goldenshine.employee.ui.components.GsBigHeader
import java.time.LocalDate
import java.time.YearMonth

// His palette, and nothing outside it.
internal val NAVY = Color(0xFF0F2A44)
internal val NAVY_DEEP = Color(0xFF17324F)
internal val GOLD = Color(0xFFC9A227)
internal val GOLD_LIGHT = Color(0xFFD4AF37)
internal val GREEN_SURF = Color(0xFFE7F4EC)
internal val GREEN_INK = Color(0xFF1E7A46)
internal val BLUE_SURF = Color(0xFFEAF0F7)
internal val RED_INK = Color(0xFFB3261E)
internal val RED_S1 = Color(0xFFFDECEA)
internal val RED_S2 = Color(0xFFFBE1DE)
internal val RED_S3 = Color(0xFFF7D5D1)
internal val PAPER = Color(0xFFFAF9F6)
internal val PAPER_LINE = Color(0xFFE6E1D7)
internal val MUTED = Color(0xFF5B6675)

private val VAR_MONTHS =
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
private val VAR_WD = listOf("الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت", "الأحد")

/** The month's attendance facts, computed with the same functions the shipped screen uses. */
internal data class AttFacts(
    val present: Int,
    val absent: Int,
    val off: Int,
    val lates: Int,
    val extras: Int,
    val rows: List<com.goldenshine.employee.domain.AttendanceRow>,
    val absentDays: List<String>,
    val offDays: List<String>,
)

internal fun attFacts(
    state: AppState,
    month: YearMonth,
): AttFacts {
    // 18 Dec 2026: the month's facts are the server's own rows. Nothing is counted or priced here.
    val key = month.toString()
    val calc = state.monthCalc[key]
    val rows = state.attendanceOf(key).sortedByDescending { it.day + " " + it.time }
    val absent = calc?.absences.orEmpty()
    val offDays = (calc?.restPaid.orEmpty() + calc?.restPending.orEmpty()).sortedDescending()
    val lates = calc?.days?.count { (it.lateMinutes ?: 0) > 0 } ?: 0
    return AttFacts(
        present = rows.size,
        absent = absent.size,
        off = offDays.size,
        lates = lates,
        extras = calc?.money?.extrasCount ?: 0,
        rows = rows,
        absentDays = absent.sortedDescending(),
        offDays = offDays,
    )
}

/** راتبي's figures: every one of them the server's own (`gs_my_month_pay`). */
internal data class PayFacts(
    val base: Double,
    val absent: Double,
    val absentDays: Int,
    val daily: Double,
    val advances: Double,
    val penalties: Double,
    val extra: Double,
    val extraCount: Int,
    val net: Double,
    val payable: Int,
    val monthKey: String,
)

internal fun payFacts(
    state: AppState,
    month: YearMonth,
): PayFacts {
    val key = month.toString()
    val calc = state.monthCalc[key]
    val m = calc?.money
    return PayFacts(
        base = state.payBase ?: 0.0,
        absent = m?.absentTotal ?: 0.0,
        absentDays = m?.absentDays ?: 0,
        daily = calc?.dailyWage ?: 0.0,
        advances = m?.deductionsTotal ?: 0.0,
        penalties = m?.penaltiesTotal ?: 0.0,
        extra = m?.extrasTotal ?: 0.0,
        extraCount = m?.extrasCount ?: 0,
        net = m?.net ?: 0.0,
        payable = m?.paidDays ?: 0,
        monthKey = key,
    )
}

private fun dayLabel(day: String): String {
    val d = LocalDate.parse(day)
    return "${VAR_WD[d.dayOfWeek.value - 1]} ${d.dayOfMonth} ${VAR_MONTHS[d.monthValue - 1]}"
}

private fun shortDay(day: String): String {
    val d = LocalDate.parse(day)
    return "${VAR_WD[d.dayOfWeek.value - 1]} ${d.dayOfMonth}"
}

/** Money and signed figures read left-to-right even inside an RTL screen. */
@Composable
private fun MoneyText(
    text: String,
    color: Color,
    size: androidx.compose.ui.unit.TextUnit,
    weight: FontWeight,
) {
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr,
    ) { Text(text, color = color, fontSize = size, fontWeight = weight) }
}

@Composable
private fun SectionTitle(
    text: String,
    trailing: String? = null,
) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .width(4.dp)
                .height(18.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(GOLD),
        )
        Spacer(Modifier.width(8.dp))
        Text(text, color = NAVY, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.weight(1f))
        trailing?.let { Text(it, color = MUTED, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun Counter(
    surface: Color,
    ink: Color,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .clip(RoundedCornerShape(16.dp))
                .background(surface)
                .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = ink, fontSize = 21.sp, lineHeight = 24.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(3.dp))
        Text(
            label,
            color = ink.copy(alpha = 0.78f),
            fontSize = 10.5.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun MonthHead(
    month: YearMonth,
    light: Boolean = false,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "${VAR_MONTHS[month.monthValue - 1]} ${month.year}",
            color = if (light) Color.White else NAVY,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.weight(1f))
        Text("‹", color = if (light) Color.White.copy(alpha = 0.8f) else NAVY, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(14.dp))
        Text("›", color = if (light) Color.White.copy(alpha = 0.35f) else MUTED, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

// ------------------------------------------------------------------ سجل الحضور · variant A

/** A: the month's board — one navy block that leads, three coloured counters, one sheet of days. */
@Composable
fun AttendanceVariantA(state: AppState) {
    val month = YearMonth.from(GsClock.now().toLocalDate())
    val f = attFacts(state, month)
    Column(Modifier.fillMaxSize().background(PAPER).verticalScroll(rememberScrollState())) {
        GsBigHeader(title = "سجل الحضور", onBack = {})
        Column(Modifier.padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(4.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(NAVY)
                    .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 16.dp),
            ) {
                MonthHead(month, light = true)
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("${f.present}", color = Color.White, fontSize = 44.sp, lineHeight = 48.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "يوم حضور",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    Spacer(Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.End) {
                        Text("${f.lates} تأخير", color = GOLD_LIGHT, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "${f.extras} وردية إضافية",
                            color = Color.White.copy(alpha = 0.62f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Counter(GREEN_SURF, GREEN_INK, "${f.present}", "حضور", Modifier.weight(1f))
                    Counter(RED_S1, RED_INK, "${f.absent}", "غياب", Modifier.weight(1f))
                    Counter(BLUE_SURF, NAVY, "${f.off}", "إجازة أسبوعية", Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(14.dp))
            SectionTitle("أيام الشهر", "${f.present + f.absent + f.off} أيام مسجلة")
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White)) {
                val lines =
                    buildList {
                        f.rows.take(5).forEach { add(Triple(it.day, "حضور", it)) }
                        f.absentDays.take(2).forEach { add(Triple(it, "غياب", null)) }
                    }
                lines.forEachIndexed { i, (day, kind, row) ->
                    if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(PAPER_LINE))
                    DayRow(day, kind, row?.time ?: "", row?.siteName ?: "لم يسجل حضور")
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun DayRow(
    day: String,
    kind: String,
    time: String,
    sub: String,
) {
    val d = LocalDate.parse(day)
    val ink =
        when (kind) {
            "حضور" -> GREEN_INK
            "غياب" -> RED_INK
            else -> NAVY
        }
    val surf =
        when (kind) {
            "حضور" -> GREEN_SURF
            "غياب" -> RED_S1
            else -> BLUE_SURF
        }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(surf),
            contentAlignment = Alignment.Center,
        ) { Text("${d.dayOfMonth}", color = ink, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(shortDay(day), color = NAVY, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text(sub, color = MUTED, fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(kind, color = ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
            if (time.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(time, color = MUTED, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ------------------------------------------------------------------ سجل الحضور · variant B

/** B: the month as a calendar — every day a coloured cell, then only the exceptions in a list. */
@Composable
fun AttendanceVariantB(state: AppState) {
    val month = YearMonth.from(GsClock.now().toLocalDate())
    val today = GsClock.now().toLocalDate()
    val f = attFacts(state, month)
    val presentDays = f.rows.map { LocalDate.parse(it.day).dayOfMonth }.toSet()
    val absentDays = f.absentDays.map { LocalDate.parse(it).dayOfMonth }.toSet()
    val offDays = f.offDays.map { LocalDate.parse(it).dayOfMonth }.toSet()
    val lead = month.atDay(1).dayOfWeek.value - 1
    val cells = List(lead) { 0 } + (1..month.lengthOfMonth()).toList()
    Column(Modifier.fillMaxSize().background(PAPER).verticalScroll(rememberScrollState())) {
        GsBigHeader(title = "سجل الحضور", onBack = {})
        Column(Modifier.padding(horizontal = 16.dp)) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color.White)
                    .border(1.dp, PAPER_LINE, RoundedCornerShape(22.dp))
                    .padding(14.dp),
            ) {
                MonthHead(month)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth()) {
                    listOf("ن", "ث", "ر", "خ", "ج", "س", "ح").forEach {
                        Text(
                            it,
                            color = MUTED,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                cells.chunked(7).forEach { week ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        week.forEach { d ->
                            val isToday = d == today.dayOfMonth
                            val bg =
                                when {
                                    d == 0 -> Color.Transparent
                                    presentDays.contains(d) -> GREEN_INK
                                    absentDays.contains(d) -> RED_S1
                                    offDays.contains(d) -> BLUE_SURF
                                    else -> Color.Transparent
                                }
                            val ink =
                                when {
                                    presentDays.contains(d) -> Color.White
                                    absentDays.contains(d) -> RED_INK
                                    offDays.contains(d) -> NAVY
                                    else -> MUTED.copy(alpha = 0.55f)
                                }
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(bg)
                                    .then(if (isToday) Modifier.border(1.5.dp, GOLD_LIGHT, RoundedCornerShape(11.dp)) else Modifier),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (d != 0) Text("$d", color = ink, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                        repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    LegendDot(GREEN_INK, "حضور")
                    LegendDot(RED_INK, "غياب")
                    LegendDot(NAVY.copy(alpha = 0.45f), "إجازة")
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Counter(GREEN_SURF, GREEN_INK, "${f.present}", "حضور", Modifier.weight(1f))
                Counter(RED_S1, RED_INK, "${f.absent}", "غياب", Modifier.weight(1f))
                Counter(BLUE_SURF, NAVY, "${f.off}", "إجازة أسبوعية", Modifier.weight(1f))
            }
            Spacer(Modifier.height(14.dp))
            SectionTitle("أيام الغياب", "${f.absent} يوم")
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White)) {
                f.absentDays.forEachIndexed { i, day ->
                    if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(PAPER_LINE))
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .width(4.dp)
                                .height(30.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(RED_INK),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(dayLabel(day), color = NAVY, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            Text("لم يسجل حضور في هذا اليوم", color = MUTED, fontSize = 10.5.sp)
                        }
                        Text("غياب", color = RED_INK, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun LegendDot(
    color: Color,
    label: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(9.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Spacer(Modifier.width(5.dp))
        Text(label, color = MUTED, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
    }
}

// ------------------------------------------------------------------ سجل الحضور · variant C

/** C: the rate first — a green figure, a proportion bar, then the days grouped by week. */
@Composable
fun AttendanceVariantC(state: AppState) {
    val month = YearMonth.from(GsClock.now().toLocalDate())
    val f = attFacts(state, month)
    val worked = f.present + f.absent
    val rate = if (worked == 0) 0 else (f.present * 100) / worked
    Column(Modifier.fillMaxSize().background(PAPER).verticalScroll(rememberScrollState())) {
        GsBigHeader(title = "سجل الحضور", onBack = {})
        Column(Modifier.padding(horizontal = 16.dp)) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(GREEN_SURF)
                    .border(1.dp, GREEN_INK.copy(alpha = 0.12f), RoundedCornerShape(24.dp))
                    .padding(16.dp),
            ) {
                MonthHead(month)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    MoneyText("$rate%", GREEN_INK, 44.sp, FontWeight.ExtraBold)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.padding(bottom = 7.dp)) {
                        Text("نسبة الحضور", color = GREEN_INK, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold)
                        Text(
                            "${f.present} من $worked يوم عمل",
                            color = GREEN_INK.copy(alpha = 0.7f),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp))) {
                    if (f.present > 0) Box(Modifier.weight(f.present.toFloat()).fillMaxSize().background(GREEN_INK))
                    if (f.absent > 0) Box(Modifier.weight(f.absent.toFloat()).fillMaxSize().background(RED_INK))
                    if (f.present == 0 && f.absent == 0) Box(Modifier.weight(1f).fillMaxSize().background(GREEN_INK.copy(alpha = 0.2f)))
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("حضور ${f.present}", color = GREEN_INK, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    Text("غياب ${f.absent}", color = RED_INK, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    Text("تأخير ${f.lates}", color = NAVY, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Counter(Color.White, GREEN_INK, "${f.present}", "حضور", Modifier.weight(1f))
                Counter(Color.White, RED_INK, "${f.absent}", "غياب", Modifier.weight(1f))
                Counter(Color.White, NAVY, "${f.extras}", "ورديات إضافية", Modifier.weight(1f))
            }
            Spacer(Modifier.height(14.dp))
            SectionTitle("آخر أيام مسجلة", "أحدث ${minOf(5, f.rows.size)}")
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color.White)) {
                f.rows.take(5).forEachIndexed { i, row ->
                    if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(PAPER_LINE))
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(GREEN_INK))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(dayLabel(row.day), color = NAVY, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            Text(row.siteName.ifBlank { "الموقع" }, color = MUTED, fontSize = 10.5.sp)
                        }
                        Text(row.time, color = GREEN_INK, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

// ------------------------------------------------------------------ راتبي · variant A

/** A: the net leads — gold on navy, then what is added and what is taken, each in its own colour. */
@Composable
fun PayslipVariantA(state: AppState) {
    val month = YearMonth.from(GsClock.now().toLocalDate())
    val p = payFacts(state, month)
    Column(Modifier.fillMaxSize().background(PAPER).verticalScroll(rememberScrollState())) {
        GsBigHeader(title = "راتبي", onBack = {})
        Column(Modifier.padding(horizontal = 16.dp)) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(NAVY)
                    .padding(18.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("الصافي المستحق", color = Color.White.copy(alpha = 0.72f), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier
                            .clip(
                                RoundedCornerShape(8.dp),
                            ).background(Color.White.copy(alpha = 0.12f))
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                    ) {
                        Text(
                            "${VAR_MONTHS[month.monthValue - 1]} ${month.year}",
                            color = Color.White,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(GsText.money(p.net), color = GOLD_LIGHT, fontSize = 42.sp, lineHeight = 46.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "ج.م",
                        color = GOLD_LIGHT,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Box(Modifier.width(46.dp).height(2.dp).background(GOLD))
                Spacer(Modifier.height(10.dp))
                Text(
                    "الأساسي ${GsText.money(p.base)} · أيام العمل ${p.payable} · قيمة اليوم ${GsText.money(p.daily)} ج.م",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(14.dp))
            SectionTitle("يُضاف", null)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White)) {
                MoneyRow("الراتب الأساسي", GsText.money(p.base), GREEN_INK, null, GREEN_SURF)
                Box(Modifier.fillMaxWidth().height(1.dp).background(PAPER_LINE))
                MoneyRow("الورديات الإضافية", GsText.money(p.extra), GREEN_INK, "+${p.extraCount} وردية", GREEN_SURF)
            }
            Spacer(Modifier.height(12.dp))
            SectionTitle("يُخصم", null)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                MoneyRow(
                    "قيمة الغيابات",
                    GsText.money(p.absent),
                    RED_INK,
                    "${p.absentDays} يوم × ${GsText.money(p.daily)}",
                    RED_S1,
                    sign = "−",
                )
                MoneyRow("المصاريف", GsText.money(p.advances), RED_INK, "سلف ومصاريف معتمدة", RED_S2, sign = "−")
                MoneyRow("الجزاءات", GsText.money(p.penalties), RED_INK, null, RED_S3, sign = "−")
            }
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(BLUE_SURF)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("الصافي المستحق", color = NAVY, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.weight(1f))
                Text("${GsText.money(p.net)} ج.م", color = NAVY, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun MoneyRow(
    label: String,
    money: String,
    ink: Color,
    sub: String?,
    surface: Color,
    sign: String? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(surface)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = NAVY, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            sub?.let { Text(it, color = MUTED, fontSize = 10.sp, fontWeight = FontWeight.Medium) }
        }
        MoneyText((sign ?: "") + money, ink, 14.5.sp, FontWeight.ExtraBold)
    }
}

// ------------------------------------------------------------------ راتبي · variant B

/** B: the month as a statement — two summary blocks, then the itemised lines under them. */
@Composable
fun PayslipVariantB(state: AppState) {
    val month = YearMonth.from(GsClock.now().toLocalDate())
    val p = payFacts(state, month)
    val gross = p.base + p.extra
    val taken = p.absent + p.advances + p.penalties
    Column(Modifier.fillMaxSize().background(PAPER).verticalScroll(rememberScrollState())) {
        GsBigHeader(title = "راتبي", onBack = {})
        Column(Modifier.padding(horizontal = 16.dp)) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color.White)
                    .border(1.dp, PAPER_LINE, RoundedCornerShape(22.dp)),
            ) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("كشف راتب", color = NAVY, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.weight(1f))
                    Text(
                        "${VAR_MONTHS[month.monthValue - 1]} ${month.year}",
                        color = MUTED,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Box(Modifier.fillMaxWidth().height(3.dp).background(GOLD))
                Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(GREEN_SURF)
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("المستحق", color = GREEN_INK, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        MoneyText(GsText.money(gross), GREEN_INK, 22.sp, FontWeight.ExtraBold)
                        Spacer(Modifier.height(2.dp))
                        Text("أساسي + إضافي", color = GREEN_INK.copy(alpha = 0.65f), fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(RED_S1)
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("الخصم", color = RED_INK, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        MoneyText(GsText.money(taken), RED_INK, 22.sp, FontWeight.ExtraBold)
                        Spacer(Modifier.height(2.dp))
                        Text("غياب + مصاريف + جزاءات", color = RED_INK.copy(alpha = 0.65f), fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(PAPER_LINE))
                Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    LedgerRow("الراتب الأساسي", GsText.money(p.base), NAVY, "")
                    LedgerRow("الورديات الإضافية (${p.extraCount})", GsText.money(p.extra), GREEN_INK, "+")
                    LedgerRow("قيمة الغيابات (${p.absentDays} يوم)", GsText.money(p.absent), RED_INK, "−")
                    LedgerRow("المصاريف", GsText.money(p.advances), RED_INK, "−")
                    LedgerRow("الجزاءات", GsText.money(p.penalties), RED_INK, "−")
                }
                Row(
                    Modifier.fillMaxWidth().background(NAVY).padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("الصافي المستحق", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "${p.payable} يوم عمل · قيمة اليوم ${GsText.money(p.daily)} ج.م",
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 10.sp,
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    MoneyText(GsText.money(p.net), GOLD_LIGHT, 22.sp, FontWeight.ExtraBold)
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun StatementLine(
    label: String,
    money: String,
    ink: Color,
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = MUTED, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        Text(money, color = ink, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
    }
}

// ------------------------------------------------------------------ راتبي · variant C

/** C: the split — one bar that shows where the money goes, then the ledger under it. */
@Composable
fun PayslipVariantC(state: AppState) {
    val month = YearMonth.from(GsClock.now().toLocalDate())
    val p = payFacts(state, month)
    val gross = p.base + p.extra
    val taken = p.absent + p.advances + p.penalties
    val kept = gross - taken
    Column(Modifier.fillMaxSize().background(PAPER).verticalScroll(rememberScrollState())) {
        GsBigHeader(title = "راتبي", onBack = {})
        Column(Modifier.padding(horizontal = 16.dp)) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color.White)
                    .border(1.dp, PAPER_LINE, RoundedCornerShape(22.dp))
                    .padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${VAR_MONTHS[month.monthValue - 1]} ${month.year}",
                        color = NAVY,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Spacer(Modifier.weight(1f))
                    Text("الإجمالي ${GsText.money(gross)} ج.م", color = MUTED, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(8.dp))) {
                    if (kept > 0) Box(Modifier.weight(kept.toFloat()).fillMaxSize().background(GREEN_INK))
                    if (p.absent >
                        0
                    ) {
                        Box(
                            Modifier
                                .weight(
                                    p.absent.toFloat(),
                                ).fillMaxSize()
                                .background(RED_S1)
                                .border(1.dp, RED_INK.copy(alpha = 0.25f)),
                        )
                    }
                    if (p.advances >
                        0
                    ) {
                        Box(
                            Modifier
                                .weight(
                                    p.advances.toFloat(),
                                ).fillMaxSize()
                                .background(RED_S2)
                                .border(1.dp, RED_INK.copy(alpha = 0.25f)),
                        )
                    }
                    if (p.penalties >
                        0
                    ) {
                        Box(
                            Modifier
                                .weight(
                                    p.penalties.toFloat(),
                                ).fillMaxSize()
                                .background(RED_S3)
                                .border(1.dp, RED_INK.copy(alpha = 0.25f)),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                SplitLegend(GREEN_INK, "الباقي من الراتب", GsText.money(kept))
                SplitLegend(RED_S1, "قيمة الغيابات", GsText.money(p.absent))
                SplitLegend(RED_S2, "المصاريف", GsText.money(p.advances))
                SplitLegend(RED_S3, "الجزاءات", GsText.money(p.penalties))
                SplitLegend(GREEN_SURF, "الورديات الإضافية", GsText.money(p.extra))
            }
            Spacer(Modifier.height(12.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(
                        RoundedCornerShape(20.dp),
                    ).background(Color.White)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                LedgerRow("الراتب الأساسي", GsText.money(p.base), NAVY, "")
                LedgerRow("قيمة الغيابات (${p.absentDays} يوم)", GsText.money(p.absent), RED_INK, "−")
                LedgerRow("المصاريف", GsText.money(p.advances), RED_INK, "−")
                LedgerRow("الجزاءات", GsText.money(p.penalties), RED_INK, "−")
                LedgerRow("الورديات الإضافية", GsText.money(p.extra), GREEN_INK, "+")
            }
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(NAVY_DEEP)
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("الصافي المستحق", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    Text("بعد ${p.absentDays} أيام غياب", color = Color.White.copy(alpha = 0.58f), fontSize = 10.sp)
                    Text("خصومات الشهر ${GsText.money(taken)} ج.م", color = Color.White.copy(alpha = 0.58f), fontSize = 10.sp)
                }
                Spacer(Modifier.weight(1f))
                Text(GsText.money(p.net), color = GOLD_LIGHT, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun SplitLegend(
    color: Color,
    label: String,
    value: String,
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(
                    10.dp,
                ).clip(RoundedCornerShape(3.dp))
                .background(color)
                .border(1.dp, NAVY.copy(alpha = 0.12f), RoundedCornerShape(3.dp)),
        )
        Spacer(Modifier.width(8.dp))
        Text(label, color = MUTED, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        Text(value, color = NAVY, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun LedgerRow(
    label: String,
    value: String,
    ink: Color,
    sign: String,
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = NAVY, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        MoneyText(sign + value, ink, 12.5.sp, FontWeight.ExtraBold)
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(PAPER_LINE))
}
