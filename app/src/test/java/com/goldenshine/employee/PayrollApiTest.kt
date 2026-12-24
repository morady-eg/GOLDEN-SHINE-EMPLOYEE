package com.goldenshine.employee

import com.goldenshine.employee.data.payroll.ApiException
import com.goldenshine.employee.data.payroll.ApiFailure
import com.goldenshine.employee.data.payroll.ApiReply
import com.goldenshine.employee.data.payroll.ApiTransport
import com.goldenshine.employee.data.payroll.Money
import com.goldenshine.employee.data.payroll.PayrollApi
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The new server's contract, pinned without a network: what the app sends, how a refusal is typed,
 * and the one money conversion. These fail before a screen can be written against a wrong shape.
 */
class PayrollApiTest {

    private class FakeTransport(
        var reply: ApiReply,
        var onCall: (String, String, String?) -> Unit = { _, _, _ -> },
    ) : ApiTransport {
        val calls = mutableListOf<Triple<String, String, String?>>()
        override suspend fun call(method: String, path: String, body: String?): ApiReply {
            calls += Triple(method, path, body)
            onCall(method, path, body)
            return reply
        }
    }

    @Test
    fun `login sends the device with the credentials and keeps the token`() = runBlocking {
        val transport = FakeTransport(
            ApiReply(
                200,
                """{"status":"ok","token":"tok123","expires_at":"2026-12-29T10:52:02Z",
                   "must_change_password":false,
                   "user":{"id":10,"name":"موظف تجريبي","role":"employee","employee_id":10}}""",
            ),
        )
        val api = PayrollApi(transport)
        val reply = api.login("01000000077", "secret123", "dev-1", "Vivo V40")

        assertEquals("POST", transport.calls[0].first)
        assertEquals("/login", transport.calls[0].second)
        val body = transport.calls[0].third.orEmpty()
        assertTrue(body, body.contains("\"mobile\":\"01000000077\""))
        assertTrue(body, body.contains("\"device_id\":\"dev-1\""))
        assertTrue(body, body.contains("\"platform\":\"android\""))

        assertEquals("tok123", reply.token)
        assertEquals("tok123", api.token)
        assertEquals(10L, reply.userId)
        assertEquals(false, reply.mustChangePassword)
    }

    @Test
    fun `a wrong password says the number or password is wrong, not that the session ended`() = runBlocking {
        val transport = FakeTransport(ApiReply(401, """{"status":"error","message":"تعذر تسجيل الدخول"}"""))
        val api = PayrollApi(transport)
        val thrown = runCatching { api.login("01000000077", "wrong", "dev-1", "Vivo") }.exceptionOrNull()

        assertTrue(thrown is ApiException)
        // 23 Dec 2026 — 401 على /login: «الرقم أو كلمة السر غلط»، مش «الجلسة خلصت».
        assertEquals(ApiFailure.BadCredentials, (thrown as ApiException).failure)
        assertEquals("الرقم أو كلمة السر غلط", thrown.message)
        assertEquals(null, api.token)
    }

    @Test
    fun `a lockout with a date instead of seconds never reads as zero`() {
        assertEquals(
            ApiFailure.Locked(null),
            PayrollApi.failureOf(ApiReply(423, """{"status":"locked","retry_after":"2026-12-23T21:00:00Z"}""")),
        )
        assertEquals(
            ApiFailure.Locked(null),
            PayrollApi.failureOf(ApiReply(423, """{"status":"locked","retry_after":0}""")),
        )
        assertEquals(
            ApiFailure.Locked(120),
            PayrollApi.failureOf(ApiReply(423, """{"status":"locked","retry_after":120}""")),
        )
    }

    @Test
    fun `the five refusals the screens act on are typed`() {
        assertEquals(ApiFailure.Unauthorized, PayrollApi.failureOf(ApiReply(401, "{}")))
        assertEquals(
            ApiFailure.MustChangePassword,
            PayrollApi.failureOf(ApiReply(403, """{"status":"must_change_password"}""")),
        )
        assertEquals(
            ApiFailure.DevicePending,
            PayrollApi.failureOf(ApiReply(403, """{"status":"device_pending"}""")),
        )
        assertEquals(
            ApiFailure.Conflict("conflict", "فيه بصمة النهاردة"),
            PayrollApi.failureOf(ApiReply(409, """{"status":"conflict","message":"فيه بصمة النهاردة"}""")),
        )
        assertEquals(
            ApiFailure.Refused("out_of_range", "أنت خارج النطاق"),
            PayrollApi.failureOf(ApiReply(400, """{"status":"out_of_range","message":"أنت خارج النطاق"}""")),
        )
        assertEquals(
            ApiFailure.Locked(120),
            PayrollApi.failureOf(ApiReply(423, """{"status":"locked","retry_after":120}""")),
        )
    }

    @Test
    fun `a server error keeps its own sentence`() {
        val failure = PayrollApi.failureOf(ApiReply(500, """{"status":"error","message":"حصل خطأ"}"""))
        assertTrue(failure is ApiFailure.Server)
        assertEquals("حصل خطأ", (failure as ApiFailure.Server).message)
    }

    @Test
    fun `me reads the shift and the permissions`() = runBlocking {
        val transport = FakeTransport(
            ApiReply(
                200,
                """{"status":"ok",
                   "user":{"id":10,"name":"موظف تجريبي","code":"1010","role":"employee","employee_id":10,
                           "login_mobile":"01000000077","sites":[{"site_id":1,"name":"site A","is_primary":true}],
                           "shift":{"id":4,"name":"shift 12","start_minute":720,"duration_min":480,"status":"open"}},
                   "permissions":[{"key":"checkin","allowed":true},{"key":"expenses","allowed":false}]}""",
            ),
        )
        val me = PayrollApi(transport).me()

        assertEquals(10L, me.userId)
        assertEquals("1010", me.code)
        // `/me` sends the sites as objects, not ids: a parser that reads numbers leaves this empty.
        assertEquals(listOf(1L), me.sites)
        assertEquals("shift 12", me.shift?.name)
        assertEquals(720, me.shift?.startMinute)
        // 23 Dec 2026 — النص للعرض بقى ١٢ ساعة، والدقيقة صفر بتتعرض ساعة بس.
        assertEquals("12 م", me.shift?.start)
        assertEquals(480, me.shift?.durationMinutes)
        assertEquals("open", me.shift?.status)
        assertEquals(true, me.permissions["checkin"])
        assertEquals(false, me.permissions["expenses"])
    }

    @Test
    fun `the older shift spelling still reads, so a server rollback cannot blank it`() = runBlocking {
        val transport = FakeTransport(
            ApiReply(
                200,
                """{"status":"ok","user":{"id":10,"sites":[1],
                   "shift":{"id":4,"name":"shift 12","start":"12:00","duration_minutes":480}}}""",
            ),
        )
        val me = PayrollApi(transport).me()

        assertEquals(listOf(1L), me.sites)
        assertEquals(720, me.shift?.startMinute)
        assertEquals(480, me.shift?.durationMinutes)
    }

    @Test
    fun `money reads piasters as pounds in one place`() {
        // 23 Dec 2026 — الاتجاه الواحد بس: السيرفر بيبعت قروش، والتطبيق بيعرض جنيه.
        assertEquals(250.0, Money.pounds(25000L), 0.0)
        assertEquals(123.45, Money.pounds(12345L), 0.000001)
    }
}
