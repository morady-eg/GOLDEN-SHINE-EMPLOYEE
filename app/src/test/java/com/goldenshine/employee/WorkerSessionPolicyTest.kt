package com.goldenshine.employee

import com.goldenshine.employee.data.payroll.WorkerSessionPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The worker has no refresh token, so these two limits are the only thing standing between a stale
 * token and a screen full of failed calls. They are pinned here.
 */
class WorkerSessionPolicyTest {

    private val day = 24L * 60 * 60 * 1000
    private val now = 1_800_000_000_000L

    @Test
    fun `a fresh session is usable`() {
        assertTrue(WorkerSessionPolicy.usable(now + 20 * day, now - day, now))
    }

    @Test
    fun `the absolute 30 day limit ends it`() {
        assertFalse(WorkerSessionPolicy.usable(now - 1, now - day, now))
        assertTrue(WorkerSessionPolicy.usable(now + 1, now - day, now))
    }

    @Test
    fun `seven days without a call ends it, even with time left on the token`() {
        // The token still has 20 days, but nothing reached the server for 7: the server has dropped it.
        assertFalse(WorkerSessionPolicy.usable(now + 20 * day, now - 7 * day, now))
        assertTrue(WorkerSessionPolicy.usable(now + 20 * day, now - 6 * day, now))
    }

    @Test
    fun `a clock that jumps backwards does not keep a dead token alive`() {
        // The token expired before "now" whatever the last use was.
        assertFalse(WorkerSessionPolicy.usable(now - day, now + day, now))
    }
}
