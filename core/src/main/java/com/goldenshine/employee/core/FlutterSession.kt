package com.goldenshine.employee.core

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * What the Flutter app left on the phone, read once when the Kotlin build first opens over it.
 *
 * Why this exists (14 December 2026, the night technicians could not get in): the Flutter app kept the
 * session in `files/session.json` as `{rt, uid, phone, pwv}` and the phone's identity in
 * `files/device.id`. The Kotlin build keeps its own session in SharedPreferences and generates its own
 * device id, so a technician who updated found himself signed out, typed his password, and then waited
 * for the operations manager to approve what the server saw as a brand-new phone.
 *
 * The parse is separated from the file reading on purpose: this half is pure, so it is covered by the
 * unit tests, and the file half in [SessionStore.adoptFlutterSession] stays a few lines that can be
 * read in one glance.
 */
object FlutterSession {
    /** The Flutter file's own keys, exactly as its repository wrote them. */
    fun parse(json: String?): StoredSession? {
        if (json.isNullOrBlank()) return null
        val root = runCatching { GsJson.parseToJsonElement(json) as? JsonObject }.getOrNull() ?: return null

        fun text(key: String): String? = runCatching { root[key]?.jsonPrimitive?.content }.getOrNull()

        // `rt` is the refresh token and `uid` the user id: without either there is nothing to adopt,
        // and a half session would send the app into the server with a token that belongs to nobody.
        val refresh = text("rt")?.trim().orEmpty()
        val userId = text("uid")?.trim().orEmpty()
        if (refresh.isBlank() || userId.isBlank()) return null
        return StoredSession(
            refreshToken = refresh,
            userId = userId,
            phone = text("phone")?.trim().orEmpty(),
            pwVersion = text("pwv")?.trim()?.takeIf { it.isNotBlank() },
        )
    }

    /**
     * The Flutter device id: 32 hex characters, one per install, the thing the server uses to decide
     * whether this phone is already approved. Anything shorter than 16 characters is treated as
     * absent, which is the same rule the Flutter app applied when it read the file back.
     */
    fun parseDeviceId(text: String?): String? {
        val value = text?.trim().orEmpty()
        if (value.length < 16) return null
        return value
    }
}
