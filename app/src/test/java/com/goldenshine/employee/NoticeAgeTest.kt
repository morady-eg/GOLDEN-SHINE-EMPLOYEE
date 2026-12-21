package com.goldenshine.employee

import com.goldenshine.employee.domain.NoticeAge
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * 18 Dec 2026, the owner's rule: a notice he has read leaves the list an hour after he read it.
 * Nothing else moves: an unread notice always stays, and a stamp the app cannot read is treated as
 * just-read so nothing disappears on a guess.
 */
class NoticeAgeTest {
    private val now = Instant.parse("2026-12-18T10:00:00Z").toEpochMilli()

    private fun ago(minutes: Long): String = Instant.ofEpochMilli(now - minutes * 60_000L).toString()

    @Test
    fun `an unread notice is always in the list`() {
        assertTrue(NoticeAge.visible(null, now))
        assertTrue(NoticeAge.visible("", now))
    }

    @Test
    fun `a notice read a minute ago is still there`() {
        assertTrue(NoticeAge.visible(ago(1), now))
    }

    @Test
    fun `a notice read 59 minutes ago is still there`() {
        assertTrue(NoticeAge.visible(ago(59), now))
    }

    @Test
    fun `a notice read an hour ago is gone`() {
        assertFalse(NoticeAge.visible(ago(60), now))
    }

    @Test
    fun `a notice read yesterday is gone`() {
        assertFalse(NoticeAge.visible(ago(60 * 24), now))
    }

    @Test
    fun `a stamp the app cannot read is treated as just read`() {
        assertTrue(NoticeAge.visible("not a timestamp", now))
    }

    @Test
    fun `a stamp in the future does not hide the notice`() {
        val future = Instant.ofEpochMilli(now + 5 * 60_000L).toString()
        assertTrue(NoticeAge.visible(future, now))
    }
}
