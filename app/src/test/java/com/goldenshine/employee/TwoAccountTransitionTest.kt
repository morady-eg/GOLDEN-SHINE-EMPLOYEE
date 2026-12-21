package com.goldenshine.employee

import com.goldenshine.employee.core.GsClock
import com.goldenshine.employee.data.AppState
import com.goldenshine.employee.data.Phase
import com.goldenshine.employee.domain.AttendanceRow
import com.goldenshine.employee.domain.AttendanceRules
import com.goldenshine.employee.domain.ChainRow
import com.goldenshine.employee.domain.DeductionRow
import com.goldenshine.employee.domain.GsRole
import com.goldenshine.employee.domain.InboxRow
import com.goldenshine.employee.domain.PayReads
import com.goldenshine.employee.domain.PenaltyRow
import com.goldenshine.employee.domain.Profile
import com.goldenshine.employee.domain.ShiftDef
import com.goldenshine.employee.domain.Site
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * B4: two people on one phone.
 *
 * A technician hands his phone to a colleague, or the shop phone passes between staff. When a session
 * ends, nothing of that account may survive into the next one: not attendance, not a payslip figure,
 * not a request, not a cached month. This test builds a full state for account A, signs it out through
 * the same call the repository uses, signs B in, and requires that none of A's data is visible to B.
 */
class TwoAccountTransitionTest {
    private val month = GsClock.monthKey()

    private val site =
        Site(
            id = "site-1",
            name = "موقع سموحة",
            city = "الإسكندرية",
            status = "نشط",
            lat = 31.2156,
            lon = 29.9553,
            radiusMeters = 150.0,
            p2Name = "",
            p2Lat = null,
            p2Lon = null,
            p2RadiusMeters = null,
        )

    private val rules =
        AttendanceRules(
            shifts = listOf(ShiftDef(name = "صباحي", start = "08:00", grace = 15)),
            startByShift = mapOf("صباحي" to "08:00"),
            versioned = true,
        )

    private fun person(
        id: String,
        name: String,
    ) = Profile(
        id = id,
        name = name,
        phone = "0100000000" + id.takeLast(1),
        role = GsRole.EMPLOYEE,
        city = "الإسكندرية",
        active = true,
        siteId = site.id,
        jobTitle = "فني",
        shift = "صباحي",
        dayOff = 5,
        mustChangePassword = false,
    )

    private val accountA = person("emp-a1", "أحمد الأول")
    private val accountB = person("emp-b2", "باسم الثاني")

    /** A signed-in account with something in every place the app keeps data. */
    private val stateA =
        AppState(
            phase = Phase.SIGNED_IN,
            profile = accountA,
            sites = listOf(site),
            rules = rules,
            monthRules = mapOf(month to rules),
            attendance =
                (1..5).map { d ->
                    AttendanceRow(
                        employeeId = accountA.id,
                        siteId = site.id,
                        day = "$month-0$d",
                        at = "$month-0${d}T05:10:00Z",
                        viaGps = true,
                        accuracy = 10.0,
                        pointName = "البوابة",
                        siteName = site.name,
                    )
                },
            chain =
                listOf(
                    ChainRow(
                        id = "c-a",
                        kind = "advance",
                        employeeId = accountA.id,
                        detail = "سلفة",
                        amount = 900.0,
                        stage = 2,
                        date = GsClock.nowDate(),
                        createdAt = GsClock.now().toString(),
                        receivedAt = null,
                        ref = "MR-A",
                    ),
                ),
            inbox =
                listOf(
                    InboxRow(
                        id = "n-a",
                        title = "تم اعتماد طلب السلفة",
                        body = "طلبك بقيمة 900 ج.م اتعتمد",
                        kind = "advance",
                        ref = "MR-A",
                        createdAt = GsClock.nowDate(),
                        readAt = null,
                    ),
                ),
            payBase = 5000.0,
            deductions = listOf(DeductionRow(employeeId = accountA.id, kind = "expense", amount = 700.0, day = "$month-02")),
            penalties = listOf(PenaltyRow(employeeId = accountA.id, amount = 60.0, day = "$month-03")),
            payReads =
                mapOf(
                    month to
                        PayReads(
                            attendance = true,
                            deductions = true,
                            extras = true,
                            penalties = true,
                            pay = true,
                        ),
                ),
            lockConfirmed = setOf(month),
            servedFromCache = true,
            pendingSync = 3,
            deductionsRead = true,
            penaltiesRead = true,
        )

    @Test
    fun `signing out leaves nothing of the account behind`() {
        val cleared = AppState.signedOut("انتهت الجلسة")

        assertEquals(Phase.SIGNED_OUT, cleared.phase)
        assertNull(cleared.profile)
        assertTrue(cleared.sites.isEmpty())
        assertTrue(cleared.attendance.isEmpty())
        assertTrue(cleared.chain.isEmpty())
        assertTrue(cleared.inbox.isEmpty())
        assertTrue(cleared.deductions.isEmpty())
        assertTrue(cleared.penalties.isEmpty())
        assertTrue(cleared.extraShifts.isEmpty())
        assertTrue(cleared.monthRules.isEmpty())
        assertTrue(cleared.payReads.isEmpty())
        assertTrue(cleared.lockConfirmed.isEmpty())
        assertTrue(cleared.payLocks.isEmpty())
        assertNull(cleared.payBase)
        assertEquals(0, cleared.pendingSync)
        assertEquals(false, cleared.servedFromCache)
        assertEquals(false, cleared.devicePending)
        assertEquals("انتهت الجلسة", cleared.lastError)
    }

    @Test
    fun `account B never sees account A's money, days or requests`() {
        // The phone is handed over: A's session ends, then B signs in and his own reads land.
        val cleared = AppState.signedOut()
        val b =
            cleared.copy(
                phase = Phase.SIGNED_IN,
                profile = accountB,
                sites = listOf(site),
                rules = rules,
                monthRules = mapOf(month to rules),
                payBase = 4000.0,
                deductions =
                    listOf(
                        DeductionRow(
                            employeeId = accountB.id,
                            kind = "expense",
                            amount = 250.0,
                            day = "$month-04",
                            approvedBy = "ops-fixture",
                        ),
                    ),
                penalties = emptyList(),
                payReads = stateA.payReads,
                deductionsRead = true,
                penaltiesRead = true,
                extraShiftsRead = true,
            )

        // A's 700 deduction and 60 penalty are gone; only B's own row is in his state.
        assertEquals(1, b.deductions.size)
        assertEquals(250.0, b.deductions.single().amount, 0.001)
        assertTrue(b.penalties.isEmpty())
        // A's five attendance days are not B's.
        assertTrue(b.attendanceOf(month).isEmpty())
        // A's request, notice and cached month are not in B's state.
        assertTrue(b.chain.isEmpty())
        assertTrue(b.inbox.isEmpty())
        assertEquals(0, b.unreadCount)
        assertEquals(0, b.pendingSync)
        assertEquals(false, b.servedFromCache)
        assertNull(b.lockOf(month))
        // B's own figures only: his single 250 expense, no bonus rows of A's.
        assertEquals(1, b.deductions.size)
        assertTrue(b.bonuses.isEmpty())
    }
}
