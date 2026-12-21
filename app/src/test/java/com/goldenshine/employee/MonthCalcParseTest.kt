package com.goldenshine.employee

import com.goldenshine.employee.data.monthCalcOf
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 17 Dec 2026: the app prints what `gs_my_month` returned. This checks the reading itself on synthetic
 * JSON — no server, no database — so a shape change on the server cannot silently become a zero here.
 */
class MonthCalcParseTest {
    private fun row(json: String): JsonObject = Json.parseToJsonElement(json) as JsonObject

    @Test
    fun theCoreFiguresAreCopiedAsTheyArrive() {
        val calc =
            monthCalcOf(
                "2026-12",
                row(
                    """{"month":"2026-12","last_counted_day":16,"attendance_days":6,
                   "absences":["2026-12-01","2026-12-02"],
                   "rest_paid":["2026-12-04"],"rest_pending":[],
                   "daily_wage":200.0,"late":[],"late_total":0}""",
                ),
            )
        assertEquals(6, calc.attendanceDays)
        assertEquals(2, calc.absences.size)
        assertEquals(listOf("2026-12-04"), calc.restPaid)
        assertEquals(200.0, calc.dailyWage!!, 0.001)
        assertEquals(16, calc.lastCountedDay)
    }

    @Test
    fun aLateDayKeepsTheMoneyTheServerCharged() {
        val calc =
            monthCalcOf(
                "2026-12",
                row(
                    """{"month":"2026-12","attendance_days":1,"absences":[],"rest_paid":[],"rest_pending":[],
                   "daily_wage":200.0,"late":[{"day":"2026-12-17","minutes":27,"amount":20.0}],
                   "late_total":20.0,"last_counted_day":16}""",
                ),
            )
        assertEquals(1, calc.late.size)
        assertEquals(20.0, calc.late.first().amount, 0.001)
        assertEquals(20.0, calc.lateTotal, 0.001)
    }

    @Test
    fun withoutThePayFunctionThereIsNoMoneyBlockAtAll() {
        val calc = monthCalcOf("2026-12", row("""{"attendance_days":0,"absences":[]}"""))
        assertNull(calc.money) // never a zero invented in place of the server's figure
    }

    @Test
    fun thePayBlockIsReadWhenTheServerSendsIt() {
        val calc =
            monthCalcOf(
                "2026-12",
                row(
                    """{"attendance_days":6,"absences":[],"rest_paid":[],"rest_pending":[],
                   "daily_wage":200.0,"late":[],"late_total":0,"last_counted_day":16,
                   "net":1150.0,"gross_pay":1200.0,"absent_total":0.0,"rest_paid_total":0.0,
                   "rest_pending_total":0.0,"extras_count":1,"extras_total":150.0,"bonus_total":0.0,
                   "penalties_total":0.0,"expenses_total":100.0,"deductions_total":100.0,
                   "log_all_total":1150.0,"log_present_total":1200.0,"log_extra_total":150.0,
                   "log_bonus_total":0.0,"log_penalty_total":0.0,"log_expense_total":100.0,
                   "export_present_days":6,"export_absent_days":0,"export_net":1150.0}""",
                ),
            )
        val money = calc.money!!
        assertEquals(1150.0, money.net, 0.001)
        assertEquals(150.0, money.extrasTotal, 0.001)
        assertEquals(1, money.extrasCount)
        assertEquals(1150.0, money.logAllTotal, 0.001)
    }

    /**
     * 18 Dec 2026, the incident: the owner's phone showed «مش قادر أجيب البيانات من السيرفر» on four
     * screens while the month had actually loaded. This is the literal reply gs_my_month_pay gave for a
     * real technician (01000000001, 2026-12), pasted as it came — so the parse is proved on the real
     * shape, including numeric fields written as 1200.00 and the export_* / last_counted_day fields.
     */
    @Test
    fun theRealServerReplyParsesIntoMoney() {
        val calc =
            monthCalcOf(
                "2026-12",
                row(
                    """{"net":2700,"late":[],"month":"2026-12","leaves":[],"absences":["2026-12-17"],
                   "gross_pay":3200,"paid_days":16,"rest_paid":[],"daily_wage":200,"export_net":2700,
                   "late_total":0,"absent_days":1,"bonus_total":0,"extras_count":0,"extras_total":0,
                   "rest_pending":[],"log_all_total":2700,"expenses_total":0,"attendance_days":16,
                   "log_bonus_total":0,"log_extra_total":0,"penalties_total":0,"rest_paid_total":0,
                   "deductions_total":500,"last_counted_day":17,"log_expense_total":500,
                   "log_penalty_total":0,"log_present_total":3200,"export_absent_days":1,
                   "rest_pending_total":0,"export_present_days":16,"net_negative_reason":null}""",
                ),
            )
        val money = calc.money ?: error("the real reply must parse into a money block")
        assertEquals(2700.0, money.net, 0.001)
        assertEquals(3200.0, money.grossPay, 0.001)
        assertEquals(500.0, money.deductionsTotal, 0.001)
        assertEquals(0.0, money.expensesTotal, 0.001)
        assertEquals(16, money.paidDays)
        assertEquals(17, calc.lastCountedDay)
    }
}
