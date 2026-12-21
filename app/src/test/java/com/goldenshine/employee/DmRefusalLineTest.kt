package com.goldenshine.employee

import com.goldenshine.employee.data.dmRefusalLine
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * What a DM says when the server refuses it. These pin the two phrases the DM paths have always
 * matched, and the neighbouring phrases the central classifier folds into the same reasons but the
 * DM must not: "too many" and "blocked" stay on the generic line, exactly as before.
 */
class DmRefusalLineTest {
    private val rate = "رسائل كثيرة، انتظر شوية"
    private val muted = "الرسائل موقوفة لك"
    private val fallback = "تعذر إرسال الرسالة"

    private fun line(raw: String) = dmRefusalLine(raw, rate, muted, fallback)

    @Test
    fun `the rate limit phrase keeps its own sentence`() {
        assertEquals(rate, line("""{"code":"P0001","message":"rate limit exceeded"}"""))
    }

    @Test
    fun `the muted phrase keeps its own sentence`() {
        assertEquals(muted, line("""{"code":"P0001","message":"muted for this channel"}"""))
    }

    @Test
    fun `phrases the central classifier widens do not change the DM line`() {
        assertEquals(fallback, line("""{"code":"P0001","message":"too many requests"}"""))
        assertEquals(fallback, line("""{"code":"P0001","message":"blocked"}"""))
    }

    @Test
    fun `anything else stays generic`() {
        assertEquals(fallback, line("""{"code":"P0001","message":"not allowed"}"""))
        assertEquals(fallback, line(""))
    }
}
