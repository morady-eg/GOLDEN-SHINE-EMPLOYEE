package com.goldenshine.employee

import com.goldenshine.employee.domain.CheckInReminder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** #21: the reminder fires at the shift start, and only when it still makes sense. */
class CheckInReminderTest {
    private val zone = ZoneId.of("Africa/Cairo")
    private val day = LocalDate.of(2026, 12, 12)
    private val morning = Instant.parse("2026-12-12T05:00:00Z") // 07:00 Cairo

    @Test
    fun `fires at the shift start when he has not checked in`() {
        val at = CheckInReminder.atMillis(day, "09:00", checkedIn = false, now = morning, zone = zone)
        assertEquals(
            day
                .atTime(9, 0)
                .atZone(zone)
                .toInstant()
                .toEpochMilli(),
            at,
        )
    }

    @Test
    fun `never fires for a day he already checked in`() {
        assertNull(CheckInReminder.atMillis(day, "09:00", checkedIn = true, now = morning, zone = zone))
    }

    @Test
    fun `never fires without a shift start on record`() {
        assertNull(CheckInReminder.atMillis(day, null, checkedIn = false, now = morning, zone = zone))
        assertNull(CheckInReminder.atMillis(day, "", checkedIn = false, now = morning, zone = zone))
        assertNull(CheckInReminder.atMillis(day, "abc", checkedIn = false, now = morning, zone = zone))
    }

    @Test
    fun `never fires a late alarm for a start that has passed`() {
        val after = Instant.parse("2026-12-12T08:00:00Z") // 10:00 Cairo
        assertNull(CheckInReminder.atMillis(day, "09:00", checkedIn = false, now = after, zone = zone))
    }
}
