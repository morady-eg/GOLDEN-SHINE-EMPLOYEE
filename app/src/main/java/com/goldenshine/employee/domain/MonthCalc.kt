package com.goldenshine.employee.domain

/**
 * 17 Dec 2026, his rule: the month's figures are the server's, not the phone's.
 *
 * `gs_my_month(p_month)` returns this shape and the app only prints it — no addition, no subtraction,
 * no percentage, no average, and no date arithmetic that produces a number. Every figure here belongs
 * to one month and to one employee, and the function itself filters both.
 */
data class MonthCalc(
    val month: String,
    /** Distinct days with a punch, counted by the server. */
    val attendanceDays: Int,
    /** The dates the server calls absences (rest days and days out of service already excluded). */
    val absences: List<String>,
    /** Rest days the server settled as paid, and the ones still waiting for a decision. */
    val restPaid: List<String>,
    val restPending: List<String>,
    /** The day's wage the server prices, or null when it hides the salary. */
    val dailyWage: Double?,
    /** One row per late day: the date, the minutes and the money the server already charged. */
    val late: List<LateDay>,
    val lateTotal: Double,
    /** Last day of the month the server counted (today itself is never counted). */
    val lastCountedDay: Int,
    /**
     * The money the server returns only when `gs_my_month_pay` is live. Null means this build did not
     * receive it, and the screens say so instead of computing it themselves.
     */
    val money: MonthMoney? = null,
    /**
     * 17 Dec 2026, his order: one row per day of the month, exactly as `gs_my_month_days` returned it —
     * the status, the first punch, its site, the day's wage and the late minutes. The screen prints
     * these; it never derives a day, a minute or a figure of its own.
     */
    val days: List<DayRow> = emptyList(),
    /** Every movement the server reported for the month: تطبيق / مكافأة / جزاء / خصم تأخير / مصاريف / سلفة. */
    val movements: List<Movement> = emptyList(),
) {
    /** One day of the month, straight from the server. `value` is null for an unpaid day. */
    data class DayRow(
        val day: String,
        /** present | rest_paid | rest_pending | absent */
        val status: String,
        val at: String?,
        val siteName: String?,
        val value: Double?,
        /** The server's own minutes late for this day; null when there was no punch. */
        val lateMinutes: Int?,
        /** True only when the month's tiers actually charged this day. */
        val lateCharged: Boolean?,
        /** 18 Dec 2026, his rule: صافي اليوم — day pay + awards − late − penalties/advances, from the server. */
        val net: Double? = null,
        /** The day's own note («تأخير ١١٥ دقيقة»), only when the server has something to say. */
        val notes: String? = null,
        /**
         * 19 Dec 2026, his rule: a punch is either عادي or محتاج مراجعة, and only the second is marked.
         * The server decides; the card only shows the chip.
         */
        val review: Boolean = false,
    )

    /** One movement of the month, with its site, the punch a late deduction was charged on, and its reason. */
    data class Movement(
        val day: String,
        val kind: String,
        val siteName: String?,
        val at: String?,
        val value: Double,
        val reason: String?,
        val by: String?,
        val count: Int?,
        /** 20 Dec 2026: حالة الصف زي ما السيرفر كتبها (approved / rejected / cancelled …). */
        val status: String? = null,
        /** 20 Dec 2026: نص الحالة العربي الجاهز من السيرفر (`status_label`) — بيتعرض زي ما هو. */
        val statusLabel: String? = null,
    )

    data class LateDay(
        val day: String,
        val minutes: Int,
        val amount: Double,
    )

    /** Every money figure of the month, all of them the server's own. */
    data class MonthMoney(
        /** 17 Dec 2026, his rule: the days shown are the paid days — present + rest, capped at 30. */
        val paidDays: Int,
        val grossPay: Double,
        val absentTotal: Double,
        val restPaidTotal: Double,
        val restPendingTotal: Double,
        val extrasCount: Int,
        val extrasTotal: Double,
        val bonusTotal: Double,
        val penaltiesTotal: Double,
        val expensesTotal: Double,
        val deductionsTotal: Double,
        val net: Double,
        val logAllTotal: Double,
        val logPresentTotal: Double,
        val logExtraTotal: Double,
        val logBonusTotal: Double,
        val logPenaltyTotal: Double,
        val logExpenseTotal: Double,
        /** 17 Dec 2026: the server's own absence count for the month (display only, never a deduction). */
        val absentDays: Int,
        val exportPresentDays: Int,
        val exportAbsentDays: Int,
        val exportNet: Double,
    )
}

/**
 * 19 Dec 2026, his decision: a day the server did not pay is never printed as «0 EGP».
 *
 * An absence costs one day's wage, and that wage is the one the server itself returned for the same
 * month (`gs_my_month_pay` → `daily_wage`). The figure is the server's own with its sign turned; there
 * is no constant here. Where the server sent a figure, that figure is printed exactly as it came — a
 * net it priced wins over the day's wage, and a day it paid keeps the wage it sent. Where the server
 * sent nothing at all, or hid the salary, the answer is null and the screen prints «—» rather than a
 * zero the phone made up.
 */
fun dayNet(
    status: String,
    value: Double?,
    net: Double?,
    dailyWage: Double?,
): Double? {
    net?.let { return it }
    value?.let { return it }
    // 20 Dec 2026 — «present» كان بيرجّع أجر اليوم لما السيرفر مابعتش قيمة لليوم، وده رقم
    // التطبيق اخترعه. اليوم اللي السيرفر مابعتش له رقم يطبع «—» زي أي رقم ناقص.
    if (status == "absent") dailyWage?.let { return -it }
    return null
}
