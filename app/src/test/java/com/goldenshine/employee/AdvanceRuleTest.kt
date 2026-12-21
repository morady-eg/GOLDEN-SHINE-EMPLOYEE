package com.goldenshine.employee

import com.goldenshine.employee.domain.AdvanceRule
import com.goldenshine.employee.domain.ChainStatus
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** «مينفعش يطلب مصاريف مرتين في نفس اليوم» — pinned, including the offline queue case. */
class AdvanceRuleTest {
    @Test
    fun `the first request of the day is allowed`() {
        assertNull(AdvanceRule.refusal(AdvanceRule.Today(emptyList(), queuedToday = false)))
    }

    @Test
    fun `a second request after one was sent is refused and shows the first`() {
        val said = AdvanceRule.refusal(AdvanceRule.Today(listOf(AdvanceRule.Sent(500.0, ChainStatus.Approved)), queuedToday = false))
        assertTrue(said != null && said.contains("مرتين في نفس اليوم"))
        assertTrue("names the amount already sent", said!!.contains("500"))
    }

    @Test
    fun `a rejected expense does not block sending again`() {
        val rejected = AdvanceRule.Sent(500.0, ChainStatus.Rejected)
        assertNull(AdvanceRule.refusal(AdvanceRule.Today(listOf(rejected), queuedToday = false)))
    }

    @Test
    fun `both pending stages block and rejected rows do not supply their amount`() {
        for (status in listOf(ChainStatus.PendingSupervisor, ChainStatus.PendingOps)) {
            val rows = listOf(AdvanceRule.Sent(500.0, ChainStatus.Rejected), AdvanceRule.Sent(350.0, status))
            val refusal = AdvanceRule.refusal(AdvanceRule.Today(rows, queuedToday = false))
            assertTrue(refusal != null && refusal.contains("350") && !refusal.contains("500"))
        }
    }

    @Test
    fun `a second request while one is still queued offline is refused`() {
        // The offline case he asked about: nothing has reached the server, so only the queue can stop it.
        val said = AdvanceRule.refusal(AdvanceRule.Today(emptyList(), queuedToday = true))
        assertTrue(said != null && said.contains("مستني يتبعت"))
    }
}
