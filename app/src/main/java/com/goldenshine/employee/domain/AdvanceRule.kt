package com.goldenshine.employee.domain

import com.goldenshine.employee.core.GsText

/**
 * «مينفعش يطلب مصاريف مرتين في نفس اليوم» — his rule, 11 Dec 2026 22:15.
 *
 * A pending or approved advance blocks another one on the same Cairo day. Rejected rows never
 * block. Kept here, as a pure decision, so the rule can be tested
 * without a server, a queue or a screen: the repository passes what it knows and gets back either
 * null (send it) or the sentence the employee reads.
 */
object AdvanceRule {
    data class Sent(
        val amount: Double,
        val status: ChainStatus,
    )

    /** What the app knows about today, before a request is written. */
    data class Today(
        /** Advance rows already sent for this employee and Cairo date. */
        val sent: List<Sent>,
        /** True when a request for today is already sitting in the offline queue. */
        val queuedToday: Boolean,
    )

    fun refusal(today: Today): String? {
        if (today.queuedToday) {
            return "مينفعش تبعت طلب مصاريف مرتين في نفس اليوم. عندك طلب النهاردة مستني يتبعت."
        }
        val first =
            today.sent
                .firstOrNull { request ->
                    when (request.status) {
                        ChainStatus.PendingSupervisor, ChainStatus.PendingOps, ChainStatus.Approved -> true
                        ChainStatus.Rejected -> false
                    }
                }?.amount ?: return null
        return "مينفعش تبعت طلب مصاريف مرتين في نفس اليوم. عندك طلب النهاردة: ${GsText.money(first)} جنيه"
    }
}

sealed interface AdvanceSubmission {
    data object Sent : AdvanceSubmission

    data object Queued : AdvanceSubmission

    data class Refused(
        val message: String,
    ) : AdvanceSubmission
}

internal fun advanceEditDeadline(createdAt: String?): java.time.LocalDateTime? =
    com.goldenshine.employee.core.GsClock
        .toLocalDateTime(createdAt)
        ?.plusMinutes(3)
