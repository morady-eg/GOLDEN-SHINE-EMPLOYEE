package com.goldenshine.employee.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Work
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
import com.goldenshine.employee.domain.ReadKey
import com.goldenshine.employee.domain.failedLine
import com.goldenshine.employee.ui.components.GsPullRefreshScreen
import com.goldenshine.employee.ui.theme.CairoFamily
import java.time.YearMonth

/**
 * الملف الشخصي: who he is, the month in five numbers, then the file's own data — including the
 * national ID the owner asked for. Every number comes from the same functions the payslip and the
 * calendar use, so a figure on this screen can always be traced to the screen it belongs to.
 */
@Composable
fun DsProfileScreen(
    state: AppState,
    unread: Int,
    onBell: () -> Unit,
    onMenu: () -> Unit,
    onOpenPayslip: () -> Unit,
    onOpenAttendance: () -> Unit = {},
    onOpenExpenses: () -> Unit = {},
    onOpenLeaves: () -> Unit = {},
    onOpenPenalties: () -> Unit = {},
    onOpenAbsences: () -> Unit = {},
    /** The person's own photo, already decoded; null draws the bundled default. */
    photo: android.graphics.Bitmap? = null,
    /** Opens the photo sheet. Null in renders and in the demo build, where nothing is uploaded. */
    onTapPhoto: (() -> Unit)? = null,
    onRefresh: suspend () -> Unit = {},
) {
    val me = state.profile
    val today = GsClock.now().toLocalDate()
    val month = YearMonth.from(today)
    val monthKey = month.toString()
    val rows = state.attendanceOf(monthKey)
    // 17 Dec 2026, his rule: the six cards print the server's figures. Nothing here counts, sums or
    // subtracts; a month the server has not answered yet prints «—» instead of a made-up zero.
    val calc = state.monthCalc[monthKey]
    val money = calc?.money
    // 20 Dec 2026 — السيرفر الجديد: أرقام الشهر من `my_payslip`. الشرطة بس لما القراءة تفشل فعلاً.
    val pay = state.serverPay[monthKey]
    val notKnown = "—"
    // 20 Dec 2026 — الاسم الجاهز من `employee_self().site_name` الأول، وبعده اسم الموقع من قايمة المواقع.
    val site =
        me
            ?.siteName
            .orEmpty()
            .ifBlank { me?.siteId?.let { state.siteNameOf(it) }.orEmpty() }
    // 22 Dec 2026 — الوردية من `/me` زي ما السيرفر سمّاها، مش من محرك القواعد المحلي.
    // المحرك بقى احتياطي للبناء القديم بس.
    val shiftName =
        me?.shift.orEmpty().takeIf { it.isNotBlank() && !it.contains("_") }
            ?: state
                .rulesFor(monthKey)
                .pricedShiftFor(null, me?.id.orEmpty(), me?.shift.orEmpty(), GsClock.nowDate(), me?.siteId.orEmpty())
                ?.name
                .orEmpty()
    val shiftStart = me?.shiftStart.orEmpty().ifBlank { state.shiftStartOf(shiftName) }

    GsPullRefreshScreen(
        onRefresh = onRefresh,
        failure = { state.lastError },
    ) {
        Column(modifier = Modifier.fillMaxSize().background(D.page)) {
            DsTopBar(title = "الملف الشخصي", onBell = onBell, onMenu = onMenu, unread = unread)
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp),
            ) {
                Spacer(Modifier.height(10.dp))
                // 20 Dec 2026, اعتماده النهائي: الهيدر صورة في المنتصف وتحتها شيب الحالة بس.
                DsCard(padding = 16.dp) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        com.goldenshine.employee.ui.components.ProfileAvatar(
                            name = me?.name.orEmpty(),
                            bitmap = photo,
                            size = 96.dp,
                            onTap = onTapPhoto,
                        )
                        Spacer(Modifier.height(10.dp))
                        val (statusText, statusKind) = employeeStatus(state)
                        DsChip(statusText, statusKind, fontSize = 11)
                    }
                }
                // 18 Dec 2026, his rule: a month the server has not answered is «—» on every card and one
                // clear line under them, never a number worked out on the phone.
                if (pay == null && state.reads[ReadKey.Month] == com.goldenshine.employee.domain.ReadStatus.Failed) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = state.reads.failedLine(ReadKey.Month, state.readCodes[ReadKey.Month]),
                        color = D.redInk,
                        fontFamily = CairoFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Normal,
                    )
                }
                Spacer(Modifier.height(12.dp))
                // 20 Dec 2026, اعتماده (نسخة B1 النهائية): كارت واحد فيه 10 صفوف بالترتيب،
                // أيقونة ملوّنة لكل صف، ومفيش حضور/غياب ولا كروت أرقام ولا مرفقات.
                val baseSalary = pay?.salary ?: pay?.baseSalaryAtMonthEnd
                val shiftValue =
                    run {
                        val todayShift =
                            state.attendance
                                .lastOrNull { it.day.take(10) == com.goldenshine.employee.core.GsClock.nowDate() }
                                ?.shiftName
                                ?.trim()
                                .orEmpty()
                        val name =
                            todayShift.ifBlank {
                                shiftName.trim().takeIf { it.isNotBlank() && !it.contains("_") }.orEmpty()
                            }
                        when {
                            name.isBlank() && shiftStart.isNullOrBlank() -> ""
                            shiftStart.isNullOrBlank() -> name
                            name.isBlank() -> GsText.t12(shiftStart)
                            else -> name + " " + GsText.t12(shiftStart)
                        }
                    }
                val blue = Color(0xFF2F6FB0)
                val teal = Color(0xFF1FA3A3)
                // 20 Dec 2026, مراجعة: كل صف ثابت في مكانه، والناقص بيعرض «—» بدل ما الصف يختفي
                // والترتيب يتلخبط.
                fun orDash(value: String?): String = value?.takeIf { it.isNotBlank() } ?: "—"
                DsCard(padding = 14.dp) {
                    InfoLine("الاسم", orDash(me?.name), Icons.Outlined.Person, blue)
                    InfoLine(
                        "المرتب الأساسي",
                        baseSalary?.let { GsText.egp(it) } ?: "—",
                        Icons.Outlined.Payments,
                        D.amberInk,
                    )
                    InfoLine("الرقم الوظيفي", orDash(me?.employeeNo), Icons.Outlined.Badge, blue)
                    InfoLine("الفرع", orDash(site), Icons.Outlined.Place, D.okInk)
                    InfoLine(
                        "المسمى الوظيفي",
                        me?.jobTitle?.takeIf { it.isNotBlank() }?.let { com.goldenshine.employee.domain.jobTitleAr(it) } ?: "—",
                        Icons.Outlined.Work,
                        teal,
                    )
                    InfoLine("الوردية", orDash(shiftValue), Icons.Outlined.Schedule, D.purpleDeep)
                    InfoLine(
                        "تاريخ التعيين",
                        me?.hiredAt?.take(10)?.takeIf { it.length == 10 }?.let { D.dayLabel(it) } ?: "—",
                        Icons.Outlined.Event,
                        D.okInk,
                    )
                    InfoLine("الرقم القومي", orDash(me?.nationalId), Icons.Outlined.Badge, blue)
                    InfoLine(
                        "المدير المسؤول",
                        me?.managerName?.takeIf { it.isNotBlank() }?.let { GsText.shownManagerName(it) } ?: "—",
                        Icons.Outlined.Person,
                        D.amberInk,
                    )
                    InfoLine("الموبايل", orDash(me?.phone?.let { formatPhone(it) }), Icons.Outlined.Phone, D.okInk, last = true)
                }
                // The approved design ends the profile at بيانات التواصل: no tools card under it.
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/**
 * «حالة الموظف» as the admin sets it. `left_service` + `left_at` mean he has left, `suspended_from`
 * means he is suspended from that date, and `active = false` means the account is stopped; anything
 * else is on the job.
 */
