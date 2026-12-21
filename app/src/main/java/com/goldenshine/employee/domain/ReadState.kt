package com.goldenshine.employee.domain

import com.goldenshine.employee.core.GsError

/**
 * 18 Dec 2026, the owner's decision: one mechanism for every read from the server.
 *
 * Before this, a read that failed was written as `runCatching { read(...) }.getOrNull()` and the screen
 * printed whatever was left: an empty list read as "you have nothing", and a missing function read as
 * a zero. That is how a whole materials path stayed broken for weeks without anyone seeing it.
 *
 * Every read now names its key and lands in one of three states. A screen that prints a figure asks the
 * state first: [ReadStatus.Ok] prints the server's number, anything else prints «—» with one sentence.
 * Nothing else is allowed to decide what a missing answer looks like.
 */
enum class ReadStatus {
    /** Asked and answered: the value on the screen is the server's. */
    Ok,

    /** Asked and the answer did not come back: the figure is unknown, never zero. */
    Failed,

    /** Not asked yet, or asked and still waiting. Same treatment on screen as [Failed], but said differently. */
    Loading,

    /**
     * 18 Dec 2026: the server answered 401 — the session is gone, and no read can succeed until he
     * signs in again. Kept apart from [Failed] because the sentence he needs to read is different.
     */
    Expired,
}

/** The reads whose answer a screen depends on. One key per read, named after what it brings. */
enum class ReadKey(
    val labelAr: String,
) {
    Month("الشهر"),
    Payroll("كشف المرتب"),
    Bonuses("المكافآت"),
    Attendance("الحضور"),
    Chain("الطلبات"),
    Inbox("الإشعارات"),
    Extras("التطبيقات"),
    Sites("المواقع"),
    Devices("الأجهزة"),
    Weekly("الإجازة الأسبوعية"),
    Rules("قواعد الشهر"),
    ServiceDates("بيانات الخدمة"),
    DayOffSwaps("تبديل الإجازة"),
    LiveShifts("بدايات الورديات"),
    Lookups("قوايم الاختيار"),
    MachineTypes("أنواع الماكينات"),
    Update("التحديث"),
    LocalRejections("الطلبات المرفوضة"),
    PushToken("تسجيل إشعارات الجهاز"),
    Outbox("إرسال الطابور"),
}

/** What a screen prints in place of a figure whose read did not come back. */
const val UNKNOWN_FIGURE = "—"

/** The one sentence a screen shows when its read failed — the same words the expenses screen uses. */
const val READ_FAILED_LINE = "حصلت مشكلة، حاول تاني"

/**
 * 18 Dec 2026, his order: a dead session says so. Before this every failure — a 401 included — printed
 * [READ_FAILED_LINE], so a technician whose session had expired read "can't reach the server" on every
 * screen and kept retrying a call that could never work.
 */
const val SESSION_EXPIRED_LINE = "انتهت الجلسة. سجّل دخولك من جديد"

/**
 * The line a screen prints under its «—»: the session sentence when the read died on a 401, the plain
 * failure sentence otherwise. One function, so no screen can pick the wrong words for a 401.
 */
fun Map<ReadKey, ReadStatus>.failedLine(
    key: ReadKey,
    code: String? = null,
): String {
    val line = if (this[key] == ReadStatus.Expired) SESSION_EXPIRED_LINE else READ_FAILED_LINE
    // 18 Dec 2026, his order: a short code rides along with the sentence so the failure can be named
    // without a log. It is four characters at most: S<status> from the server, N for no answer at all,
    // P when the answer could not be read.
    return if (code.isNullOrBlank()) line else "$line ($code)"
}

/**
 * The four-character name of a failure, for the line on screen and for the log.
 * `S401` is the server's own status, `N` is no answer at all, `P` is an answer that could not be read.
 */
fun failureCode(error: Throwable): String =
    when {
        error is GsError && error.status > 0 -> "S" + error.status
        error is kotlinx.serialization.SerializationException -> "P"
        error.message?.contains("مقروء") == true -> "P"
        else -> "N"
    }

/** True when the read answered: only then may a screen print the value it holds. */
fun Map<ReadKey, ReadStatus>.ok(key: ReadKey): Boolean = this[key] == ReadStatus.Ok

/** True when the read was asked and did not come back. */
fun Map<ReadKey, ReadStatus>.failed(key: ReadKey): Boolean = this[key] == ReadStatus.Failed
