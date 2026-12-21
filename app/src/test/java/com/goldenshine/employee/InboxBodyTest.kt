package com.goldenshine.employee

import com.goldenshine.employee.domain.InboxRow
import org.junit.Assert.assertEquals
import org.junit.Test

/** Notification text reads as coming from Management, and never twice. */
class InboxBodyTest {
    @Test
    fun aPlainBodyIsAttributedToManagement() {
        assertEquals("الإدارة: تم اعتماد طلبك", InboxRow.inboxBody("تم اعتماد طلبك"))
    }

    @Test
    fun anAlreadyAttributedBodyIsLeftAlone() {
        assertEquals("الإدارة: تم اعتماد طلبك", InboxRow.inboxBody("الإدارة: تم اعتماد طلبك"))
    }

    @Test
    fun anEmptyBodyStaysEmpty() {
        assertEquals("", InboxRow.inboxBody("   "))
    }
}
