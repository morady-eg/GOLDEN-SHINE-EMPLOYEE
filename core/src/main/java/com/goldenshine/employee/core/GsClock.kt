package com.goldenshine.employee.core

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

/**
 * The clock every date and every timestamp comes from.
 *
 * Same rule as the Flutter app: the server's clock wins. The offset is learned from the HTTP Date
 * header of every successful read, so a phone with the wrong time still files attendance on the day
 * the server says it is. A phone whose clock is more than two minutes off is refused at check-in,
 * because a wrong phone clock is what produces an attendance row on the wrong day.
 */
object GsClock {
    // Locale.ROOT is not cosmetic. With the default locale these formatters print Arabic-Indic
    // digits on an Arabic phone (٢٠٢٦ instead of 2026), and then every date the app sends to the
    // server is rejected as an invalid date (SQLSTATE 22007). Root digits are always ASCII.
    private val HH_MM: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
    private val HH_MM_SS: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ROOT)
    private val MONTHS_AR =
        listOf(
            "يناير",
            "فبراير",
            "مارس",
            "أبريل",
            "مايو",
            "يونيو",
            "يوليو",
            "أغسطس",
            "سبتمبر",
            "أكتوبر",
            "نوفمبر",
            "ديسمبر",
        )
    private val WEEKDAYS_AR =
        listOf(
            "الاثنين",
            "الثلاثاء",
            "الأربعاء",
            "الخميس",
            "الجمعة",
            "السبت",
            "الأحد",
        )

    @Volatile
    var serverOffsetSeconds: Long = 0
        private set

    /**
     * 20 Dec 2026 — قرار محمد: كل وقت في التطبيق يتكتب «7:58 ص» — ص/م على شمال الرقم زي العربي.
     * دي الدالة الوحيدة اللي بتكوّن نص الوقت؛ أي شاشة بتطبع وقت لازم تعدي من هنا.
     */
    fun clockText(time: LocalDateTime): String {
        val hour12 = when (val h = time.hour % 12) {
            0 -> 12
            else -> h
        }
        val suffix = if (time.hour < 12) "ص" else "م"
        return String.format(Locale.ROOT, "%d:%02d %s", hour12, time.minute, suffix)
    }

    /** نفس النص من نص السيرفر (`2026-12-20T02:18:15+00:00`)؛ null لو مش وقت معروف. */
    fun clockText(raw: String?): String? {
        val text = raw?.takeIf { it.isNotBlank() } ?: return null
        if (!text.contains("T")) return text
        val parsed = toLocalDateTime(text) ?: return null
        return clockText(parsed)
    }

    fun learnFromServerDate(header: String?) {
        if (header.isNullOrBlank()) return
        try {
            val server = OffsetDateTime.parse(header, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant()
            val delta = Duration.between(Instant.now(), server).seconds
            if (delta in -86_400..86_400) serverOffsetSeconds = delta
        } catch (_: DateTimeParseException) {
            // Leave the offset as it was; the next response will try again.
        }
    }

    /**
     * The business zone. Every business date in this app is the Cairo calendar date, because that is
     * what the server writes: `attendance.day` is a `date` defaulting to
     * `(now() at time zone 'Africa/Cairo')::date`. A handset set to another zone (or to the wrong
     * zone) must not be able to file a check-in on a different day than the row the server stores.
     */
    val CAIRO: ZoneId = ZoneId.of("Africa/Cairo")

    fun now(): LocalDateTime = LocalDateTime.ofInstant(nowInstant(), CAIRO)

    /** The Cairo calendar date of any instant — the one function every business date goes through. */
    fun dateIn(instant: Instant): LocalDate = instant.atZone(CAIRO).toLocalDate()

    /**
     * B1: the server-corrected moment as a real instant. `now()` is a local wall clock, so calling
     * `toInstant(UTC)` on it declares Cairo time to be UTC and moves every stored check-in by the
     * zone offset. This is the only correct way to turn the app's clock into a timestamp.
     */
    fun nowInstant(): Instant = Instant.now().plusSeconds(serverOffsetSeconds)

    fun nowDate(): String = dateIn(nowInstant()).toString()

    fun nowTime(): String = now().format(HH_MM)

    fun nowStamp(): String = "${nowDate()} ${nowTime()}"

    /** Minutes the phone clock is away from the server clock (positive = phone behind). */
    fun skewMinutes(): Long = serverOffsetSeconds / 60

    /**
     * "2026-12". Built with Locale.ROOT on purpose: `"%04d".format(...)` alone follows the phone's
     * language and prints Arabic-Indic digits, which Postgres refuses as a date (22007). Flutter
     * never had this bug because it builds the same string from `int.toString().padLeft(2, '0')`.
     */
    fun monthKey(date: LocalDate = dateIn(nowInstant())): String = String.format(Locale.ROOT, "%04d-%02d", date.year, date.monthValue)

    fun monthStart(month: String): String = "${asciiDigits(month)}-01"

    fun monthLastDay(month: String): Int {
        val clean = asciiDigits(month)
        val year = clean.substring(0, 4).toInt()
        val m = clean.substring(5, 7).toInt()
        return LocalDate.of(year, m, 1).lengthOfMonth()
    }

    /**
     * A month that came back from the server or from an older cache as Arabic-Indic digits is turned
     * back into ASCII before it is used to build a query or a date. Cheap, and it keeps a value
     * stored by an older build from breaking a read.
     */
    fun asciiDigits(value: String): String = GsText.latinDigits(value)

    fun dayTitle(date: String): String {
        val parsed =
            try {
                LocalDate.parse(date)
            } catch (_: Exception) {
                return date
            }
        return "${WEEKDAYS_AR[parsed.dayOfWeek.value - 1]} ${parsed.dayOfMonth} ${MONTHS_AR[parsed.monthValue - 1]}"
    }

    fun monthTitle(month: String): String {
        val year = month.substring(0, 4).toIntOrNull() ?: return month
        val m = month.substring(5, 7).toIntOrNull() ?: return month
        if (m !in 1..12) return month
        return "${MONTHS_AR[m - 1]} $year"
    }

    /** "09:05" -> 545. Null when the value is not a time the app can read. */
    fun minutesOfDay(value: String?): Int? {
        if (value.isNullOrBlank()) return null
        val trimmed = value.trim()
        val pattern = if (trimmed.count { it == ':' } == 2) HH_MM_SS else HH_MM
        return try {
            val t = java.time.LocalTime.parse(trimmed, pattern)
            t.hour * 60 + t.minute
        } catch (_: Exception) {
            null
        }
    }

    fun toLocalDateTime(iso: String?): LocalDateTime? {
        if (iso.isNullOrBlank()) return null
        val normalized = iso.trim().replace(' ', 'T').replace(Regex("([+-][0-9]{2})$"), "$1:00")
        return try {
            OffsetDateTime.parse(normalized).atZoneSameInstant(CAIRO).toLocalDateTime()
        } catch (_: Exception) {
            try {
                LocalDateTime.parse(iso)
            } catch (_: Exception) {
                // 9.2: `nowStamp()` writes «2026-12-12 06:30», with a space. The parser only accepted
                // the ISO 'T', so a row the app had just written itself came back as zero editable
                // minutes and its edit and cancel actions disappeared with no explanation.
                try {
                    LocalDateTime.parse(normalized)
                } catch (_: Exception) {
                    null
                }
            }
        }
    }
}
