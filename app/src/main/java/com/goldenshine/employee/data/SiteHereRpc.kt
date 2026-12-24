package com.goldenshine.employee.data

import com.goldenshine.employee.core.GsError
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * 118: the body the check-in card sends to `site_here`.
 *
 * `p_acc` is the fix's own accuracy and it goes every time: the server allows a GPS margin from it,
 * so a call without it measures as a perfect fix and the in-range list narrows to almost nothing.
 * When the fix carried no accuracy the field is sent as a JSON null — the same thing the check-in
 * itself sends — so the server's own rule decides instead of the app inventing a number.
 */
internal fun siteHereBody(
    lat: Double,
    lon: Double,
    acc: Double?,
): JsonObject =
    buildJsonObject {
        put("p_lat", lat)
        put("p_lon", lon)
        put("p_acc", acc?.let { JsonPrimitive(it) } ?: JsonNull)
    }

/**
 * 118: does this failure mean the server has no function with that argument list?
 *
 * PostgREST answers an unknown parameter with PGRST202, and an older project only has the
 * three-argument `site_here`. The card must keep working there, so this is the one place that decides
 * whether to repeat the call with the arguments that version declares.
 *
 * Only that one failure counts. A bare 404 is deliberately not enough: the same status also comes back
 * for a refused or missing object, and retrying those would hide a real refusal behind a second call.
 */
internal fun missingRpcFunction(e: GsError): Boolean = e.raw.contains("PGRST202") || e.raw.contains("Could not find the function")

/** The check-in's own accuracy gate: 1 m at the tightest, 60 m at the loosest (check_in_at_impl). */
internal const val MIN_ACCURACY_M = 1.0
internal const val MAX_ACCURACY_M = 60.0

/**
 * 118: why this fix cannot be used, in the same words the server uses when it refuses the check-in.
 *
 * The card must not offer a choice that the check-in itself will refuse, so this one rule decides
 * both: no accuracy, a non-finite or non-positive one, too loose, or too good to be true. Null means
 * the fix is usable.
 */
internal fun accuracyRefusal(acc: Double?): String? =
    when {
        acc == null || !acc.isFinite() || acc <= 0.0 ->
            "دقة الموقع ضعيفة. اخرج لمكان مفتوح وحاول مرة أخرى"
        acc > MAX_ACCURACY_M ->
            "دقة الموقع ضعيفة. اخرج لمكان مفتوح وحاول مرة أخرى"
        acc < MIN_ACCURACY_M ->
            "قراءة الموقع غير موثوقة"
        else -> null
    }
