package com.goldenshine.employee

import com.goldenshine.employee.data.payroll.ApiException
import com.goldenshine.employee.data.payroll.ApiFailure
import com.goldenshine.employee.data.payroll.ApiReply
import com.goldenshine.employee.data.payroll.ApiTransport
import com.goldenshine.employee.data.payroll.PayrollApi
import com.goldenshine.employee.data.payroll.PayrollSession
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The session rules the server enforces, pinned so no screen has to remember them: a password change
 * ends the session, a dead token is dropped rather than retried, and a generic reset answer is not a
 * success. All without a network.
 */
class PayrollSessionTest {

    private class FakeTransport(var reply: ApiReply) : ApiTransport {
        val calls = mutableListOf<Triple<String, String, String?>>()
        override suspend fun call(method: String, path: String, body: String?): ApiReply {
            calls += Triple(method, path, body)
            return reply
        }
    }

    @Test
    fun `changing the password ends the session instead of leaving a dead token`() = runBlocking {
        val transport = FakeTransport(ApiReply(200, """{"status":"ok","reauth_required":true}"""))
        val session = PayrollSession(PayrollApi(transport))
        transport.reply = ApiReply(
            200,
            """{"status":"ok","token":"tok123","expires_at":"2026-12-29T10:52:02Z",
               "must_change_password":false,
               "user":{"id":6,"name":"موظف","role":"employee","employee_id":10}}""",
        )
        session.signIn("01000000077", "secret123", "dev-1", "Vivo")
        assertTrue(session.signedIn)
        transport.reply = ApiReply(200, """{"status":"ok","reauth_required":true}""")

        val reauth = session.changePassword("secret123", "fresh1234")

        assertTrue(reauth)
        assertFalse(session.signedIn)
        assertNull(session.token)
        assertEquals("/change-password", transport.calls.last().second)
    }

    @Test
    fun `a reset answer is passed through as a sentence, never as proof a code was sent`() = runBlocking {
        val sentence = "لو الرقم مسجل هيوصلك كود"
        val transport = FakeTransport(ApiReply(200, """{"status":"ok","message":"$sentence"}"""))
        val session = PayrollSession(PayrollApi(transport))

        val answer = session.forgotPassword("01000000077")

        assertEquals(sentence, answer)
        assertFalse(session.signedIn)
    }

    @Test
    fun `a stored token the server rejects is dropped`() = runBlocking {
        val transport = FakeTransport(
            ApiReply(401, """{"status":"unauthorized","message":"الجلسة خلصت"}"""),
        )
        val session = PayrollSession(PayrollApi(transport))

        val failure = runCatching { session.resume("old-token") }.exceptionOrNull()

        assertTrue(failure is ApiException)
        assertEquals(ApiFailure.Unauthorized, (failure as ApiException).failure)
        assertNull(session.token)
    }

    @Test
    fun `the app version is asked for with this build's version code`() = runBlocking {
        val transport = FakeTransport(
            ApiReply(
                200,
                """{"status":"ok","update_available":true,"update_required":false,
                   "reason":"below_latest",
                   "latest":{"version_code":113,"version_name":"2.27.23",
                             "apk_url":"https://example.com/gs-113.apk","notes":"إصلاحات"}}""",
            ),
        )
        val session = PayrollSession(PayrollApi(transport))

        val version = session.appVersion(113)

        assertTrue(transport.calls.single().second.contains("version_code=113"))
        assertTrue(version.updateAvailable)
        assertFalse(version.updateRequired)
        assertEquals(113, version.versionCode)
        assertEquals("2.27.23", version.versionName)
        assertEquals("https://example.com/gs-113.apk", version.apkUrl)
    }
}

/** The update card: what the server says, and the cases where the app must offer nothing. */
class UpdateRowTest {

    private fun version(
        code: Int,
        available: Boolean = true,
        required: Boolean = false,
        url: String = "https://example.com/gs.apk",
    ) = com.goldenshine.employee.data.payroll.AppVersion(
        updateAvailable = available,
        updateRequired = required,
        reason = "below_latest",
        versionCode = code,
        versionName = "2.$code",
        apkUrl = url,
        notes = "",
    )

    @Test
    fun `a newer build becomes the update card`() {
        val row = com.goldenshine.employee.data.payroll.updateRowOf(version(114), 113)

        assertEquals(114, row?.build)
        assertEquals("2.114", row?.version)
        assertEquals("https://example.com/gs.apk", row?.url)
        assertEquals(false, row?.required)
        assertTrue(row!!.isNewerThan(113))
    }

    @Test
    fun `a mandatory build is required`() {
        val row = com.goldenshine.employee.data.payroll.updateRowOf(version(120, required = true), 113)
        assertEquals(true, row?.required)
    }

    @Test
    fun `the same or an older build offers nothing`() {
        assertNull(com.goldenshine.employee.data.payroll.updateRowOf(version(113), 113))
        assertNull(com.goldenshine.employee.data.payroll.updateRowOf(version(112), 113))
    }

    @Test
    fun `no update and no url both mean no card`() {
        assertNull(
            com.goldenshine.employee.data.payroll.updateRowOf(
                version(120, available = false, required = false), 113,
            ),
        )
        assertNull(com.goldenshine.employee.data.payroll.updateRowOf(version(120, url = ""), 113))
    }
}
