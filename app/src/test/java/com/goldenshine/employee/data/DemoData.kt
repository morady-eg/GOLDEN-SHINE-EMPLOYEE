package com.goldenshine.employee.data

import com.goldenshine.employee.core.GsClock
import com.goldenshine.employee.domain.AttendanceRow
import com.goldenshine.employee.domain.AttendanceRules
import com.goldenshine.employee.domain.ChainRow
import com.goldenshine.employee.domain.DeductionRow
import com.goldenshine.employee.domain.ExtraShiftRow
import com.goldenshine.employee.domain.GsRole
import com.goldenshine.employee.domain.InboxRow
import com.goldenshine.employee.domain.PenaltyRow
import com.goldenshine.employee.domain.Profile
import com.goldenshine.employee.domain.ShiftDef
import com.goldenshine.employee.domain.Site

/**
 * The demo build's whole world: one made-up technician and enough of his month to show every screen.
 *
 * 16 December 2026, the owner's request for a build to look at: «نسخة عرض ملهاش علاقة بالسيرفر».
 * Nothing here is read from or written to the server — the demo build never opens a socket at all
 * (see the `demo` flag in [com.goldenshine.employee.core.GsHttp]), so a screen that looks empty here
 * is a screen with no fixture, not a network problem.
 */
object DemoData {
    const val EMPLOYEE_ID = "demo-employee-1"

    val profile =
        Profile(
            id = EMPLOYEE_ID,
            name = "محمد راضي",
            // 18 Dec 2026: an impossible number, so any picture or log of the demo can never be mistaken for a
            // real technician's line.
            phone = "00000000000",
            role = GsRole.EMPLOYEE,
            city = "الإسكندرية",
            active = true,
            siteId = "demo-site-1",
            jobTitle = "موظف استقبال",
            shift = "وردية 9 ص",
            dayOff = 5,
            mustChangePassword = false,
            employeeNo = "1042",
            // 18 Dec 2026: an impossible id for the same reason — no real Egyptian id starts with zero.
            nationalId = "00000000000000",
            hiredAt = "2024-03-01",
            contractType = "دوام كامل",
            managerName = "مدير الفرع",
        )

    /**
     * One shift, so the demo can price a check-in the way the server would: 09:00 with a five minute
     * grace. Without it every row after 15 December reads «محتاج مراجعة», which is the honest answer
     * for a row with no shift but the wrong face for a demo.
     */
    val rules =
        AttendanceRules(
            shifts = listOf(ShiftDef("وردية 9 ص", "09:00", 5, "sh0900")),
            startByShift = mapOf("وردية 9 ص" to "09:00", "sh0900" to "09:00"),
            versioned = true,
        )

    val sites =
        listOf(
            Site(
                id = "demo-site-1",
                name = "فرع سموحة",
                city = "الإسكندرية",
                status = "active",
                lat = 31.2156,
                lon = 29.9553,
                radiusMeters = 150.0,
                p2Name = "",
                p2Lat = null,
                p2Lon = null,
                p2RadiusMeters = null,
            ),
            Site(
                id = "demo-site-2",
                name = "فرع العجمي",
                city = "الإسكندرية",
                status = "active",
                lat = 31.1150,
                lon = 29.7600,
                radiusMeters = 150.0,
                p2Name = "",
                p2Lat = null,
                p2Lon = null,
                p2RadiusMeters = null,
            ),
        )

    private fun day(offset: Int): String =
        GsClock
            .now()
            .toLocalDate()
            .minusDays(offset.toLong())
            .toString()

    /**
     * The month so far: every working day from the 1st up to yesterday, Fridays off (his weekly day),
     * two days missed on purpose so غياب has something to show, and three late mornings. Built rather
     * than typed so the demo calendar and the profile's five numbers agree with each other and with
     * today's date, whenever the build is opened.
     */
    val attendance: List<AttendanceRow> =
        run {
            val today = GsClock.now().toLocalDate()
            val out = ArrayList<AttendanceRow>()
            for (d in 1 until today.dayOfMonth) {
                val date = today.withDayOfMonth(d)
                if (date.dayOfWeek.value == 5) continue // Friday, his day off
                if (d == 3 || d == 9) continue // two days he missed
                val time =
                    when (d) {
                        7, 12 -> "09:18"
                        15 -> "09:11"
                        5 -> "09:04"
                        else -> "08:57"
                    }
                out.add(
                    AttendanceRow(
                        employeeId = EMPLOYEE_ID,
                        siteId = if (d % 4 == 0) "demo-site-2" else "demo-site-1",
                        day = date.toString(),
                        at = "${date}T$time:00+02:00",
                        viaGps = true,
                        accuracy = 9.0,
                        pointName = if (d % 4 == 0) "فرع العجمي" else "فرع سموحة",
                        siteName = if (d % 4 == 0) "فرع العجمي" else "فرع سموحة",
                        shiftId = "sh0900",
                    ),
                )
            }
            out
        }

