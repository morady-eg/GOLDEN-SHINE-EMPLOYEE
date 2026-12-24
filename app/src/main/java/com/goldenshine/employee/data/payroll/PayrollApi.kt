package com.goldenshine.employee.data.payroll

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/**
 * One HTTP answer, already read as text. The transport is an interface so every rule below can be
 * tested without a server, and so the one production implementation can stay a thin wrapper.
 */
data class ApiReply(val status: Int, val body: String)

interface ApiTransport {
    suspend fun call(method: String, path: String, body: String?): ApiReply
}

/** A 2xx answer, with the status kept because the caller may need to tell 201 from 200. */
data class ParsedReply(val status: Int, val body: JsonObject)

/** What went wrong, as the new server says it: `{"status":"...","message":"...","hint":"?"}`. */
sealed interface ApiFailure {
    /** 401: the token is gone or the session expired. The app must sign in again. */
    data object Unauthorized : ApiFailure

    /** 403 `must_change_password`: every route is closed until the password changes. */
    data object MustChangePassword : ApiFailure

    /** 403 `device_pending`: this phone is waiting for the operations manager. */
    data object DevicePending : ApiFailure

    /** 409: the same request already exists (check-in today, expense today, locked month). */
    data class Conflict(val status: String, val message: String) : ApiFailure

    /**
     * 23 Dec 2026 — 401 على `/login` معناها «الرقم أو كلمة السر غلط»، ومش «الجلسة خلصت».
     * الاتنين 401، والفرق إن هنا مفيش جلسة أصلًا تتقفل.
     */
    data object BadCredentials : ApiFailure

    /** 423: too many attempts. `retryAfter` بالثواني، و`null` لما السيرفر مابعتش رقم مفهوم. */
    data class Locked(val retryAfter: Int?) : ApiFailure

    /** 400 with a machine-readable reason: `weak_gps`, `out_of_range`, `amount_over_base`, … */
    data class Refused(val status: String, val message: String) : ApiFailure

    /** Anything else the server said, kept as its own sentence. */
    data class Server(val httpStatus: Int, val status: String, val message: String) : ApiFailure
}

class ApiException(val failure: ApiFailure) : Exception(
    when (failure) {
        ApiFailure.Unauthorized -> "الجلسة خلصت. سجّل دخولك تاني."
        ApiFailure.BadCredentials -> "الرقم أو كلمة السر غلط"
        ApiFailure.MustChangePassword -> "لازم تغيّر كلمة السر الأول."
        ApiFailure.DevicePending -> "الجهاز مستني موافقة مدير النظام."
        is ApiFailure.Conflict -> failure.message.ifBlank { "الطلب موجود بالفعل." }
        is ApiFailure.Locked ->
            failure.retryAfter
                ?.let { "محاولات كتير. استنى $it ثانية وجرّب تاني." }
                ?: "محاولات كتير. استنى شوية وجرّب تاني."
        is ApiFailure.Refused -> failure.message.ifBlank { "الطلب مرفوض." }
        is ApiFailure.Server -> failure.message.ifBlank { "السيرفر رد بحاجة مش مفهومة." }
    },
)

/**
 * One shift as `/me` reports it. The server sends `start_minute` (minutes from midnight, computed in
 * Cairo) and `duration_min`; the older `start`/`duration_minutes` spelling is still read so a server
 * rollback cannot leave the app with a blank shift.
 */
data class MeShift(
    val id: Long,
    val name: String,
    val startMinute: Int,
    val durationMinutes: Int,
    val status: String,
) {
    /**
     * 23 Dec 2026 — الوقت جاهز للعرض من الأول (`7 ص` / `7:30 ص`)، من نفس دالة الوقت الوحيدة.
     * السيرفر بيبعت الدقايق (`start_minute`) وهي المرجع؛ ده نص عرض بس، ومفيش مكان يقدر
     * يطبع ٢٤ ساعة لو عرضه مباشرة.
     */
    val start: String
        get() = com.goldenshine.employee.core.GsClock.clockText(startMinute / 60, startMinute % 60)
}

