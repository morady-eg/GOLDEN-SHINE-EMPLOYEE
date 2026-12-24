package com.goldenshine.employee

import com.goldenshine.employee.data.payroll.AppNotification
import com.goldenshine.employee.data.payroll.AttendanceDay
import com.goldenshine.employee.data.payroll.Me
import com.goldenshine.employee.data.payroll.MeShift
import com.goldenshine.employee.data.payroll.roleOf
import com.goldenshine.employee.data.payroll.toInboxRow
import com.goldenshine.employee.data.payroll.toProfile
import com.goldenshine.employee.data.payroll.toRow
import com.goldenshine.employee.domain.GsRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The worker's answer as the models the screens already draw. */
class PayrollMappingTest {

    private val me = Me(
        userId = 6,
        name = "موظف تجريبي",
        code = "1010",
        role = "employee",
        employeeId = 10,
        loginMobile = "01000000077",
        sites = listOf(1L),
        shift = MeShift(4, "shift 12", 720, 480, "open"),
        permissions = emptyMap(),
        jobTitle = "فني تكييف",
        dayOff = 0,
    )

    @Test
    fun `the profile carries the person, his primary site and his shift`() {
        val profile = me.toProfile(mustChangePassword = false)

        // 22 Dec 2026 — `id` هو صف الموظف (10) مش حساب الدخول (6)؛ الحساب في `accountId`.
        assertEquals("10", profile.id)
        assertEquals("6", profile.accountId)
        assertEquals("1010", profile.employeeNo)
        assertEquals("موظف تجريبي", profile.name)
        assertEquals("01000000077", profile.phone)
        assertEquals("1", profile.siteId)
        assertEquals("shift 12", profile.shift)
        assertEquals(GsRole.EMPLOYEE, profile.role)
        assertTrue(profile.active)
    }

    @Test
    fun `the job title and the day off come from the server, and Sunday stays Sunday`() {
        val profile = me.toProfile(mustChangePassword = false)

        assertEquals("فني تكييف", profile.jobTitle)
        // 23 Dec 2026 — السيرفر بيرقّم 0=الأحد، والتطبيق بيرقّم 1=الإثنين…7=الأحد.
        // فالأحد بيوصل للتطبيق 7، و«مفيش يوم راحة» بتبقى -1.
        assertEquals(7, profile.dayOff)
    }

    @Test
    fun `a city the schema does not have stays empty, and a missing day off is -1`() {
        val profile = me.copy(dayOff = null).toProfile(mustChangePassword = false)

        assertEquals("", profile.city)
        assertEquals(-1, profile.dayOff)
    }

    @Test
    fun `a day keeps the server's status and lateness`() {
        val row = AttendanceDay(
            id = 1,
            workDate = "2026-12-22",
            checkedAt = "2026-12-22T11:29:27Z",
            status = "accepted",
            statusLabel = "حضور",
            siteName = "site A",
            shiftName = "shift 12",
            lateMinutes = 91,
            graceMinutes = 0,
            distanceMetres = 12,
            accuracyMetres = 8,
            note = "",
        ).toRow(employeeId = "10", siteId = "1")

        assertEquals("10", row.employeeId)
        assertEquals("1", row.siteId)
        assertEquals("2026-12-22", row.day)
        assertEquals("site A", row.siteName)
        assertEquals(8.0, row.accuracy!!, 0.001)
        assertEquals("2026-12-22T11:29:27Z", row.at)
    }

    @Test
    fun `a notification becomes an inbox row and a read one is not unread`() {
        val unread = AppNotification(
            19, "password_changed", "تم تغيير كلمة السر", "سجّل دخول تاني", "users", "6", "", "2026-12-22T11:00:00Z",
        ).toInboxRow()
        val read = unread.copy(readAt = "2026-12-22T11:26:19Z")

        assertTrue(unread.unread)
        assertEquals(false, read.unread)
        assertEquals("password_changed", unread.kind)
        assertEquals("6", unread.ref)
    }

    @Test
    fun `the four server roles all open this app as the one employee role, and anything else is null`() {
        // 22 Dec 2026 — تطبيق الموظف عنده دور واحد؛ الأدوار الأربعة بتدخل كلها كموظف.
        assertEquals(GsRole.EMPLOYEE, roleOf("employee"))
        assertEquals(GsRole.EMPLOYEE, roleOf("gs"))
        assertEquals(GsRole.EMPLOYEE, roleOf("ops"))
        assertEquals(GsRole.EMPLOYEE, roleOf("gm"))
        assertNull(roleOf("supervisor"))
        assertNull(roleOf("storekeeper"))
        assertNull(roleOf("accountant"))
        assertNull(roleOf(null))
    }
}

/** «سجل الجزاءات» feeds the card the fields it already draws, and nothing new. */
class PenaltyMappingTest {

    @Test
    fun `a penalty fills the card the screen already draws`() {
        val row = com.goldenshine.employee.data.payroll.PayrollRepository.Penalty(
            id = 1,
            workDate = "2026-12-22",
            title = "تأخير متكرر",
            reason = "تأخير متكرر عن موعد الوردية",
            source = "manual",
            status = "active",
            valueDays = 0.5,
            amountPiasters = 15000,
            appliedAt = "2026-12-22T11:49:18.043Z",
            voidedAt = "",
            voidReason = "",
        ).toRow(employeeId = "10")

        assertEquals("10", row.employeeId)
        assertEquals("تأخير متكرر", row.type)
        assertEquals("2026-12-22", row.day)
        assertEquals(150.0, row.amount, 0.001)
        // No name in the answer, so the card shows no approver rather than a bare user id.
        assertEquals("", row.by)
    }
}
