package com.goldenshine.employee.data.payroll

import java.io.IOException

/**
 * 23 Dec 2026 — قاعدة محمد: «مفيش إنترنت» تتقال بس لما فعلاً مفيش شبكة.
 *
 * كل رسالة خطأ بتظهر للموظف بتعدي من هنا:
 *  - 401 → «سجّل دخولك تاني» (الجلسة خلصت، مش الشبكة).
 *  - 404 → «الخدمة دي لسه مش متاحة» (المسار مش موجود على السيرفر).
 *  - 5xx → «مشكلة في السيرفر، جرّب تاني».
 *  - رفض منطقي من السيرفر → نص السيرفر العربي زي ما هو.
 *  - خطأ شبكة حقيقي (IOException / UnknownHost) → «مفيش إنترنت».
 *  - أي حاجة تانية → سطر عام، ومش بنقول إن الإنترنت واقع.
 */
fun errorText(error: Throwable?): String {
    if (error == null) return "حصلت مشكلة. جرّب تاني."
    val api = error as? ApiException
    if (api != null) {
        return when (val f = api.failure) {
            ApiFailure.Unauthorized -> "سجّل دخولك تاني."
            ApiFailure.BadCredentials -> "الرقم أو كلمة السر غلط"
            is ApiFailure.Refused -> f.message.ifBlank { "الطلب مرفوض." }
            is ApiFailure.Conflict -> f.message.ifBlank { "الطلب موجود بالفعل." }
            // 23 Dec 2026, محمد: الرسالة العامة بتخفي السبب. الكود ونص السيرفر بيظهروا.
            is ApiFailure.Server ->
                "مشكلة في السيرفر (HTTP ${f.httpStatus}${if (f.status.isNotBlank()) " / ${f.status}" else ""})." +
                    (if (f.message.isNotBlank()) " ${f.message}" else "")
            is ApiFailure.Locked ->
                f.retryAfter
                    ?.let { "محاولات كتير. استنى $it ثانية وجرّب تاني." }
                    ?: "محاولات كتير. استنى شوية وجرّب تاني."
            ApiFailure.MustChangePassword -> "لازم تغيّر كلمة السر الأول."
            ApiFailure.DevicePending -> "الجهاز مستني موافقة مدير النظام."
        }
    }
    val text = error.message.orEmpty()
    val code = Regex("""\b(401|403|404|4\d\d|5\d\d)\b""").find(text)?.value?.toIntOrNull()
    when {
        code == 401 || code == 403 -> return "سجّل دخولك تاني."
        code == 404 -> return "الخدمة دي لسه مش متاحة."
        code != null && code in 500..599 -> return "مشكلة في السيرفر. جرّب تاني بعد شوية."
        error is IOException || error is java.net.UnknownHostException || error is java.net.ConnectException ->
            return "مفيش إنترنت."
        text.any { it in '\u0600'..'\u06FF' } -> return text
        else -> return "حصلت مشكلة. جرّب تاني."
    }
}

/**
 * 23 Dec 2026 — «السيرفر ماقبلش الطلب» مش معلومة. دي تفاصيل الرد كما رجعت: الكود والحالة،
 * عشان محمد يعرف السبب بدل ما يخمّن. بترجع نص فاضي لما مفيش تفاصيل تتحط.
 */
fun detailOf(error: Throwable?): String {
    val api = error as? ApiException ?: return ""
    return when (val f = api.failure) {
        is ApiFailure.Server -> "(HTTP ${f.httpStatus}${if (f.status.isNotBlank()) " / ${f.status}" else ""})"
        is ApiFailure.Refused -> "(HTTP 400${if (f.status.isNotBlank()) " / ${f.status}" else ""})"
        is ApiFailure.Conflict -> "(HTTP 409${if (f.status.isNotBlank()) " / ${f.status}" else ""})"
        is ApiFailure.Locked -> "(HTTP 423)"
        else -> ""
    }
}
