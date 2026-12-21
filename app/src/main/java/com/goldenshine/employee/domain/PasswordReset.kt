package com.goldenshine.employee.domain

import com.goldenshine.employee.core.GsText

/**
 * 20 Dec 2026 — قواعد كود استعادة كلمة المرور، بقرار محمد:
 *  • الكود صالح **دقيقتين** بس، وبيتستخدم **مرة واحدة**.
 *  • **٥ محاولات كحد أقصى في اليوم** للموظف الواحد؛ بعدها مفيش كود لحد تاني يوم.
 *  • الجهاز المعتمد بياخد الكود إشعار على موبايله؛ غير المعتمد بيدخل رقمه القومي والسيرفر يرجّع
 *    الكود في نفس الشاشة.
 *  • كلمة المرور الجديدة ما تكونش زي القديمة (السيرفر هو اللي بيرفض، والشاشة بتعرض رفضه).
 */
object PasswordReset {
    /** الكود من ٤ لـ٦ أرقام: الشاشة تقبل الاتنين، والسيرفر هو اللي بيحدد طوله. */
    const val CODE_MIN_DIGITS = 4
    const val CODE_MAX_DIGITS = 6

    const val MIN_LENGTH = 8
    const val MAX_LENGTH = 72

    /** صلاحية الكود بالدقايق، وده اللي الشاشة بتقوله للموظف. */
    const val VALID_MINUTES = 2

    /** أقصى عدد طلبات في اليوم للموظف الواحد. */
    const val DAILY_LIMIT = 5

    /** An Arabic keyboard types Arabic-Indic digits; the server compares ASCII. */
    fun code(text: String): String = GsText.latinDigits(text).filter { it.isDigit() }

    fun password(text: String): String = GsText.latinDigits(text.trim())

    /** Null when the two values are worth sending; otherwise the line the screen prints. */
    fun refusal(
        code: String,
        password: String,
    ): String? =
        when {
            code.length !in CODE_MIN_DIGITS..CODE_MAX_DIGITS -> "اكتب الكود اللي وصلك"
            password.isEmpty() -> "اكتب كلمة المرور الجديدة"
            password.length < MIN_LENGTH -> "كلمة المرور ٨ حروف على الأقل"
            password.length > MAX_LENGTH -> "كلمة المرور طويلة جدًا"
            else -> null
        }
}