private fun employeeStatus(state: AppState): Pair<String, ChipKind> =
    when {
        state.leftAt != null -> "منتهي الخدمة" to ChipKind.RED
        state.suspendedFrom != null -> "موقوف" to ChipKind.AMBER
        // 23 Dec 2026 — `employee_status` من `/me` هو المصدر، و`active` احتياطي.
        state.profile?.employeeStatus.equals("left", ignoreCase = true) -> "منتهي الخدمة" to ChipKind.RED
        state.profile?.employeeStatus.equals("suspended", ignoreCase = true) -> "موقوف" to ChipKind.AMBER
        state.profile?.active == false -> "موقوف" to ChipKind.RED
        else -> "على رأس العمل" to ChipKind.OK
    }

@Composable
private fun StatCard(
    label: String,
    value: String,
    unit: String,
    modifier: Modifier,
    valueColor: Color,
    onClick: (() -> Unit)?,
) {
    Column(
        modifier =
            modifier
                .clip(RoundedCornerShape(16.dp))
                .background(D.card)
                .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
                .padding(vertical = 12.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            color = D.muted,
            fontFamily = CairoFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, color = valueColor, fontFamily = CairoFamily, fontSize = 16.sp, fontWeight = FontWeight.Normal)
            Spacer(Modifier.width(3.dp))
            Text(unit, color = valueColor, fontFamily = CairoFamily, fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun InfoLine(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    tint: Color = D.muted,
    last: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Box(
                modifier =
                    Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
            }
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = label,
            color = D.muted,
            fontFamily = CairoFamily,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = value,
            color = D.ink,
            fontFamily = CairoFamily,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Normal,
            textAlign = TextAlign.End,
        )
    }
    if (!last) DsHairline()
}

@Composable
/** 01000000000 -> 0100 000 0000, the way the design prints it. */
private fun formatPhone(phone: String): String {
    // 20 Dec 2026 — قرار محمد: الرقم المحلي زي ما هو مخزَّن، بدون +20 وبدون تقسيم: «01000000001».
    val digits = phone.filter { it.isDigit() }
    if (digits.isBlank()) return "—"
    return when {
        digits.length == 12 && digits.startsWith("20") -> "0" + digits.drop(2)
        else -> digits
    }
}
