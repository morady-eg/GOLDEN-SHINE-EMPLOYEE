package com.goldenshine.employee

import com.goldenshine.employee.domain.AppUpdateRow
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** #20: the card's one rule — only a build above the installed one is offered. */
class AppUpdateRuleTest {
    private fun row(build: Int) = AppUpdateRow(build = build, version = "9.9.9", url = "u", required = false, notes = "")

    @Test
    fun `a newer build is offered and an older or equal one is not`() {
        assertTrue(row(91).isNewerThan(90))
        assertFalse(row(90).isNewerThan(90))
        assertFalse(row(89).isNewerThan(90))
        assertFalse(row(0).isNewerThan(90))
    }
}
