package com.goldenshine.employee

import com.goldenshine.employee.data.payroll.ApiReply
import com.goldenshine.employee.data.payroll.ApiTransport
import com.goldenshine.employee.data.payroll.PayrollApi
import com.goldenshine.employee.data.payroll.PayrollRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The repository against the bodies the server actually sends (the generated doc's section 9, and the
 * same shapes seen live on the test worker). Every case here exists because a field name or a status
 * code carries meaning the app would otherwise get wrong.
 */
class PayrollRepositoryTest {

    private class FakeTransport(var reply: ApiReply) : ApiTransport {
        val calls = mutableListOf<Triple<String, String, String?>>()
        override suspend fun call(method: String, path: String, body: String?): ApiReply {
            calls += Triple(method, path, body)
            return reply
        }
    }

    private fun repo(reply: ApiReply) = PayrollRepository(PayrollApi(FakeTransport(reply)))

    private val fix = PayrollRepository.Fix(31.2001, 29.9187, 8.0)

    @Test
    fun `a first check-in is 201 and its outcome is in attendance_status, not the top-level status`() =
        runBlocking {
            val transport = FakeTransport(
                ApiReply(
                    201,
                    """{"status":"ok","attendance":{"id":1,"work_date":"2026-12-22",
                       "checked_at":"2026-12-22T11:29:27Z","status":"accepted",
                       "site":{"id":1,"name":"site A"},
                       "shift":{"id":4,"name":"shift 12","start_minute":720},
                       "distance_m":0,"accuracy_m":8,"note":null,
                       "late_minutes_raw":89,"grace_minutes":0,"late_minutes":89},
                       "lateness_penalty":{"created":false,"reason":"lateness_deduction_disabled"}}""",
                ),
            )
            val result = PayrollRepository(PayrollApi(transport)).checkIn(fix, "outbox-1")

            assertEquals(201, result.httpStatus)
            assertTrue(result.created)
            assertFalse(result.needsReview)
            assertEquals("accepted", result.attendanceStatus)
            assertEquals(1L, result.attendanceId)
            assertEquals("2026-12-22", result.workDate)
            assertTrue(transport.calls.single().third!!.contains("outbox-1"))
        }

    @Test
    fun `a review check-in is 202 and says review`() = runBlocking {
        val result = repo(
            ApiReply(
                202,
                """{"status":"ok","attendance_status":"review",
                   "attendance":{"id":1,"work_date":"2026-12-22","status":"review"}}""",
            ),
        ).checkIn(fix, "outbox-2")

        assertEquals(202, result.httpStatus)
        assertTrue(result.needsReview)
        assertEquals("review", result.attendanceStatus)
    }

    @Test
    fun `a repeated key is 200 with duplicate true and is not a new row`() = runBlocking {
        val result = repo(
            ApiReply(
                200,
                """{"status":"ok","duplicate":true,
                   "attendance":{"id":1,"work_date":"2026-12-22","status":"accepted"}}""",
            ),
        ).checkIn(fix, "outbox-1")

        assertFalse(result.created)
        assertTrue(result.duplicate)
        assertEquals(1L, result.attendanceId)
    }

    @Test
    fun `the preview carries the server's own verdict`() = runBlocking {
        val preview = repo(
            ApiReply(
                200,
                """{"status":"ok","would_status":"accepted","in_range":true,
                   "nearest_site":{"id":1,"name":"site A"},
                   "open_shift":{"id":4,"name":"shift 12","start_minute":720,"is_mine":true},
                   "already_checked_in":false}""",
            ),
        ).preview(fix)

        assertTrue(preview.accepted)
        assertTrue(preview.inRange)
        assertEquals("shift 12", preview.openShiftName)
        assertTrue(preview.openShiftIsMine)
        assertFalse(preview.alreadyCheckedIn)
    }

    @Test
    fun `a day carries the lateness and distance the server computed`() = runBlocking {
        val days = repo(
            ApiReply(
                200,
                """{"status":"ok","month":"2026-12","count":1,
                   "days":[{"id":1,"work_date":"2026-12-22","checked_at":"2026-12-22T11:29:27Z",
                            "status":"accepted","status_label":"حضور",
                            "site":{"id":1,"name":"site A"},
                            "shift":{"id":4,"name":"shift 12","start_minute":720},
                            "distance_m":12,"accuracy_m":8,"note":"",
                            "late_minutes_raw":89,"grace_minutes":5,"late_minutes":84}],
                   "attempts":[]}""",
            ),
        ).myAttendance("2026-12")

        val day = days.single()
        assertEquals("accepted", day.status)
        assertEquals("حضور", day.statusLabel)
        assertEquals("site A", day.siteName)
        assertEquals(84, day.lateMinutes)
        assertEquals(5, day.graceMinutes)
        assertEquals(12, day.distanceMetres)
    }