/** The signed-in person, as `GET /me` reports him. */
data class Me(
    val userId: Long,
    val name: String,
    val code: String,
    val role: String,
    val employeeId: Long?,
    val loginMobile: String,
    val sites: List<Long>,
    val shift: MeShift?,
    val permissions: Map<String, Boolean>,
    /** The employee's job title, as the employee file holds it. */
    val jobTitle: String = "",
    /**
     * The day off, 0..6 with **0 = Sunday**, or null when it was never set. Null and 0 are different
     * answers: 0 is a real day off, so it must never be filled in with a default.
     */
    val dayOff: Int? = null,
    /** `sites[].name` keyed by `sites[].site_id`; display only, the ids stay the reference. */
    val siteNames: Map<Long, String> = emptyMap(),
    /** `sites[is_primary].site_id`, or the first site when the server marked none. */
    val primarySiteId: Long? = null,
    /** 22 Dec 2026 — `has_photo` من `/me`: الحقيقة اللي الشاشة بتعتمد عليها، مش الرابط. */
    val hasPhoto: Boolean = false,
    /** `photo_updated_at`: بيتغير مع كل صورة، وبيخلي الكاش المحلي يعرف إن الصورة اتغيرت. */
    val photoUpdatedAt: String = "",
    /**
     * 23 Dec 2026 — حالة الموظف (`employee_status`) لما السيرفر يبعتها في `/me`.
     * فاضية معناها «السيرفر مابعتش»، مش «موقوف».
     */
    val employeeStatus: String = "",
    /**
     * 23 Dec 2026 — اليوم من السيرفر: `today_date`، و`today_status` (`present` · `not_checked_in` ·
     * `leave` · `leave_pending` · `rest` · `before_hire` · `suspended` · `left`)، و`can_check_in`،
     * و`can_check_in_reason` (`already_checked_in` · `approved_leave` · `day_off` · `month_closed` ·
     * `account_suspended` · `account_left` · `before_hire` · `no_employee_file`).
     * التطبيق مابيحسبش حالة اليوم من ساعته ولا من `day_off`.
     */
    val todayDate: String = "",
    val todayStatus: String = "",
    val canCheckIn: Boolean? = null,
    val canCheckInReason: String = "",
)

data class LoginReply(
    val token: String,
    val expiresAt: String,
    val mustChangePassword: Boolean,
    val userId: Long,
    val name: String,
    val role: String,
    val employeeId: Long?,
)

/**
 * The new server's own client: `GOLDEN SHINE PAYROLL SYSTEM`.
 *
 * Three rules are enforced here and nowhere else, so no screen can get them wrong:
 *  - **money is piasters on the wire** and pounds in the app: [Money] is the only converter;
 *  - **every refusal is one of the typed failures above**, never a raw body a screen has to read;
 *  - **the clock, the work date and the month come from the server**, never from the phone.
 */
class PayrollApi(private val transport: ApiTransport) {

    /** Kept here so a call site cannot forget it; the transport adds it as a Bearer header. */
    var token: String? = null
        private set

