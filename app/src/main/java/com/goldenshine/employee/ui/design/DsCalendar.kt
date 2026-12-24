package com.goldenshine.employee.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldenshine.employee.ui.components.pressable
import com.goldenshine.employee.ui.theme.CairoFamily
import java.time.LocalDate
import java.time.YearMonth

/**
 * The month as the design draws it: the month name on the right, the two arrows on the left, a row of
 * weekday letters, then a coloured cell for every day that has a state — green present, red absent,
 * grey weekly day off, a green ring on today.
 *
 * The week starts on Sunday, which is how the design's own grid falls: in its December 2026, the 1st
 * sits in the Tuesday column and the 16th in the Wednesday column, and both are true on a Sunday-first
 * week. The letters follow the same order, so a cell's colour sits under the day it belongs to.
 */
@Composable
fun DsMonthCalendar(
    month: YearMonth,
    today: LocalDate,
    presentDays: Set<Int>,
    absentDays: Set<Int>,
    offDays: Set<Int>,
    /** 22 Dec 2026 — أيام لسه ما جاتش (`status = future`): من غير لون ومن غير رقم. */
    futureDays: Set<Int> = emptySet(),
    /** 22 Dec 2026 — أيام «محتاج مراجعة»: كهرماني، مش أخضر. محمد: اليوم المعلّق مش محسوب. */
    reviewDays: Set<Int> = emptySet(),
    canGoForward: Boolean = false,
    showArrows: Boolean = true,
    onPrev: () -> Unit = {},
    onNext: () -> Unit = {},
    modifier: Modifier = Modifier,
    /**
     * 17 Dec 2026, his note on the check-in screen: the card owns the space under the legend instead
     * of leaving a dead gap. When true the caller bounds the height and the week rows spread over it.
     */
    fillHeight: Boolean = false,
) {
    val monthsAr =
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
    // Sunday-first: 0 for Sunday ... 6 for Saturday.
    val lead = month.atDay(1).dayOfWeek.value % 7
    val cells = List(lead) { 0 } + (1..month.lengthOfMonth()).toList()
    val weeks = cells.chunked(7)

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(D.card)
                .border(1.dp, D.line, RoundedCornerShape(20.dp))
                .then(
                    if (fillHeight) Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp) else Modifier.padding(16.dp),
                ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "${monthsAr[month.monthValue - 1]} ${month.year}",
                color = D.ink,
                fontFamily = CairoFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.Normal,
            )
            Spacer(Modifier.weight(1f))
            if (showArrows) {
                // RTL: the arrow pointing right goes back a month, the one pointing left goes forward.
                DsMonthArrow(Icons.Filled.ChevronRight, true, onPrev)
                Spacer(Modifier.width(2.dp))
                DsMonthArrow(Icons.Filled.ChevronLeft, canGoForward, onNext)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth()) {
            // 23 Dec 2026, محمد: الاسم كامل مش مختصر. سبعة أسماء على سبع أعمدة، من اليمين للشمال،
            // بنفس ترتيب الشبكة (الأحد أول عمود)، والخط أصغر عشان الأسماء تدخل.
            listOf("الأحد", "الإثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت").forEach {
                Text(
                    text = it,
                    color = D.muted,
                    fontFamily = CairoFamily,
                    fontSize = 7.5.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    // 23 Dec 2026 — الاسم الكامل بيلف على سطرين بدل ما يتقص.
                    maxLines = 2,
                    lineHeight = 9.sp,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Column(
            modifier = if (fillHeight) Modifier.fillMaxWidth().weight(1f) else Modifier.fillMaxWidth(),
            // 20 Dec 2026 — صفوف متساوية ومسافات متساوية: مفيش SpaceBetween ولا أوزان على الصفوف،
            // عشان أول فراغ مايبقاش أكبر من الباقي والأرقام تفضل تحت أعمدة الأيام بالظبط.
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            weeks.forEach { week ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    // نفس تقسيم صف أيام الأسبوع (أوزان متساوية بدون مسافات) فالأعمدة تتحاذى.
                    horizontalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    week.forEach { d ->
                        DsDayCell(
                            d,
                            today,
                            presentDays,
                            absentDays,
                            offDays,
                            Modifier.weight(1f),
                            future = futureDays.contains(d),
                            review = reviewDays.contains(d),
                        )
                    }
                    repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(D.line))
        Spacer(Modifier.height(if (fillHeight) 8.dp else 10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DsLegendDot(StatusPalette.present, "حضور")
            Spacer(Modifier.width(16.dp))
            DsLegendDot(StatusPalette.absent, "غياب")
            Spacer(Modifier.width(16.dp))
            DsLegendDot(StatusPalette.rest, "راحة")
            Spacer(Modifier.width(16.dp))
            // 22 Dec 2026 — «محتاج مراجعة» رابع لون في الدليل، مش حضور.
            DsLegendDot(StatusPalette.review, "مراجعة")
        }
    }
}

@Composable
private fun DsDayCell(
    day: Int,
    today: LocalDate,
    presentDays: Set<Int>,
    absentDays: Set<Int>,
    offDays: Set<Int>,
    modifier: Modifier,
    grow: Boolean = false,
    future: Boolean = false,
    review: Boolean = false,
) {
    if (future) {
        // 22 Dec 2026 — محمد اعتمد الشكل: اليوم اللي لسه ما جاش بيفضل **برقمه** بلون باهت،
        // من غير لون حالة، عشان الشهر يبان كامل (١–٣١) والصف الأخير مايبقاش فاضي.
        Box(
            modifier = modifier.then(if (grow) Modifier.fillMaxHeight() else Modifier.height(GsType.calendarCellHeight.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "$day",
                color = if (D.dark) Color(0xFF5B5869) else Color(0xFFC9C6D2),
                fontFamily = CairoFamily,
                // 23 Dec 2026, محمد: أرقام أيام التقويم أكبر درجة من الهيدر.
                fontSize = GsType.calendarDay,
                fontWeight = FontWeight.Medium,
            )
        }
        return
    }
    val present = presentDays.contains(day) && !review
    val absent = absentDays.contains(day)
    val off = offDays.contains(day)
    val isToday = day != 0 && today.dayOfMonth == day
    val filled = present || absent || off || review
    val bg =
        when {
            day == 0 -> Color.Transparent
            present -> D.presentBg
            absent -> D.absentBg
            off -> D.leaveBg
            review -> D.amberBg
            else -> Color.Transparent
        }
    val ink =
        when {
            day == 0 -> Color.Transparent
            present -> D.presentInk
            absent -> D.absentInk
            off -> D.leaveInk
            review -> D.amberInk
            else -> if (D.dark) Color(0xFF5B5869) else Color(0xFFB9B6C4)
        }
    Box(
        modifier =
            modifier
                .then(if (grow) Modifier.fillMaxHeight() else Modifier.height(32.dp))
                .clip(RoundedCornerShape(8.dp))
                .background(bg)
                // 22 Dec 2026 — محمد: يوم النهارده ياخد **لون حالته** زي أي يوم، والعلامة اللي
                // تقول إنه النهارده إطار غامق محايد + نقطة تحت الرقم. قبل كده كان إطار أخضر
                // من غير لون حالة، فاليوم المعلّق كان بيبان كأنه حضور.
                .then(if (isToday) Modifier.border(1.5.dp, D.ink, RoundedCornerShape(8.dp)) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (day != 0) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "$day",
                    color = ink,
                    fontFamily = CairoFamily,
                    // 23 Dec 2026, محمد: أرقام أيام التقويم أكبر درجة من الهيدر.
                    fontSize = GsType.calendarDay,
                    fontWeight = if (present || absent || off || review || isToday) FontWeight.Normal else FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
private fun DsLegendDot(
    color: Color,
    label: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(5.dp))
        Text(label, color = D.muted, fontFamily = CairoFamily, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun DsMonthArrow(
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier.size(30.dp).pressable().clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) D.muted else D.muted.copy(alpha = 0.35f),
            modifier = Modifier.size(20.dp),
        )
    }
}
