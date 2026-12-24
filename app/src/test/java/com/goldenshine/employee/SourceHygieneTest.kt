package com.goldenshine.employee

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 23 Dec 2026 — فحص يمنع الرجوع:
 *  1) مفيش كود في التطبيق بينادي `supabase.co` مباشرة (كل النداءات على الوركر).
 *  2) مفيش أرقام عربية (٠-٩ / ۰-۹) في أي نص ظاهر للموظف — الأرقام لاتينية دايمًا.
 */
class SourceHygieneTest {
    private val src = File("src/main/java")

    private fun kotlinFiles(): List<File> =
        src.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()

    @Test
    fun noDirectSupabaseCalls() {
        val offenders: List<String> =
            kotlinFiles()
                .filter { f -> f.readLines().any { it.contains("supabase.co") && !it.trim().startsWith("//") && !it.trim().startsWith("*") } }
                .map { it.path }.toList()
        assertTrue("نداء مباشر على supabase.co: $offenders", offenders.isEmpty())
    }

    @Test
    fun noArabicIndicDigitsInVisibleText() {
        val bad = Regex("[\\u0660-\\u0669\\u06F0-\\u06F9]")
        val offenders =
            kotlinFiles()
                .flatMap { f ->
                    f.readLines().withIndex()
                        .filter { (_, line) ->
                            val t = line.trim()
                            bad.containsMatchIn(line) &&
                                !t.startsWith("//") && !t.startsWith("*") && !t.startsWith("/*")
                        }.map { (i, _) -> "${f.name}:${i + 1}" }
                }
        assertEquals("أرقام عربية في نصوص ظاهرة: $offenders", 0, offenders.size)
    }

    @Test
    fun screensDoNotTalkToTheOldRestClient() {
        val ui = File("src/main/java/com/goldenshine/employee/ui")
        val offenders: List<String> =
            ui.walkTopDown().filter { it.isFile && it.extension == "kt" }
                .filter { f -> f.readLines().any { it.contains("rest.rpc") || it.contains("Postgrest(") } }
                .map { it.path }.toList()
        assertTrue("شاشة بتكلم الـREST القديم: $offenders", offenders.isEmpty())
    }

    /**
     * 23 Dec 2026 — كراش 216: تحويل بيدخل فواصل كان بيرجّع `OffsetMapping.Identity`.
     * البند الدائم: أي `VisualTransformation` مكتوبة بإيد لازم تكون في القائمة المسموحة هنا،
     * وكل واحدة ليها اختبار وحدة بيراجع الـmapping (فاضي، ١، ١٢، ١٢٣، ١٠٠٠، ١٢٣٤٥٦).
     */
    @Test
    fun customVisualTransformationsAreAllowlisted() {
        val allowed = setOf("ThousandsSeparator.kt")
        val offenders =
            kotlinFiles()
                .filter { it.name !in allowed }
                .filter { f ->
                    f.readLines().any { line ->
                        val t = line.trim()
                        (t.contains("VisualTransformation {") || t.contains(": VisualTransformation")) &&
                            !t.startsWith("//") && !t.startsWith("*")
                    }
                }.map { it.path }
        assertTrue(
            "تحويل نص مكتوب بإيد من غير مراجعة: $offenders — ضيفه للقائمة واكتب له اختبار mapping",
            offenders.isEmpty(),
        )
        val mapper = File("src/main/java/com/goldenshine/employee/ui/design/ThousandsSeparator.kt")
        assertTrue("ThousandsSeparator.kt مش موجود", mapper.exists())
        assertTrue(
            "مفيش اختبار للـmapping",
            File("src/test/java/com/goldenshine/employee/ThousandsSeparatorTest.kt").exists(),
        )
    }
}
