package com.goldenshine.employee

import org.junit.Test
import java.io.File
import org.junit.Assert.assertTrue

/**
 * 23 Dec 2026, قرار محمد: «وصل كل حاجة بالسيرفر الجديد، ملكش دعوة بالقديم».
 *
 * التحويل خلص: مفيش أي نداء للسيرفر القديم، وعميله اتشال من الكونستركتور خالص.
 * الاختبار ده بيفشل لو أي نداء قديم رجع، فالرجوع للقديم مش بيمر في صمت.
 */
class LegacyServerHygieneTest {
    /**
     * 23 Dec 2026 — مرحلتين: دلوقتي بنمنع رجوع المسارين الميتين، ولما التحويل الكامل يخلص
     * (وشيل `rest` من الـrepository) القايمة دي تبقى فاضية والاختبار يبقى compile error مش نص.
     */
    @Test
    fun noLegacyCallsAtAll() {
        val file = File("src/main/java/com/goldenshine/employee/data/GsRepository.kt")
        assertTrue("GsRepository.kt not found at ${file.absolutePath}", file.exists())
        val text = file.readText()
        val calls =
            Regex("""rest\.rpc[A-Za-z]*\(\s*"([a-z_]+)"""")
                .findAll(text)
                .map { it.groupValues[1] }
                .toSet()
        assertTrue(
            "فضل نداءات للسيرفر القديم: ${calls.sorted()}",
            calls.isEmpty(),
        )
        assertTrue(
            "عميل السيرفر القديم لسه موجود في الكونستركتور",
            !text.contains("RestClient"),
        )
    }
}
