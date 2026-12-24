package com.goldenshine.employee

import com.goldenshine.employee.data.payroll.Money
import com.goldenshine.employee.ui.design.amountProblem
import com.goldenshine.employee.ui.design.cleanAmount
import org.junit.Assert.assertEquals
import org.junit.Test

/** 25 Dec 2026 — الجنيه ↔ القرش من غير فقد، وتنظيف خانة المبلغ (عربي/لاتيني/عشري). */
class MoneyPiastreTest {
    @Test
    fun poundsBecomePiastresWithoutLosingThePiastre() {
        assertEquals(99999L, Money.piasters(999.99))
        assertEquals(29L, Money.piasters(0.29))
        assertEquals(100000L, Money.piasters(1000.0))
        assertEquals(1L, Money.piasters(0.01))
        assertEquals(0L, Money.piasters(0.0))
    }

    @Test
    fun theTextShownInTheFieldKeepsThePiastres() {
        assertEquals("999.99", Money.egpText(999.99))
        assertEquals("0.29", Money.egpText(0.29))
        assertEquals("1000", Money.egpText(1000.0))
        assertEquals("1.05", Money.egpText(1.05))
    }

    @Test
    fun arabicDigitsInTheAmountFieldBecomeLatin() {
        assertEquals("1234", cleanAmount("١٢٣٤"))
        assertEquals("1234", cleanAmount("۱۲۳۴"))
        assertEquals("999.99", cleanAmount("٩٩٩٫٩٩"))
        assertEquals("0.29", cleanAmount("٠٫٢٩"))
    }

    /** 25 Dec 2026 — مفيش قص صامت: المبلغ فوق ٦ أرقام بيفضل زي ما هو، والرسالة هي اللي بتقول الحد. */
    @Test
    fun theAmountIsNeverSilentlyCut() {
        assertEquals("1000000", cleanAmount("1000000"))
        assertEquals("1500000", cleanAmount("1500000"))
        assertEquals("10000000", cleanAmount("10000000"))
        assertEquals(null, amountProblem("9999999.99"))
        assertEquals("الحد الأقصى 9,999,999 جنيه", amountProblem("10000000"))
        assertEquals("الحد الأقصى 9,999,999 جنيه", amountProblem("1500000.00".replace("1500000", "15000000")))
    }

    /** أرقام عريضة (０-９) من كيبوردات شرق آسيا. */
    @Test
    fun fullwidthDigitsBecomeLatin() {
        assertEquals("1000", cleanAmount("１０００"))
        assertEquals("9999999.99", cleanAmount("９９９９９９９．９９"))
    }

    @Test
    fun aTextThatIsNotANumberSaysSo() {
        assertEquals("اكتب رقم صحيح", amountProblem("."))
        assertEquals(null, amountProblem(""))
        assertEquals(null, amountProblem("0.29"))
    }

    @Test
    fun theAmountFieldKeepsOneDecimalPointAndTwoDecimals() {
        assertEquals("12.5", cleanAmount("12.5"))
        assertEquals("12.50", cleanAmount("12.504"))
        assertEquals("12.50", cleanAmount("12.50.7"))
        assertEquals("", cleanAmount("abc"))
        assertEquals("1500", cleanAmount("1,500"))
        assertEquals("9999999", cleanAmount("9999999"))
    }
}
