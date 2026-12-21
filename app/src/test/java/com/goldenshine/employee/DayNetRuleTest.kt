package com.goldenshine.employee

import com.goldenshine.employee.domain.dayNet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 19 Dec 2026, his decision, and the guard that keeps it honest: an absence costs the day's wage the
 * server returned for the month, and no combination of missing figures may ever turn into a zero the
 * phone made up. A day the server did not price is «—», not «0 EGP».
 */
class DayNetRuleTest {
    @Test
    fun anAbsenceCostsTheWageTheServerSent() {
        assertEquals(-200.0, dayNet("absent", null, null, 200.0)!!, 0.0001)
    }

    @Test
    fun theWageIsWhateverTheServerSaidNeverAConstant() {
        assertEquals(-250.0, dayNet("absent", null, null, 250.0)!!, 0.0001)
        assertEquals(-87.5, dayNet("absent", null, null, 87.5)!!, 0.0001)
    }

    @Test
    fun anAbsenceWithNoWageIsUnknownNeverZero() {
        assertNull(dayNet("absent", null, null, null))
    }

    @Test
    fun aFigureTheServerSentIsPrintedAsItCame() {
        assertEquals(200.0, dayNet("present", 200.0, 200.0, 200.0)!!, 0.0001)
        assertEquals(150.0, dayNet("present", 200.0, 150.0, 200.0)!!, 0.0001)
        assertEquals(200.0, dayNet("rest_paid", 200.0, null, 200.0)!!, 0.0001)
    }

    @Test
    fun aDayWithNoFigureAtAllIsUnknownNeverZero() {
        for (status in listOf("present", "rest_paid", "rest_pending")) {
            assertNull(status, dayNet(status, null, null, 200.0))
        }
        assertNull(dayNet("", null, null, 200.0))
    }

    @Test
    fun nothingEverFallsBackToZero() {
        // Every status, every wage, and a day row with no figure: the answer is a number only when the
        // server gave one, and it is never 0.0 by default. This is the guard the review asked for.
        for (status in listOf("present", "rest_paid", "rest_pending", "absent", "")) {
            for (wage in listOf(null, 200.0)) {
                val net = dayNet(status, null, null, wage)
                val expected = if (status == "absent" && wage != null) -wage else null
                if (expected == null) {
                    assertNull("$status/$wage", net)
                } else {
                    assertEquals("$status/$wage", expected, net!!, 0.0001)
                }
            }
        }
    }
}
