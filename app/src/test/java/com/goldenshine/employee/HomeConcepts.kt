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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material3.Icon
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
import com.goldenshine.employee.ui.components.AssetImage
import java.time.LocalDate
import java.time.YearMonth

private val C_NAVY = Color(0xFF0F2A44)
private val C_GOLD = Color(0xFFD4AF37)
private val C_GOLD_DEEP = Color(0xFFC9A227)
private val C_GREEN = Color(0xFF1E9E5A)
private val C_GREEN_INK = Color(0xFF1E7A46)
private val C_GREEN_SURF = Color(0xFFE7F4EC)
private val C_RED = Color(0xFFB3261E)
private val C_RED_SURF = Color(0xFFFDECEA)
private val C_BLUE_SURF = Color(0xFFEAF0F7)
private val C_PAPER = Color(0xFFFAF9F6)
private val C_MUTED = Color(0xFF5B6675)

private fun shiftName(state: AppState): String {
    val raw =
        state.profile
            ?.shift
            .orEmpty()
            .trim()
    return if (raw.startsWith("وردية")) raw else raw.takeIf { it.isNotBlank() }?.let { "وردية $it" }.orEmpty()
}

private fun siteName(state: AppState): String {
    val raw =
        state
            .sitesToday()
            .firstOrNull()
            ?.name
            ?.trim()
            .orEmpty()
    return if (raw.startsWith("موقع")) raw else raw.takeIf { it.isNotBlank() }?.let { "موقع $it" }.orEmpty()
}

private fun monthNumbers(state: AppState): Triple<Int, Int, Int> {
    val f = attFacts(state, YearMonth.from(GsClock.now().toLocalDate()))
    return Triple(f.present, f.absent, f.off)
}

// ================================================================== concept 1 · البصمة

/**
 * The check-in IS the screen. A full-bleed navy block owns the top two thirds, the clock and the
 * fingerprint are the only things that matter, and the rest of the app is a thin strip under it.
 * No greeting card: the technician opens this app to record that he arrived.
 */
