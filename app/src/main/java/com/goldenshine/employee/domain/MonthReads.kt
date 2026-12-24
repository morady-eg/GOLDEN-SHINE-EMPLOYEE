package com.goldenshine.employee.domain

/**
 * Which of راتبي's reads came back from the server for one month.
 *
 * Bookkeeping only. It decides whether the screen prints the server's figures or «—», and no figure
 * is ever derived from it: the money itself comes from `gs_my_month_pay` and nowhere else.
 */
data class PayReads(
    val attendance: Boolean = false,
    val deductions: Boolean = false,
    val extras: Boolean = false,
    val penalties: Boolean = false,
    val pay: Boolean = false,
) {
    val complete: Boolean
        get() = attendance && deductions && extras && penalties && pay

    /** The parts that did not come back, named for the note that replaces the figures. */
    fun missingAr(): List<String> =
        buildList {
            if (!attendance) add("حضور الشهر")
            if (!deductions) add("الخصومات")
            if (!extras) add("التطبيقات")
            if (!penalties) add("الجزاءات")
            if (!pay) add("الراتب الأساسي")
        }
}

/**
 * How the month's lock stands for display, decided from the server's own `payroll_locks` row.
 *
 * A refused or empty answer is [NOT_KNOWN] — unverified, never "unlocked".
 */
enum class LockState { FROZEN, FROZEN_UNCONFIRMED, NOT_KNOWN }

fun lockState(
    hasRow: Boolean,
    confirmed: Boolean,
): LockState =
    when {
        hasRow && confirmed -> LockState.FROZEN
        hasRow -> LockState.FROZEN_UNCONFIRMED
        else -> LockState.NOT_KNOWN
    }
