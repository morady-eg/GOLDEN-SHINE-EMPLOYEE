package com.goldenshine.employee

import com.goldenshine.employee.data.Outbox
import com.goldenshine.employee.domain.OutboxEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * 18 Dec 2026, Lina's find: the queue wrote itself through `java.nio.file.Files.move` with
 * ATOMIC_MOVE, which is API 26+, while minSdk is 24 — so on Android 7 and 8 the first write to the
 * queue threw NoClassDefFoundError, and that is the offline check-in path.
 *
 * These tests pin the two halves of the fix: the queue, the rejection history and the seen-file are
 * still replaced whole on every write (nothing half-written, no temporary left behind), and no main
 * source file may reach into java.nio.file again.
 */
class OutboxWritePathTest {
    private fun entry(n: Int) =
        OutboxEntry(
            id = "emp-1$n",
            kind = "attendance",
            payload = mapOf("day" to "2026-12-1$n"),
            createdAtMillis = 1_000L + n,
        )

    private fun tempDir(name: String) = Files.createTempDirectory(name).toFile()

    @Test
    fun everyWriteReplacesTheQueueWholeAndLeavesNoTemporary() {
        val dir = tempDir("outbox-write")
        val file = File(dir, "queue.json")
        val outbox = Outbox(file)
        outbox.add(entry(1))
        // The second write lands on a file that already exists: that is the path where the old code
        // asked java.nio.file for a plain replace.
        outbox.add(entry(2))
        val reopened = Outbox(file).also { it.load() }
        assertEquals(listOf(entry(1).id, entry(2).id), reopened.all().map { it.id })
        assertTrue("the queue file exists after the second write", file.exists())
        assertFalse("no temporary is left beside the queue", File(dir, "queue.json.tmp").exists())
    }

    @Test
    fun rejectionHistoryAndSeenFileAreReplacedWholeToo() {
        val dir = tempDir("outbox-write-rejected")
        val file = File(dir, "queue.json")
        val outbox = Outbox(file)
        outbox.add(entry(1))
        outbox.reject(entry(1), "refused")
        outbox.add(entry(2))
        outbox.reject(entry(2), "refused again")
        assertEquals(listOf(entry(1).id, entry(2).id), outbox.rejected().map { it.id })
        assertTrue(outbox.acknowledgeRejections("emp", setOf(entry(1).id, entry(2).id)))
        assertEquals(emptyList<String>(), Outbox(file).unreadRejections("emp").map { it.id })
        assertFalse(File(dir, "queue.json.rejected.tmp").exists())
        assertFalse(File(dir, "queue.json.rejected-seen.tmp").exists())
    }

    @Test
    fun noMainSourceTouchesJavaNioFile() {
        // Unit tests run with the module directory as the working directory, so the sources are here.
        val roots = listOf("src/main/java", "../core/src/main/java", "../admin/src/main/java")
        val offenders = mutableListOf<String>()
        for (root in roots) {
            val dir = File(root)
            if (!dir.isDirectory) continue
            dir.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { source ->
                // Comments are allowed to name the API (they explain why it is not used); only code counts.
                val code =
                    source
                        .readText()
                        .replace(Regex("(?s)/\\*.*?\\*/"), "")
                        .lines()
                        .joinToString("\n") { it.substringBefore("//") }
                if (code.contains("java.nio.file")) offenders += source.path
            }
        }
        assertEquals("java.nio.file is API 26+ and minSdk is 24: $offenders", emptyList<String>(), offenders)
    }
}
