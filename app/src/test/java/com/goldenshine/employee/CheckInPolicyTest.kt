package com.goldenshine.employee

import com.goldenshine.employee.domain.CheckInPolicy
import com.goldenshine.employee.domain.Fix
import com.goldenshine.employee.domain.Site
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CheckInPolicyTest {
    private fun site(
        id: String = "s1",
        lat: Double = 31.2001,
        lon: Double = 29.9187,
        radius: Double = 200.0,
    ) = Site(
        id = id,
        name = "مخزن سموحة",
        city = "الإسكندرية",
        status = "active",
        lat = lat,
        lon = lon,
        radiusMeters = radius,
        p2Name = "",
        p2Lat = null,
        p2Lon = null,
        p2RadiusMeters = null,
    )

    private fun fix(
        lat: Double,
        lon: Double,
        accuracy: Double = 10.0,
        mocked: Boolean = false,
    ) = Fix(lat = lat, lon = lon, accuracyMeters = accuracy, mocked = mocked, ageMillis = 1_000)

    @Test
    fun `distance between two points about 111 km apart`() {
        val d = CheckInPolicy.distanceMeters(31.0, 29.0, 32.0, 29.0)
        assertTrue("expected about 111 km, was $d", d in 110_000.0..112_000.0)
    }

    /**
     * 18 Dec 2026, the owner's rule: the phone never refuses a punch. Every reading below produces a
     * target to send and, at most, a note to show — the decision itself is the server's.
     */
    @Test
    fun `the second point of a site is not a place to check in`() {
        val twoPoint =
            site().copy(
                p2Name = "فرع تاني",
                p2Lat = 31.3000,
                p2Lon = 29.9187,
                p2RadiusMeters = 200.0,
            )
        val nearSecond = fix(31.3001, 29.9187)
        val target = CheckInPolicy.evaluate(nearSecond, listOf(twoPoint))
        // Out of range, so the note says how far — and the punch still goes up.
        assertNotNull(target.hint)
        assertNotNull(target.site)
    }

    @Test
    fun `inside the radius sends the site with no note`() {
        val target = CheckInPolicy.evaluate(fix(31.2005, 29.9190), listOf(site()))
        assertEquals("s1", target.site?.id)
        assertNull(target.hint)
    }

    @Test
    fun `far away still sends, with the distance as a note`() {
        val target = CheckInPolicy.evaluate(fix(31.2600, 29.9800), listOf(site()))
        assertNotNull(target.site)
        assertTrue("the note names the distance", target.hint?.contains("م") == true)
    }

    @Test
    fun `weak accuracy is a note, never a refusal`() {
        val target = CheckInPolicy.evaluate(fix(31.2001, 29.9187, accuracy = 120.0), listOf(site()))
        assertNotNull(target.site)
        assertTrue(target.hint?.contains("دقتك ضعيفة") == true)
    }

    @Test
    fun `a stale fix says so and is still sent`() {
        val stale = fix(31.2001, 29.9187, accuracy = 10.0).copy(ageMillis = CheckInPolicy.MAX_FIX_AGE_MILLIS + 1)
        val target = CheckInPolicy.evaluate(stale, listOf(site()))
        assertTrue("the note says the reading is old", target.hint?.contains("قديمة") == true)
        assertNotNull(target.site)
    }

    @Test
    fun `mocked position is a note, never a refusal`() {
        val target = CheckInPolicy.evaluate(fix(31.2001, 29.9187, mocked = true), listOf(site()))
        assertNotNull(target.site)
        assertTrue(target.hint?.contains("وهمي") == true)
    }

    @Test
    fun `slack never exceeds 75 metres`() {
        assertEquals(10.0, CheckInPolicy.slackFor(10.0), 0.001)
        assertEquals(75.0, CheckInPolicy.slackFor(90.0), 0.001)
    }

    @Test
    fun `a fix just outside the radius is inside when the reading is weak`() {
        // about 230 m north of the site, radius 200 m, accuracy 40 m -> inside 200 + 40
        val target = CheckInPolicy.evaluate(fix(31.2022, 29.9187, accuracy = 40.0), listOf(site()))
        assertEquals("s1", target.site?.id)
    }

    @Test
    fun `no site at all still sends, with a note`() {
        val target = CheckInPolicy.evaluate(fix(31.2, 29.9), emptyList())
        assertNull(target.site)
        assertNotNull(target.hint)
    }

    @Test
    fun `clock within two minutes passes`() {
        assertTrue(CheckInPolicy.clockAcceptable(0))
        assertTrue(CheckInPolicy.clockAcceptable(2))
        assertTrue(CheckInPolicy.clockAcceptable(-2))
        assertFalse(CheckInPolicy.clockAcceptable(3))
    }

    @Test
    fun `day off honours a swap`() {
        // 2026-12-11 is a Friday, day 5
        val friday = LocalDate.of(2026, 12, 11)
        assertTrue(CheckInPolicy.isDayOff(5, friday))
        assertFalse(CheckInPolicy.isDayOff(5, friday, movedAwayFrom = setOf("2026-12-11")))
        assertTrue(CheckInPolicy.isDayOff(5, friday, swappedTo = setOf("2026-12-11")))
        assertFalse(CheckInPolicy.isDayOff(0, friday))
    }
}
