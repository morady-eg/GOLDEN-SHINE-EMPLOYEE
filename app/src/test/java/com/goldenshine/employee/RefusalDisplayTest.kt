package com.goldenshine.employee

import com.goldenshine.employee.core.UNREADABLE_REFUSAL
import com.goldenshine.employee.core.readableRefusal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The refused-requests history must never print a payload. Legacy rows stored the raw body, so the
 * cleaning happens at display time and is pinned here on the exact shapes that reached a phone.
 */
class RefusalDisplayTest {
    private val sentence = "مش وقت حضورك دلوقتي. التسجيل بيفتح قبل ميعاد الوردة بـ 15 دقيقة ويقفل بعد نهايتها."

    @Test
    fun `a clean sentence is shown as written`() {
        assertEquals(sentence, readableRefusal(sentence))
    }

    @Test
    fun `a full server envelope shows only its message`() {
        val stored = """{"code":"P0001","details":null,"hint":null,"message":"$sentence"}"""
        assertEquals(sentence, readableRefusal(stored))
    }

    @Test
    fun `an envelope cut short by the old 300 character store still shows its message`() {
        val stored = """{"code":"P0001","details":null,"hint":null,"message":"$sentence""".take(300)
        val shown = readableRefusal(stored)
        assertFalse("no payload reaches the screen: $shown", shown.contains("P0001"))
        assertFalse("no braces reach the screen: $shown", shown.contains("{"))
        assertFalse("no field names reach the screen: $shown", shown.contains("message"))
    }

    @Test
    fun `an English body becomes one plain Arabic line`() {
        val shown = readableRefusal("""{"code":"P0001","message":"not allowed"}""")
        assertFalse(shown.contains("not allowed"))
        assertEquals(UNREADABLE_REFUSAL, shown)
    }

    @Test
    fun `a legacy row stored in English becomes one plain Arabic line`() {
        assertEquals(UNREADABLE_REFUSAL, readableRefusal("not allowed"))
        assertEquals(UNREADABLE_REFUSAL, readableRefusal("photo 500"))
    }

    @Test
    fun `an empty or unreadable row says one plain thing`() {
        assertEquals(UNREADABLE_REFUSAL, readableRefusal(""))
        assertEquals(UNREADABLE_REFUSAL, readableRefusal("{not json"))
    }

    @Test
    fun `the plain line does not offer a retry the phone cannot keep`() {
        assertFalse(UNREADABLE_REFUSAL.contains("جرّب"))
        assertTrue(UNREADABLE_REFUSAL.contains("مش متسجل"))
    }
}
