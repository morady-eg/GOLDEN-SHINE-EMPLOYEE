package com.goldenshine.employee

import com.goldenshine.employee.data.AppState
import com.goldenshine.employee.domain.READ_FAILED_LINE
import com.goldenshine.employee.domain.ReadKey
import com.goldenshine.employee.domain.ReadStatus
import com.goldenshine.employee.domain.UNKNOWN_FIGURE
import com.goldenshine.employee.domain.failed
import com.goldenshine.employee.domain.ok
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 18 Dec 2026, the owner's decision: one mechanism for every read. A figure is printed only when its
 * read answered; anything else prints «—» and one sentence. These are the rules a screen relies on.
 */
class ReadStateTest {
    @Test
    fun `a read that is absent is not ok and not failed`() {
        val reads = emptyMap<ReadKey, ReadStatus>()
        assertFalse(reads.ok(ReadKey.Month))
        assertFalse(reads.failed(ReadKey.Month))
    }

    @Test
    fun `a read that answered is ok`() {
        val reads = mapOf(ReadKey.Month to ReadStatus.Ok)
        assertTrue(reads.ok(ReadKey.Month))
        assertFalse(reads.failed(ReadKey.Month))
    }

    @Test
    fun `a read that did not answer is failed, never ok`() {
        val reads = mapOf(ReadKey.Month to ReadStatus.Failed)
        assertFalse(reads.ok(ReadKey.Month))
        assertTrue(reads.failed(ReadKey.Month))
    }

    @Test
    fun `a read still waiting is not ok`() {
        val reads = mapOf(ReadKey.Payroll to ReadStatus.Loading)
        assertFalse(reads.ok(ReadKey.Payroll))
    }

    @Test
    fun `the state answers the same question the screen asks`() {
        val state = AppState(reads = mapOf(ReadKey.Bonuses to ReadStatus.Failed))
        assertFalse(state.readOk(ReadKey.Bonuses))
        assertTrue(state.readFailed(ReadKey.Bonuses))
        assertFalse(state.readOk(ReadKey.Payroll))
    }

    @Test
    fun `one failed read never marks another one`() {
        val reads = mapOf(ReadKey.Extras to ReadStatus.Failed, ReadKey.Inbox to ReadStatus.Ok)
        assertTrue(reads.ok(ReadKey.Inbox))
        assertFalse(reads.ok(ReadKey.Extras))
    }

    @Test
    fun `the unknown figure and the sentence are the ones he approved`() {
        assertEquals("—", UNKNOWN_FIGURE)
        assertEquals("حصلت مشكلة، حاول تاني", READ_FAILED_LINE)
    }
}
