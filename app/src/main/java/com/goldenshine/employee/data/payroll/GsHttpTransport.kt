package com.goldenshine.employee.data.payroll

import com.goldenshine.employee.core.GsError
import com.goldenshine.employee.core.GsHttp
import io.ktor.http.HttpMethod

/**
 * The production door to `GOLDEN SHINE PAYROLL SYSTEM`, on top of the app's one HTTP client.
 *
 * Nothing here decides anything: it moves bytes and reports the status the server sent, so the rules
 * stay in [PayrollApi] where they are tested. The Supabase `apikey` header the shared client adds is
 * ignored by the worker; the bearer token is the one this class is given.
 */
class GsHttpTransport(
    private val http: GsHttp,
    /** The worker's bearer token, read fresh on every call so a re-login takes effect at once. */
    private val token: () -> String? = { null },
) : ApiTransport {

    override suspend fun call(method: String, path: String, body: String?): ApiReply {
        http.accessToken = token()
        val verb = when (method.uppercase()) {
            "GET" -> HttpMethod.Get
            "POST" -> HttpMethod.Post
            "PATCH" -> HttpMethod.Patch
            "PUT" -> HttpMethod.Put
            "DELETE" -> HttpMethod.Delete
            else -> throw GsError("طريقة غير معروفة: $method", permanent = true)
        }
        return try {
            // 22 Dec 2026 — الحالة الحقيقية مش 200 دايمًا: البصمة بترد 201 أو 202، والتكرار 200.
            var status = 200
            val text = http.call(verb, path.trimStart('/'), body, onStatus = { status = it })
            ApiReply(status, text)
        } catch (e: GsError) {
            // A refusal is data, not an exception: the caller needs the status to tell 409 from 403.
            ApiReply(if (e.status > 0) e.status else 0, e.raw.ifBlank { """{"message":"${e.message}"}""" })
        }
    }
}
