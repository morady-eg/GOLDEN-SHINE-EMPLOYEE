package com.goldenshine.employee.domain

import com.goldenshine.employee.core.bool
import com.goldenshine.employee.core.str
import kotlinx.serialization.json.JsonObject

/*
 * The shapes of the server rows the app still reads. Nothing here computes: every field is copied
 * from a reply, and the screens print the server's own figures from `gs_my_month_pay` and
 * `gs_my_month_days`.
 */

/** A server timestamp cut to its date part, the same `day10` the server stores. */
internal fun day10(value: String): String {
    val trimmed = value.trim()
    return if (trimmed.length >= 10) trimmed.substring(0, 10) else ""
}

/**
 * The period a person was actually in service, read from his `profiles` row. Used for the status chip
 * on الملف الشخصي (موقوف / منتهي الخدمة) and nothing else: no day count is derived from it.
 *
 * 23 Dec 2026 — `profiles` has no `suspended_from` and no `left_service`. The server sends
 * `employee_status` (`active` / `suspended` / `left`) and `left_at`, so the chip reads those and a
 * status it does not recognise prints nothing extra instead of guessing «على رأس العمل».
 */
data class ServiceDates(
    val workStart: String?,
    val suspendedFrom: String?,
    val leftAt: String?,
    val employeeStatus: String = "",
) {
    companion object {
        fun from(row: JsonObject?): ServiceDates {
            if (row == null) return ServiceDates(null, null, null)
            val status = row.str("employee_status").trim().lowercase()
            return ServiceDates(
                workStart = day10(row.str("work_start")).ifBlank { null },
                // معلّق = يوم بداية التعليق اللي السيرفر بعته، ولو مابعتهوش بنعلّم بس إنه معلّق.
                suspendedFrom = if (status == "suspended") day10(row.str("suspended_from")).ifBlank { "—" } else null,
                leftAt = if (status == "left") day10(row.str("left_at")).ifBlank { "—" } else null,
                employeeStatus = status,
            )
        }
    }
}

/** A `deductions` row: an advance or an expense, both subtracted from the net by the server. */
data class DeductionRow(
    val employeeId: String,
    val kind: String, // advance | expense
    val amount: Double,
    val day: String,
    val approvedBy: String? = null,
)

/** An `extra_shifts` row, with the price frozen on it when it was approved. */
data class ExtraShiftRow(
    val employeeId: String,
    val day: String,
    val count: Int,
    val amount: Double?,
    val id: String = "",
)

/** An approved `records` penalty row. */
data class PenaltyRow(
    /** 20 Dec 2026: رقم الجزاء على السيرفر — الاعتراض بيتبعت بيه (`payroll_penalties`). */
    val id: String = "",
    val employeeId: String,
    val amount: Double,
    val day: String,
    val type: String = "",
    val by: String = "",
)

/** A `payroll_locks` row: the net the server froze when it locked the month. */
data class PayrollLockRow(
    val employeeId: String,
    val month: String,
    val net: Double,
    val snapshot: Map<String, Double> = emptyMap(),
)


/** 20 Dec 2026: بند من لائحة الجزاءات على السيرفر (`penalty_items_list`). */
data class PenaltyItem(
    val id: String,
    val sort: Int,
    val titleAr: String,
    val valueDays: Double,
    val fixedValue: Boolean,
    val active: Boolean,
) {
    /** القيمة بأيام من اليومية — 0.5 نص يوم، 1 يوم كامل. */
    val valueText: String
        get() =
            when {
                !fixedValue -> "حسب التقييم"
                valueDays == 0.5 -> "نص يوم من اليومية"
                valueDays == 1.0 -> "يوم من اليومية"
                valueDays % 1.0 == 0.0 -> "${valueDays.toInt().toString()} أيام من اليومية"
                else -> "$valueDays يوم من اليومية"
            }
}
