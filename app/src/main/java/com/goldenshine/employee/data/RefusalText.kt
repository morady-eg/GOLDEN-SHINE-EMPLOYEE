package com.goldenshine.employee.data

import com.goldenshine.employee.core.GsError
import com.goldenshine.employee.core.RefusalReason

/**
 * N3, the real path: one refusal sentence, decided by the reason the error already carries.
 *
 * This replaces `refusalText(message: String)`, which read the *display* sentence and matched English
 * fragments inside it (`contains("accuracy")`, `contains("not allowed")`). That is the defect Jo found:
 * the typed reason existed and was tested, but this — the path an attendance refusal actually takes —
 * still parsed localized text, and `GsError.reason` had no production consumer at all.
 *
 * Now the reason decides the sentence. Nothing here reads the words.
 */
internal fun refusalTextFor(error: GsError): String =
    when (error.reason) {
        RefusalReason.Accuracy -> "إشارة GPS ضعيفة"
        RefusalReason.OutsideRadius -> "أنت خارج نطاق الموقع"
        RefusalReason.NoSite -> "لا يوجد موقع معيّن لك"
        RefusalReason.NotAllowed -> "غير مسموح لهذا الحساب"
        RefusalReason.Permission -> "مالكش صلاحية تعمل ده."
        RefusalReason.AlreadyPending, RefusalReason.AlreadyDecided ->
            "الحضور مسجل بالفعل لهذا اليوم"
        RefusalReason.Session -> "انتهت الجلسة. سجّل دخولك من جديد."
        RefusalReason.Muted -> "الحساب موقوف عن الطلبات دلوقتي. كلّم مدير النظام."
        RefusalReason.ServerArabic -> error.message.ifBlank { GENERIC_REFUSAL }
        RefusalReason.RateLimited -> "طلبات كتير في وقت قصير. استنى شوية وجرّب تاني."
        RefusalReason.Invalid, RefusalReason.BadDay, RefusalReason.BadEmployee,
        RefusalReason.NotFound, RefusalReason.Conflict, RefusalReason.Unknown, RefusalReason.AdvanceAlreadyToday,
        RefusalReason.WindowClosed, RefusalReason.NotYourTeam, RefusalReason.SiteNotInScope,
        -> GENERIC_REFUSAL
    }

private const val GENERIC_REFUSAL = "رفض السيرفر الطلب"
