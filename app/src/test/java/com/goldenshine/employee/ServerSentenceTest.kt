package com.goldenshine.employee

import com.goldenshine.employee.core.serverSentence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What a refused call says on a screen. Two rules: a raw body never reaches a technician, and a
 * refusal the server already wrote in Arabic keeps its own words.
 */
class ServerSentenceTest {
    private fun postgres(message: String) = """{"code":"P0001","details":null,"hint":null,"message":"$message"}"""

    @Test
    fun `an Arabic refusal from the server is shown as it was written`() {
        val reason = "مش وقت حضورك دلوقتي. التسجيل بيفتح قبل ميعاد الوردية بـ 30 دقيقة ويقفل بعد نهايتها."
        assertEquals(reason, serverSentence(400, postgres(reason)))
        assertEquals("مش موقع مجدول ليك النهارده", serverSentence(400, postgres("مش موقع مجدول ليك النهارده")))
    }

    @Test
    fun `a machine code is translated and never printed`() {
        val text = serverSentence(400, postgres("not allowed"))
        assertFalse(text.contains("not allowed"))
        assertTrue(text.contains("مش مسموح"))
        assertTrue(serverSentence(400, postgres("GPS accuracy too low")).contains("دقة الموقع"))
        assertTrue(serverSentence(400, postgres("outside site radius")).contains("بعيد عن الموقع"))
        assertTrue(serverSentence(400, postgres("already pending")).contains("اتبعت قبل كده"))
    }

    @Test
    fun `no payload ever survives, whatever the body holds`() {
        val text = serverSentence(500, """{"code":"XX000","message":"internal secret stack"}""")
        assertFalse(text.contains("XX000"))
        assertFalse(text.contains("internal secret"))
        assertTrue(text.contains("جرّب تاني"))
    }

    @Test
    fun `a body that is not even JSON still yields a sentence`() {
        val text = serverSentence(502, "<html>Bad Gateway</html>")
        assertFalse(text.contains("html"))
        assertTrue(text.contains("جرّب تاني"))
    }
}