    @Test
    fun `the month's money keeps piasters and the server's own totals`() = runBlocking {
        val money = repo(
            ApiReply(
                200,
                """{"status":"ok","month":"2026-12","month_status":"open","frozen":false,
                   "currency":"EGP","money_visible":true,"tab":"all","rows":[],
                   "counts":{"attendance":0,"extra_shifts":0,"bonuses":0,"penalties":0,"expenses":0},
                   "rows_sum_piasters":0,
                   "totals":{"salary_piasters":600000,"bonuses_piasters":0,"extra_shifts_piasters":0,
                             "penalties_piasters":0,"expenses_piasters":25000,"net_piasters":575000},
                   "negative":false,"paid_days":0,"attendance_days":1,"rest_paid_days":0,
                   "rest_earned_days":0,"review_days":0,"engine_version":"money-2"}""",
            ),
        ).myMoney("2026-12")

        assertEquals(575000L, money.totalsPiasters["net_piasters"])
        assertEquals(25000L, money.totalsPiasters["expenses_piasters"])
        assertEquals("money-2", money.engineVersion)
        assertEquals(1, money.attendanceDays)
        assertTrue(money.visible)
    }

    @Test
    fun `the payslip shows the server's EGP strings next to the piasters`() = runBlocking {
        val slip = repo(
            ApiReply(
                200,
                """{"status":"ok","month_status":"open","frozen":false,
                   "payslip":{"employee_id":10,"month":"2026-12","base_salary_piasters":600000,
                              "attendance_days":1,"review_days":0,"paid_days":0,
                              "salary_piasters":600000,"bonuses_piasters":0,"extra_shifts_piasters":0,
                              "penalties_piasters":0,"expenses_piasters":0,"net_piasters":600000,
                              "negative":false,"net_egp":"6000.00","day_wage_egp":"230.77",
                              "currency":"EGP","engine_version":"money-2"}}""",
            ),
        ).payslip("2026-12")

        assertEquals(600000L, slip.netPiasters)
        assertEquals("6000.00", slip.netEgp)
        assertEquals("230.77", slip.dayWageEgp)
        assertEquals("EGP", slip.currency)
    }

    @Test
    fun `an unread inbox can be read and marked`() = runBlocking {
        val transport = FakeTransport(
            ApiReply(
                200,
                """{"status":"ok","unread_count":2,"count":1,
                   "notifications":[{"id":19,"type":"password_changed","title":"تم تغيير كلمة السر",
                                     "body":"سجّل دخول تاني","ref_type":"users","ref_id":"6",
                                     "read_at":null,"created_at":"2026-12-22T11:00:00Z"}]}""",
            ),
        )
        val repository = PayrollRepository(PayrollApi(transport))
        val inbox = repository.notifications()

        assertEquals(2, inbox.unreadCount)
        assertEquals("", inbox.items.single().readAt)
        assertEquals("users", inbox.items.single().refType)

        repository.markRead(19)
        assertEquals("/notifications/19/read", transport.calls.last().second)
    }

    @Test
    fun `messages are asked for by room, because the server refuses without it`() = runBlocking {
        val transport = FakeTransport(
            ApiReply(
                200,
                """{"status":"ok","room":{"id":1,"kind":"team","name":"الفريق"},"count":1,
                   "messages":[{"id":7,"room_id":1,"sender_user_id":6,"body":"تمام",
                                "has_image":false,"created_at":"2026-12-22T11:00:00Z"}]}""",
            ),
        )
        val messages = PayrollRepository(PayrollApi(transport)).messages(1)

        assertEquals("/chat/messages?room_id=1", transport.calls.single().second)
        assertEquals("تمام", messages.single().body)
        assertFalse(messages.single().hasImage)
    }

