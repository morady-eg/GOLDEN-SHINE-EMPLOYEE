package com.goldenshine.employee

import com.goldenshine.employee.ui.components.GENERIC_FAILURE
import com.goldenshine.employee.ui.components.pullNotice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * What a pull-to-refresh says when it finishes.
 *
 * 16 Dec 2026, his request: a pull that works shows nothing but the spinner, and a pull that cannot
 * reach the server says so in one short line. The reads here report failure in state rather than
 * throwing, so the notice must be this pull's own message and never an older one left on the screen.
 */
class PullRefreshTest {
    @Test
    fun a_clean_pull_says_nothing() {
        assertNull(pullNotice(before = null, after = null, threw = false))
    }

    @Test
    fun an_older_error_already_on_the_screen_is_not_this_pulls_failure() {
        val old = "الطلب اترفض"
        assertNull(pullNotice(before = old, after = old, threw = false))
    }

    @Test
    fun a_new_message_from_this_pull_is_shown() {
        assertEquals("مفيش نت", pullNotice(before = null, after = "مفيش نت", threw = false))
        assertEquals("مفيش نت", pullNotice(before = "قديم", after = "مفيش نت", threw = true))
    }

    @Test
    fun a_throw_with_no_message_still_says_something() {
        assertEquals(GENERIC_FAILURE, pullNotice(before = null, after = null, threw = true))
    }
}