    val chain: List<ChainRow> =
        listOf(
            ChainRow(
                "demo-exp-1",
                "expense",
                EMPLOYEE_ID,
                "مصاريف أسبوعية",
                250.0,
                2,
                day(3),
                "${day(3)}T10:00:00+02:00",
                null,
                false,
                "EXP-1001",
            ),
            ChainRow(
                "demo-exp-2",
                "expense",
                EMPLOYEE_ID,
                "مصاريف أسبوعية",
                180.0,
                1,
                day(1),
                "${day(1)}T11:00:00+02:00",
                null,
                false,
                "EXP-1002",
            ),
            // The 300 advance that payroll already posted below: without its request the tab would count
            // money the list never shows. The demo has to obey the same rule as the server data.
            ChainRow(
                "demo-exp-3",
                "advance",
                EMPLOYEE_ID,
                "مصاريف أسبوعية",
                300.0,
                3,
                day(6),
                "${day(6)}T09:00:00+02:00",
                null,
                false,
                "EXP-1003",
            ),
        )

    val deductions: List<DeductionRow> =
        listOf(
            DeductionRow(EMPLOYEE_ID, "expense", 250.0, day(3), "مدير النظام"),
            DeductionRow(EMPLOYEE_ID, "advance", 300.0, day(6), "مدير النظام"),
        )

    val extraShifts: List<ExtraShiftRow> =
        listOf(
            ExtraShiftRow(EMPLOYEE_ID, day(2), 1, 150.0, "demo-extra-1"),
        )

    val penalties: List<PenaltyRow> =
        listOf(
            // 20 Dec 2026 — الصف بقى فيه `id` أول بارامتر (الاعتراض بيتبعت بيه)، فالنداء بالاسم.
            PenaltyRow(employeeId = EMPLOYEE_ID, amount = 50.0, day = day(5), type = "تأخير", by = "مدير النظام"),
        )

    val inbox: List<InboxRow> =
        listOf(
            InboxRow(
                "demo-n-0",
                "تمت الموافقة على إجازتك",
                "إجازة السبت 19 ديسمبر اتعمدت.",
                "approved",
                "demo-exp-1",
                "${day(0)}T12:00:00+02:00",
                null,
            ),
            InboxRow(
                "demo-n-1",
                "طلب المصاريف اترفض",
                "الفاتورة مش واضحة، ارفعها تاني.",
                "rejected",
                "demo-exp-2",
                "${day(1)}T10:20:00+02:00",
                null,
            ),
            InboxRow(
                "demo-n-2",
                "تم اعتماد طلب المصاريف",
                "هتتضاف مع مرتب شهر ديسمبر.",
                "expense",
                "demo-exp-1",
                "${day(3)}T12:00:00+02:00",
                null,
            ),
            InboxRow("demo-n-3", "وردية جديدة بكرة", "فرع سموحة، من 7:00 ص لـ 3:00 م.", "shift", "", "${day(1)}T11:20:00+02:00", null),
            InboxRow(
                "demo-n-4",
                "رسالة من الإدارة",
                "برجاء تحديث بياناتك البنكية.",
                "message",
                "",
                "${day(4)}T09:00:00+02:00",
                "${day(4)}T09:30:00+02:00",
            ),
            InboxRow(
                "demo-n-5",
                "قسيمة المرتب جاهزة",
                "قسيمة نوفمبر جاهزة للتحميل.",
                "payslip",
                "",
                "${day(5)}T08:00:00+02:00",
                "${day(5)}T08:10:00+02:00",
            ),
            InboxRow(
                "demo-n-6",
                "تغيير موقع العمل",
                "من الأحد في فرع العجمي بدل سموحة.",
                "place",
                "",
                "${day(6)}T16:00:00+02:00",
                "${day(6)}T17:00:00+02:00",
            ),
        )

    /** The state a demo build boots into, and the state it returns to after «signing in». */
    fun signedIn(): AppState =
        AppState(
            phase = Phase.SIGNED_IN,
            profile = profile,
            sites = sites,
            attendance = attendance,
            rules = rules,
            chain = chain,
            deductions = deductions,
            extraShifts = extraShifts,
            penalties = penalties,
            inbox = inbox,
            payBase = 6000.0,
            payExtraFixed = 150.0,
            attendanceMonths =
                setOf(
                    GsClock.monthKey(),
                    GsClock
                        .now()
                        .toLocalDate()
                        .minusMonths(1)
                        .toString()
                        .take(7),
                ),
            deductionsRead = true,
            extraShiftsRead = true,
            penaltiesRead = true,
        )
}
