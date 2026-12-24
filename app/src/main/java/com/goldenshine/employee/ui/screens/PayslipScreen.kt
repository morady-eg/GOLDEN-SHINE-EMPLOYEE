package com.goldenshine.employee.ui.screens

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
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldenshine.employee.core.GsClock
import com.goldenshine.employee.core.GsText
import com.goldenshine.employee.data.AppState
import com.goldenshine.employee.domain.Formatters
import com.goldenshine.employee.domain.LockState
import com.goldenshine.employee.domain.ReadKey
import com.goldenshine.employee.domain.failedLine
import com.goldenshine.employee.domain.lockState
import com.goldenshine.employee.ui.components.GsCard
import com.goldenshine.employee.ui.components.GsEmpty
import com.goldenshine.employee.ui.components.GsPullRefreshScreen
import com.goldenshine.employee.ui.components.OfflineBanner
import com.goldenshine.employee.ui.components.StatusChip
import com.goldenshine.employee.ui.theme.Gs
import com.goldenshine.employee.ui.theme.LocalGsDark
import java.time.LocalDate
import java.time.YearMonth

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

private val RED_INK = Color(0xFFB23B3B)
private val GREEN_INK = Color(0xFF25794A)
private val AMBER_INK = Color(0xFFA9761A)

// 7.3: the money chips are pale tints in light and dark surfaces in dark, with the ink lightened to
// match, so the rows belong to the page instead of reading as light cards pasted on it.
@Composable private fun inkGreen(): Color = if (LocalGsDark.current) Color(0xFF7FD69B) else GREEN_INK

@Composable private fun inkRed(): Color = if (LocalGsDark.current) Color(0xFFFF9A96) else RED_INK

@Composable private fun chipGreen(): Color = if (LocalGsDark.current) Color(0xFF16301F) else Color(0xFFE7F4EC)

@Composable private fun chipRed(): Color = if (LocalGsDark.current) Color(0xFF33191A) else Color(0xFFFDECEA)

private val ARROW_OFF = Color(0xFFC3CCD6)
private val LABEL_INK = Color(0xFF3A4757)

/**
 * راتبي: the month line by line in the order Mohammed approved:
 * أيام الحضور والراحة المدفوعة × أجر اليوم − المصاريف − الجزاءات + التطبيقات والمكافآت = الصافي.
 * الغياب مش خصم: اليوم الغايب مش بيتدفع، ومش بيتخصم منه حاجة (قراره 18 ديسمبر 2026).
 *
 * The figures are live and move with any new operation, a change to the base salary or the shift
 * price; they freeze only when the month is locked (the lock snapshot).
 *
 * One rule overrides all of that: **no figure is printed for a month whose reads did not all come
 * back.** A month whose attendance read failed has an empty present set, so every active day would
 * count absent and the net would print far below what the technician is owed, as a number he cannot
 * tell apart from a right one. The month card stays, with its arrows, so he can move to a month that
 * did load.
 */
