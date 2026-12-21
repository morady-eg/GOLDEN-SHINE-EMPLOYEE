package com.goldenshine.employee

import com.goldenshine.employee.core.GsError
import com.goldenshine.employee.data.accuracyRefusal
import com.goldenshine.employee.data.missingRpcFunction
import com.goldenshine.employee.data.siteHereBody
import com.goldenshine.employee.domain.SiteHere
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 118: the two things that can go wrong quietly around the card's site read, tested without a server.
 *
 * The body has to carry the fix's accuracy (a call without it measures as a perfect fix and the
 * in-range list narrows to nothing), and the fallback has to fire on exactly the one failure that
 * means "this project has no four-argument site_here" — not on every refusal, or a real refusal would
 * be retried and hidden.
 */
class SiteHereRpcTest {
    @Test
    fun `the body carries the accuracy of the fix`() {
        val body = siteHereBody(31.2, 29.9, 12.5)
        assertEquals(31.2, body["p_lat"]!!.jsonPrimitive.content.toDouble(), 0.000001)
        assertEquals(29.9, body["p_lon"]!!.jsonPrimitive.content.toDouble(), 0.000001)
        assertEquals(12.5, body["p_acc"]!!.jsonPrimitive.content.toDouble(), 0.000001)
    }

    @Test
    fun `a fix with no accuracy sends a null, not a zero`() {
        val body = siteHereBody(31.2, 29.9, null)
        assertEquals("null", body["p_acc"]!!.jsonPrimitive.content)
    }

    @Test
    fun `the missing-function fallback fires only on the two shapes of that failure`() {
        assertTrue(missingRpcFunction(GsError("nope", status = 400, raw = """{"code":"PGRST202"}""")))
        assertTrue(missingRpcFunction(GsError("nope", raw = "Could not find the function public.site_here")))
    }

    @Test
    fun `the fallback stays off for every other refusal, including a bare 404`() {
        // 118: a bare 404 used to trigger the retry. It also comes back for a refused or missing
        // object, so retrying on it would hide a real refusal behind a second call.
        assertFalse(missingRpcFunction(GsError("not found", status = 404)))
        assertFalse(missingRpcFunction(GsError("no position", permanent = true, status = 400, raw = """{"code":"P0001"}""")))
        assertFalse(missingRpcFunction(GsError("denied", status = 401, raw = """{"code":"42501"}""")))
        assertFalse(missingRpcFunction(GsError("offline", status = 0)))
        assertFalse(missingRpcFunction(GsError("server", status = 500, raw = "internal")))
    }

    @Test
    fun `the accuracy gate matches the check-in's own limits`() {
        assertNull(accuracyRefusal(8.0))
        assertNull(accuracyRefusal(60.0))
        assertNull(accuracyRefusal(1.0))
        assertEquals("دقة الموقع ضعيفة. اخرج لمكان مفتوح وحاول مرة أخرى", accuracyRefusal(null))
        assertEquals("دقة الموقع ضعيفة. اخرج لمكان مفتوح وحاول مرة أخرى", accuracyRefusal(0.0))
        assertEquals("دقة الموقع ضعيفة. اخرج لمكان مفتوح وحاول مرة أخرى", accuracyRefusal(-3.0))
        assertEquals("دقة الموقع ضعيفة. اخرج لمكان مفتوح وحاول مرة أخرى", accuracyRefusal(Double.NaN))
        assertEquals("دقة الموقع ضعيفة. اخرج لمكان مفتوح وحاول مرة أخرى", accuracyRefusal(60.5))
        assertEquals("قراءة الموقع غير موثوقة", accuracyRefusal(0.4))
    }

    @Test
    fun `a list entry with no distance, no radius or no name is dropped`() {
        val raw =
            """
            {"ok":true,"site_id":"site-1","site_name":"المستشفى","distance_m":4.6,"radius_m":150,
             "in_range":true,"shift_id":"s2","shift_name":"وردية 11 م","shift_open":true,
             "in_range_count":-2,
             "in_range_sites":[
               {"site_id":"a","site_name":"كامل","point_no":1,"distance_m":4.6,"radius_m":150},
               {"site_id":"b","site_name":"بدون مسافة","point_no":1,"radius_m":150},
               {"site_id":"c","site_name":"بدون نطاق","point_no":1,"distance_m":4.6},
               {"site_id":"d","site_name":"","point_no":1,"distance_m":4.6,"radius_m":150}
             ]}
            """.trimIndent()
        val at = SiteHere.fromJson(raw)!!
        assertEquals(1, at.inRangeSites.size)
        assertEquals("a", at.inRangeSites[0].siteId)
        // A negative count from the server must not read as "minus two sites".
        assertEquals(0, at.inRangeCount)
    }

    @Test
    fun `the 118 answer is read whole`() {
        val raw =
            """
            {"ok":true,"site_id":"site-1","site_name":"المستشفى","point_no":1,
             "distance_m":4.6,"radius_m":150,"in_range":true,
             "shift_id":"s2","shift_name":"وردية 11 م","shift_start":"23:00","shift_open":true,
             "slack_m":25,"own_site_only":true,"own_site_id":"site-1","in_range_count":2,
             "in_range_sites":[
               {"site_id":"site-1","site_name":"المستشفى","point_no":1,"distance_m":4.6,
                "radius_m":150,"shift_id":"s2","shift_name":"وردية 11 م","shift_start":"23:00","shift_open":true},
               {"site_id":"site-2","site_name":"المعرض","point_no":2,"distance_m":80.0,
                "radius_m":150,"shift_id":"sh0700","shift_name":"وردية 7 ص","shift_start":"07:00","shift_open":false}
             ]}
            """.trimIndent()
        val at = SiteHere.fromJson(raw)!!
        assertTrue(at.ok)
        assertEquals("site-1", at.siteId)
        assertTrue(at.inRange)
        assertTrue(at.shiftOpen)
        assertEquals(2, at.inRangeCount)
        assertEquals(2, at.inRangeSites.size)
        assertEquals("site-2", at.inRangeSites[1].siteId)
        assertEquals(2, at.inRangeSites[1].pointNo)
        assertFalse(at.inRangeSites[1].shiftOpen)
        assertEquals(25.0, at.slackM!!, 0.000001)
        assertTrue(at.ownSiteOnly)
        assertEquals("site-1", at.ownSiteId)
    }

    @Test
    fun `a 117 answer still reads, with the new fields absent`() {
        val raw =
            """
            {"ok":true,"site_id":"site-1","site_name":"المستشفى","point_no":1,"distance_m":0,
             "radius_m":150,"in_range":true,"shift_id":"s2","shift_name":"وردية 11 م",
             "shift_start":"23:00","shift_open":false}
            """.trimIndent()
        val at = SiteHere.fromJson(raw)!!
        assertTrue(at.ok)
        assertEquals(0, at.inRangeCount)
        assertTrue(at.inRangeSites.isEmpty())
        assertNull(at.slackM)
        assertFalse(at.ownSiteOnly)
        assertNull(at.ownSiteId)
    }

    @Test
    fun `no position is a reason, not a site`() {
        val at = SiteHere.fromJson("""{"ok":false,"reason":"no_position"}""")!!
        assertFalse(at.ok)
        assertEquals("no_position", at.reason)
        assertEquals("", at.siteId)
    }

    @Test
    fun `a body that is not json is not a site`() {
        assertNull(SiteHere.fromJson("<html>502</html>"))
    }
}
