package com.goldenshine.employee.data.payroll

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * The session against the new server: who is signed in, what the server says about him, and the two
 * password paths. It owns no screens and no state of its own beyond the token, so the same object can
 * be used by the sign-in screen today and by the whole app when [GsRepository] is replaced.
 *
 * Two rules from the API that are easy to get wrong, and live here so no screen repeats them:
 *  - **changing the password invalidates every token**, so the caller is told `reauthRequired` and the
 *    token is dropped: continuing with the old one would fail on the next call with a bare 401;
 *  - **a password reset requested from an unapproved device answers generically and sends no code**,
 *    so a 200 is not a success and the app must say the same sentence either way.
 */
class PayrollSession(private val api: PayrollApi) {

    var token: String? = null
        private set

    /** 22 Dec 2026 — يرجع توكن محفوظ مكانه قبل أول نداء في فتحة جديدة. */
    fun useToken(saved: String?) {
        token = saved
        api.useToken(saved)
    }

    val signedIn: Boolean get() = !token.isNullOrBlank()

    /** Signs in and keeps the token. A wrong password or a locked account comes back as [ApiException]. */
    suspend fun signIn(
        mobile: String,
        password: String,
        deviceId: String,
        deviceName: String,
    ): LoginReply {
        val reply = api.login(mobile, password, deviceId, deviceName)
        token = reply.token
        return reply
    }

    /** Resumes a stored session. Returns null when the token the phone kept is no longer good. */
    suspend fun resume(storedToken: String): Me? {
        token = storedToken
        return runCatching { api.me() }.getOrElse { failure ->
            if (failure is ApiException && failure.failure == ApiFailure.Unauthorized) token = null
            throw failure
        }
    }

    suspend fun me(): Me = api.me()

    suspend fun signOut() {
        api.logout()
        token = null
    }

    /**
     * Changes the password.
     *
     * 22 Dec 2026 — السيرفر بقى بيرد `reauth_required: false` وبيسيب الجلسة الحالية شغالة، فالتوكن
     * بيفضل مكانه. لو رد بـ`true` (نسخة قديمة من السيرفر) التوكن بيتشال، والنداء اللي بعده هيقول
     * للموظف يسجل دخول تاني بدل ما يفشل ب401 من غير سبب.
     */
    suspend fun changePassword(current: String, fresh: String): Boolean {
        val body = buildJsonObject {
            put("current_password", current)
            put("new_password", fresh)
        }
        val reply = api.postJson("/change-password", body)
        val reauth = reply["reauth_required"]?.jsonPrimitive?.content?.toBoolean() ?: false
        if (reauth) token = null
        return reauth
    }

    /**
     * Asks for a reset code. The server answers the same generic sentence whether or not the number
     * and the device are known, so the caller must not treat the answer as proof a code was sent.
     */
    suspend fun forgotPassword(mobile: String): String {
        val body = buildJsonObject { put("mobile", mobile) }
        val reply = api.postJson("/auth/forgot-password", body)
        return reply["message"]?.jsonPrimitive?.content.orEmpty()
    }

    /** Completes a reset with the six-digit code. The old sessions are closed by the server. */
    suspend fun resetPassword(mobile: String, code: String, fresh: String): Boolean {
        val body = buildJsonObject {
            put("mobile", mobile)
            put("code", code)
            put("new_password", fresh)
        }
        val reply = api.postJson("/auth/reset-password", body)
        token = null
        return reply["reauth_required"]?.jsonPrimitive?.content?.toBoolean() ?: true
    }

    /** Registers this phone for push. Needs the real FCM token and the device id, as the server checks both. */
    suspend fun registerPush(fcmToken: String, deviceId: String): Boolean {
        val body = buildJsonObject {
            put("token", fcmToken)
            put("platform", "android")
            put("device_id", deviceId)
        }
        return runCatching { api.postJson("/push/register", body) }.isSuccess
    }

    /**
     * 22 Dec 2026 — إلغاء تسجيل الجهاز عند الخروج، عشان مايفضلش يستقبل إشعارات موظف تاني
     * دخل على نفس الموبايل.
     */
    suspend fun unregisterPush(fcmToken: String, deviceId: String): Boolean {
        val body = buildJsonObject {
            put("token", fcmToken)
            put("device_id", deviceId)
        }
        return runCatching { api.postJson("/push/unregister", body) }.isSuccess
    }

    /**
     * 23 Dec 2026, محمد: تسجيل نسخة الجهاز مرة عند فتح التطبيق — `POST /app/update-report`.
     * الرد مابيتعرضش؛ الفايدة إن السيرفر يعرف مين على أنهي بناء قبل أي نشر.
     */
    suspend fun reportUpdate(versionCode: Int, versionName: String, deviceId: String): Boolean {
        if (versionCode <= 0 || deviceId.isBlank()) return false
        val reply =
            api.postJsonRaw(
                "/app/update-report",
                buildJsonObject {
                    put("app", "employee")
                    put("version_code", versionCode)
                    put("version_name", versionName)
                    put("device_id", deviceId)
                },
            )
        return reply.status in 200..299
    }

    /** The app's own version is sent with the request: without it the server answers "update required". */
    suspend fun appVersion(
        versionCode: Int,
        deviceId: String = "",
    ): AppVersion {
        // 22 Dec 2026 — السيرفر بيفرّق بين التطبيقات بـ`app`؛ من غيره بيرد بإصدار الأدمن.
        // 23 Dec 2026, محمد: `device_id` كمان، عشان السيرفر يعرف كل جهاز على أنهي بناء
        // (`recordDeviceVersion`) ويقدر يرد على كل جهاز بالمناسب ليه.
        val device = if (deviceId.isBlank()) "" else "&device_id=" + java.net.URLEncoder.encode(deviceId, "UTF-8")
        val body = api.getJson("/app/version?app=employee&version_code=$versionCode$device")
        val latest: JsonObject? = body["latest"]?.let { runCatching { it.jsonObject }.getOrNull() }
        return AppVersion(
            updateAvailable = text(body["update_available"])?.toBoolean() ?: false,
            updateRequired = text(body["update_required"])?.toBoolean() ?: false,
            reason = text(body["reason"]).orEmpty(),
            versionCode = text(latest?.get("version_code"))?.toIntOrNull() ?: 0,
            versionName = text(latest?.get("version_name")).orEmpty(),
            apkUrl = text(latest?.get("apk_url")).orEmpty(),
            notes = text(latest?.get("notes")).orEmpty(),
            sha256 = text(latest?.get("sha256")).orEmpty(),
            mandatoryAt = text(body["mandatory_at"]).orEmpty(),
        )
    }
}

/**
 * A field that may be absent or null. `notes` comes back as a JSON null on a release published
 * without notes, and reading it as a primitive would put the word "null" on the screen.
 */
private fun text(element: kotlinx.serialization.json.JsonElement?): String? =
    if (element == null || element is kotlinx.serialization.json.JsonNull) null
    else runCatching { element.jsonPrimitive.content }.getOrNull()

/** What `/app/version` says about this build. */
data class AppVersion(
    val updateAvailable: Boolean,
    val updateRequired: Boolean,
    val reason: String,
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val notes: String,
    val mandatoryAt: String = "",
    val sha256: String = "",
)
