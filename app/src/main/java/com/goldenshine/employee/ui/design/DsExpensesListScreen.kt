package com.goldenshine.employee.ui.design

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldenshine.employee.core.GsClock
import com.goldenshine.employee.core.GsText
import com.goldenshine.employee.data.AppState
import com.goldenshine.employee.domain.ChainRow
import com.goldenshine.employee.domain.LogStatus
import com.goldenshine.employee.domain.ReadKey
import com.goldenshine.employee.domain.failedLine
import com.goldenshine.employee.ui.components.GsPullRefreshScreen
import com.goldenshine.employee.ui.components.pressable
import com.goldenshine.employee.ui.theme.CairoFamily

/**
 * «المصاريف» (approved render 75, 16 Dec 2026): the month's approved total, one green door to a new
 * request, the four filters, then every request with its state. The words are the app's three —
 * معتمد / معلق / مرفوض — never the server's internal stage.
 */
@Composable
fun DsExpensesListScreen(
    state: AppState,
    unread: Int,
    onBell: () -> Unit,
    onMenu: () -> Unit,
    onNewRequest: () -> Unit,
    onRefresh: suspend () -> Unit = {},
) {
    var filter by remember { mutableStateOf("الكل") }
    val month = GsClock.monthKey()
    val mine = state.chain.filter { it.employeeId == state.profile?.id && it.date.startsWith(month) }
    // 17 Dec 2026, his rule: the approved total is the server's own figure, not a sum computed here.
    // 20 Dec 2026 — المصدر الوحيد لأرقام الشهر: `my_payslip`.
    val approved = state.serverPay[month]?.expenses ?: if (state.readOk(ReadKey.Month)) state.monthCalc[month]?.money?.expensesTotal else null
    val shown: List<ChainRow> =
        when (filter) {
            "معتمد" -> mine.filter { it.ended == LogStatus.COMPLETE }
            "مرفوض" -> mine.filter { it.ended == LogStatus.REJECTED }
            "معلق" -> mine.filter { it.ended == LogStatus.PENDING || (it.ended == null && it.stage <= 1) }
            else -> mine
        }.sortedByDescending { it.createdAt ?: it.date }

    GsPullRefreshScreen(onRefresh = onRefresh, failure = { state.lastError }) {
        Column(modifier = Modifier.fillMaxSize().background(D.page)) {
            DsTopBar(title = "المصاريف", onBell = onBell, onMenu = onMenu, unread = unread)
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp),
            ) {
                Spacer(Modifier.height(10.dp))
                DsGreenCard(
                    label = "مصاريف معتمدة",
                    value = approved?.let { GsText.egp(it) } ?: "—",
                    trailing = {
                        Box(
                            modifier =
                                Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Outlined.ReceiptLong,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    },
                )
                // 18 Dec 2026, his rule: no answer from the server is «—» and one clear line.
                if (approved == null &&
                    (state.reads[ReadKey.Month] == com.goldenshine.employee.domain.ReadStatus.Failed || state.reads[ReadKey.Month] == com.goldenshine.employee.domain.ReadStatus.Expired)
                ) {
                    Text(
                        text = state.reads.failedLine(ReadKey.Month, state.readCodes[ReadKey.Month]),
                        color = D.redInk,
                        fontFamily = CairoFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Normal,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("الكل", "معلق", "معتمد", "مرفوض").forEach { label ->
                        val on = label == filter
                        Box(
                            modifier =
                                Modifier
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (on) Color(0xFF2DB35C) else D.pill)
                                    .pressable()
                                    .clickable { filter = label }
                                    .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                color = if (on) Color.White else D.pillInk,
                                fontFamily = CairoFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Normal,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                DsSection("الطلبات")
                DsCard(padding = 14.dp) {
                    if (shown.isEmpty()) {
                        Text(
                            text = "مفيش طلبات الشهر ده.",
                            color = D.muted,
                            fontFamily = CairoFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    shown.forEachIndexed { index, row ->
                        if (index > 0) DsHairline()
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val fallback =
                                when (row.ended) {
                                    LogStatus.COMPLETE -> "معتمد" to ChipKind.OK
                                    // 20 Dec 2026 — «مرفوض» بقى يقول مين رفضه.
                                    LogStatus.REJECTED ->
                                        (if (row.rejectedBySupervisor) "مرفوض من المشرف" else "مرفوض من الإدارة") to ChipKind.RED
                                    LogStatus.CANCELLED -> "ملغي من الموظف" to ChipKind.GREY
                                    LogStatus.PENDING -> "معلق" to ChipKind.AMBER
                                    null -> if (row.stage <= 1) "معلق" to ChipKind.AMBER else "" to ChipKind.GREY
                                }
                            // 22 Dec 2026 — النص من السيرفر (`status_label`) زي ما هو؛ الـwhen احتياطي.
                            // 23 Dec 2026 — الكلمة هي اللي بتحدد اللون: «ملغي» رمادي مهما كان مصدرها.
                            val word = row.statusLabel?.takeIf { it.isNotBlank() } ?: fallback.first
                            val kind = if (word.isBlank()) fallback.second else kindOfWord(word)
                            // 23 Dec 2026 — الشيب في مساحته، والنص جنبه بيتقص بدل ما يتراكب.
                            if (word.isNotBlank()) DsChip(word, kind, fontSize = 11)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = GsText.egpOrDash(if (row.amountKnown) row.amount else null),
                                color = D.ink,
                                fontFamily = CairoFamily,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Normal,
                            )
                            Spacer(Modifier.weight(1f))
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = row.detail.ifBlank { "مصاريف" },
                                    color = D.ink,
                                    fontFamily = CairoFamily,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Normal,
                                )
                                Text(
                                    text = D.dayLabel(row.date),
                                    color = D.muted,
                                    fontFamily = CairoFamily,
                                    fontSize = GsType.dayNumber,
                                )
                                // 20 Dec 2026 — نص سبب الرفض اللي السيرفر كتبه، تحت الحالة.
                                row.rejectionLine?.let { line ->
                                    Text(
                                        text = line,
                                        color = D.redInk,
                                        fontFamily = CairoFamily,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}