@Composable
fun PayslipScreen(
    state: AppState,
    onLoadMonth: suspend (String) -> String?,
    onBack: () -> Unit = {},
    today: LocalDate = GsClock.now().toLocalDate(),
    onRefresh: suspend () -> Unit = {},
    /** 20 Dec 2026 — سهم التحميل: بينزّل كشف المرتب PDF بنفس التصميم المعتمد. */
    onExport: (String) -> Unit = {},
) {
    val now = YearMonth.from(today)
    var selectedMonth by remember { mutableStateOf(now) }
    val month = minOf(selectedMonth, now)
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    // The month comes from the server clock, never the phone's: a wrong phone date would show a wrong month.
    val current = month == now
    val attendanceSignal = if (current) state.attendanceOf(month.toString()) else null
    val expenseSignal = if (current) state.chain.filter { it.employeeId == state.profile?.id } else null
    val syncSignal = if (current) state.pendingSync else null
    LaunchedEffect(month, attendanceSignal, expenseSignal, syncSignal) {
        loading = true
        error = onLoadMonth(month.toString())
        loading = false
        // An expense entered on another device need not change this phone's request list.
        // Re-read while this screen is open, on the same minute cadence as normal app refresh.
        if (current) {
            while (true) {
                kotlinx.coroutines.delay(60_000)
                error = onLoadMonth(month.toString())
            }
        }
    }

    val me = state.profile
    val key = month.toString()
    val base = state.payBase
    // A month with no base salary is not a month with a salary of zero: it stays incomplete.
    val reads = state.readsFor(key).let { if (it.pay && base == null && !state.payHidden) it.copy(pay = false) else it }
    val rows = state.attendanceOf(key)

    GsPullRefreshScreen(
        // A pull re-reads this month's pay inputs, then the rest of the snapshot.
        onRefresh = {
            onLoadMonth(month.toString())
            onRefresh()
        },
        failure = { state.lastError },
    ) {
        Column(modifier = Modifier.fillMaxSize().background(Gs.Bg)) {
            PayslipHeader(onBack = onBack, onExport = { onExport(GsClock.monthKey(month.atDay(1))) })
            OfflineBanner(
                servedFromCache = state.servedFromCache,
                pendingSync = state.pendingSync,
                truncated = state.truncatedReads,
            )
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
            ) {
                Spacer(Modifier.height(12.dp))

                // 20 Dec 2026 — the new server's payslip (`my_payslip`). It is added, not substituted:
                // the figures below stay exactly as they were, and this block shows the fields the new
                // server sends with its own labels. Every number is the server's; a field it did not
                // send prints «—» instead of a zero made up here.
                state.serverPay[key]?.let { pay ->
                    ServerPayCard(pay)
                    Spacer(Modifier.height(10.dp))
                }

                if (state.payHidden) {
                    GsEmpty(Icons.Filled.VisibilityOff, "إدارة التشغيل أخفت الراتب عن حسابك")
                } else if (me != null) {
                    // The cache flag is wording only: it never stands in for this month's completeness, and
                    // it is not shown above a card that is withholding every figure.
                    if (state.servedFromCache && reads.complete) {
                        Spacer(Modifier.height(2.dp))
                        StatusChip("أرقام محفوظة على الجهاز — آخر تحديث من السيرفر مش متاح", Gs.Warning)
                        Spacer(Modifier.height(8.dp))
                    }

                    val lock = state.lockOf(key)
                    // A refused or empty lock answer is Flutter's own situation and stays silent; a row kept
                    // after a failed refresh, or a read that came back without his row, speaks.
                    val lockNow =
                        lockState(
                            hasRow = lock != null,
                            confirmed = key in state.lockConfirmed,
                        )
                    val lockStale = lockNow == LockState.FROZEN_UNCONFIRMED

                    // The locked figures when the month is locked, the live ones otherwise. `frozen` says
                    // whether the printed number really came from the lock.
                    // 23 Dec 2026 — الرقم بيفضل null لو السيرفر مابعتهوش، والشاشة بتطبع «—».
                    fun fig(
                        name: String,
                        live: Double?,
                    ): Pair<Double?, Boolean> {
                        if (lock == null) return live to false
                        val frozen = lock.snapshot[name] ?: return live to false
                        return frozen to true
                    }
                    val fixed = state.fixedSalaryRole
                    // 17 Dec 2026, his rule: every figure on this screen is the server's. The phone reads
                    // `gs_my_month_pay` (money) and prints it; a figure the server did not send prints «—»
                    // instead of a number worked out here.
                    // 20 Dec 2026 — السيرفر الجديد: `my_payslip` هو مصدر أرقام الشهر.
                    val pay = state.serverPay[key]
                    val serverMoney = state.monthCalc[key]?.money
                    val shownNet = pay?.net ?: serverMoney?.net
                    val netLabel = "الصافي المستحق"
                    // 20 Dec 2026, قرار محمد: لو السيرفر مابعتش الرقم (gross_pay / deductions_total /
                    // log_*_total) السطر بيعرض «—»، مش صفر ولا سطر فاضي.
                    fun moneyOf(live: Double?, legacy: Double?): String =
                        when {
                            live != null -> GsText.money(live)
                            legacy != null -> GsText.money(legacy)
                            else -> "—"
                        }
                    val baseFigure = fig("base_salary", base)
                    val absentFigure = fig("absent_days", serverMoney?.absentDays?.toDouble())
                    val advancesFigure = fig("advances", serverMoney?.deductionsTotal)
                    val penaltiesFigure = fig("penalties", serverMoney?.logPenaltyTotal)
                    val extraCountFigure = fig("extra_count", serverMoney?.extrasCount?.toDouble())
                    val extraAmountFigure = fig("extra_amount", serverMoney?.extrasTotal)
                    val payableFigure = fig("payable_days", serverMoney?.paidDays?.toDouble())
                    val notFrozen =
                        listOf(
                            baseFigure,
                            absentFigure,
                            advancesFigure,
                            penaltiesFigure,
                            extraCountFigure,
                            extraAmountFigure,
                            payableFigure,
                        ).any { !it.second }
                    val locked = lock != null

                    MonthCard(
                        month = month,
                        canGoForward = month < now,
                        onPrev = { selectedMonth = month.minusMonths(1) },
                        onNext = { if (month < now) selectedMonth = month.plusMonths(1) },
                    ) {
                        if (!reads.complete && pay == null) {
                            // Nothing but the reason. No base, no absences, no net.
                            if (loading) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 26.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(color = Gs.Gold)
                                }
                            } else {
                                Spacer(Modifier.height(12.dp))
                                // 18 Dec 2026, his rule: «—» and one clear line. The month's figures are the
                                // server's, so with no answer there is no number to print at all.
                                Text(
                                    text = "الصافي المستحق",
                                    color = Gs.Muted,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Normal,
                                )
                                Text(
                                    text = "—",
                                    color = Gs.Ink,
                                    fontSize = 40.sp,
                                    lineHeight = 44.sp,
                                    fontWeight = FontWeight.Normal,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = state.reads.failedLine(ReadKey.Month, state.readCodes[ReadKey.Month]),
                                    color = inkRed(),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Normal,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "لم تُقرأ: ${reads.missingAr().joinToString("، ")}",
                                    color = LABEL_INK,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Normal,
                                )
                                error?.let {
                                    Spacer(Modifier.height(6.dp))
                                    Text(it, color = AMBER_INK, fontSize = 11.sp, fontWeight = FontWeight.Normal)
                                }
                            }
                        } else {
                            // The shape he picked: the net leads on navy, then what is added and what is
                            // taken, each row in its own tint. His three circled captions are gone.
                            // 16 Dec 2026, the approved render: the hero is a card like the rest of the
                            // app, not the navy block. Every figure and word below is the same as before;
                            // only where they sit and how they are drawn changed.
                            GsCard {
                                Row(verticalAlignment = Alignment.Top) {
                                    // First in an RTL row is the right-hand side: the figure leads.
                                    Spacer(Modifier.weight(1f))
                                    Column(horizontalAlignment = Alignment.Start) {
                                        Box(
                                            Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Gs.SurfaceAlt)
                                                .padding(horizontal = 9.dp, vertical = 4.dp),
                                        ) {
                                            Text(monthLabel(month), color = Gs.Ink, fontSize = 10.5.sp, fontWeight = FontWeight.Normal)
                                        }
                                        Spacer(Modifier.height(10.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            // 23 Dec 2026 — نفس اتجاه الكالندر: اليمين = الشهر اللي فات،
                                            // والشمال = الشهر الجاي. كان معكوس هنا.
                                            MonthArrow(Icons.Filled.ChevronRight, { selectedMonth = month.minusMonths(1) })
                                            MonthArrow(
                                                Icons.Filled.ChevronLeft,
                                                if (month < now) {
                                                    ({ if (month < now) selectedMonth = month.plusMonths(1) })
                                                } else {
                                                    null
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            PaySectionLabel("يُضاف", inkGreen())
                            GsCard {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    // 17 Dec 2026: the paid days and their money, exactly as the server priced
                                    // them. No local wage, no local day count.
                                    PayRow(
                                        "أجر الأيام المدفوعة",
                                        // 20 Dec 2026: `paid_amount_total` من السيرفر، ومفيش جمع في التطبيق.
                                        moneyOf(null, pay?.paidAmountTotal ?: serverMoney?.grossPay),
                                        inkGreen(),
                                        chipGreen(),
                                        "",
                                        sub = serverMoney?.let { dayCount(it.exportPresentDays) },
                                        icon = Icons.Filled.AccountBalanceWallet,
                                    )
                                    PayRow(
                                        "التطبيقات",
                                        moneyOf(pay?.extras, serverMoney?.extrasTotal),
                                        GREEN_INK,
                                        chipGreen(),
                                        "",
                                        sub = serverMoney?.let { Formatters.extraShifts(it.extrasCount) },
                                        icon = Icons.Filled.CalendarMonth,
                                        note =
                                            if (lock != null && (!extraCountFigure.second || !extraAmountFigure.second)) {
                                                "غير محفوظ في قفل الشهر — معروض من البيانات الحالية"
                                            } else {
                                                null
                                            },
                                    )
                                    // 17 Dec 2026, his order: المكافآت is a line of «يُضاف» every month, not one
                                    // that appears only when the admin happened to give something. A month with
                                    // no approved bonus prints 0 EGP and adds nothing to the net.
                                    PayRow(
                                        "المكافآت",
                                        moneyOf(pay?.bonuses, serverMoney?.bonusTotal),
                                        GREEN_INK,
                                        chipGreen(),
                                        "",
                                        // 17 Dec 2026, his rule: the number and nothing else. No sub-line
                                        // unless it carries a real figure or date.
                                        sub = null,
                                        icon = Icons.Filled.CardGiftcard,
                                    )
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            PaySectionLabel("يُخصم", inkRed())
                            GsCard {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    // 18 Dec 2026, his decision: الغياب مش خصم. الأجر بيتحسب على أيام الحضور
                                    // (والراحة المدفوعة)، واليوم الغايب ببساطة مش بيتدفع — مش بيتخصم منه حاجة.
                                    // فمفيش سطر غياب في «يُخصم» ولا رقم ليه هنا. الرقم اللي بيتحسب على السيرفر
                                    // أصلاً مش بيتغير: gs_my_month_pay مبني على أيام مدفوعة × أجر اليوم.
                                    // 22 Dec 2026 — «المصاريف» هي المصاريف، مش مجموع كل الخصومات:
                                    // `deductionsTotal` فيه الجزاءات والتأخير كمان، وكان بيعرض رقم غلط.
                                    PayRow(
                                        "المصاريف",
                                        moneyOf(pay?.expenses, null),
                                        inkRed(),
                                        chipRed(),
                                        "",
                                        icon = Icons.Filled.ReceiptLong,
                                        note =
                                            if (lock != null &&
                                                !advancesFigure.second
                                            ) {
                                                "غير محفوظ في قفل الشهر — معروض من البيانات الحالية"
                                            } else {
                                                null
                                            },
                                    )
                                    PayRow(
                                        "الجزاءات",
                                        moneyOf(pay?.penalties, serverMoney?.logPenaltyTotal),
                                        inkRed(),
                                        chipRed(),
                                        "",
                                        icon = Icons.Filled.WarningAmber,
                                        // 17 Dec 2026: the review count is the server's flag on each day, so the
                                        // note is built from `days` and never from a client-side check.
                                        note =
                                            listOfNotNull(
                                                serverMoney?.let { null },
                                                if (lock != null &&
                                                    !penaltiesFigure.second
                                                ) {
                                                    "غير محفوظ في قفل الشهر — معروض من البيانات الحالية"
                                                } else {
                                                    null
                                                },
                                            ).joinToString(" • ").ifBlank { null },
                                    )
                                }
                            }
                            // 18 Dec 2026, his rule: no answer from the server is «—» and one clear line.
                            // Nothing is priced on the phone, so there is no fallback figure to print.
                            if (pay == null && serverMoney == null) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = state.reads.failedLine(ReadKey.Month, state.readCodes[ReadKey.Month]),
                                    color = inkRed(),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Normal,
                                )
                            }
                            if (locked && notFrozen) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "قفل الشهر لا يحتوي كل أرقامه — السطور لا تجمع للصافي المقفول بالكامل.",
                                    color = AMBER_INK,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Normal,
                                )
                            }
                            if (lockStale) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "قفل الشهر محفوظ من قراءة سابقة ولم يتأكد الآن — المبلغ المجمد كما هو.",
                                    color = AMBER_INK,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Normal,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/**
 * «راتبي» centred with the back chevron in a rounded box on the right, exactly as the approved render
 * draws it. Built here rather than by changing GsBigHeader, which every other screen shares.
 */
@Composable
private fun PayslipHeader(
    onBack: () -> Unit,
    onExport: () -> Unit = {},
) {
    Box(Modifier.fillMaxWidth().background(Gs.Bg).padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(
            text = "كشف المرتب",
            color = if (LocalGsDark.current) Gs.Ink else Color(0xFF0B2545),
            fontSize = 22.sp,
            fontWeight = FontWeight.Normal,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Box(
            modifier =
                Modifier
                    // In an RTL screen Start is the right-hand edge, which is where the render puts it.
                    .align(Alignment.CenterStart)
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (LocalGsDark.current) Gs.Surface else Color(0xFFEFEAFF))
                    .clickable { onBack() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                // The render's chevron points into the page; Compose does not mirror this glyph.
                Icons.Filled.ChevronRight,
                contentDescription = "رجوع",
                tint = if (LocalGsDark.current) Gs.Ink else Color(0xFF0B2545),
                modifier = Modifier.size(20.dp),
            )
        }
        // 20 Dec 2026 — سهم التحميل في رأس كشف المرتب.
        Box(
            modifier =
                Modifier
                    .align(Alignment.CenterEnd)
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (LocalGsDark.current) Gs.Surface else Color(0xFFEFEAFF))
                    .clickable { onExport() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                androidx.compose.material.icons.Icons.Outlined.FileDownload,
                contentDescription = "تحميل كشف المرتب",
                tint = if (LocalGsDark.current) Gs.Ink else Color(0xFF0B2545),
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

private fun monthLabel(month: YearMonth): String = "${MONTHS_AR[month.monthValue - 1]} ${month.year}"

/** The month with its two arrows: forward is disabled on the current month, back is always allowed. */
@Composable
private fun MonthCard(
    month: YearMonth,
    canGoForward: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    // One month on the screen: the hero and the two money sections are separate cards now, so this
    // only stacks them.
    Column { content() }
}

@Composable
private fun MonthArrow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: (() -> Unit)?,
) {
    // Plain chevrons on the page: a pale filled circle reads as a disabled control.
    Box(
        modifier =
            Modifier
                .size(34.dp)
                .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (onClick == null) ARROW_OFF else Gs.Navy,
            modifier = Modifier.size(24.dp),
        )
    }
}

/** «يُضاف» / «يُخصم»: a gold tick and a word, so the two halves of the month are named. */
@Composable
private fun PaySectionLabel(
    text: String,
    tone: Color = Gs.Ink,
) {
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .width(4.dp)
                .height(16.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(tone),
        )
        Spacer(Modifier.width(8.dp))
        // 7.1: was Gs.Navy, which is nearly invisible on the dark page — on the payslip, the
        // screen he cares most about.
        Text(text, color = tone, fontSize = 14.sp, fontWeight = FontWeight.Normal)
    }
}

/** One tinted row of راتبي: the name and its amount, the money in the colour of what it does. */
@Composable
private fun PayRow(
    label: String,
    amount: String,
    ink: Color,
    surface: Color,
    sign: String,
    sub: String? = null,
    note: String? = null,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    // 22 Dec 2026 - the unit after the number: money is EGP, a day count is «يوم».
    unit: String = "EGP",
    /**
     * 23 Dec 2026, محمد: المبلغ بيتقري من الشمال (LTR) عشان «9,000 EGP» تفضل زي ما هي،
     * لكن عدّاد الأيام لازم يفضل في اتجاه الصفحة (RTL) عشان «21» يبقى أول حاجة من اليمين
     * وبعده «يوم». لو فرضنا LTR عليه بيطلع «يوم 21».
     */
    ltr: Boolean = true,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Gs.Surface)
            .padding(horizontal = 14.dp, vertical = 11.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                // The icon sits at the right edge of the row, in the colour of what the row does.
                Box(
                    Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)).background(surface),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(19.dp))
                }
                Spacer(Modifier.width(10.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(label, color = Gs.Ink, fontSize = 12.5.sp, fontWeight = FontWeight.Normal)
                // 16 Dec 2026: the sub-line is a chip now, in the colour of what the row does.
                if (sub != null) {
                    Spacer(Modifier.height(4.dp))
                    HeroChip(sub, ink, surface)
                }
            }
            val shown = if (amount.trim() == "—") "—" else "$sign$amount $unit"
            if (!ltr && unit.isNotBlank()) {
                // 23 Dec 2026, محمد: عدّاد الأيام بيتقري «21 يوم» — الرقم الأول وبيقع على اليمين.
                // بنفرض اتجاه النص RTL على السطر نفسه، فالرقم ياخد أول موضع من اليمين والكلمة
                // تيجي على شماله. من غير كده الـbidi بتحط الرقم على الشمال فتبقى «يوم 21».
                Text(
                    shown,
                    color = ink,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Normal,
                    style =
                        androidx.compose.ui.text.TextStyle(
                            textDirection = androidx.compose.ui.text.style.TextDirection.Rtl,
                        ),
                )
            } else if (ltr) {
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr,
                ) {
                    Text(shown, color = ink, fontSize = 14.5.sp, fontWeight = FontWeight.Normal)
                }
            } else {
                Text(shown, color = ink, fontSize = 14.5.sp, fontWeight = FontWeight.Normal)
            }
        }
        if (note != null) {
            Spacer(Modifier.height(4.dp))
            Text(note, color = AMBER_INK, fontSize = 10.sp, fontWeight = FontWeight.Normal)
        }
    }
}

/** A small rounded chip: the day count, «تطبيق واحد», the amber «تحت الحساب» line. */
@Composable
private fun HeroChip(
    text: String,
    ink: Color,
    surface: Color,
) {
    Box(
        Modifier.clip(RoundedCornerShape(8.dp)).background(surface).padding(horizontal = 9.dp, vertical = 4.dp),
    ) {
        // 23 Dec 2026 — نفس قاعدة عدّاد الأيام: الرقم أول حاجة من اليمين.
        Text(
            text,
            color = ink,
            fontSize = 11.sp,
            fontWeight = FontWeight.Normal,
            style =
                androidx.compose.ui.text.TextStyle(
                    textDirection = androidx.compose.ui.text.style.TextDirection.Rtl,
                ),
        )
    }
}

/**
 * 20 Dec 2026 — كارت راتب الشهر من السيرفر الجديد. الحقول اللي السيرفر بيبعتها بس هي اللي بتظهر،
 * وبنفس ألوان الشاشة: الأخضر للمستحق، الأحمر للخصم، والكهرماني للي بانتظار مراجعة.
 */
/**
 * 23 Dec 2026, قرار محمد: الرقم الأول وبعده «يوم» في كل عدّاد على الشاشة — «21 يوم» · «2 يوم» ·
 * «1 يوم»، ومش «يوم واحد» ولا «يومين». الصفر «لا يوجد»، واللي مش موجود «غير متاح».
 */
private fun dayCount(value: Int?): String =
    when {
        value == null -> "غير متاح"
        value == 0 -> "لا يوجد"
        else -> Formatters.money(value.toDouble()) + " يوم"
    }

@Composable
private fun ServerPayCard(pay: com.goldenshine.employee.domain.ServerPay) {
    fun money(value: Double?): String = value?.let { Formatters.money(it) } ?: "—"
    // 23 Dec 2026 — «300.00» اللي جاي من السيرفر بيتكتب «300» زي باقي الشاشة: مفيش كسور عشرية.
    fun plainAmount(text: String): String {
        val trimmed = text.trim()
        val match = Regex("^(\\d+)\\.0+$").find(trimmed)
        return match?.groupValues?.get(1) ?: trimmed
    }

    GsCard {
        PaySectionLabel("بيان الشهر", inkGreen())
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PayRow(
                label = "الصافي",
                amount = if (pay.noSalary) "—" else money(pay.net),
                ink = inkGreen(),
                surface = chipGreen(),
                sign = "",
                note = pay.monthNote,
            )
            PayRow(
                label = "الأساس الشهري",
                // 22 Dec 2026 — الأساس هو `base_salary`، مش `salary` (اللي هو أجر الأيام المدفوعة).
                amount = money(pay.baseSalaryAtMonthEnd ?: pay.salary),
                ink = Gs.Ink,
                surface = Gs.Bg,
                sign = "",
                sub = null,
            )
            // 23 Dec 2026, محمد (من سكرين شوت): سطر واحد لليومية. لما السيرفر يبعت أكتر من فترة،
            // كل فترة سطرها بمبلغها وأيامها، ومفيش سطر عام مكرر. الملاحظة سطر تحت السطور، مش فوقها.
            if (pay.dayWagePeriods.isEmpty()) {
                PayRow(
                    label = "اليومية",
                    amount = money(pay.dailyRate),
                    ink = Gs.Ink,
                    surface = Gs.Bg,
                    sign = "",
                    sub = null,
                )
            } else {
                pay.dayWagePeriods.forEach { period ->
                    PayRow(
                        label = if (period.label.isBlank()) "اليومية" else "اليومية · ${period.label}",
                        amount = plainAmount(period.amount),
                        ink = Gs.Ink,
                        surface = Gs.Bg,
                        sign = "",
                        sub = period.days?.let { count -> dayCount(count) },
                    )
                }
            }
            if (pay.basicUsedNote.isNotBlank()) {
                Text(
                    pay.basicUsedNote,
                    color = Gs.Muted,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Normal,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                )
            }
            // 23 Dec 2026, محمد: أربعة سطور أيام من `days_breakdown`، والحقل المفرد احتياطي.
            // مفيش «—» في الأيام: اللي مش موجود خالص بيقول «غير متاح».
            // 23 Dec 2026, محمد: الرقم لوحده والوحدة جنبه («26 يوم»)، وصفر أيام «لا يوجد»،
            // واللي مش موجود «غير متاح». مفيش «26 يوم يوم» ولا «0 يوم».
            fun dayFigure(value: Int?): Pair<String, String> =
                when {
                    value == null -> "غير متاح" to ""
                    value == 0 -> "لا يوجد" to ""
                    else -> Formatters.money(value.toDouble()) to "يوم"
                }
            PayRow(
                label = "أيام الحضور",
                amount = dayFigure(pay.daysPresent).first,
                unit = dayFigure(pay.daysPresent).second,
                ltr = false,
                ink = inkGreen(),
                surface = chipGreen(),
                sign = "",
                sub = null,
            )
            PayRow(
                label = "أيام الإجازة",
                amount = dayFigure(pay.daysLeave).first,
                unit = dayFigure(pay.daysLeave).second,
                ltr = false,
                ink = Gs.Ink,
                surface = Gs.Bg,
                sign = "",
                sub = null,
            )
            PayRow(
                label = "أيام الراحة",
                amount = dayFigure(pay.daysRest).first,
                unit = dayFigure(pay.daysRest).second,
                ltr = false,
                ink = Gs.Ink,
                surface = Gs.Bg,
                sign = "",
                sub = null,
            )
            PayRow(
                label = "إجمالي الأيام المدفوعة",
                amount = dayFigure(pay.daysTotal).first,
                unit = dayFigure(pay.daysTotal).second,
                ltr = false,
                ink = Gs.Ink,
                surface = Gs.Bg,
                sign = "",
                sub = null,
            )
            PayRow(
                label = "أيام الغياب",
                amount = dayFigure(pay.daysAbsent).first,
                unit = dayFigure(pay.daysAbsent).second,
                ltr = false,
                ink = inkRed(),
                surface = chipRed(),
                sign = "",
                sub = null,
            )
            // 22 Dec 2026 — مفيش سطر «خصم الغياب»: الغياب عرض مش خصم، والسيرفر مابيرسلش خصم غياب.
            if ((pay.latenessDeduction ?: 0.0) > 0.0) {
                PayRow("خصم التأخير", money(pay.latenessDeduction), inkRed(), chipRed(), "")
            }
            if ((pay.penalties ?: 0.0) > 0.0) {
                PayRow("جزاءات", money(pay.penalties), inkRed(), chipRed(), "")
            }
            if ((pay.expenses ?: 0.0) > 0.0) {
                PayRow("مصاريف", money(pay.expenses), inkRed(), chipRed(), "")
            }
            if ((pay.bonuses ?: 0.0) > 0.0) {
                PayRow("مكافآت", money(pay.bonuses), inkGreen(), chipGreen(), "")
            }
            if ((pay.extras ?: 0.0) > 0.0) {
                PayRow("تطبيقات", money(pay.extras), inkGreen(), chipGreen(), "")
            }
            // «التسوية» بتظهر بس لما تكون أكبر من صفر — زي ما اتفقنا.
            if ((pay.settlementAmount ?: 0.0) > 0.0) {
                PayRow(
                    label = "تسوية",
                    amount = money(pay.settlementAmount),
                    ink = inkGreen(),
                    surface = chipGreen(),
                    sign = "",
                    sub = pay.settlementDays?.let { dayCount(it) },
                )
            }
            // «بانتظار مراجعة» سطر لوحده، وبيظهر بس لما يكون فيه أيام مستنية.
            if ((pay.reviewHoldAmount ?: 0.0) > 0.0) {
                PayRow(
                    label = "بانتظار مراجعة",
                    amount = money(pay.reviewHoldAmount),
                    ink = AMBER_INK,
                    surface = Gs.Bg,
                    sign = "",
                    sub = pay.reviewHoldDays?.let { dayCount(it) },
                    note = "المبلغ ده مش داخل الصافي لحد ما المراجعة تخلص",
                )
            }
            if ((pay.carryIn ?: 0.0) != 0.0 || (pay.carryOut ?: 0.0) != 0.0) {
                PayRow(
                    label = "ترحيل من الشهر اللي فات",
                    amount = money(pay.carryIn),
                    ink = Gs.Ink,
                    surface = Gs.Bg,
                    sign = "",
                    sub = pay.carryOut?.let { "للي بعده ${Formatters.money(it)} EGP" },
                )
            }
        }
    }
}
