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
        // 23 Dec 2026 — نفس قارئ الوقت الوحيد (`ShiftCoverage.minutesOfDay`) بدل التقسيم اليدوي.
        // قبل كده «9:30 م» كانت تطلع 9:00 صباحًا: الدقيقة كانت تفشل ترجع 0، والمنبه يضرب في
        // الوقت الغلط بصمت.
        val minutes = ShiftCoverage.minutesOfDay(start) ?: return null
        val at =
            day
                .atTime(minutes / 60, minutes % 60)
                .atZone(zone)
                .toInstant()
                .toEpochMilli()
        return if (at > now.toEpochMilli()) at else null
    }
}