    @Test
    fun `a money list keeps the server's total and its paging flag`() = runBlocking {
        val transport = FakeTransport(
            ApiReply(
                200,
                """{"status":"ok","month":"2026-12","count":0,"penalties":[],"total_piasters":0,
                   "limit":200,"offset":0,"has_more":false,"currency":"EGP","money_visible":true}""",
            ),
        )
        val list = PayrollRepository(PayrollApi(transport)).penalties("2026-12")

        assertEquals("/penalties?month=2026-12", transport.calls.single().second)
        assertEquals(0, list.count)
        assertEquals(0L, list.totalPiasters)
        assertTrue(list.visible)
        assertFalse(list.hasMore)
    }

    @Test
    fun `a leave request sends the day and leaves the optional fields out when empty`() = runBlocking {
        val transport = FakeTransport(ApiReply(201, """{"status":"ok"}"""))
        PayrollRepository(PayrollApi(transport)).requestLeave("2026-12-25", "", "")

        val body = transport.calls.single().third!!
        assertTrue(body.contains("2026-12-25"))
        assertFalse(body.contains("type"))
        assertFalse(body.contains("reason"))
    }

    @Test
    fun `a penalty keeps its priced size and amount exactly as the server sent them`() = runBlocking {
        val list = repo(
            ApiReply(
                200,
                """{"status":"ok","month":"2026-12","count":1,
                   "penalties":[{"id":1,"employee_id":10,"work_date":"2026-12-22","month":"2026-12",
                     "site_id":null,"catalog_id":null,"title":"تأخير متكرر",
                     "reason":"تأخير متكرر عن موعد الوردية","source":"manual","lateness_minutes":null,
                     "status":"active","applied_by":7,"applied_at":"2026-12-22T11:49:18.043Z",
                     "voided_by":null,"voided_at":null,"void_reason":null,
                     "value_days":0.5,"value_hundredths":50,"daily_wage_piasters":30000,
                     "basic_used_piasters":900000,"amount_piasters":15000}],
                   "total_piasters":15000,"limit":200,"offset":0,"has_more":false,
                   "currency":"EGP","money_visible":true}""",
            ),
        ).penalties("2026-12")

        val penalty = list.rows.single()
        assertEquals("تأخير متكرر", penalty.title)
        assertEquals(0.5, penalty.valueDays, 0.0001)
        assertEquals(15000L, penalty.amountPiasters)
        assertEquals("active", penalty.status)
        assertEquals(15000L, list.totalPiasters)
    }

    @Test
    fun `a bonus keeps the server's total even when it does not count a pending row`() = runBlocking {
        val list = repo(
            ApiReply(
                200,
                """{"status":"ok","month":"2026-12","count":1,
                   "bonuses":[{"id":1,"employee_id":10,"work_date":"2026-12-22","month":"2026-12",
                     "reason":"مكافأة أداء على الشهر","status":"pending","created_by":7,
                     "created_at":"2026-12-22T11:49:19.474Z","voided_by":null,"voided_at":null,
                     "void_reason":null,"amount_piasters":25000}],
                   "total_piasters":0,"limit":200,"offset":0,"has_more":false,
                   "currency":"EGP","money_visible":true}""",
            ),
        ).bonuses("2026-12")

        assertEquals(25000L, list.rows.single().amountPiasters)
        assertEquals("pending", list.rows.single().status)
        // The server's own total is kept as it is; it is not recomputed from the rows here.
        assertEquals(0L, list.totalPiasters)
    }

    @Test
    fun `an extra shift carries its price and its approval`() = runBlocking {
        val list = repo(
            ApiReply(
                200,
                """{"status":"ok","month":"2026-12","count":1,
                   "extra_shifts":[{"id":1,"employee_id":10,"site_id":1,"work_date":"2026-12-22",
                     "month":"2026-12","status":"approved","requested_by":7,"requested_role":"ops",
                     "approved_by":7,"approved_at":"2026-12-22T11:49:20Z","reject_reason":null,
                     "created_at":"2026-12-22T11:49:20.860Z","price_piasters":15000}],
                   "total_piasters":15000,"limit":200,"offset":0,"has_more":false,
                   "currency":"EGP","money_visible":true}""",
            ),
        ).extraShifts("2026-12")

        val shift = list.rows.single()
        assertEquals(1L, shift.siteId)
        assertEquals(15000L, shift.pricePiasters)
        assertEquals("approved", shift.status)
        assertEquals("", shift.rejectReason)
    }
}
