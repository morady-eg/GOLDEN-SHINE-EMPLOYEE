package com.goldenshine.employee.ui.design

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.goldenshine.employee.core.GsText

/**
 * 25 Dec 2026 — تنظيف خانة المبلغ قبل أي استخدام:
 *  • ٠-٩ (عربي) و۰-۹ (فارسي) و０-９ (عريض) بيتحوّلوا لأرقام لاتيني، و«٫»/«،» بتبقى نقطة.
 *  • نقطة عشرية واحدة، وبعدها رقمين (قرش) على الأكثر.
 *  • **مفيش قص صامت**: الجزء الصحيح مهما طال بيفضل زي ما هو، و[amountProblem] هي اللي بتقول
 *    للموظف إنه عدّى الحد — عشان مايشوفش رقم اتغيّر من نفسه.
 */
internal fun cleanAmount(raw: String): String {
    // زي `GsText.moneyFrom`: «٫» و«،» بتبقى نقطة، والفاصلة اللاتينية بتتشال (فواصل الآلاف).
    val latin =
        GsText.latinDigits(raw)
            .replace('\u066B', '.') // ٫
            .replace('\u060C', '.') // ،
            .replace('\uFF0E', '.') // ．(عريضة)
            .replace('\uFF0C', ',') // ，(عريضة)
            .replace(",", "")
    val out = StringBuilder(latin.length)
    var dot = false
    var frac = 0
    for (ch in latin) {
        when {
            ch.isDigit() && !dot -> out.append(ch)
            ch.isDigit() && frac < 2 -> { out.append(ch); frac++ }
            ch == '.' && !dot -> { out.append(ch); dot = true }
        }
    }
    return out.toString()
}

/** أكبر مبلغ بيقبله التطبيق: ٩٬٩٩٩٬٩٩٩٫٩٩ ج (٧ أرقام صحيح + قرشين). */
internal const val AMOUNT_MAX_WHOLE_DIGITS = 7
internal const val AMOUNT_MAX_TEXT = "9,999,999"

/**
 * 25 Dec 2026 — رسالة تحت خانة المبلغ، أو null لو الرقم سليم. الشاشة بتعرضها وتقفل الزرار،
 * بدل ما تقص الرقم في نص الخانة من غير ما الموظف ياخد باله.
 */
internal fun amountProblem(text: String): String? {
    if (text.isEmpty()) return null
    if (text == ".") return "اكتب رقم صحيح"
    if (text.toDoubleOrNull() == null) return "اكتب رقم صحيح"
    val whole = text.substringBefore('.').trimStart('0').length
    if (whole > AMOUNT_MAX_WHOLE_DIGITS) return "الحد الأقصى $AMOUNT_MAX_TEXT جنيه"
    return null
}

/**
 * «1,500» و«1,500.75» — الرقم بيتعرض مجموع بفواصل في الجزء الصحيح بس، والقيمة اللي التطبيق بيحتفظ
 * بيها ويبعتها هي الأرقام والنقطة زي ما هي.
 *
 * 23 Dec 2026 — الكراش على 216: التحويل كان بيحط فواصل (النص المعروض أطول من الأصلي) ويرجّع
 * `OffsetMapping.Identity`، فلما المؤشر يقف على آخر النص المعروض (٥ في «1,500») كان بيقول للأصلي
 * «٥» والنص الأصلي طوله ٤ → `IllegalStateException` من `BasicTextField`.
 *
 * الـmapping هنا محسوب من مواضع الفواصل والنقطة: كل فاصلة بتزحزح مكانها بمقدار واحد، والنقطة
 * بتحجز مكانها، والاتجاه العكسي بيدوّر على آخر مكان أصلي بيوصل له المؤشر، ومحدود بالطول في الحالتين.
 */
internal object ThousandsSeparator : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (raw.isEmpty()) return TransformedText(AnnotatedString(raw), OffsetMapping.Identity)
        val dot = raw.indexOf('.')
        val intPart = if (dot >= 0) raw.substring(0, dot) else raw
        val fracPart = if (dot >= 0) raw.substring(dot + 1) else ""
        // أي حاجة غير الأرقام (أو نقطتين) بتتعرض زي ما هي بمابنج مطابق بدل مابنج مش مضمون.
        if (intPart.any { !it.isDigit() } || fracPart.any { !it.isDigit() }) {
            return TransformedText(AnnotatedString(raw), OffsetMapping.Identity)
        }
        val n = intPart.length
        val groupedInt =
            buildString(n + n / 3) {
                intPart.forEachIndexed { i, c ->
                    if (i > 0 && (n - i) % 3 == 0) append(',')
                    append(c)
                }
            }
        val grouped = if (dot >= 0) groupedInt + "." + fracPart else groupedInt
        // مواضع الفواصل في إحداثيات النص الأصلي: قبل الحرف i.
        val commaAt = HashSet<Int>()
        for (i in 1 until n) if ((n - i) % 3 == 0) commaAt.add(i)

        fun commasBefore(offset: Int): Int {
            var count = 0
            val end = offset.coerceIn(0, n)
            for (i in 1..end) if (commaAt.contains(i)) count++
            return count
        }

        val mapping =
            object : OffsetMapping {
                override fun originalToTransformed(offset: Int): Int {
                    val o = offset.coerceIn(0, raw.length)
                    val t =
                        if (o <= n) {
                            o + commasBefore(o)
                        } else {
                            groupedInt.length + (o - n)
                        }
                    return t.coerceIn(0, grouped.length)
                }

                override fun transformedToOriginal(offset: Int): Int {
                    val t = offset.coerceIn(0, grouped.length)
                    if (t <= groupedInt.length) {
                        var o = 0
                        while (o < n && (o + 1) + commasBefore(o + 1) <= t) o++
                        return o.coerceIn(0, raw.length)
                    }
                    return (n + (t - groupedInt.length)).coerceIn(0, raw.length)
                }
            }
        return TransformedText(AnnotatedString(grouped), mapping)
    }
}
