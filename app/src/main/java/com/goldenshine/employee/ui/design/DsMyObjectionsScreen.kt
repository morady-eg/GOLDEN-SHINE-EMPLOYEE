package com.goldenshine.employee.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldenshine.employee.domain.MyObjectionRow
import com.goldenshine.employee.ui.theme.CairoFamily

/**
 * 23 Dec 2026, محمد: «اعتراضاتي» — كل اعتراض قدّمه الموظف وحالته.
 *
 * الشاشة عرض بس: اليوم ونوع الحركة والحالة وسبب القرار كلهم من `GET /me/objections`،
 * ومفيش أي حقل بيتحسب هنا. الحالة بتتكتب بالكلمة اللي السيرفر بعتها، ولون الشيب من
 * `kindOfWord` زي باقي الشاشات.
 */
@Composable
fun DsMyObjectionsScreen(
    unread: Int,
    onBell: () -> Unit,
    onMenu: () -> Unit,
    rows: List<MyObjectionRow> = emptyList(),
    monthLabel: String = "",
) {
    Column(modifier = Modifier.fillMaxSize().background(D.page)) {
        DsTopBar(title = "اعتراضاتي", onBell = onBell, onMenu = onMenu, unread = unread)
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
        ) {
            Spacer(Modifier.height(12.dp))
            if (monthLabel.isNotBlank()) {
                // نفس كارت الفلتر بالشهر اللي في باقي الشاشات: عرض بس، والشهر من التقويم.
                DsChip(monthLabel, ChipKind.GREY)
                Spacer(Modifier.height(12.dp))
            }
            if (rows.isEmpty()) {
                DsCard(modifier = Modifier.fillMaxWidth(), padding = 18.dp) {
                    Text(
                        text = "مفيش اعتراضات",
                        color = D.muted,
                        fontFamily = CairoFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(12.dp))
            } else {
                // 23 Dec 2026, محمد: الأحدث الأول — `work_date` تنازلي، وبعدها `decided_at`.
                val ordered =
                    rows.sortedWith(
                        compareByDescending<MyObjectionRow> { it.day }
                            .thenByDescending { it.decidedAt },
                    )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ordered.forEach { row -> ObjectionCard(row) }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun ObjectionCard(row: MyObjectionRow) {
    DsCard(modifier = Modifier.fillMaxWidth(), padding = 14.dp) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = dayText(row.day),
                    color = D.ink,
                    fontFamily = CairoFamily,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Normal,
                )
                Spacer(Modifier.width(8.dp))
                DsChip(kindText(row.kind), ChipKind.NAME)
                Spacer(Modifier.weight(1f))
                DsChip(statusText(row), statusKind(row))
            }
            if (row.body.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = row.body,
                    color = D.ink,
                    fontFamily = CairoFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Normal,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (row.reason.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = row.reason,
                    color = D.muted,
                    fontFamily = CairoFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Normal,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (row.decidedAt.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "اتقرر في " + dayText(row.decidedAt.take(10)),
                    color = D.muted,
                    fontFamily = CairoFamily,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Normal,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** «2026-12-18» → «18 ديسمبر 2026». التاريخ من السيرفر، والتنسيق بس هنا. */
private fun dayText(day: String): String {
    val parsed = runCatching { java.time.LocalDate.parse(day.take(10)) }.getOrNull() ?: return day
    val months =
        listOf(
            "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
            "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر",
        )
    return parsed.dayOfMonth.toString() + " " + months[parsed.monthValue - 1] + " " + parsed.year
}

/** نوع الحركة بكلمة الموظف: نفس أسماء الكروت في السجل. */
private fun kindText(kind: String): String =
    when (kind.trim().lowercase()) {
        "attendance" -> "حضور"
        "payroll_penalties", "penalties", "penalty" -> "جزاء"
        "payroll_bonuses", "bonuses", "bonus" -> "مكافأة"
        "payroll_expenses", "expenses", "expense" -> "مصروف"
        "extra_shifts", "extras", "extra" -> "تطبيقات"
        else -> "اعتراض"
    }

/**
 * 23 Dec 2026, قرار محمد: معلّق رمادي · مقبول أخضر · مرفوض أحمر. اللون من كود السيرفر مش من نص
 * الشيب، عشان الكلمة العربية بتتغير واللون يفضل صح.
 */
private fun statusKind(row: MyObjectionRow): ChipKind =
    when (row.status.trim().lowercase()) {
        "approved", "accepted" -> ChipKind.OK
        "rejected" -> ChipKind.RED
        else -> ChipKind.GREY
    }

/**
 * 23 Dec 2026, قرار محمد: السيرفر مابيبعتش `status_label`؛ بيبعت `status` بس.
 * pending → «معلّق» · accepted → «مقبول» · rejected → «مرفوض»، وأي قيمة تانية تتطبع زي ما هي.
 */
private fun statusText(row: MyObjectionRow): String =
    when (row.status.trim().lowercase()) {
        "pending" -> "معلّق"
        "accepted", "approved" -> "مقبول"
        "rejected" -> "مرفوض"
        else -> row.status.ifBlank { "معلّق" }
    }
