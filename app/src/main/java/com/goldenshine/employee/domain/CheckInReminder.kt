package com.goldenshine.employee.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * #21: when the check-in reminder should fire, decided in one place so it can be tested.
 *
 * Rules, and each one is a real case: a man who has already checked in is never reminded; a day with
 * no shift start on record is never guessed at; a start that has already passed does not fire a late
 * alarm at him. Everything else fires exactly at his shift start.
 */
object CheckInReminder {
    fun atMillis(
        day: LocalDate,
        shiftStart: String?,
        checkedIn: Boolean,
        now: Instant,
        zone: ZoneId,
    ): Long? {
        if (checkedIn) return null
        val start = shiftStart?.trim().orEmpty()
        if (start.isBlank()) return null
        val parts = start.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val minute = parts.getOrNull(1)?.toIntOrNull() ?: 0
        if (hour !in 0..23 || minute !in 0..59) return null
        val at =
            day
                .atTime(hour, minute)
                .atZone(zone)
                .toInstant()
                .toEpochMilli()
        return if (at > now.toEpochMilli()) at else null
    }
}
