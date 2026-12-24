package com.goldenshine.employee.notify

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 23 Dec 2026, قرار محمد: أيقونة الإشعار الصغيرة أحادية اللون في شريط الحالة، وأيقونة التطبيق
 * الملوّنة كبيرة على الكارت، في كل إشعار التطبيق بيعمله.
 *
 * الاختبار بيمشي على السورس: أي ملف فيه `NotificationCompat.Builder` لازم يستخدم الاتنين.
 * كده أي إشعار جديد يتضاف بكرة من غير الأيقونات بيفشل هنا، مش على تليفون محمد.
 */
class NotificationIconHygieneTest {
    @Test
    fun everyNotificationUsesBothIcons() {
        val root = File("src/main/java")
        assertTrue("source root not found: ${root.absolutePath}", root.isDirectory)
        val builders =
            root.walkTopDown()
                .filter { it.isFile && it.extension == "kt" }
                .filter { it.readText().contains("NotificationCompat") && it.readText().contains(".Builder(") }
                .toList()
        assertTrue("مفيش أي إشعارات؟ الاختبار مش لاقي Builder", builders.isNotEmpty())
        val missing =
            builders.filter { f ->
                val t = f.readText()
                !t.contains(".setSmallIcon(GsNotificationIcon.SMALL)") ||
                    !t.contains(".setLargeIcon(GsNotificationIcon.large(")
            }.map { it.name }
        assertTrue("إشعارات من غير الأيقونتين: $missing", missing.isEmpty())
    }

    @Test
    fun smallIconIsNeverTheColourLauncherBitmap() {
        val offenders =
            File("src/main/java").walkTopDown()
                .filter { it.isFile && it.extension == "kt" }
                .filter { t ->
                    Regex("""setSmallIcon\(\s*(com\.goldenshine\.employee\.)?R\.mipmap""").containsMatchIn(t.readText())
                }.map { it.name }.toList()
        assertTrue("أيقونة ملوّنة في شريط الحالة: $offenders", offenders.isEmpty())
    }

    @Test
    fun notificationsAreBuiltWithTheArabicContext() {
        // 23 Dec 2026 — قالب الإشعار بيتعكس من لوكيل الكانتيكست اللي بيتبني بيه.
        val builders =
            File("src/main/java").walkTopDown()
                .filter { it.isFile && it.extension == "kt" }
                .filter { it.readText().contains("NotificationCompat") && it.readText().contains(".Builder(") }
                .toList()
        val wrong =
            builders.filter { f ->
                val t = f.readText()
                !t.contains("GsNotify.context(") || Regex("""\.Builder\(\s*(this|context)\s*,""").containsMatchIn(t)
            }.map { it.name }
        assertTrue("إشعارات بتتبني بكانتيكست النظام مش كانتيكست عربي: $wrong", wrong.isEmpty())
    }

    @Test
    fun manifestSupportsRtl() {
        val manifest = File("src/main/AndroidManifest.xml")
        assertTrue("manifest not found", manifest.exists())
        assertTrue(
            "supportsRtl مش مفعّل — الواجهة والإشعارات مش هتتعكس",
            Regex("""android:supportsRtl="true"""").containsMatchIn(manifest.readText()),
        )
    }
}
