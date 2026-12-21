package com.goldenshine.employee

import com.goldenshine.employee.domain.AppUpdateRow
import com.goldenshine.employee.domain.updateAppliesTo
import com.goldenshine.employee.domain.updateForThisApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 16 Dec 2026, his rule: a published row is only an update for the package it was built for. The
 * preview app must never be offered the production APK, the production app must never be offered a
 * preview build, and anything that cannot be told apart is treated as no update at all.
 */
class UpdateFilterTest {
    private val preview = "com.goldenshine.employee.preview"
    private val live = "com.goldenshine.golden_shine_app"

    private fun row(url: String) = AppUpdateRow(build = 40, version = "2.28.16", url = url, required = true, notes = "")

    @Test
    fun `a file name with this app's own prefix applies`() {
        assertTrue(updateAppliesTo("https://goldenshine-apk.pages.dev/goldenshine-demo-2-28-16-30.apk", preview))
        assertTrue(updateAppliesTo("https://goldenshine-apk.pages.dev/goldenshine-tech-v2-27-29-119.apk", live))
        assertEquals(40, updateForThisApp(row("https://goldenshine-apk.pages.dev/goldenshine-demo-2-28-16-30.apk"), preview)?.build)
    }

    @Test
    fun `a file name with another flavour's prefix never applies`() {
        // The production APK of a different package, and a preview build offered to the live app.
        assertFalse(updateAppliesTo("https://goldenshine-apk.pages.dev/goldenshine-tech-v2-27-29-119.apk", preview))
        assertFalse(updateAppliesTo("https://goldenshine-apk.pages.dev/goldenshine-demo-2-28-16-30.apk", live))
        assertNull(updateForThisApp(row("https://goldenshine-apk.pages.dev/goldenshine-tech-v2-27-29-119.apk"), preview))
    }

    @Test
    fun `an empty url never applies`() {
        assertFalse(updateAppliesTo("", preview))
        assertFalse(updateAppliesTo("", live))
        assertFalse(updateAppliesTo("https://goldenshine-apk.pages.dev/", preview))
        assertNull(updateForThisApp(row(""), preview))
        assertNull(updateForThisApp(null, preview))
    }
}
