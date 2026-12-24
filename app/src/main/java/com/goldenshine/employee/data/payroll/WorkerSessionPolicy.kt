package com.goldenshine.employee.data.payroll

/**
 * When the phone may open on a saved session without asking the server first.
 *
 * The worker's token lives 30 days and dies after 7 days without use, and there is **no refresh
 * token**: once it is gone the only way back is the password. So the app checks both limits before it
 * draws anything, and treats a token past either one as gone rather than spending a call to be told.
 *
 * The idle limit is measured from the last call that reached the server, not from the last time the
 * app was opened: opening the app offline must not keep a dead token alive in the phone's head.
 */
object WorkerSessionPolicy {

    /** The server's own limits, kept here so a wrong number is caught in a test, not on a phone. */
    const val LIFETIME_DAYS = 30
    const val IDLE_DAYS = 7

    /**
     * True when the session can still be used. [expiresAtMillis] is the server's `expires_at`,
     * [lastUsedMillis] the last successful call, and [nowMillis] the phone's clock.
     */
    fun usable(expiresAtMillis: Long, lastUsedMillis: Long, nowMillis: Long): Boolean {
        if (expiresAtMillis <= nowMillis) return false
        val idleLimit = lastUsedMillis + IDLE_DAYS * DAY_MILLIS
        return idleLimit > nowMillis
    }

    /** What the person is told when a saved session is no longer usable. */
    const val EXPIRED_SENTENCE = "انتهت الجلسة. سجّل دخولك من جديد."

    private const val DAY_MILLIS = 24L * 60 * 60 * 1000
}
