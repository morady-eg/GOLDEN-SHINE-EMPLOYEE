package com.goldenshine.employee

import com.goldenshine.employee.domain.AttendanceRules
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Test

/** W2: which shift applies decides the start time, so the resolution order is the money. */
class ShiftRulesTest {
    private val rules =
        AttendanceRules.from(
            Json
                .parseToJsonElement(
                    """
                    {"start":{"صباحي":"08:00","مسائي":"16:00","ليلي":"22:00"},
                     "grace":{"صباحي":5},
                     "shifts":[{"id":"s1","name":"صباحي","start":"08:00","grace":5},
                               {"id":"s2","name":"مسائي","start":"16:00","grace":0},
                               {"id":"s3","name":"ليلي","start":"22:00","grace":0}],
                     "assign":{"day":{"e1|2026-12-10":"s3"},"emp":{"e2":"s2"},"site":{"st1":"s2"}}}
                    """.trimIndent(),
                ).jsonObject,
        )

    @Test
    fun theDayOverrideWins() {
        assertEquals("ليلي", rules.shiftNameFor("e1", "صباحي", "2026-12-10", "st1"))
    }

    @Test
    fun theProfileShiftWinsOverAnAssignment() {
        assertEquals("صباحي", rules.shiftNameFor("e1", "صباحي", "2026-12-11", "st1"))
    }

    /** 16 Dec 2026: the profile shift given as a name still wins over every assignment. */
    @Test
    fun theProfileShiftGivenByNameWinsToo() {
        assertEquals("صباحي", rules.shiftNameFor("e4", "صباحي", "2026-12-11", "st1"))
    }

    @Test
    fun theProfileShiftGivenByIdWins() {
        assertEquals("صباحي", rules.shiftNameFor("e5", "s1", "2026-12-11", "st1"))
    }

    /** A name this month's rules do not know changes nothing: the assignments decide, as before. */
    @Test
    fun anUnknownProfileShiftFallsThrough() {
        assertEquals("مسائي", rules.shiftNameFor("e6", "وردية مش موجودة", "2026-12-11", "st1"))
    }

    @Test
    fun noProfileShiftLeavesTheAssignmentsToDecide() {
        assertEquals("مسائي", rules.shiftNameFor("e7", "", "2026-12-11", "st1"))
    }

    @Test
    fun anEmployeeAssignmentWinsOverTheSite() {
        assertEquals("مسائي", rules.shiftNameFor("e2", "", "2026-12-11", "st1"))
    }

    @Test
    fun theSiteAssignmentIsLast() {
        assertEquals("مسائي", rules.shiftNameFor("e3", "", "2026-12-11", "st1"))
    }

    @Test
    fun theStartComesFromTheResolvedShift() {
        val name = rules.shiftNameFor("e1", "صباحي", "2026-12-11", "")!!
        assertEquals("08:00", rules.startOf(name))
    }
}
