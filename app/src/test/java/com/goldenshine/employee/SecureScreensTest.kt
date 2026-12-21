package com.goldenshine.employee

import com.goldenshine.employee.ui.Route
import com.goldenshine.employee.ui.carriesMoney
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 17 Dec 2026, his order: no screenshots on the screens that carry money, and only those.
 * This pins the mapping, so a new route cannot silently start blocking — or stop.
 */
class SecureScreensTest {
    @Test
    fun moneyScreensBlockCapture() {
        listOf(Route.ATTENDANCE, Route.EXPENSES, Route.EXPENSE_LIST, Route.PAYSLIP).forEach {
            assertTrue("$it must block screen capture", it.carriesMoney())
        }
    }

    @Test
    fun everyOtherScreenStaysCapturable() {
        Route.entries
            .filterNot { it in setOf(Route.ATTENDANCE, Route.EXPENSES, Route.EXPENSE_LIST, Route.PAYSLIP) }
            .forEach { assertFalse("$it must stay capturable", it.carriesMoney()) }
    }
}
