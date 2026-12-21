package com.goldenshine.employee

import com.goldenshine.employee.data.AppState
import com.goldenshine.employee.domain.AttendanceRules
import com.goldenshine.employee.domain.Profile
import com.goldenshine.employee.domain.ShiftDef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 112: where the card's shift start comes from.
 *
 * The version in force carries only «صباحي» and «مسائي» and no technician is on either name, so every
 * start resolved from the version alone was null and the card could never close. The live
 * `app_settings.attend_rules` row carries the real shifts, and it is what these tests pin down.
 */
class LiveShiftStartTest {
    private val me =
        Profile(
            id = "emp-1",
            name = "مصطفى",
            phone = "01286067375",
            role = null,
            city = "الإسكندرية",
            active = true,
            siteId = "site-1",
            jobTitle = "فني",
            shift = "وردية 9 ص",
            dayOff = 5,
            mustChangePassword = false,
        )

    /** The version exactly as the server has it: the two retired names and nothing else. */
    private val versioned =
        AttendanceRules(
            shifts = listOf(ShiftDef(name = "صباحي", start = "08:00", grace = 15)),
            startByShift = mapOf("صباحي" to "08:00", "مسائي" to "16:00"),
            versioned = true,
        )

    @Test
    fun `the live row supplies the start the version does not have`() {
        val state =
            AppState(
                profile = me,
                rules = versioned,
                liveShiftStarts = mapOf("وردية 9 ص" to "09:00", "s1" to "09:00"),
            )
        assertEquals("09:00", state.shiftStartOf("وردية 9 ص"))
        assertEquals("09:00", state.shiftStartOf("s1"))
        // A shift the live row does not name still falls back to the version.
        assertEquals("08:00", state.shiftStartOf("صباحي"))
        assertNull(state.shiftStartOf("وردية مجهولة"))
        assertNull(state.shiftStartOf(null))
    }

    @Test
    fun `without the live row the real shift has no readable start`() {
        val state = AppState(profile = me, rules = versioned)
        assertNull(state.shiftStartOf(me.shift))
    }
}
