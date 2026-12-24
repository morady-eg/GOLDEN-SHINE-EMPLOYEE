package com.goldenshine.employee.core

import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * N3: why the server refused, as a value rather than a sentence.
 *
 * Before this, a refusal was only text: `GsError` carried a message, a status and a permanent flag,
 * and every screen that needed to tell one refusal from another read the Arabic sentence with
 * `contains(...)`. That is the defect — a refusal has no machine reason, so it cannot be branched on
 * without parsing display text.
 *
 * [ServerArabic] is not a failure to classify: the server often answers in the technician's own
 * Arabic, and that sentence is shown as written. It says "the person was spoken to directly", and a
 * screen must not try to read more out of it.
 */
enum class RefusalReason {
    NotAllowed,
    AlreadyDecided,
    WindowClosed,
    Accuracy,
    OutsideRadius,
    NoSite,
    NotYourTeam,
    SiteNotInScope,
    BadDay,
    BadEmployee,
    AlreadyPending,
    AdvanceAlreadyToday,
    RateLimited,
    Muted,
    Session,
    Permission,
    Invalid,
    NotFound,
    Conflict,
    ServerArabic,
    Unknown,
}

/**
 * One failure type for everything that talks to the server.
 *
 * [permanent] is the same distinction the Flutter client makes: a refused call (a rule was broken,
 * not allowed, bad input) must not be retried and must reach the person, while a network problem or
 * a 5xx is retried and keeps an offline entry queued.
 */
class GsError(
    override val message: String,
    val permanent: Boolean = false,
    val status: Int = 0,
    /** The server's own body, kept only so the code can tell one refusal from another. Never shown. */
    val raw: String = "",
    /** N3: the machine reason, resolved once where the error is built. Branch on this, never on text. */
    val reason: RefusalReason = RefusalReason.Unknown,
) : Exception(message)

/**
 * Turns a refused call into one plain Arabic sentence. Nothing raw ever reaches a screen.
 *
 * Build 92 printed the server's own error body on the extra-shift card — `{"code":"P0001",...,
 * "message":"not allowed"}` — because the HTTP layer put the response text straight into the message.
 * A technician must never see a payload. The body is read only to pick which sentence applies, and
 * anything unrecognised becomes one generic line, so a new server error can never leak either.
 */
fun serverSentence(
    status: Int,
    body: String,
): String {
    val reason = refusalReason(status, body)
    val arabic = reasonText(body)
    // 23 Dec 2026 — قرار محمد: 404 معناها «الخدمة دي لسه مش متاحة» (مسار مش موجود على السيرفر)،
    // مش «الطلب ماوصلش» ولا «تأكد من الإنترنت». لو السيرفر كتب جملة عربية بنفسه، بنعرضها زي ما هي.
    if (status == 404 && arabic.isBlank()) return "الخدمة دي لسه مش متاحة."
    return sentenceFor(reason, arabicText = arabic)
}

/** The server's own sentence, when it wrote one. Never shown for a machine code. */
private fun reasonText(body: String): String =
    runCatching {
        val root = GsJson.parseToJsonElement(body).jsonObject
        root["message"]?.jsonPrimitive?.content
            ?: root["msg"]?.jsonPrimitive?.content
            ?: root["error_code"]?.jsonPrimitive?.content
            ?: ""
    }.getOrDefault("")

/**
 * N3: the machine reason for a refusal, resolved once from the server's own answer.
 *
 * The Arabic check comes first and is not a fallback: when the server answers in the technician's
 * language, that sentence is the answer and it is shown as written. [RefusalReason.ServerArabic]
 * records that so no caller tries to classify it further by reading it.
 */
