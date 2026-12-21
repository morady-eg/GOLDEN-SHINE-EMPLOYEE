package com.goldenshine.employee

import com.goldenshine.employee.domain.AppUpdateRow
import com.goldenshine.employee.domain.forcedUpdateFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 119: the one rule the mandatory-update gate hangs on. A published row locks the app only when it is
 * both required and newer than what is installed — anything else must leave the app usable, because a
 * wrong lock here stops every technician from checking in.
 */
class UpdateGateTest {
    private fun row(
        build: Int,
        required: Boolean,
    ) = AppUpdateRow(
        build = build,
        version = "2.27.$build",
        url = "https://example.invalid/app.apk",
        required = required,
        notes = "",
    )

    @Test
    fun `a required build above the installed one locks the app`() {
        val forced = forcedUpdateFor(row(119, required = true), installedBuild = 118)
        assertEquals(119, forced?.build)
    }

    @Test
    fun `the same build does not lock`() {
        assertNull(forcedUpdateFor(row(119, required = true), installedBuild = 119))
    }

    @Test
    fun `an older build never locks, even when it is marked required`() {
        assertNull(forcedUpdateFor(row(112, required = true), installedBuild = 118))
    }

    @Test
    fun `an optional newer build is only a card`() {
        assertNull(forcedUpdateFor(row(119, required = false), installedBuild = 118))
    }

    @Test
    fun `no published row means no gate`() {
        assertNull(forcedUpdateFor(null, installedBuild = 118))
    }
}