@Composable
fun HomeConceptCheckIn(state: AppState) {
    val me = state.profile
    val first =
        me
            ?.name
            ?.trim()
            ?.split(Regex("\\s+"))
            ?.firstOrNull()
            .orEmpty()
    val now = GsClock.now()
    val clockPair = GsText.clockLabel(now)
    val clock = clockPair.first
    val clockSuffix = clockPair.second
    val (present, absent, off) = monthNumbers(state)
    val today = GsClock.now().toLocalDate().toString()
    val mine = state.attendanceOf(today.take(7)).firstOrNull { it.day == today }
    Column(Modifier.fillMaxSize().background(C_PAPER).verticalScroll(rememberScrollState())) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                .background(C_NAVY)
                .padding(start = 20.dp, end = 20.dp, top = 18.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("GOLDEN SHINE", color = C_GOLD, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.weight(1f))
                Box {
                    Box(
                        Modifier.size(36.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.10f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsNone,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    if (state.unreadCount > 0) {
                        Box(
                            Modifier
                                .align(Alignment.TopEnd)
                                .size(15.dp)
                                .clip(CircleShape)
                                .background(C_GOLD)
                                .border(1.2.dp, C_NAVY, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) { Text("${state.unreadCount}", color = C_NAVY, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold) }
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
            Text(
                text = if (first.isBlank()) "مساء الورد" else "مساء الورد يا $first",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(clock, color = Color.White, fontSize = 54.sp, lineHeight = 58.sp, fontWeight = FontWeight.ExtraBold)
                Text(
                    " $clockSuffix",
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 10.dp),
                )
            }
            Text("الجمعة 11 ديسمبر", color = Color.White.copy(alpha = 0.55f), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                text = listOf(siteName(state).ifBlank { "مفيش موقع مجدول" }, shiftName(state).ifBlank { "—" }).joinToString(" • "),
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(26.dp))
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .size(184.dp)
                        .clip(CircleShape)
                        .background(C_GREEN)
                        .border(10.dp, Color.White.copy(alpha = 0.12f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Filled.Fingerprint,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(64.dp),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (mine != null) "مسجل ${mine.time}" else "سجل حضوري",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("انت في نطاق الموقع", color = C_GREEN_SURF, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(24.dp))
        }
        // The rest of the app, as one strip: three numbers, then the two things a technician checks.
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                .background(C_PAPER)
                .padding(horizontal = 16.dp, vertical = 16.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumBlock("$present", "حضور", C_GREEN_INK, C_GREEN_SURF, Modifier.weight(1f))
                NumBlock("$absent", "غياب", C_RED, C_RED_SURF, Modifier.weight(1f))
                NumBlock("$off", "إجازة", C_NAVY, C_BLUE_SURF, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NavBlock("راتبي", "الصافي 4,850", C_NAVY, C_GOLD, Modifier.weight(1.4f))
                NavBlock("طلب مصاريف", "سلفة أو مصاريف", C_GOLD_DEEP, Color.White, Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            RecentDays(state)
            Spacer(Modifier.height(14.dp))
            Text(
                "الإصدار ${com.goldenshine.employee.BuildConfig.VERSION_NAME} • بيانات السيرفر بتتحدث كل دقيقة",
                color = C_MUTED,
                fontSize = 10.5.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** The last three days he recorded: a chip each, green for a check-in, red for a miss. */
@Composable
private fun RecentDays(state: AppState) {
    val rows =
        state
            .attendanceOf(YearMonth.from(GsClock.now().toLocalDate()).toString())
            .sortedByDescending { it.day }
            .take(3)
    if (rows.isEmpty()) return
    Column {
        Text("آخر أيامك", color = C_NAVY, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { r ->
                val d = LocalDate.parse(r.day)
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(C_GREEN_SURF)
                        .padding(vertical = 9.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("${d.dayOfMonth}", color = C_GREEN_INK, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                    Text(r.time, color = C_GREEN_INK.copy(alpha = 0.75f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun NumBlock(
    value: String,
    label: String,
    ink: Color,
    surface: Color,
    modifier: Modifier,
) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(surface).padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = ink, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        Text(label, color = ink.copy(alpha = 0.75f), fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun NavBlock(
    title: String,
    sub: String,
    surface: Color,
    ink: Color,
    modifier: Modifier,
) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(surface).padding(vertical = 12.dp, horizontal = 12.dp)) {
        Text(title, color = ink, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(2.dp))
        Text(sub, color = ink.copy(alpha = 0.7f), fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
    }
}

// ================================================================== concept 2 · خط اليوم

/**
 * The day as a line: no cards, no borders, one rail down the screen with today's three facts on it,
 * then the month as a strip of coloured days, then the destinations as three solid pills.
 * Nothing is drawn twice: the shift, the site and the check-in appear once each.
 */
@Composable
fun HomeConceptTimeline(state: AppState) {
    val now = GsClock.now()
    val clockPair = GsText.clockLabel(now)
    val clock = clockPair.first
    val clockSuffix = clockPair.second
    val today = now.toLocalDate()
    val mine = state.attendanceOf(today.toString().take(7)).firstOrNull { it.day == today.toString() }
    val month = YearMonth.from(today)
    val f = attFacts(state, month)
    val presentDays = f.rows.map { LocalDate.parse(it.day).dayOfMonth }.toSet()
    val absentDays = f.absentDays.map { LocalDate.parse(it).dayOfMonth }.toSet()
    val offDays = f.offDays.map { LocalDate.parse(it).dayOfMonth }.toSet()
    Column(Modifier.fillMaxSize().background(C_PAPER).verticalScroll(rememberScrollState())) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                AssetImage(path = "images/logo_full_t.png", modifier = Modifier.height(34.dp).width(98.dp))
                Spacer(Modifier.weight(1f))
                Text("$clock $clockSuffix", color = C_NAVY, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
            }
            Spacer(Modifier.height(18.dp))
            TimelineNode(C_GOLD, "الوردية", "${shiftName(state).ifBlank { "—" }} — تبدأ 9:00 ص", first = true)
            TimelineNode(
                if (mine != null) C_GREEN else C_RED,
                "تسجيل الحضور",
                if (mine != null) "مسجل ${mine.time}" else "لسه مسجلتش — التسجيل مفتوح",
                action = if (mine != null) null else "سجل الآن",
            )
            TimelineNode(C_NAVY, "الموقع", siteName(state).ifBlank { "مفيش موقع مجدول" })
            Spacer(Modifier.height(34.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("الشهر", color = C_NAVY, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.weight(1f))
                Text(monthAr(month), color = C_MUTED, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
            // One small square per day: the whole month in one line, no numbers to read.
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.fillMaxWidth()) {
                (1..month.lengthOfMonth()).forEach { d ->
                    val colour =
                        when {
                            presentDays.contains(d) -> C_GREEN
                            absentDays.contains(d) -> C_RED
                            offDays.contains(d) -> C_NAVY.copy(alpha = 0.28f)
                            d == today.dayOfMonth -> C_GOLD
                            else -> Color(0xFFE4E0D8)
                        }
                    Box(
                        Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(colour),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Legend(C_GREEN, "حضور ${f.present}")
                Legend(C_RED, "غياب ${f.absent}")
                if (f.off > 0) Legend(C_NAVY.copy(alpha = 0.28f), "إجازة ${f.off}")
            }
            Spacer(Modifier.height(34.dp))
            Text("وجهاتك", color = C_NAVY, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(4.dp))
            TimelineNode(C_GREEN, "سجل الحضور", "الشهر كله في تقويم", action = "افتح")
            TimelineNode(C_RED, "طلب مصاريف", "سلفة أو مصاريف معتمدة", action = "افتح")
            TimelineNode(C_NAVY, "راتبي", "الصافي والخصومات", action = "افتح")
            TimelineNode(C_GREEN, "آخر تسجيل", lastRecorded(state), last = true)
            Spacer(Modifier.height(26.dp))
            Text(
                "الإصدار ${com.goldenshine.employee.BuildConfig.VERSION_NAME} • بيانات السيرفر بتتحدث كل دقيقة",
                color = C_MUTED,
                fontSize = 10.5.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun TimelineNode(
    dot: Color,
    title: String,
    sub: String,
    first: Boolean = false,
    action: String? = null,
    last: Boolean = false,
) {
    Row(Modifier.fillMaxWidth()) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(24.dp)) {
            if (!first) Box(Modifier.width(2.dp).height(10.dp).background(Color(0xFFE4E0D8)))
            Box(Modifier.size(11.dp).clip(CircleShape).background(dot))
            if (!last) Box(Modifier.width(2.dp).height(40.dp).background(Color(0xFFE4E0D8)))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f).padding(bottom = 14.dp)) {
            Text(title, color = C_NAVY, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(2.dp))
            Text(sub, color = C_MUTED, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
        }
        action?.let {
            Text(
                it,
                color = C_GREEN_INK,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}

private val MONTHS_AR =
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

private fun monthAr(month: YearMonth): String = "${MONTHS_AR[month.monthValue - 1]} ${month.year}"

/** The newest day in this month he actually checked in, in words rather than a number. */
private fun lastRecorded(state: AppState): String {
    val last =
        state
            .attendanceOf(YearMonth.from(GsClock.now().toLocalDate()).toString())
            .maxByOrNull { it.day } ?: return "مفيش تسجيل الشهر ده"
    return GsText.humanStamp("${last.day}T${last.time}")
}

@Composable
private fun Legend(
    colour: Color,
    label: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(colour))
        Spacer(Modifier.width(4.dp))
        Text(label, color = C_MUTED, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Pill(
    label: String,
    colour: Color,
    modifier: Modifier,
) {
    Box(
        modifier.clip(RoundedCornerShape(14.dp)).background(colour).padding(vertical = 13.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold) }
}

// ================================================================== concept 3 · لوحة الأرقام

/**
 * A colour mosaic of what he stands on: attendance in green and red, money in navy with gold, the
 * shift and the site underneath. Check-in is a slim gold bar at the top, not a card.
 */
@Composable
fun HomeConceptBoard(state: AppState) {
    val now = GsClock.now()
    val clockPair = GsText.clockLabel(now)
    val clock = clockPair.first
    val clockSuffix = clockPair.second
    val (present, absent, off) = monthNumbers(state)
    val p = payFacts(state, YearMonth.from(now.toLocalDate()))
    val todayIso = now.toLocalDate().toString()
    val mineToday = state.attendanceOf(todayIso.take(7)).firstOrNull { it.day == todayIso }
    Column(Modifier.fillMaxSize().background(C_PAPER).verticalScroll(rememberScrollState())) {
        Column(Modifier.padding(16.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(C_NAVY)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("$clock $clockSuffix", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        if (mineToday != null) "مسجل ${mineToday.time}" else "لسه مسجلتش النهاردة",
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.weight(1f))
                Row(
                    Modifier.clip(RoundedCornerShape(12.dp)).background(C_GOLD).padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(imageVector = Icons.Filled.Fingerprint, contentDescription = null, tint = C_NAVY, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("سجل", color = C_NAVY, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(
                    Modifier
                        .weight(1.5f)
                        .height(210.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(C_GREEN)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Text("$present", color = Color.White, fontSize = 64.sp, lineHeight = 66.sp, fontWeight = FontWeight.ExtraBold)
                    Text("يوم حضور", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Column(
                    Modifier
                        .weight(1f)
                        .height(210.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(C_RED)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Text("$absent", color = Color.White, fontSize = 46.sp, lineHeight = 48.sp, fontWeight = FontWeight.ExtraBold)
                    Text("غياب", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    if (off > 0) Text("$off إجازة", color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(10.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(C_NAVY)
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("الصافي المستحق", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Text("راتبي ←", color = Color.White.copy(alpha = 0.75f), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(GsText.money(p.net), color = C_GOLD, fontSize = 44.sp, lineHeight = 46.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.width(5.dp))
                    Text("ج.م", color = C_GOLD, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 7.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFFFBF6E9))
                        .border(1.dp, Color(0xFFF2E6C6), RoundedCornerShape(18.dp))
                        .padding(16.dp),
                ) {
                    Text("الوردية", color = Color(0xFFA9761B), fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(3.dp))
                    Text(shiftName(state).ifBlank { "—" }, color = C_NAVY, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                }
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(C_BLUE_SURF)
                        .padding(16.dp),
                ) {
                    Text("الموقع", color = C_NAVY.copy(alpha = 0.7f), fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(3.dp))
                    Text(siteName(state).ifBlank { "—" }, color = C_NAVY, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(C_RED_SURF)
                        .padding(14.dp),
                ) {
                    Text("خصومات الشهر", color = C_RED, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "${GsText.money(p.absent + p.advances + p.penalties)} ج.م",
                        color = C_RED,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(C_GREEN_SURF)
                        .padding(14.dp),
                ) {
                    Text("سجل الحضور", color = C_GREEN_INK, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(3.dp))
                    Text("افتح التقويم", color = C_GREEN_INK, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("آخر أيامك", color = C_NAVY, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                state
                    .attendanceOf(YearMonth.from(GsClock.now().toLocalDate()).toString())
                    .sortedByDescending { it.day }
                    .take(3)
                    .forEach { r ->
                        val d = LocalDate.parse(r.day)
                        Column(
                            Modifier
                                .weight(
                                    1f,
                                ).height(84.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(C_NAVY.copy(alpha = 0.06f))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.Bottom,
                        ) {
                            Text("${d.dayOfMonth}", color = C_NAVY, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                            Text(r.time, color = C_MUTED, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "الإصدار ${com.goldenshine.employee.BuildConfig.VERSION_NAME} • بيانات السيرفر بتتحدث كل دقيقة",
                color = C_MUTED,
                fontSize = 10.5.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}
