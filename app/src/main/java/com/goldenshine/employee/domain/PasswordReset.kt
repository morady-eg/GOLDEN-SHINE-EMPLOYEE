package com.goldenshine.employee.domain

import com.goldenshine.employee.core.GsText

/**
 * 25 Dec 2026 — قواعد كود استعادة كلمة المرور، زي ما السيرفر بيعملها بالظبط:
 *  • الكود صالح **٣٠ دقيقة**، وبيتستخدم **مرة واحدة**.
 *  • **٥ طلبات كحد أقصى في الساعة** للموظف الواحد؛ بعدها مفيش كود لحد ما الساعة تعدّي.
 *  • الجهاز المعتمد بياخد الكود إشعار على موبايله؛ غير المعتمد بيدخل رقمه القومي والسيرفر يرجّع
 *    الكود في نفس الشاشة.
 *  • كلمة المرور الجديدة ما تكونش زي القديمة (السيرفر هو اللي بيرفض، والشاشة بتعرض رفضه).
 */
object PasswordReset {
    /** الكود من ٤ لـ٦ أرقام: الشاشة تقبل الاتنين، والسيرفر هو اللي بيحدد طوله. */
    const val CODE_MIN_DIGITS = 4
    const val CODE_MAX_DIGITS = 6

    /** صلاحية الكود بالدقايق، وده اللي الشاشة بتقوله للموظف — ٣٠ دقيقة على السيرفر. */
    const val VALID_MINUTES = 30

    /** أقصى عدد طلبات في الساعة للموظف الواحد. */
    const val HOURLY_LIMIT = 5

    /** An Arabic keyboard types Arabic-Indic digits; the server compares ASCII. */
    fun code(text: String): String = GsText.latinDigits(text).filter { it.isDigit() }

    fun password(text: String): String = GsText.latinDigits(text.trim())

    /** Null when the two values are worth sending; otherwise the line the screen prints. */
    fun refusal(
        code: String,
        password: String,
    ): String? =
        when {
            code.isEmpty() -> "اكتب الكود اللي وصلك"
            password.isEmpty() -> "اكتب كلمة المرور الجديدة"
            else -> null
        }
}
