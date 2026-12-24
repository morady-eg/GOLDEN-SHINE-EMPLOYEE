package com.goldenshine.employee.domain

import com.goldenshine.employee.data.payroll.Money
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
    /** 23 Dec 2026 — أجر اليوم لكل فترة لما الشهر فيه أكتر من أجر (من `basic_periods`). */
    val dayWagePeriods: List<DayWagePeriod> = emptyList(),
    /** `basic_used_note` زي ما السيرفر كتبها. */
    val basicUsedNote: String = "",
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
    /** 23 Dec 2026 — إجمالي الأيام المدفوعة (`paid_days` أو `days_breakdown.total`). */
    val daysTotal: Int?,
    val reviewHoldAmount: Double?,
    val carryIn: Double?,
    val carryOut: Double?,
    val net: Double?,
    val monthNote: String?,
    val noSalary: Boolean,
)

/** أجر اليوم لفترة واحدة: الاسم والمبلغ النصّي زي ما السيرفر بعتهم. */
data class DayWagePeriod(
    val label: String,
    val amount: String,
    val days: Int?,
)
