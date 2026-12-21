package com.goldenshine.employee.data

import com.goldenshine.employee.core.arr
import com.goldenshine.employee.core.int
import com.goldenshine.employee.core.numberOrNull
import com.goldenshine.employee.core.str
import com.goldenshine.employee.core.stringList
import com.goldenshine.employee.domain.MonthCalc
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull

/**
 * 17 Dec 2026, his rule: the app takes the request and prints what the server returned. This reads
 * `gs_my_month` (and, when it is live, `gs_my_month_pay`) into [MonthCalc]. It computes nothing: every
 * number below is copied from the reply, and a key the server did not send stays null.
 */
internal fun monthCalcOf(
    month: String,
    row: JsonObject,
): MonthCalc {
    val late =
        row.arr("late")?.mapNotNull { element ->
            val day = element as? JsonObject ?: return@mapNotNull null
            val date = day.str("day")
            if (date.isBlank()) return@mapNotNull null
            MonthCalc.LateDay(
                day = date,
                minutes = day.int("minutes"),
                amount = day.numberOrNull("amount") ?: 0.0,
            )
        } ?: emptyList()

    // The money block is present only when gs_my_month_pay answered with every figure it prints.
    // 18 Dec 2026, the review's blocker: a missing server amount is unknown, never zero. One figure
    // short and the block stays null, so the screens print «—» instead of an invented 0 EGP.
    val net = row.numberOrNull("net")
    val gross = row.numberOrNull("gross_pay")
    val deductions = row.numberOrNull("deductions_total")
    val extras = row.numberOrNull("extras_total")
    val bonus = row.numberOrNull("bonus_total")
    val penalties = row.numberOrNull("penalties_total")
    val logAll = row.numberOrNull("log_all_total")
    val logPresent = row.numberOrNull("log_present_total")
    val logExtra = row.numberOrNull("log_extra_total")
    val logBonus = row.numberOrNull("log_bonus_total")
    val logPenalty = row.numberOrNull("log_penalty_total")
    val logExpense = row.numberOrNull("log_expense_total")
    val money =
        if (
            net == null ||
            gross == null ||
            deductions == null ||
            extras == null ||
            bonus == null ||
            penalties == null ||
            logAll == null ||
            logPresent == null ||
            logExtra == null ||
            logBonus == null ||
            logPenalty == null ||
            logExpense == null
        ) {
            null
        } else {
            MonthCalc.MonthMoney(
                paidDays = row.int("paid_days"),
                grossPay = gross,
                absentTotal = row.numberOrNull("absent_total") ?: 0.0,
                restPaidTotal = row.numberOrNull("rest_paid_total") ?: 0.0,
                restPendingTotal = row.numberOrNull("rest_pending_total") ?: 0.0,
                extrasCount = row.int("extras_count"),
                extrasTotal = extras,
                bonusTotal = bonus,
                penaltiesTotal = penalties,
                expensesTotal = row.numberOrNull("expenses_total") ?: deductions,
                deductionsTotal = deductions,
                net = net,
                logAllTotal = logAll,
                logPresentTotal = logPresent,
                logExtraTotal = logExtra,
                logBonusTotal = logBonus,
                logPenaltyTotal = logPenalty,
                logExpenseTotal = logExpense,
                absentDays = row.int("absent_days"),
                exportPresentDays = row.int("export_present_days"),
                exportAbsentDays = row.int("export_absent_days"),
                exportNet = row.numberOrNull("export_net") ?: net,
            )
        }

    fun text(
        element: JsonObject,
        key: String,
    ): String? {
        val value: String? = (element[key] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull
        return if (value.isNullOrBlank()) null else value
    }

    val days =
        row.arr("days")?.mapNotNull { element ->
            val day = element as? JsonObject ?: return@mapNotNull null
            val date = day.str("day")
            if (date.isBlank()) return@mapNotNull null
            MonthCalc.DayRow(
                day = date,
                status = day.str("status"),
                at = text(day, "at"),
                siteName = text(day, "site_name"),
                value = day.numberOrNull("value"),
                lateMinutes = text(day, "late_minutes")?.toIntOrNull(),
                lateCharged =
                    when (val flag = text(day, "late_charged")) {
                        null -> null
                        else -> flag == "true"
                    },
                net = day.numberOrNull("net"),
                notes = text(day, "notes"),
                review = text(day, "review") == "review",
            )
        } ?: emptyList()

    val movements =
        row.arr("movements")?.mapNotNull { element ->
            val move = element as? JsonObject ?: return@mapNotNull null
            val date = move.str("day")
            if (date.isBlank()) return@mapNotNull null
            MonthCalc.Movement(
                day = date,
                kind = move.str("kind"),
                siteName = text(move, "site_name"),
                at = text(move, "at"),
                value = move.numberOrNull("value") ?: 0.0,
                reason = text(move, "reason"),
                by = text(move, "by"),
                count = text(move, "count")?.toIntOrNull(),
            )
        } ?: emptyList()

    return MonthCalc(
        month = row.str("month").ifBlank { month },
        attendanceDays = row.int("attendance_days"),
        absences = row.stringList("absences"),
        restPaid = row.stringList("rest_paid"),
        restPending = row.stringList("rest_pending"),
        dailyWage = row.numberOrNull("daily_wage"),
        late = late,
        lateTotal = row.numberOrNull("late_total") ?: 0.0,
        lastCountedDay = row.int("last_counted_day"),
        money = money,
        days = days,
        movements = movements,
    )
}
