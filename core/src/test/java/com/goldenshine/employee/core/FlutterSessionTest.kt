package com.goldenshine.employee.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The adoption of the Flutter session, tested at the parse boundary.
 *
 * The file reading around it is three lines in [SessionStore.adoptFlutterSession] and needs a real
 * Context; this half is where the ways a session file can be wrong actually live.
 */
class FlutterSessionTest {
    @Test
    fun `reads the four fields the Flutter app wrote`() {
        val json = """{"rt":"refresh-abc","uid":"user-1","phone":"01286067375","pwv":"7"}"""
        val parsed = FlutterSession.parse(json)
        assertEquals("refresh-abc", parsed?.refreshToken)
        assertEquals("user-1", parsed?.userId)
        assertEquals("01286067375", parsed?.phone)
        assertEquals("7", parsed?.pwVersion)
    }

    @Test
    fun `a session without a password version still adopts`() {
        val parsed = FlutterSession.parse("""{"rt":"r","uid":"u","phone":"01000000000"}""")
        assertEquals("u", parsed?.userId)
        assertNull(parsed?.pwVersion)
    }

    @Test
    fun `a session without a refresh token is not adopted`() {
        assertNull(FlutterSession.parse("""{"uid":"u","phone":"01000000000"}"""))
    }

    @Test
    fun `a session without a user id is not adopted`() {
        assertNull(FlutterSession.parse("""{"rt":"r","phone":"01000000000"}"""))
    }

    @Test
    fun `a blank refresh token is not adopted`() {
        assertNull(FlutterSession.parse("""{"rt":"   ","uid":"u"}"""))
    }

    @Test
    fun `garbage is not adopted`() {
        assertNull(FlutterSession.parse("not json at all"))
        assertNull(FlutterSession.parse(""))
        assertNull(FlutterSession.parse(null))
        assertNull(FlutterSession.parse("[1,2,3]"))
    }

    @Test
    fun `extra keys and whitespace are tolerated`() {
        val json = """ {"rt":"  refresh  ","uid":" user ","phone":" 0100 ","pwv":" ","other":42} """
        val parsed = FlutterSession.parse(json)
        assertEquals("refresh", parsed?.refreshToken)
        assertEquals("user", parsed?.userId)
        assertEquals("0100", parsed?.phone)
        assertNull(parsed?.pwVersion)
    }

    @Test
    fun `the Flutter device id is taken as written`() {
        val id = "0123456789abcdef0123456789abcdef"
        assertEquals(id, FlutterSession.parseDeviceId("$id\n"))
    }

    @Test
    fun `a short device id is treated as absent`() {
        assertNull(FlutterSession.parseDeviceId("abc123"))
        assertNull(FlutterSession.parseDeviceId(""))
        assertNull(FlutterSession.parseDeviceId(null))
    }

    @Test
    fun `sixteen characters is the boundary`() {
        assertEquals("0123456789abcdef", FlutterSession.parseDeviceId("0123456789abcdef"))
        assertNull(FlutterSession.parseDeviceId("0123456789abcde"))
    }
}
