package com.goldenshine.employee.domain

import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Whether the last check-in still covers the shift running now, ported from `currentShiftEntry` in
 * the Flutter repository. A night shift that started yesterday covers the early hours of today, so
 * the person must not be offered a second check-in; the card comes back 30 minutes before the next
 * scheduled shift starts.
 */
object ShiftCoverage {
    /**
     * How long before the next shift the check-in button comes back, in minutes.
     *
     * One number, used by the coverage rule above and by the sentence the app shows, so the two can
     * never disagree. Mohammed set it to a quarter of an hour on 14 December 2026: «مش عاوزين بقى
     * الزرار ده يظهر تاني الا قبل ميعاد الوردية الجديدة بربع ساعة مثلا».
     */
    const val NEXT_SHIFT_WINDOW_MINUTES = 15

    /**
     * 112: how long a check-in on record keeps the card closed when the shift's start cannot be read.
     *
     * Reopening the button is the dangerous direction: it tells a technician who is already in his
     * shift to check in again, and the server then refuses the duplicate. A start that cannot be read
     * is not a reason to reopen, so a row on record holds the card closed for as long as a shift could
     * still be running. One working day, the same ceiling the coverage rule already uses.
     */
    const val UNREADABLE_START_HOLD_HOURS = 12L

    fun covers(
        lastDate: String,
        lastTime: String,
        shiftStart: String?,
        now: LocalDateTime,
        dayOff: Int,
        swappedTo: Set<String> = emptySet(),
        movedAwayFrom: Set<String> = emptySet(),
    ): Boolean {
        val startMinutes = minutesOfDay(shiftStart)
        val checkMinutes = minutesOfDay(lastTime) ?: return false
        val date = runCatching { LocalDate.parse(lastDate) }.getOrNull() ?: return false
        var lastAt = date.atStartOfDay().plusMinutes(checkMinutes.toLong())
        if (startMinutes == null) {
            // 112: no readable start is not "no shift". See UNREADABLE_START_HOLD_HOURS.
            return now.isBefore(lastAt.plusHours(UNREADABLE_START_HOLD_HOURS))
        }
        // The server dates a post-midnight check-in by the day the shift started, so 00:10 belongs
        // to the following calendar day.
        if (startMinutes - checkMinutes > 12 * 60) lastAt = lastAt.plusDays(1)
        if (lastAt.isAfter(now)) return false

        var start = date.atStartOfDay().plusMinutes(startMinutes.toLong())
        if (lastAt.isAfter(start.plusHours(12))) start = start.plusDays(1)
        if (start.isAfter(lastAt.plusHours(12))) start = start.minusDays(1)

        // The next scheduled start: the next day that is not his weekly day off.
        var next = start.plusDays(1)
        var guard = 0
        while (guard < 7 && CheckInPolicy.isDayOff(dayOff, next.toLocalDate(), swappedTo, movedAwayFrom)) {
            next = next.plusDays(1)
            guard++
        }
        return now.isBefore(next.minusMinutes(NEXT_SHIFT_WINDOW_MINUTES.toLong()))
    }

    /**
     * 23 Dec 2026 — بتقرا الشكل اللي التطبيق بيعرضه (`7:58 ص` · `12:30 م`) والشكل القديم
     * `HH:mm` (`07:58` · `23:59`) كمان.
     *
     * قبل كده كانت بتقرا ٢٤ ساعة بس: `"7:58 ص"` كانت بترجع null، فـ[checkInRowForCard] كانت
     * ترجّع false دايمًا، والوردية الليلية بعد نص الليل كان الكارت يقول «سجّل حضوري» للموظف اللي
     * بصم خلاص، والسيرفر يرد `409`.
     */
    internal fun minutesOfDay(text: String?): Int? {
        if (text.isNullOrBlank()) return null
        val raw = text.trim()
        val pm = raw.contains("م")
        val am = raw.contains("ص")
        val clock = raw.replace("م", "").replace("ص", "").trim()
        val parts = clock.split(":")
        var hour = parts[0].trim().toIntOrNull() ?: return null
        // «7 ص» — الدقيقة صفر بتتعرض ساعة بس، فمفيش «:».
        val minute = if (parts.size < 2) 0 else parts[1].trim().take(2).toIntOrNull() ?: return null
        if (minute !in 0..59) return null
        if (am || pm) {
            // ١٢ ساعة: ١٢ ص = ٠، ١٢ م = ١٢، وباقي الصباح زي ما هو، وباقي المساء + ١٢.
            if (hour !in 1..12) return null
            hour %= 12
            if (pm) hour += 12
        }
        if (hour !in 0..23) return null
        return hour * 60 + minute
    }
}
