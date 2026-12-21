package com.goldenshine.employee

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.app.ActivityOptionsCompat
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.goldenshine.employee.core.GsClock
import com.goldenshine.employee.data.AppState
import com.goldenshine.employee.data.DemoData
import com.goldenshine.employee.domain.MonthCalc
import com.goldenshine.employee.ui.design.DsLogScreen
import com.goldenshine.employee.ui.theme.GsTheme
import org.junit.Rule
import org.junit.Test

/**
 * 21 Dec 2026, his question «فين الحالات الاخرى»: every other card state the log can draw, with the
 * same row alignment as the four pictures he already saw. Data is test data; the server's own words
 * and figures are used as-is, nothing is computed here.
 */
class LogStatesRenderTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            deviceConfig = DeviceConfig.PIXEL_6.copy(screenWidth = 1080, screenHeight = 2000, softButtons = false),
        )

    private val fakeRegistryOwner =
        object : ActivityResultRegistryOwner {
            override val activityResultRegistry =
                object : ActivityResultRegistry() {
                    override fun <I, O> onLaunch(
                        requestCode: Int,
                        contract: ActivityResultContract<I, O>,
                        input: I,
                        options: ActivityOptionsCompat?,
                    ) = Unit
                }
        }

    private fun shot(
        name: String,
        tab: Int,
        state: AppState,
        monthClosed: Boolean? = null,
    ) {
        paparazzi.snapshot(name) {
            GsTheme(dark = false) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalActivityResultRegistryOwner provides fakeRegistryOwner,
                ) {
                    DsLogScreen(
                        state = state,
                        unread = 2,
                        onBell = {},
                        onMenu = {},
                        onLoadMonth = {},
                        onExport = { _, _ -> },
                        initialTab = tab,
                        monthClosed = monthClosed,
                    )
                }
            }
        }
    }

    private val month = GsClock.monthKey()

    private fun day(
        d: String,
        status: String,
        value: Double?,
        net: Double?,
        at: String? = "2026-12-20T05:52:00+00:00",
        site: String? = "فرع سموحة",
        lateMinutes: Int? = null,
        lateCharged: Boolean? = null,
        notes: String? = null,
        review: Boolean = false,
    ) = MonthCalc.DayRow(
        day = "$month-$d",
        status = status,
        at = at,
        siteName = site,
        value = value,
        lateMinutes = lateMinutes,
        lateCharged = lateCharged,
        net = net,
        notes = notes,
        review = review,
    )

    private fun move(
        d: String,
        kind: String,
        value: Double,
        reason: String?,
        status: String? = null,
        label: String? = null,
        count: Int? = null,
    ) = MonthCalc.Movement(
        day = "$month-$d",
        kind = kind,
        siteName = "فرع سموحة",
        at = "2026-12-20T05:52:00+00:00",
        value = value,
        reason = reason,
        by = "مدير النظام",
        count = count,
        status = status,
        statusLabel = label,
    )

    private fun stateWith(calc: MonthCalc): AppState =
        DemoData.signedIn().copy(
            monthCalc = mapOf(month to calc),
            // الحالات بتتعرض لوحدها: بنشيل حركات الديمو عشان كل كارت يبان في مكانه.
            chain = emptyList(),
            penalties = emptyList(),
            extraShifts = emptyList(),
            bonuses = emptyList(),
            deductions = emptyList(),
        )

    private fun calc(
        days: List<MonthCalc.DayRow>,
        moves: List<MonthCalc.Movement> = emptyList(),
    ) = MonthCalc(
        month = month,
        attendanceDays = days.count { it.status == "present" },
        absences = days.filter { it.status == "absent" }.map { it.day },
        restPaid = days.filter { it.status == "rest_paid" }.map { it.day },
        restPending = days.filter { it.status == "rest_pending" }.map { it.day },
        dailyWage = 200.0,
        late = emptyList(),
        lateTotal = 0.0,
        lastCountedDay = 20,
        money = null,
        days = days,
        movements = moves,
    )

    /** 1) يوم غياب: الصافي -200 بالأحمر. */
    @Test
    fun absence() {
        shot(
            "states-absence",
            0,
            stateWith(
                calc(
                    listOf(
                        day("20", "absent", null, -200.0, at = null, site = null),
                        day("19", "present", 200.0, 200.0),
                    ),
                ),
            ),
        )
    }

    /** 2) بصمة محتاجة مراجعة: مفيش أجر ولا صافي، وشيب «محتاج مراجعة». */
    @Test
    fun review() {
        shot(
            "states-review",
            0,
            stateWith(
                calc(
                    listOf(
                        day("20", "present", null, null, review = true, site = "فرع العجمي"),
                        day("19", "present", 200.0, 200.0),
                    ),
                ),
            ),
        )
    }

    /** 3) كارت مكافأة: المبلغ + السبب. */
    @Test
    fun bonus() {
        shot(
            "states-bonus",
            0,
            stateWith(
                calc(
                    listOf(day("20", "present", 200.0, 200.0)),
                    listOf(move("20", "مكافأة", 150.0, "مكافأة التزام بالبصمة")),
                ),
            ),
        )
    }

    /** 4) مصروف مرفوض ومصروف ملغي من الموظف. */
    @Test
    fun expensesRejectedCancelled() {
        shot(
            "states-expenses-rejected-cancelled",
            0,
            stateWith(
                calc(
                    listOf(day("01", "present", 200.0, 200.0)),
                    listOf(
                        move("20", "مصاريف", -180.0, "مصاريف أسبوعية", status = "rejected", label = "مرفوض"),
                        move("19", "مصاريف", -250.0, "مصاريف أسبوعية", status = "cancelled", label = "ملغي من الموظف"),
                        move("18", "مصاريف", -300.0, "مصاريف أسبوعية", status = "pending", label = "معلق"),
                    ),
                ),
            ),
        )
    }

    /** 5) يوم متأخر: ملاحظة «تأخير N دقيقة» + صف خصم التأخير في تاب الجزاءات. */
    @Test
    fun lateDay() {
        val s =
            stateWith(
                calc(
                    listOf(
                        day("20", "present", 200.0, 175.0, lateMinutes = 25, lateCharged = true, notes = "تأخير 25 دقيقة"),
                    ),
                    listOf(move("20", "خصم تأخير", -25.0, "تأخير 25 دقيقة")),
                ),
            )
        shot("states-late-day", 0, s)
        shot("states-late-penalty-tab", 4, s)
    }

    /** 6) راحة مدفوعة وراحة معلقة. */
    @Test
    fun restDays() {
        shot(
            "states-rest",
            0,
            stateWith(
                calc(
                    listOf(
                        day("19", "rest_paid", 200.0, 200.0, at = null, site = null),
                        day("18", "rest_pending", null, null, at = null, site = null),
                    ),
                ),
            ),
        )
    }

    /** 7) إجازة مدفوعة، وبصمة في موقع غير موقع الموظف. */
    @Test
    fun leaveAndSiteMismatch() {
        shot(
            "states-leave-mismatch",
            0,
            stateWith(
                calc(
                    listOf(
                        day("17", "leave_paid", 200.0, 200.0, at = null, site = null),
                        day("16", "present", 200.0, 200.0, site = "فرع العجمي"),
                    ),
                ),
            ),
        )
    }

    /** 8) تاب فاضي: مفيش حركات الشهر ده. */
    @Test
    fun emptyTab() {
        shot("states-empty", 3, stateWith(calc(listOf(day("20", "present", 200.0, 200.0)))))
    }

    /** 9) كارت التطبيق بقى له حالة: معتمد / معلق / مرفوض. */
    @Test
    fun extraStatuses() {
        shot(
            "states-extra-statuses",
            2,
            stateWith(
                calc(
                    listOf(day("01", "present", 200.0, 200.0)),
                    listOf(
                        move("20", "تطبيق", 150.0, null, status = "approved", count = 1),
                        move("19", "تطبيق", 150.0, null, status = "pending", count = 1),
                        move("18", "تطبيق", 150.0, null, status = "rejected", count = 1),
                    ),
                ),
            ),
        )
    }

    /** 10) المكافأة بكلمات ثابتة: معتمد / ملغي. */
    @Test
    fun bonusStatuses() {
        shot(
            "states-bonus-statuses",
            3,
            stateWith(
                calc(
                    listOf(day("01", "present", 200.0, 200.0)),
                    listOf(
                        move("20", "مكافأة", 150.0, "مكافأة التزام بالبصمة", status = "approved"),
                        move("19", "مكافأة", 100.0, "مكافأة عيد", status = "cancelled"),
                    ),
                ),
            ),
        )
    }

    /** 11) الجزاء بكلمات ثابتة: معتمد / معلق / ملغي. */
    @Test
    fun penaltyStatuses() {
        shot(
            "states-penalty-statuses",
            4,
            stateWith(
                calc(
                    listOf(day("01", "present", 200.0, 200.0)),
                    listOf(
                        move("20", "جزاء", -50.0, "تأخير متكرر", status = "approved"),
                        move("19", "جزاء", -30.0, "عدم التزام بالزي", status = "pending"),
                        move("18", "جزاء", -40.0, "غياب بدون إذن", status = "cancelled"),
                    ),
                ),
            ),
        )
    }

    /** 12) شيب الشهر: مقفول «مدفوع» ومفتوح «لم يدفع». */
    @Test
    fun monthChips() {
        val s = stateWith(calc(listOf(day("20", "present", 200.0, 200.0))))
        shot("states-month-closed", 0, s, monthClosed = true)
        shot("states-month-open", 0, s, monthClosed = false)
    }
}