fun refusalReason(
    status: Int,
    body: String,
): RefusalReason {
    if (isSameDayAdvanceConflict(body)) return RefusalReason.AdvanceAlreadyToday
    val reason = reasonText(body)
    if (reason.any { it in '\u0600'..'\u06FF' }) return RefusalReason.ServerArabic
    val lower = reason.lowercase()
    return when {
        lower.contains("window closed") || lower.contains("window_closed") -> RefusalReason.WindowClosed
        lower.contains("already decided") || lower.contains("already_decided") -> RefusalReason.AlreadyDecided
        lower.contains("not allowed") || lower.contains("not_allowed") -> RefusalReason.NotAllowed
        lower.contains("gps accuracy too low") || lower.contains("accuracy") -> RefusalReason.Accuracy
        lower.contains("outside site radius") -> RefusalReason.OutsideRadius
        lower.contains("no site") -> RefusalReason.NoSite
        lower.contains("not your team") -> RefusalReason.NotYourTeam
        lower.contains("site not in your scope") -> RefusalReason.SiteNotInScope
        lower.contains("bad day") -> RefusalReason.BadDay
        lower.contains("bad employee") -> RefusalReason.BadEmployee
        lower.contains("already pending") || lower.contains("already") || lower.contains("duplicate") ->
            RefusalReason.AlreadyPending
        lower.contains("rate limit") || lower.contains("too many") -> RefusalReason.RateLimited
        lower.contains("muted") || lower.contains("blocked") -> RefusalReason.Muted
        lower.contains("jwt") || lower.contains("token") || status == 401 -> RefusalReason.Session
        lower.contains("permission denied") || status == 403 -> RefusalReason.Permission
        lower.contains("invalid") ||
            lower.contains("violates") ||
            lower.contains("credentials") ||
            status == 400 ||
            status == 422 -> RefusalReason.Invalid
        status == 404 -> RefusalReason.NotFound
        status == 409 -> RefusalReason.Conflict
        else -> RefusalReason.Unknown
    }
}

/** Only the specific trigger or index for the advance rule, never a blanket 23505. */
internal fun isSameDayAdvanceConflict(body: String): Boolean =
    runCatching {
        val fields = GsJson.parseToJsonElement(body).jsonObject
        if (fields["code"]?.jsonPrimitive?.content != "23505") return@runCatching false
        val message = fields["message"]?.jsonPrimitive?.content.orEmpty()
        message == "advance_twice_today" ||
            message == "duplicate key value violates unique constraint \"chain_requests_one_advance_per_day\""
    }.getOrDefault(false)

/**
 * The sentence a reason is shown as. One place, so the reason and the words cannot disagree.
 * The sentences for the reasons that existed before N3 are unchanged; AlreadyDecided and
 * WindowClosed are new and were previously flattened into the "already sent" line.
 */
fun sentenceFor(
    reason: RefusalReason,
    arabicText: String = "",
): String =
    when (reason) {
        RefusalReason.ServerArabic -> arabicText
        RefusalReason.NotAllowed -> "مش مسموح بالطلب ده دلوقتي. كلّم مدير النظام لو محتاجه."
        RefusalReason.AlreadyDecided -> "الطلب اتقرر خلاص، مش هينفع يتعدل."
        RefusalReason.WindowClosed -> "الوقت المسموح للتعديل خلص."
        RefusalReason.Accuracy -> "دقة الموقع ضعيفة. اخرج لمكان مفتوح وحاول تاني."
        RefusalReason.OutsideRadius -> "انت بعيد عن الموقع. قرّب من مكان الشغل وحاول تاني."
        RefusalReason.NoSite -> "مفيش موقع مربوط بحسابك. كلّم شؤون الموظفين."
        RefusalReason.NotYourTeam -> "الموظف ده مش من فريقك."
        RefusalReason.SiteNotInScope -> "الموقع ده مش في نطاقك."
        RefusalReason.BadDay -> "اليوم ده مش متاح للطلب."
        RefusalReason.BadEmployee -> "الحساب ده مش مؤهل للطلب."
        RefusalReason.AdvanceAlreadyToday -> "عندك طلب مصاريف قيد المراجعة أو معتمد النهارده."
        RefusalReason.AlreadyPending -> "الطلب اتبعت قبل كده. استنى رد مدير النظام."
        RefusalReason.RateLimited -> "طلبات كتير في وقت قصير. استنى شوية وجرّب تاني."
        RefusalReason.Muted -> "الحساب موقوف عن الطلبات دلوقتي. كلّم مدير النظام."
        RefusalReason.Session -> "انتهت الجلسة. سجّل دخولك من جديد."
        RefusalReason.Permission -> "مالكش صلاحية تعمل ده."
        RefusalReason.Invalid -> "البيانات مش مظبوطة. راجعها وجرّب تاني."
        RefusalReason.NotFound -> "الحاجة المطلوبة مش موجودة."
        RefusalReason.Conflict -> "حصل تعارض، حد تاني عدّل نفس الحاجة. حدّث وجرّب تاني."
        RefusalReason.Unknown -> "الطلب ماوصلش. جرّب تاني، ولو فضل كده كلّم مدير النظام."
    }

fun Throwable.toUserMessage(): String =
    when (this) {
        is GsError -> message
        // An exception from anywhere else carries a Java message, a stack fragment or a URL. None of that
        // is a sentence a technician can act on, so it never leaves this function.
        else -> "حصلت مشكلة، حاول تاني"
    }
