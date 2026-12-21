package com.goldenshine.employee.domain

import java.time.Instant

/**
 * 18 Dec 2026, the owner's rule: a notice he has read goes away an hour after he read it, so the list
 * stays the things that still need him.
 *
 * Read-only and pure: it decides what the list shows, nothing else. An unread notice is always shown;
 * a read one is shown for [VISIBLE_MINUTES] after the moment it was read, then it leaves the list.
 * A read stamp that cannot be parsed is treated as just-read (shown), because hiding a notice the app
 * cannot date would be the app deciding he is done with something he may never have seen.
 */
object NoticeAge {
    const val VISIBLE_MINUTES = 60L

    /** True while the notice still belongs in the list. */
    fun visible(
        readAt: String?,
        nowMillis: Long,
    ): Boolean {
        if (readAt.isNullOrBlank()) return true
        val read = parseMillis(readAt) ?: return true
        val age = nowMillis - read
        // A stamp in the future (a phone clock behind the server) is not an old notice.
        return age < VISIBLE_MINUTES * 60_000L
    }

    private fun parseMillis(value: String): Long? = runCatching { Instant.parse(value.trim()).toEpochMilli() }.getOrNull()
}
