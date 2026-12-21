package com.goldenshine.employee

import com.goldenshine.employee.domain.ChainRow
import com.goldenshine.employee.domain.ChainStatus
import com.goldenshine.employee.domain.LogStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** N3: the chip's colour follows the stage as a value, not the Arabic sentence beside it. */
class ChainStatusTest {
    private fun row(
        stage: Int,
        closedReason: String? = null,
        lastRef: String? = null,
    ) = ChainRow(
        id = "r1",
        kind = "advance",
        employeeId = "e1",
        detail = "",
        amount = 100.0,
        stage = stage,
        date = "2026-12-12",
        createdAt = null,
        receivedAt = null,
        ref = null,
        closedReason = closedReason,
        lastRef = lastRef,
    )

    @Test
    fun `stage maps to status`() {
        assertEquals(ChainStatus.PendingSupervisor, row(0).status)
        assertEquals(ChainStatus.PendingOps, row(1).status)
        assertEquals(ChainStatus.Approved, row(2).status)
        assertEquals(ChainStatus.Rejected, row(3).status)
        assertEquals(ChainStatus.Rejected, row(9).status)
    }

    /**
     * 17 Dec 2026, his report: «كل الطلبات طالعة مرفوض». A closed row is stage 3 whatever ended it, so
     * the word is read from how it ended, not from the stage.
     */
    @Test
    fun `a closed request is named by how it ended, not by its stage`() {
        assertEquals(LogStatus.CANCELLED, row(3, closedReason = "ألغاه صاحب الطلب", lastRef = "CAN-261216-00060").ended)
        assertEquals(LogStatus.REJECTED, row(3, lastRef = "REJ-261214-00055").ended)
        assertEquals(LogStatus.COMPLETE, row(2).ended)
        assertNull("a row still in the chain has no word yet", row(1).ended)
        assertNull("a closed row with no signal gets no word, never a guessed «مرفوض»", row(3).ended)
        assertEquals("ملغي من الموظف", row(3, closedReason = "ألغاه صاحب الطلب").statusAr)
        // 20 Dec 2026 — الرفض بقى يقول مين رفض: «مرفوض من الإدارة» لما تكون إشارة REJ.
        assertEquals("مرفوض من الإدارة", row(3, lastRef = "REJ-1").statusAr)
        assertEquals("معتمد", row(2).statusAr)
        assertEquals("", row(3).statusAr)
    }

    @Test
    fun `the sentence still agrees with the status it describes`() {
        assertEquals("معتمد", row(2).statusAr)
    }
}
