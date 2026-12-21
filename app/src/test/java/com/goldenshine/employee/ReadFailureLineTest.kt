package com.goldenshine.employee

import com.goldenshine.employee.domain.READ_FAILED_LINE
import com.goldenshine.employee.domain.ReadKey
import com.goldenshine.employee.domain.ReadStatus
import com.goldenshine.employee.domain.SESSION_EXPIRED_LINE
import com.goldenshine.employee.domain.failedLine
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 18 Dec 2026, his order: a dead session must say so. Before this, every failure — a 401 included —
 * printed the same "can't reach the server" line, so a technician whose session had expired kept
 * retrying a call that could never work.
 */
class ReadFailureLineTest {
    @Test
    fun aDeadSessionSaysTheSessionIsGone() {
        val reads = mapOf(ReadKey.Month to ReadStatus.Expired)
        assertEquals(SESSION_EXPIRED_LINE, reads.failedLine(ReadKey.Month))
    }

    @Test
    fun everyOtherFailureKeepsThePlainSentence() {
        assertEquals(READ_FAILED_LINE, mapOf(ReadKey.Month to ReadStatus.Failed).failedLine(ReadKey.Month))
        // A read that was never asked, or is still loading, keeps the plain sentence too: it is the
        // one line a screen may print, and it never claims a session problem it did not see.
        assertEquals(READ_FAILED_LINE, emptyMap<ReadKey, ReadStatus>().failedLine(ReadKey.Month))
        assertEquals(READ_FAILED_LINE, mapOf(ReadKey.Month to ReadStatus.Loading).failedLine(ReadKey.Month))
    }

    @Test
    fun theTwoSentencesAreDifferentAndBothArabic() {
        assertEquals(false, READ_FAILED_LINE == SESSION_EXPIRED_LINE)
        assertEquals(true, SESSION_EXPIRED_LINE.contains("الجلسة"))
    }

    @Test
    fun aShortCodeRidesWithTheSentence() {
        val reads = mapOf(ReadKey.Month to ReadStatus.Failed)
        assertEquals("$READ_FAILED_LINE (S500)", reads.failedLine(ReadKey.Month, "S500"))
        assertEquals("$READ_FAILED_LINE (N)", reads.failedLine(ReadKey.Month, "N"))
        // No code, no brackets: a screen that has none prints exactly the sentence it printed before.
        assertEquals(READ_FAILED_LINE, reads.failedLine(ReadKey.Month, null))
    }
}
