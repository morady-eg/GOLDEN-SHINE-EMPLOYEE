package com.goldenshine.employee

import com.goldenshine.employee.domain.ChainStatus
import com.goldenshine.employee.domain.LogStatus
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The one word a technician reads about a request.
 *
 * 16 Dec 2026, his rule: whatever the internal state, the screen shows one of three words —
 * «مكتمل»، «ملغي»، «مرفوض» — and the internal detail that an approved request has not been posted to
 * payroll yet never reaches him. A rejected or cancelled request still appears in his log, with its
 * status, and never enters a total.
 */
class LogStatusTest {
    @Test
    fun an_approved_request_is_complete_whether_or_not_it_is_posted() {
        assertEquals(LogStatus.COMPLETE, LogStatus.of(ChainStatus.Approved))
        // The posting is internal: both states read the same word on screen.
        // 20 Dec 2026 — الكلمة المعتمدة بقت «معتمد» بدل «مكتمل».
        assertEquals("معتمد", LogStatus.of(ChainStatus.Approved)?.label)
    }

    @Test
    fun a_rejected_request_is_refused_and_still_has_a_word() {
        assertEquals(LogStatus.REJECTED, LogStatus.of(ChainStatus.Rejected))
        assertEquals("مرفوض", LogStatus.REJECTED.label)
    }

    @Test
    fun a_cancelled_request_is_cancelled() {
        assertEquals(LogStatus.CANCELLED, LogStatus.of(ChainStatus.Approved, cancelled = true))
        // 20 Dec 2026 — «ملغي من الموظف» هي الكلمة المعتمدة.
        assertEquals("ملغي من الموظف", LogStatus.CANCELLED.label)
    }

    @Test
    fun a_request_still_in_the_chain_is_shown_waiting() {
        // 17 Dec 2026, his order: a request still in the chain is shown as «مستني موافقة», not hidden.
        assertEquals(LogStatus.PENDING, LogStatus.of(ChainStatus.PendingSupervisor))
        assertEquals(LogStatus.PENDING, LogStatus.of(ChainStatus.PendingOps))
    }

    @Test
    fun the_words_he_reads_and_none_of_them_is_internal() {
        // 20 Dec 2026: أربع كلمات، واللي مستني بيتكتب «معلق».
        assertEquals(4, LogStatus.entries.size)
        val words = LogStatus.entries.map { it.label }
        // 20 Dec 2026 — الكلمات الأربعة المعتمدة عند محمد.
        assertEquals(listOf("معتمد", "ملغي من الموظف", "مرفوض", "معلق"), words)
    }
}
