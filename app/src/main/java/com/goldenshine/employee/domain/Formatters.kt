package com.goldenshine.employee.domain

/**
 * The Arabic count and money wording the screens print. They were lifted out of the old screen file
 * when it was removed (17 Dec 2026). These are pure formatting functions and nothing else.
 * راتبي and the rest of the app already used, kept with the same output so no number or word changes.
 */
object Formatters {
    /** «3 أيام», not «3 يوم»: the count and the word have to agree or it reads like a machine wrote it. */
    fun days(count: Int): String =
        when {
            count == 1 -> "يوم واحد"
            count == 2 -> "يومين"
            count in 3..10 -> "$count أيام"
            else -> "$count يوم"
        }

    /** «جزاء واحد», «جزاءين», «3 جزاءات» — the same agreement rule for penalties. */
    fun penalties(count: Int): String =
        when {
            count == 1 -> "جزاء واحد"
            count == 2 -> "جزاءين"
            count in 3..10 -> "$count جزاءات"
            else -> "$count جزاء"
        }

    /** «حاجة واحدة», «حاجتين», «3 حاجات» — for a count of pending items. */
    fun things(count: Int): String =
        when {
            count == 1 -> "حاجة واحدة"
            count == 2 -> "حاجتين"
            count in 3..10 -> "$count حاجات"
            else -> "$count حاجة"
        }

    /** «3 ورديات», «ورديتين», «وردية واحدة» — the same agreement rule for shifts. */
    fun shifts(count: Int): String =
        when {
            count == 1 -> "وردية واحدة"
            count == 2 -> "ورديتين"
            count in 3..10 -> "$count ورديات"
            else -> "$count وردية"
        }

    /** A count with its noun, agreeing in Arabic. */
    fun countOf(
        count: Int,
        noun: String,
    ): String =
        when {
            count == 1 -> "$noun ${days(1)}"
            count == 2 -> "$noun ${days(2)}"
            else -> "${days(count)} $noun"
        }

    /** «تطبيق واحدة» / «تطبيقين» / «3 تطبيقات» — the extra-shift count, agreeing. */
    fun extraShifts(count: Int): String =
        when {
            count == 1 -> "تطبيق واحدة"
            count == 2 -> "تطبيقين"
            count in 3..10 -> "$count تطبيقات"
            else -> "$count تطبيق"
        }

    /** «دقيقة واحدة» / «دقيقتين» / «3 دقايق» — the minutes left on the edit window, agreeing. */
    fun minutes(count: Int): String =
        when {
            count == 1 -> "دقيقة واحدة"
            count == 2 -> "دقيقتين"
            count in 3..10 -> "$count دقايق"
            else -> "$count دقيقة"
        }

    /** A signed figure that keeps its sign on the left in an Arabic line. */
    fun signed(value: Double): String {
        val text = money(kotlin.math.abs(value))
        return when {
            value < 0 -> "\u200E-" + text
            value > 0 -> "\u200E+" + text
            else -> text
        }
    }

    fun money(value: Double): String {
        val n = Math.round(value).toLong()
        val digits = n.toString()
        val out = StringBuilder()
        for ((i, c) in digits.withIndex()) {
            if (i > 0 && (digits.length - i) % 3 == 0) out.append(',')
            out.append(c)
        }
        return out.toString()
    }
}
