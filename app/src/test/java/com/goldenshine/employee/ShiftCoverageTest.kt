package com.goldenshine.employee

import com.goldenshine.employee.domain.ShiftCoverage
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

/** A night shift that started yesterday still covers the early hours of today. */
class ShiftCoverageTest {
    @Test
    fun aMorningShiftIsCoveredUntilTheNextMorning() {
        assertTrue(ShiftCoverage.covers("2026-12-10", "08:00", "08:00", LocalDateTime.of(2026, 12, 10, 14, 0), 0))
    }

    @Test
    fun theCardComesBackAFifteenMinutesBeforeTheNextShift() {
        // Mohammed set the window to a quarter of an hour on 14 December 2026. At 07:44 the button is
        // back; at 07:45 the shift is considered covered and it is not.
        assertTrue(ShiftCoverage.covers("2026-12-10", "08:00", "08:00", LocalDateTime.of(2026, 12, 11, 7, 44), 0))
        assertFalse(ShiftCoverage.covers("2026-12-10", "08:00", "08:00", LocalDateTime.of(2026, 12, 11, 7, 45), 0))
    }

    @Test
    fun aNightShiftThatCrossedMidnightStillCoversNow() {
        assertTrue(ShiftCoverage.covers("2026-12-10", "22:05", "22:00", LocalDateTime.of(2026, 12, 11, 1, 0), 0))
    }

    @Test
    fun aCheckInThatHasNotHappenedYetCoversNothing() {
        assertFalse(ShiftCoverage.covers("2026-12-10", "22:05", "22:00", LocalDateTime.of(2026, 12, 10, 21, 0), 0))
    }

    /**
     * 112. Before this build an unreadable start returned false, which reopened the button in the
     * middle of the technician's own shift. The dangerous direction is reopening, so a row on record
     * now holds the card closed for as long as a shift could still be running.
     */
    @Test
    fun aMissingShiftStartKeepsTheCardClosedWhileAShiftCouldStillBeRunning() {
        assertTrue(ShiftCoverage.covers("2026-12-10", "08:00", null, LocalDateTime.of(2026, 12, 10, 12, 0), 0))
        assertTrue(ShiftCoverage.covers("2026-12-10", "23:05", null, LocalDateTime.of(2026, 12, 11, 6, 0), 0))
    }

    @Test
    fun aMissingShiftStartReopensTheCardOnceAWholeDayHasPassed() {
        assertFalse(ShiftCoverage.covers("2026-12-10", "08:00", null, LocalDateTime.of(2026, 12, 11, 9, 0), 0))
        assertFalse(ShiftCoverage.covers("2026-12-10", "08:00", "", LocalDateTime.of(2026, 12, 11, 9, 0), 0))
    }

    /**
     * The exact case from 14 December 2026, 04:19: his last row is 13/12 at 10:04 and today's shift is
     * 09:00. The next shift starts at 09:00 today, so the window opens at 08:45 and the button must
     * still be gone at 04:19. A row from yesterday is the normal case, not an edge: a post-midnight
     * check-in is filed on the day the shift started.
     */
    @Test
    fun aRowFromYesterdayHoldsTheCardClosedBeforeTodaysShift() {
        assertTrue(ShiftCoverage.covers("2026-12-13", "10:04", "09:00", LocalDateTime.of(2026, 12, 14, 4, 19), 0))
        // Same row, a quarter of an hour before today's 09:00: the button is back.
        assertFalse(ShiftCoverage.covers("2026-12-13", "10:04", "09:00", LocalDateTime.of(2026, 12, 14, 8, 45), 0))
    }

    /** The live row's real names are what the card resolves; the version only carries the old ones. */
    @Test
    fun aRealShiftNameFromTheLiveRowCoversTheShift() {
        assertTrue(ShiftCoverage.covers("2026-12-10", "09:05", "09:00", LocalDateTime.of(2026, 12, 10, 15, 0), 0))
        assertTrue(ShiftCoverage.covers("2026-12-10", "09:05", "09:00", LocalDateTime.of(2026, 12, 11, 8, 44), 0))
        assertFalse(ShiftCoverage.covers("2026-12-10", "09:05", "09:00", LocalDateTime.of(2026, 12, 11, 8, 45), 0))
    }
}
