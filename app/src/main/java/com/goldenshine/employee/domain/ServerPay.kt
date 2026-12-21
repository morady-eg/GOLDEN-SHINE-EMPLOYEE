package com.goldenshine.employee.domain

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

/**
 * 20 Dec 2026 — راتب الشهر من السيرفر الجديد: `my_payslip(p_month)` بيرجّع `{month, status, rows}`
 * وكل صف جوّه `rows` هو ناتج `payroll_calc` لشهر واحد.
 *
 * التطبيق مابيحسبش حاجة هنا: كل رقم بيتنسخ من الرد زي ما هو، وأي مفتاح السيرفر مابعتهوش بيفضل
 * `null` والشاشة ماتطبعش عنه رقم. الفرق عن 155 إن الحقول دي جديدة على السيرفر:
 *  `days_present` · `daily_rate_used` · `absence_deduction` · `settlement_days`/`settlement_amount` ·
 *  `review_hold_days`/`review_hold_amount` · `month_note` · `carry_in`/`carry_out` · `no_salary`.
 */
data class ServerPay(
    val month: String,
    val status: String,
    val baseAmount: Double?,
    val baseDays: Int?,
    val amountPresent: Double?,
    /** 20 Dec 2026: `paid_amount_total` — أجر الأيام المدفوعة جاهز من السيرفر. */
    val paidAmountTotal: Double? = null,
    val salary: Double?,
    val amountRest: Double?,
    val amountLeave: Double?,
    val baseSalaryAtMonthEnd: Double?,
    val dailyRate: Double?,
    val daysPresent: Int?,
    val daysAbsent: Int?,
    val daysRest: Int?,
    val daysLeave: Int?,
    val absenceDeduction: Double?,
    val latenessDeduction: Double?,
    val penalties: Double?,
    val bonuses: Double?,
    val extras: Double?,
    val expenses: Double?,
    val settlementDays: Int?,
    val settlementAmount: Double?,
    val reviewHoldDays: Int?,
    val reviewHoldAmount: Double?,
    val carryIn: Double?,
    val carryOut: Double?,
    val net: Double?,
    val monthNote: String?,
    val noSalary: Boolean,
) {
    companion object {
        fun from(
            month: String,
            status: String,
            row: JsonObject,
        ): ServerPay {
            fun text(key: String): String? =
                (row[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
            fun num(key: String): Double? = (row[key] as? JsonPrimitive)?.doubleOrNull
            fun int(key: String): Int? = num(key)?.toInt()
            return ServerPay(
                month = text("month") ?: month,
                status = status,
                baseAmount = num("base_amount"),
                baseDays = int("base_days"),
                amountPresent = num("amount_present"),
                paidAmountTotal = num("paid_amount_total"),
                salary = num("salary"),
                amountRest = num("amount_rest"),
                amountLeave = num("amount_leave"),
                baseSalaryAtMonthEnd = num("base_salary_at_month_end"),
                dailyRate = num("daily_rate_used"),
                daysPresent = int("days_present"),
                daysAbsent = int("days_absent"),
                daysRest = int("days_rest"),
                daysLeave = int("days_leave"),
                absenceDeduction = num("absence_deduction"),
                latenessDeduction = num("lateness_deduction"),
                penalties = num("penalties"),
                bonuses = num("bonuses"),
                extras = num("extras"),
                expenses = num("expenses"),
                settlementDays = int("settlement_days"),
                settlementAmount = num("settlement_amount"),
                reviewHoldDays = int("review_hold_days"),
                reviewHoldAmount = num("review_hold_amount"),
                carryIn = num("carry_in"),
                carryOut = num("carry_out"),
                net = num("net"),
                monthNote = text("month_note"),
                noSalary = (row["no_salary"] as? JsonPrimitive)?.booleanOrNull == true,
            )
        }
    }
}
