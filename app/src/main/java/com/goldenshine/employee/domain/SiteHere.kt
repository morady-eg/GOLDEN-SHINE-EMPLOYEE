package com.goldenshine.employee.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject

/**
 * 117/118: the answer to the question the check-in card asks before the person taps: which site am I
 * standing at, and which shift is that site running right now.
 *
 * It comes from the server's `site_here` RPC, which measures with the same distance and the same
 * active-site filter as the check-in itself, so the card can never name a site the check-in would
 * refuse. `ok = false` carries a reason (`no_position`, `no_active_sites`) and the card then falls
 * back to what it showed before instead of inventing an answer.
 *
 * 118 adds fields the server may or may not send yet, so every one of them is parsed tolerantly and
 * defaults to "absent" rather than failing the whole read:
 *   `in_range_sites` / `in_range_count` — every site whose radius the person is inside,
 *   `slack_m` — the margin the server allowed for GPS error,
 *   `own_site_only` / `own_site_id` — the server's rule that only the person's own site counts.
 */
data class SiteHere(
    val ok: Boolean,
    val reason: String,
    val siteId: String,
    val siteName: String,
    val distanceM: Double,
    val radiusM: Double,
    val inRange: Boolean,
    val shiftId: String?,
    val shiftName: String?,
    val shiftOpen: Boolean,
    val inRangeSites: List<SiteHereSite> = emptyList(),
    val inRangeCount: Int = 0,
    val slackM: Double? = null,
    val ownSiteOnly: Boolean = false,
    val ownSiteId: String? = null,
    /** 20 Dec 2026: `checkin_preview` بقى يقول إن النهاردة إجازة وإنه بصم خلاص. */
    val isDayOff: Boolean = false,
    val alreadyPunched: Boolean = false,
) {
    companion object {
        /**
         * 20 Dec 2026 — the new server's `checkin_preview(p_lat, p_lon)`. It answers the same question
         * the card asks (which site am I standing at, which shift is running, is the window open, will
         * this punch need review) with a smaller object than `site_here`, so it is mapped here instead
         * of being forced through [fromJson]:
         *   inside · site_id · site_name · shift_id · shift_name · shift_start_at · window_open ·
         *   would_need_review, and when the person is outside every site:
         *   nearest_site_id · nearest_site_name · distance_m.
         * Nothing is invented: a field the server did not send stays absent.
         */
        fun fromPreview(raw: String): SiteHere? =
            runCatching {
                val o = Json.parseToJsonElement(raw).jsonObject
                if (!o.flag("inside")) {
                    val nearest = o.text("nearest_site_name")
                    return@runCatching SiteHere(
                        ok = false,
                        reason = if (nearest.isNullOrBlank()) "" else "أقرب موقع: $nearest",
                        siteId = "",
                        siteName = "",
                        distanceM = o.num("distance_m") ?: 0.0,
                        radiusM = 0.0,
                        inRange = false,
                        shiftId = null,
                        shiftName = null,
                        shiftOpen = false,
                    )
                }
                val id = o.text("site_id").orEmpty()
                val name = o.text("site_name").orEmpty()
                val shiftId = o.text("shift_id")
                val shiftName = o.text("shift_name")
                val open = o.flag("window_open")
                val review = o.flag("would_need_review")
                val dayOff = o.flag("is_day_off")
                val punched = o.flag("already_punched")
                SiteHere(
                    ok = id.isNotBlank(),
                    reason = if (review) "البصمة دي هتتحول مراجعة" else "",
                    siteId = id,
                    siteName = name,
                    distanceM = 0.0,
                    radiusM = 0.0,
                    inRange = id.isNotBlank(),
                    shiftId = shiftId,
                    shiftName = shiftName,
                    shiftOpen = open,
                    isDayOff = dayOff,
                    alreadyPunched = punched,
                    inRangeSites =
                        if (id.isBlank()) {
                            emptyList()
                        } else {
                            listOf(
                                SiteHereSite(
                                    siteId = id,
                                    siteName = name,
                                    pointNo = 1,
                                    distanceM = 0.0,
                                    radiusM = 0.0,
                                    shiftId = shiftId,
                                    shiftName = shiftName,
                                    shiftStart = o.text("shift_start_at"),
                                    shiftOpen = open,
                                ),
                            )
                        },
                    inRangeCount = if (id.isBlank()) 0 else 1,
                )
            }.getOrNull()

        fun fromJson(raw: String): SiteHere? =
            runCatching {
                val o = Json.parseToJsonElement(raw).jsonObject
                val sites =
                    (o["in_range_sites"] as? JsonArray)
                        ?.mapNotNull { SiteHereSite.fromJson(it as? JsonObject) }
                        .orEmpty()
                SiteHere(
                    ok = o.flag("ok"),
                    reason = o.text("reason").orEmpty(),
                    siteId = o.text("site_id").orEmpty(),
                    siteName = o.text("site_name").orEmpty(),
                    distanceM = o.num("distance_m") ?: 0.0,
                    radiusM = o.num("radius_m") ?: 0.0,
                    inRange = o.flag("in_range"),
                    shiftId = o.text("shift_id"),
                    shiftName = o.text("shift_name"),
                    shiftOpen = o.flag("shift_open"),
                    inRangeSites = sites,
                    inRangeCount = (o.num("in_range_count")?.toInt() ?: sites.size).coerceAtLeast(0),
                    slackM = o.num("slack_m"),
                    ownSiteOnly = o.flag("own_site_only"),
                    ownSiteId = o.text("own_site_id"),
                )
            }.getOrNull()
    }
}

/** One site from `in_range_sites`: inside its radius right now, with the shift it runs. */
data class SiteHereSite(
    val siteId: String,
    val siteName: String,
    val pointNo: Int,
    val distanceM: Double,
    val radiusM: Double,
    val shiftId: String?,
    val shiftName: String?,
    val shiftStart: String?,
    val shiftOpen: Boolean,
) {
    companion object {
        /**
         * 118: an entry without a name, a distance or a radius is not a site the card can offer. The
         * old code defaulted the numbers to 0.0, which reads as "you are standing on it" — so a
         * malformed row is dropped here instead of being shown as a perfect match.
         */
        fun fromJson(o: JsonObject?): SiteHereSite? {
            if (o == null) return null
            val id = o.text("site_id").orEmpty()
            val name = o.text("site_name").orEmpty()
            val distance = o.num("distance_m")
            val radius = o.num("radius_m")
            if (id.isBlank() || name.isBlank() || distance == null || radius == null) return null
            return SiteHereSite(
                siteId = id,
                siteName = name,
                pointNo = o.num("point_no")?.toInt() ?: 1,
                distanceM = distance,
                radiusM = radius,
                shiftId = o.text("shift_id"),
                shiftName = o.text("shift_name"),
                shiftStart = o.text("shift_start"),
                shiftOpen = o.flag("shift_open"),
            )
        }
    }
}

// A JSON null is not a value: `as? JsonPrimitive` skips it, so an absent or null field reads as null
// instead of throwing. The old version of this file did the same thing with private helpers.
internal fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

internal fun JsonObject.num(key: String): Double? = (this[key] as? JsonPrimitive)?.doubleOrNull

internal fun JsonObject.flag(key: String): Boolean = (this[key] as? JsonPrimitive)?.booleanOrNull == true
