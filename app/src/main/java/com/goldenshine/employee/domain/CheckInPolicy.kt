package com.goldenshine.employee.domain

import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** One GPS reading, already chosen as the most accurate of a short burst. */
data class Fix(
    val lat: Double,
    val lon: Double,
    val accuracyMeters: Double,
    val mocked: Boolean,
    val ageMillis: Long,
)

/**
 * What the phone sends with a punch: the site it believes he is at, and a note about the reading.
 *
 * 18 Dec 2026, the owner's rule: the app sends the coordinates, the accuracy and the site, and the
 * server decides. [hint] is display only — it is never a refusal, and it never stops the send.
 */
data class CheckInTarget(
    val site: Site?,
    val distanceMeters: Double?,
    val hint: String? = null,
)

/**
 * The check-in helpers the card needs before it sends: a distance, the site the fix is nearest to,
 * and a plain-language note about the reading.
 *
 * 18 Dec 2026, the owner's rule: there is no local accept or reject here. Whatever this returns, the
 * punch is sent, and the server's own answer — recorded or refused, in its own words — is what the
 * technician sees. The notes below are information, not a gate.
 */
object CheckInPolicy {
    const val MAX_ACCURACY_METERS = 100.0
    const val WEAK_ACCURACY_METERS = 60.0
    const val GOOD_ACCURACY_METERS = 25.0
    const val MAX_SLACK_METERS = 75.0

    /**
     * 17 Dec 2026, his note: twenty seconds of hunting for a fix left the button reading «جاري تحديد
     * موقعك» long enough to feel stuck. Ten seconds, and a fresh last-known reading is used first.
     */
    const val MAX_WAIT_SECONDS = 10

    /** A reading younger than this is the place he is standing in, so it is used without waiting. */
    const val LAST_KNOWN_MAX_AGE_MILLIS = 2 * 60 * 1000L
    const val MAX_FIX_AGE_MILLIS = 30_000L
    const val MAX_CLOCK_SKEW_MINUTES = 2L

    fun distanceMeters(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double,
    ): Double {
        val earth = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a =
            sin(dLat / 2).pow(2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * earth * asin(sqrt(a))
    }

    fun slackFor(accuracyMeters: Double): Double = min(accuracyMeters, MAX_SLACK_METERS)

    /** Nearest site whose radius (plus the allowed slack) contains the fix, or null. */
    fun siteFor(
        fix: Fix,
        sites: List<Site>,
    ): Pair<Site, Double>? {
        val slack = slackFor(fix.accuracyMeters)
        var best: Pair<Site, Double>? = null
        for (site in sites) {
            val d = distanceMeters(fix.lat, fix.lon, site.lat, site.lon)
            if (d <= site.radiusMeters + slack && (best == null || d < best.second)) best = site to d
        }
        return best
    }

    /** The nearest site at all, in range or not, so a punch still names the place he is closest to. */
    fun nearestSite(
        fix: Fix,
        sites: List<Site>,
    ): Pair<Site, Double>? =
        sites
            .map { it to distanceMeters(fix.lat, fix.lon, it.lat, it.lon) }
            .minByOrNull { it.second }

    /**
     * The site to send with the punch, and the note to show beside it. Never a refusal: the server
     * decides, and a punch is sent whatever this says.
     */
    fun evaluate(
        fix: Fix,
        sites: List<Site>,
    ): CheckInTarget {
        if (sites.isEmpty()) {
            return CheckInTarget(null, null, "مفيش موقع مسجل ليك النهارده — بنبعت البصمة والسيرفر هو اللي يقرر")
        }
        val inRange = siteFor(fix, sites)
        val best = inRange ?: nearestSite(fix, sites)
        val site = best?.first
        val distance = best?.second
        val hint =
            when {
                fix.mocked -> "قراءة الموقع شكلها وهمي على الهاتف — بنبعت البصمة والسيرفر هو اللي يقرر"
                fix.ageMillis > MAX_FIX_AGE_MILLIS ->
                    "آخر قراءة للموقع عندك قديمة (من ${(fix.ageMillis / 1000).toInt()} ثانية)"
                fix.accuracyMeters > MAX_ACCURACY_METERS ->
                    "دقتك ضعيفة (${fix.accuracyMeters.toInt()} م) — جرّب في مكان مفتوح"
                inRange == null && site != null && distance != null ->
                    "إنت على بعد ${distance.toInt()} م من ${site.name}"
                else -> null
            }
        return CheckInTarget(site, distance, hint)
    }

    fun clockAcceptable(skewMinutes: Long): Boolean = abs(skewMinutes) <= MAX_CLOCK_SKEW_MINUTES

    /** The weekly day off, honouring a one-time approved swap. 0 = no day off at all. */
    fun isDayOff(
        dayOff: Int,
        date: LocalDate,
        swappedTo: Set<String> = emptySet(),
        movedAwayFrom: Set<String> = emptySet(),
    ): Boolean {
        // 23 Dec 2026 — 0 مابقتش «مفيش»: الأحد رقمه 7 في التطبيق. «مفيش» بقت -1 أو أي رقم خارج 1..7.
        if (dayOff !in 1..7) return false
        val key = date.toString()
        if (key in movedAwayFrom) return false
        if (key in swappedTo) return true
        return date.dayOfWeek.value == dayOff
    }
}
