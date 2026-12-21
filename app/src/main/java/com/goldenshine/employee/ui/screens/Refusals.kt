package com.goldenshine.employee.ui.screens

import com.goldenshine.employee.data.RejectedEntry

/**
 * The refused-request text and grouping, kept after the old notifications screen was removed: the
 * two functions are covered by their own tests (RejectedRowTextTest, ReviewFixesTest) and they are
 * the only place a refusal becomes a line of Arabic, so they stay here as plain functions with no
 * screen attached.
 */
internal data class RefusalGroup(
    val text: String,
    val ids: Set<String>,
    val newestAt: Long,
    val key: String,
)

internal fun groupRefusals(rows: List<RejectedEntry>): List<RefusalGroup> =
    rows
        .groupBy { row ->
            val reason = row.reasonCode
            if (reason.isNullOrBlank() || reason == "Unknown") {
                "refusal:entry:${row.id}"
            } else if (reason == "ServerArabic") {
                "refusal:${row.kind}:$reason:${row.reason}"
            } else {
                "refusal:${row.kind}:$reason"
            }
        }.map { (key, matches) ->
            val newest = matches.maxBy { it.rejectedAtMillis }
            RefusalGroup(rejectedRowText(newest.kind, newest.reason), matches.map { it.id }.toSet(), newest.rejectedAtMillis, key)
        }.sortedByDescending { it.newestAt }

/**
 * The one line the refused-requests card prints for a stored row: what the request was, then the
 * sentence the server wrote, cleaned at display time by [com.goldenshine.employee.core.readableRefusal].
 */
internal fun rejectedRowText(
    kind: String,
    storedReason: String,
): String = "• ${rejectedLabel(kind)} — ${com.goldenshine.employee.core.readableRefusal(storedReason)}"

private fun rejectedLabel(kind: String): String =
    when (kind) {
        "attendance" -> "تسجيل حضور"
        "material_request" -> "طلب مواد"
        "chain_new" -> "طلب مصاريف"
        "machine_report" -> "بلاغ عطل"
        "inbox_read" -> "تحديد إشعار كمقروء"
        else -> "طلب"
    }