    suspend fun login(
        mobile: String,
        password: String,
        deviceId: String,
        deviceName: String,
        platform: String = "android",
    ): LoginReply {
        // 23 Dec 2026 — 401 على الدخول معناه الرقم أو كلمة السر غلط، مش جلسة خلصت.
        val reply =
            try {
                send(
                    "POST", "/login",
                    buildJsonObject {
                        put("mobile", mobile)
                        put("password", password)
                        put("device_id", deviceId)
                        put("device_name", deviceName)
                        put("platform", platform)
                    },
                )
            } catch (e: ApiException) {
                if (e.failure == ApiFailure.Unauthorized) throw ApiException(ApiFailure.BadCredentials) else throw e
            }
        val body = reply.json()
        val user = body["user"]?.jsonObject
        val fresh = body["token"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
            ?: throw ApiException(ApiFailure.Server(reply.status, "", "رد الدخول مش كامل"))
        token = fresh
        return LoginReply(
            token = fresh,
            expiresAt = body["expires_at"]?.jsonPrimitive?.content.orEmpty(),
            mustChangePassword = body["must_change_password"]?.jsonPrimitive?.booleanOrNull ?: false,
            userId = user?.get("id")?.jsonPrimitive?.longOrNull ?: 0L,
            name = user?.get("name")?.jsonPrimitive?.content.orEmpty(),
            role = user?.get("role")?.jsonPrimitive?.content.orEmpty(),
            employeeId = user?.get("employee_id")?.jsonPrimitive?.longOrNull,
        )
    }

    /** Puts a saved token back in place before the first call of a new launch. */
    fun useToken(saved: String?) {
        token = saved
    }

    suspend fun logout() {
        runCatching { send("POST", "/logout", null) }
        token = null
    }

    suspend fun me(): Me {
        val body = send("GET", "/me", null).json()
        val user = body["user"]?.jsonObject ?: JsonObject(emptyMap())
        val shift = user["shift"]?.let { element ->
            runCatching {
                val s = element.jsonObject
                MeShift(
                    id = s["id"]?.jsonPrimitive?.longOrNull ?: 0L,
                    name = s["name"]?.jsonPrimitive?.content.orEmpty(),
                    startMinute = s["start_minute"]?.jsonPrimitive?.longOrNull?.toInt()
                        ?: minutesOf(s["start"]?.jsonPrimitive?.content),
                    durationMinutes = (s["duration_min"] ?: s["duration_minutes"])
                        ?.jsonPrimitive?.longOrNull?.toInt() ?: 0,
                    status = s["status"]?.jsonPrimitive?.content.orEmpty(),
                )
            }.getOrNull()
        }
        // `/me` answers `permissions: [{key, allowed}]`; an object form is accepted too so a server
        // change cannot blank every permission and lock the person out of his own screens.
        val permissions = body["permissions"]?.let { element ->
            runCatching {
                when (element) {
                    is kotlinx.serialization.json.JsonArray -> element.associate { row ->
                        val o = row.jsonObject
                        o["key"]?.jsonPrimitive?.content.orEmpty() to
                            (o["allowed"]?.jsonPrimitive?.booleanOrNull ?: false)
                    }
                    is JsonObject -> element.entries.associate { (key, value) ->
                        key to (value.jsonObject["allowed"]?.jsonPrimitive?.booleanOrNull ?: false)
                    }
                    else -> emptyMap()
                }
            }.getOrDefault(emptyMap())
        } ?: emptyMap()
        // `sites: [{site_id, name, is_primary}]` — the id is the reference, the name is display only.
        val siteRows: List<Triple<Long, String, Boolean>> =
            (user["sites"] as? kotlinx.serialization.json.JsonArray)?.mapNotNull { element ->
                runCatching {
                    val o = element.jsonObject
                    val id = o["site_id"]?.jsonPrimitive?.longOrNull ?: return@runCatching null
                    Triple(
                        id,
                        o["name"]?.jsonPrimitive?.content.orEmpty(),
                        o["is_primary"]?.jsonPrimitive?.booleanOrNull == true,
                    )
                }.getOrNull()
            } ?: emptyList()
        return Me(
            userId = user["id"]?.jsonPrimitive?.longOrNull ?: 0L,
            name = user["name"]?.jsonPrimitive?.content.orEmpty(),
            code = user["code"]?.jsonPrimitive?.content.orEmpty(),
            role = user["role"]?.jsonPrimitive?.content.orEmpty(),
            employeeId = user["employee_id"]?.jsonPrimitive?.longOrNull,
            loginMobile = user["login_mobile"]?.jsonPrimitive?.content.orEmpty(),
            // `/me` answers `sites: [{site_id, name, is_primary}]`; a bare list of ids is accepted too.
            sites = (user["sites"] as? kotlinx.serialization.json.JsonArray)
                ?.mapNotNull { element ->
                    runCatching { element.jsonPrimitive.longOrNull }.getOrNull()
                        ?: runCatching {
                            element.jsonObject["site_id"]?.jsonPrimitive?.longOrNull
                        }.getOrNull()
                } ?: emptyList(),
            shift = shift,
            permissions = permissions,
            jobTitle = user["job_title"]?.jsonPrimitive?.content.orEmpty(),
            dayOff = user["day_off"]?.jsonPrimitive?.longOrNull?.toInt(),
            siteNames = siteRows.associate { it.first to it.second },
            primarySiteId = siteRows.firstOrNull { it.third }?.first ?: siteRows.firstOrNull()?.first,
            hasPhoto = user["has_photo"]?.jsonPrimitive?.booleanOrNull == true,
            photoUpdatedAt = user["photo_updated_at"]?.jsonPrimitive?.content.orEmpty(),
            employeeStatus =
                (body["employee_status"] ?: user["employee_status"])?.jsonPrimitive?.content
                    ?: user["status"]?.jsonPrimitive?.content.orEmpty(),
            // 23 Dec 2026 — حالة اليوم زي ما السيرفر بعتها في `/me`، في الجذر أو جوّه `user`.
            todayDate = (body["today_date"] ?: user["today_date"])?.jsonPrimitive?.content.orEmpty(),
            todayStatus = (body["today_status"] ?: user["today_status"])?.jsonPrimitive?.content.orEmpty(),
            canCheckIn = (body["can_check_in"] ?: user["can_check_in"])?.jsonPrimitive?.booleanOrNull,
            canCheckInReason =
                (body["can_check_in_reason"] ?: user["can_check_in_reason"])?.jsonPrimitive?.content.orEmpty(),
        )
    }

    /**
     * `"12:00"` (٢٤ ساعة، زي ما السيرفر بيبعته) أو `"12 م"` — من نفس قارئ الوقت الوحيد.
     * مفيش تقسيم يدوي هنا، عشان مايبقاش فيه مكان يفهم الوقت بطريقته.
     */
    private fun minutesOf(clock: String?): Int =
        com.goldenshine.employee.domain.ShiftCoverage.minutesOfDay(clock) ?: 0

    /** The raw answer, for a caller that only needs the parsed object. */
    suspend fun getJson(path: String): JsonObject = send("GET", path, null).json()

    /** A POST that returns the parsed body. */
    suspend fun postJson(path: String, body: JsonObject?): JsonObject = send("POST", path, body).json()

    /** A PATCH that returns the parsed body and keeps the status. */
    suspend fun patchJsonRaw(path: String, body: JsonObject?): ParsedReply {
        val reply = transport.call("PATCH", path, body?.toString())
        if (reply.status !in 200..299) throw ApiException(failureOf(reply))
        return ParsedReply(reply.status, reply.json())
    }

    /**
     * A POST where the status code carries meaning: a check-in answers 201 the first time, 202 when it
     * needs review and 200 when the same idempotency key is repeated. The body alone cannot say which.
     */
    /**
     * 22 Dec 2026 — `DELETE` بنفس شكل الردود: الحالة والجسم، مش استثناء.
     * 404 هنا إجابة (مفيش صورة) مش خطأ، فمابتترميش.
     */
    suspend fun deleteJsonRaw(path: String): ParsedReply {
        val reply = transport.call("DELETE", path, null)
        val body = runCatching { reply.json() }.getOrDefault(JsonObject(emptyMap()))
        return ParsedReply(reply.status, body)
    }

    suspend fun postJsonRaw(path: String, body: JsonObject?): ParsedReply {
        val reply = send("POST", path, body)
        return ParsedReply(reply.status, reply.json())
    }

    /**
     * One request, with the server's refusals turned into [ApiFailure]. A 2xx is returned as-is:
     * 201 and 202 both mean the server accepted something, and the caller decides what to show.
     */
    private suspend fun send(method: String, path: String, body: JsonObject?): ApiReply {
        val reply = transport.call(method, path, body?.toString())
        if (reply.status in 200..299) return reply
        throw ApiException(failureOf(reply))
    }

    companion object {
        /** The one place an HTTP answer becomes a typed failure. */
        fun failureOf(reply: ApiReply): ApiFailure {
            val parsed = runCatching { Json.parseToJsonElement(reply.body).jsonObject }.getOrNull()
            val status = parsed?.get("status")?.jsonPrimitive?.content.orEmpty()
            val message = parsed?.get("message")?.jsonPrimitive?.content.orEmpty()
            return when {
                reply.status == 401 -> ApiFailure.Unauthorized
                reply.status == 403 && status == "must_change_password" -> ApiFailure.MustChangePassword
                reply.status == 403 && status == "device_pending" -> ApiFailure.DevicePending
                reply.status == 409 -> ApiFailure.Conflict(status, message)
                reply.status == 423 -> ApiFailure.Locked(retryAfterSeconds(parsed))
                reply.status == 400 -> ApiFailure.Refused(status, message)
                else -> ApiFailure.Server(reply.status, status, message)
            }
        }

    /**
     * 23 Dec 2026 — السيرفر بعت `retry_after` كتاريخ ISO والتطبيق قراه صفر، فالشاشة قالت
     * «استنى 0 ثانية». دلوقتي بناخد رقم بس؛ أي حاجة تانية (تاريخ، نص، سالب، صفر) معناها
     * «الرقم مش معروف» والشاشة تقول «استنى شوية».
     */
    private fun retryAfterSeconds(parsed: JsonObject?): Int? {
        val raw = parsed?.get("retry_after")?.jsonPrimitive?.content?.trim().orEmpty()
        val seconds = raw.toIntOrNull() ?: raw.toDoubleOrNull()?.toInt()
        return seconds?.takeIf { it > 0 }
    }
    }

    private fun ApiReply.json(): JsonObject =
        runCatching { Json.parseToJsonElement(body).jsonObject }.getOrElse { JsonObject(emptyMap()) }
}

/** Money crosses the wire in piasters and lives in the app in pounds. This is the only converter. */
object Money {
    fun pounds(piasters: Long): Double = piasters / 100.0
    fun pounds(piasters: Int): Double = piasters / 100.0

    /**
     * 25 Dec 2026 — جنيه → قرش من غير فقد: الضرب في ١٠٠ وبعدها `Math.round` (مش `toInt` اللي
     * بيقطع الكسر). 999.99 → 99999، و0.29 → 29، و1000 → 100000.
     */
    fun piasters(pounds: Double): Long = Math.round(pounds * 100.0)

    /** «999.99» و«1000» — النص اللي بيتعرض في خانة المبلغ من غير ما القرش يتقطع. */
    fun egpText(pounds: Double): String {
        val total = piasters(pounds)
        val whole = total / 100
        val frac = (total % 100).toInt()
        return if (frac == 0) whole.toString() else whole.toString() + "." + (if (frac < 10) "0$frac" else "$frac")
    }
    // 23 Dec 2026 — `piasters(pounds)` اتشالت: التطبيق مابيحوّلش جنيه لقروش تاني.
    // المبالغ بتتبعت `amount_egp` زي ما الموظف كتبها، والسيرفر هو اللي بيحوّل.
}
