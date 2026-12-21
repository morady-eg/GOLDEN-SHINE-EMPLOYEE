package com.goldenshine.employee

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 18 Dec 2026, the incident that put «مش قادر أجيب البيانات من السيرفر» on four screens while the month
 * had loaded fine: `ReadKey.Month` was consulted by the screens and written by nobody, so `readOk` was
 * false from the first frame. Nothing failed, so nothing was logged either.
 *
 * These two guards are the general form of that bug. The first one fails the moment any key the UI reads
 * is not written by the one door; the second pins the month wiring that was missing.
 */
class ReadKeyWiringTest {
    private fun sources(root: String): List<File> =
        File(root)
            .takeIf { it.isDirectory }
            ?.walkTopDown()
            ?.filter { it.isFile && it.extension == "kt" }
            ?.toList()
            ?: emptyList()

    @Test
    fun everyKeyTheUiConsultsIsWrittenByTheRepository() {
        val consulted =
            sources("src/main/java/com/goldenshine/employee/ui")
                .flatMap { file ->
                    Regex("ReadKey\\.([A-Z][A-Za-z]*)").findAll(file.readText()).map { it.groupValues[1] }
                }.toSet()
        val written =
            sources("src/main/java/com/goldenshine/employee/data")
                .flatMap { file ->
                    Regex("(?:readOr|markRead)\\(\\s*ReadKey\\.([A-Z][A-Za-z]*)").findAll(file.readText()).map { it.groupValues[1] }
                }.toSet()
        assertTrue("the UI reads no key at all — the scan is broken", consulted.isNotEmpty())
        assertEquals("keys the UI reads but nothing writes", emptySet<String>(), consulted - written)
    }

    @Test
    fun theMonthReadGoesThroughTheOneDoor() {
        val repository = File("src/main/java/com/goldenshine/employee/data/GsRepository.kt").readText()
        assertTrue(
            "loadMonthCalc must be called through readOr(ReadKey.Month), or a failed month is silent",
            repository.contains("readOr(ReadKey.Month"),
        )
        // A bare statement would throw the Boolean away again, which is how the failure stayed invisible.
        assertEquals(
            "loadMonthCalc must not be called as a bare statement",
            0,
            Regex("(?m)^\\s*loadMonthCalc\\(month\\)\\s*$").findAll(repository).count(),
        )
    }
}
