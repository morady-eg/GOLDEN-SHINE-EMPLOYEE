package com.goldenshine.employee.data.payroll

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/**
 * Reading the server's answers without trusting a single spelling.
 *
 * The server renamed fields between versions (`start` became `start_minute`, `sites` became objects),
 * so every reader here takes the current name first and the older one second, and never turns a null
 * into the word "null". This is the only place a JSON body is picked apart.
 */
internal object Wire {

    fun str(element: JsonElement?): String? = when {
        element == null || element is JsonNull -> null
        else -> runCatching { element.jsonPrimitive.content }.getOrNull()
    }

    fun long(element: JsonElement?): Long? = str(element)?.toLongOrNull()

    fun int(element: JsonElement?): Int? = str(element)?.toIntOrNull()

    fun bool(element: JsonElement?): Boolean? = str(element)?.toBooleanStrictOrNull()

    fun obj(element: JsonElement?): JsonObject? =
        if (element is JsonObject) element else null

    fun arr(element: JsonElement?): List<JsonElement> =
        if (element is JsonArray) element else emptyList()

    /** The first name that carries a value, so a renamed field cannot blank a screen. */
    fun strOf(body: JsonObject?, vararg names: String): String? =
        names.firstNotNullOfOrNull { str(body?.get(it)) }

    fun intOf(body: JsonObject?, vararg names: String): Int? =
        names.firstNotNullOfOrNull { int(body?.get(it)) }

    fun longOf(body: JsonObject?, vararg names: String): Long? =
        names.firstNotNullOfOrNull { long(body?.get(it)) }

    fun boolOf(body: JsonObject?, vararg names: String): Boolean? =
        names.firstNotNullOfOrNull { bool(body?.get(it)) }

    /** `{a_piasters}` that the server also sends as a ready string (`net_egp`): keep both. */
    fun egp(body: JsonObject?, vararg names: String): String? =
        names.firstNotNullOfOrNull { str(body?.get(it)) }?.takeIf { it.isNotBlank() }
}

/** What `/attendance/preview` says would happen, before anything is written. */
data class CheckinPreview(
    val wouldStatus: String,
    val reason: String,
    val inRange: Boolean,
    val openShiftName: String,
    val openShiftIsMine: Boolean,
    val alreadyCheckedIn: Boolean,
    val nearestSiteName: String,
    /** 23 Dec 2026 — بُعد أقرب موقع ونصف قطره، زي ما السيرفر بعتهم في `nearest_site`. */
    val nearestSiteDistanceM: Double? = null,
    val nearestSiteRadiusM: Double? = null,
    /** 23 Dec 2026 — حالة اليوم من السيرفر (`today_status`) — الشيب بيقرا منها، مش من الساعة. */
    val todayStatus: String = "",
    /** 23 Dec 2026 — `can_check_in` وسببه من السيرفر. `null` معناها إن السيرفر مابعتهمش. */
    val canCheckIn: Boolean? = null,
    val canCheckInReason: String = "",
) {
    val accepted: Boolean get() = wouldStatus == "accepted"
}

/**
 * The answer to a check-in. `created` is true only for 201/202: a repeated idempotency key answers
 * 200, and the server may also say `duplicate: true`. Both signals are kept because either alone has
 * been unreliable across versions.
 */
data class CheckinResult(
    val httpStatus: Int,
    val attendanceStatus: String,
    val duplicate: Boolean,
    val attendanceId: Long,
    val workDate: String,
    val reason: String,
) {
    val created: Boolean get() = httpStatus == 201 || httpStatus == 202
    val needsReview: Boolean get() = attendanceStatus == "review"
}

data class AttendanceDay(
    val id: Long,
    val workDate: String,
    val checkedAt: String,
    val status: String,
    val statusLabel: String,
    val siteName: String,
    val shiftName: String,
    /** `site.id` — the reference. The name above is display only. */
    val siteId: String = "",
    /** `shift.id` — the reference the day was priced against. */
    val shiftId: String = "",
    /** `shift.start_minute` as `HH:MM`, display only. */
    val shiftStart: String = "",
    /** Minutes late, computed on the server. The app never derives it from the phone clock. */
    val lateMinutes: Int,
    val graceMinutes: Int,
    val distanceMetres: Int,
    val accuracyMetres: Int,
    val note: String,
    /** 22 Dec 2026 — نص «الصافي» جاهز من السيرفر (`day_net_egp`)، بيتعرض كما هو. */
    val dayNetEgp: String = "",
    /** 22 Dec 2026 — اليوم من شهر قفله السيرفر (`frozen`). */
    val frozen: Boolean = false,
)

data class Expense(
    val id: Long,
    /** 23 Dec 2026 — `null` لما السيرفر مايبعتش المبلغ (رد مقنّع) — بيتعرض «—»، مش صفر. */
    val amountPiasters: Long?,
    val note: String,
    val workDate: String,
    val status: String,
    val source: String,
    /** 22 Dec 2026 — نص الحالة جاهز من السيرفر (`status_label`): معلق / مكتمل / مرفوض / ملغي. */
    val statusLabel: String = "",
    /** 22 Dec 2026 — وقت إنشاء الطلب من السيرفر (`created_at`). عليه قاعدة الـ٣ دقايق. */
    val createdAt: String = "",
)

data class ExpenseResult(
    val httpStatus: Int,
    val duplicate: Boolean,
    val expense: Expense?,
    /** 23 Dec 2026 — `status` السيرفر زي ما هو (`ok` / `error`)، عشان الرسالة تعرض السبب. */
    val serverStatus: String = "",
    /** نص رسالة السيرفر العربي، لو بعت واحدة. */
    val serverMessage: String = "",
) {
    /**
     * 23 Dec 2026 — الطلب اتسجل. 201 = اتعمل دلوقتي، و200 = المفتاح ده اتعمل قبله (السيرفر بيرجع
     * الصف الموجود). الاتنين نجاح؛ قبل كده 200 كان بيتقري «السيرفر ماقبلش الطلب».
     */
    val created: Boolean get() = httpStatus == 201 || (httpStatus == 200 && expense != null)
}

/** `/my-money`: the month's totals. Every amount is piasters; the EGP strings come ready-made. */
data class MoneyMonth(
    val month: String,
    val monthStatus: String,
    val frozen: Boolean,
    val currency: String,
    val visible: Boolean,
    val tab: String,
    val counts: Map<String, Int>,
    val totalsPiasters: Map<String, Long>,
    val rowsSumPiasters: Long,
    val negative: Boolean,
    val paidDays: Int,
    val attendanceDays: Int,
    val reviewDays: Int,
    val engineVersion: String,
)

/**
 * `/payroll/:month/me`: the payslip. `netEgp` and `dayWageEgp` are the server's own strings, and every
 * figure here is the server's: the app does not add anything up to produce them.
 */
data class ServerPayslip(
    val month: String,
    val monthStatus: String,
    val frozen: Boolean,
    // 23 Dec 2026 — كل مبلغ هنا nullable: اللي السيرفر مابعتهوش بيتعرض «—»، مش صفر.
    val baseSalaryPiasters: Long?,
    val salaryPiasters: Long?,
    val bonusesPiasters: Long?,
    val extraShiftsPiasters: Long?,
    val penaltiesPiasters: Long?,
    val expensesPiasters: Long?,
    val netPiasters: Long?,
    /**
     * 23 Dec 2026, محمد: أجر الأيام المدفوعة (`paid_amount_total_piasters`) — مش الصافي.
     * لو السيرفر مابعتهوش، بيفضل null والشاشة تكتب «—» بدل رقم غلط.
     */
    val paidAmountTotalPiasters: Long? = null,
    val netEgp: String,
    val dayWageEgp: String,
    val currency: String,
    val attendanceDays: Int?,
    val reviewDays: Int?,
    val paidDays: Int?,
    /** 23 Dec 2026 — أيام الإجازة والراحة زي ما السيرفر بيبعتها (`leave_paid_days` / `rest_paid_days`). */
    val leavePaidDays: Int? = null,
    val restPaidDays: Int? = null,
    /** `days_breakdown.total` لو السيرفر بعته. */
    val breakdownTotal: Int? = null,
    /**
     * Days absent, for display only: absence never takes money off the net. Null when the server does
     * not know (no hire date recorded), which the screen shows as «مش معروف» rather than as zero.
     */
    val absenceDays: Int? = null,
    val negative: Boolean,
    val engineVersion: String,
    /** 23 Dec 2026 — الشهر فيه أكتر من أجر يوم (فترات بأجر مختلف). */
    val dayWageMixed: Boolean = false,
    /** `basic_periods`: أجر اليوم لكل فترة، محسوب على السيرفر. */
    val basicPeriods: List<BasicPeriod> = emptyList(),
    /** `basic_used_note`: جملة السيرفر اللي بتقول أي أجر يوم اتستخدم. */
    val basicUsedNote: String = "",
)

/** فترة أجر واحد: اسمها، وأجر اليوم بتاعها زي ما السيرفر كتبه، وعدد أيامها لو بعته. */
/**
 * 23 Dec 2026 — فترة أجر اليوم زي ما السيرفر بيبعتها بالحرف:
 * `{base_salary_piasters, day_wage_piasters, day_wage_egp:"300.00", from:"2026-12-22", to:"2026-12-23", paid_days:2}`.
 * `label` نص عرض بنبنيه من `from`/`to` (يوم الشهر بس)، والمبلغ والعدد من السيرفر.
 */
data class BasicPeriod(
    val label: String,
    val dayWageEgp: String,
    val days: Int?,
)

data class AppNotification(
    val id: Long,
    val type: String,
    val title: String,
    val body: String,
    val refType: String,
    val refId: String,
    val readAt: String,
    val createdAt: String,
)

data class Inbox(val unreadCount: Int, val items: List<AppNotification>)

data class ChatMessage(
    val id: Long,
    val roomId: Long,
    val senderUserId: Long,
    val body: String,
    val hasImage: Boolean,
    val createdAt: String,
)

data class ChatRoom(
    val id: Long,
    val kind: String,
    val name: String,
    val unread: Int,
    val lastMessage: ChatMessage?,
)

/**
 * The employee's data, read from `GOLDEN SHINE PAYROLL SYSTEM`.
 *
 * Nothing here computes a work date, a distance, a lateness or a month total: the server owns all of
 * it, and this class only carries the answer. Money crosses the wire in piasters and is converted by
 * [Money] in exactly one place; the two EGP strings the server sends are shown as they arrive.
 */
class PayrollRepository(private val api: PayrollApi) {

    /** Where the phone is, as the sensor reported it. The server decides whether it counts. */
    // 23 Dec 2026 — نفس اللي الحساس قاله: الإحداثيات والدقة، وإن القراءة ممكن تكون مزيفة، وعمرها.
    data class Fix(
        val lat: Double,
        val lon: Double,
        val accuracy: Double,
        val mocked: Boolean = false,
        val ageMillis: Long = 0L,
    )

    suspend fun preview(fix: Fix): CheckinPreview {
        val body = api.postJson("/attendance/preview", fixJson(fix))
        val shift = Wire.obj(body["open_shift"])
        return CheckinPreview(
            wouldStatus = Wire.strOf(body, "would_status", "status_result").orEmpty(),
            reason = Wire.strOf(body, "reason").orEmpty(),
            inRange = Wire.boolOf(body, "in_range") ?: false,
            openShiftName = Wire.strOf(shift, "name").orEmpty(),
            openShiftIsMine = Wire.boolOf(shift, "is_mine") ?: false,
            alreadyCheckedIn = Wire.boolOf(body, "already_checked_in") ?: false,
            nearestSiteName = Wire.strOf(Wire.obj(body["nearest_site"]), "name").orEmpty(),
            nearestSiteDistanceM = Wire.str(Wire.obj(body["nearest_site"])?.get("distance_m"))?.toDoubleOrNull(),
            nearestSiteRadiusM = Wire.str(Wire.obj(body["nearest_site"])?.get("radius_m"))?.toDoubleOrNull(),
            todayStatus = Wire.strOf(body, "today_status").orEmpty(),
            canCheckIn = Wire.boolOf(body, "can_check_in"),
            canCheckInReason = Wire.strOf(body, "can_check_in_reason").orEmpty(),
        )
    }

    /**
     * Records the check-in. [idempotencyKey] is the offline outbox entry's own id, so a retry after a
     * dropped connection can never write a second row.
     */
    suspend fun checkIn(fix: Fix, idempotencyKey: String): CheckinResult {
        val reply = api.postJsonRaw("/attendance/checkin", fixJson(fix, idempotencyKey))
        val body = reply.body
        val attendance = Wire.obj(body["attendance"])
        return CheckinResult(
            httpStatus = reply.status,
            // The top-level `status` is "ok"; the outcome is either `attendance_status` (202) or
            // `attendance.status` (201). Reading the top-level status here would say "ok" every time.
            attendanceStatus = Wire.strOf(body, "attendance_status")
                ?: Wire.strOf(attendance, "status").orEmpty(),
            duplicate = Wire.boolOf(body, "duplicate") ?: false,
            attendanceId = Wire.longOf(attendance, "id") ?: 0L,
            workDate = Wire.strOf(attendance, "work_date").orEmpty(),
            reason = Wire.strOf(body, "reason").orEmpty(),
        )
    }

    suspend fun myAttendance(month: String? = null): List<AttendanceDay> = attendanceRows(month, "days")

    /**
     * 22 Dec 2026 — `calendar` في جذر رد `/attendance/my`: **كل** أيام الشهر بحالتها، مش الأيام اللي
     * فيها بصمة بس. الكالندر بيقرأ من هنا، والأيام اللي حالتها `future` بتتعرض فاضية.
     */
    suspend fun myCalendar(month: String? = null): List<AttendanceDay> = attendanceRows(month, "calendar")

    /**
     * 23 Dec 2026 — لائحة الجزاءات من الوركر: `GET /penalties/catalog`.
     * قبل كده الشاشة كانت بتنادي دالة Supabase (`penalty_items_list`) اللي مش موجودة على الوركر،
     * فكانت بتفشل وتقول «تأكد من الإنترنت».
     */
    suspend fun penaltiesCatalog(): List<com.goldenshine.employee.domain.PenaltyItem> {
        val body = api.getJson("/penalties/catalog")
        return Wire.arr(body["items"]).mapIndexedNotNull { index, element ->
            val row = Wire.obj(element) ?: return@mapIndexedNotNull null
            com.goldenshine.employee.domain.PenaltyItem(
                id = Wire.str(row["id"]).orEmpty(),
                sort = index,
                titleAr = Wire.str(row["title"]).orEmpty(),
                valueDays = Wire.str(row["value_days"])?.toDoubleOrNull() ?: 0.0,
                fixedValue = Wire.boolOf(row, "is_fixed") ?: true,
                active = Wire.boolOf(row, "active") ?: true,
            )
        }
    }

    private suspend fun attendanceRows(
        month: String?,
        key: String,
    ): List<AttendanceDay> {
        val body = api.getJson("/attendance/my" + (month?.let { "?month=$it" } ?: ""))
        return Wire.arr(body[key]).mapNotNull { element ->
            val row = Wire.obj(element) ?: return@mapNotNull null
            AttendanceDay(
                id = Wire.longOf(row, "id") ?: 0L,
                workDate = Wire.strOf(row, "work_date").orEmpty(),
                checkedAt = Wire.strOf(row, "checked_at").orEmpty(),
                status = Wire.strOf(row, "status").orEmpty(),
                statusLabel = Wire.strOf(row, "status_label").orEmpty(),
                siteName = Wire.strOf(Wire.obj(row["site"]), "name").orEmpty(),
                shiftName = Wire.strOf(Wire.obj(row["shift"]), "name").orEmpty(),
                // 22 Dec 2026 — الـids والاسم والبداية من الحركة نفسها، مش مستنتجة في التطبيق.
                siteId = Wire.strOf(Wire.obj(row["site"]), "id").orEmpty(),
                shiftId = Wire.strOf(Wire.obj(row["shift"]), "id").orEmpty(),
                // 23 Dec 2026 — نص عرض ١٢ ساعة من الدالة الوحيدة؛ الدقايق من السيرفر تفضل المرجع.
                shiftStart =
                    Wire.intOf(Wire.obj(row["shift"]), "start_minute")
                        ?.let { minute -> com.goldenshine.employee.core.GsClock.clockText(minute / 60, minute % 60) }
                        .orEmpty(),
                lateMinutes = Wire.intOf(row, "late_minutes") ?: 0,
                graceMinutes = Wire.intOf(row, "grace_minutes") ?: 0,
                distanceMetres = Wire.intOf(row, "distance_m") ?: 0,
                accuracyMetres = Wire.intOf(row, "accuracy_m") ?: 0,
                note = Wire.strOf(row, "note").orEmpty(),
                // 23 Dec 2026 — السيرفر بقى يبعت صافي اليوم (`day_net` بالقروش) لأيام الراحة كمان.
                // بنقرا الجاهز لو موجود، وإلا بنحوّل القروش بنفس محوّل التطبيق الوحيد (`Money.pounds`).
                dayNetEgp =
                    Wire.strOf(row, "day_net_egp").orEmpty().ifBlank {
                        (Wire.longOf(row, "day_net") ?: Wire.longOf(row, "day_net_piasters"))
                            ?.let { com.goldenshine.employee.core.GsText.money(Money.pounds(it)) }
                            .orEmpty()
                    },
                frozen = Wire.boolOf(row, "frozen") ?: false,
            )
        }
    }

    /**
     * 23 Dec 2026 — المبلغ بيتسجّل بالجنيه (`amount_egp`) **زي ما الموظف كتبه**: السيرفر هو اللي
     * بيحوّله لقروش. التطبيق مابيحوّلش حاجة، ومابيبعتش `amount_piasters` معاه (السيرفر بيرد
     * `400 amount_both` لو الاتنين وصلوا).
     */
    suspend fun submitExpense(amountEgp: Double, note: String, idempotencyKey: String): ExpenseResult {
        val reply = api.postJsonRaw(
            "/expenses",
            buildJsonObject {
                put("amount_egp", amountEgp)
                put("note", note)
                put("idempotency_key", idempotencyKey)
            },
        )
        return ExpenseResult(
            httpStatus = reply.status,
            duplicate = Wire.boolOf(reply.body, "duplicate") ?: false,
            expense = expenseOf(Wire.obj(reply.body["expense"])),
            serverStatus = Wire.strOf(reply.body, "status").orEmpty(),
            serverMessage = Wire.strOf(reply.body, "message").orEmpty(),
        )
    }

    /**
     * Changes a pending expense. The server allows it only while the request is pending and within
     * three minutes of creating it; after that it answers 403 and the app shows its sentence.
     */
    suspend fun editExpense(id: Long, amountEgp: Double, note: String): ParsedReply =
        api.patchJsonRaw(
            "/expenses/$id",
            buildJsonObject {
                // 23 Dec 2026 — الجنيه زي ما اتكتب؛ التحويل للسيرفر.
                put("amount_egp", amountEgp)
                put("note", note)
            },
        )

    /**
     * Withdraws a pending expense: `PATCH /expenses/:id` with `{"cancel": true}`.
     * The server decides whether it is still allowed — pending only, within three minutes of creating
     * it, and the month still open — and its refusal is the message the screen shows.
     */
    suspend fun cancelExpense(id: Long): ParsedReply =
        api.patchJsonRaw("/expenses/$id", buildJsonObject { put("cancel", true) })

    /**
     * «استلمت الفلوس»: the person confirms he took the money. The server also confirms it by itself
     * after 30 hours, so a person who never taps is not left in a queue for ever.
     */
    suspend fun confirmReceipt(id: Long): ParsedReply =
        api.postJsonRaw(
            "/expenses/$id/confirm-receipt",
            // 23 Dec 2026 — مفتاح ثابت: إعادة المحاولة مابتسجلش استلام مرتين.
            buildJsonObject { put("idempotency_key", "receipt-$id") },
        )

    suspend fun myExpenses(month: String? = null): List<Expense> {
        val body = api.getJson("/expenses/my" + (month?.let { "?month=$it" } ?: ""))
        return Wire.arr(body["expenses"]).mapNotNull { expenseOf(Wire.obj(it)) }
    }

    private fun expenseOf(row: JsonObject?): Expense? = row?.let {
        Expense(
            id = Wire.longOf(it, "id") ?: 0L,
            amountPiasters = Wire.longOf(it, "amount_piasters"),
            note = Wire.strOf(it, "note").orEmpty(),
            workDate = Wire.strOf(it, "work_date").orEmpty(),
            status = Wire.strOf(it, "status").orEmpty(),
            source = Wire.strOf(it, "source").orEmpty(),
            statusLabel = Wire.strOf(it, "status_label").orEmpty(),
            createdAt = Wire.strOf(it, "created_at").orEmpty(),
        )
    }

    suspend fun myMoney(month: String? = null, tab: String? = null): MoneyMonth {
        val query = listOfNotNull(month?.let { "month=$it" }, tab?.let { "tab=$it" })
            .joinToString("&").let { if (it.isEmpty()) "" else "?$it" }
        val body = api.getJson("/my-money$query")
        val counts = Wire.obj(body["counts"])?.entries
            ?.associate { (key, value) -> key to (Wire.int(value) ?: 0) } ?: emptyMap()
        val totals = Wire.obj(body["totals"])?.entries
            ?.associate { (key, value) -> key to (Wire.long(value) ?: 0L) } ?: emptyMap()
        return MoneyMonth(
            month = Wire.strOf(body, "month").orEmpty(),
            monthStatus = Wire.strOf(body, "month_status").orEmpty(),
            frozen = Wire.boolOf(body, "frozen") ?: false,
            currency = Wire.strOf(body, "currency") ?: "EGP",
            visible = Wire.boolOf(body, "money_visible") ?: false,
            tab = Wire.strOf(body, "tab").orEmpty(),
            counts = counts,
            totalsPiasters = totals,
            rowsSumPiasters = Wire.longOf(body, "rows_sum_piasters") ?: 0L,
            negative = Wire.boolOf(body, "negative") ?: false,
            paidDays = Wire.intOf(body, "paid_days") ?: 0,
            attendanceDays = Wire.intOf(body, "attendance_days") ?: 0,
            reviewDays = Wire.intOf(body, "review_days") ?: 0,
            engineVersion = Wire.strOf(body, "engine_version").orEmpty(),
        )
    }

    /** «22 إلى 23» — يوم الشهر من `from`/`to`. فاضي لو التاريخين مش موجودين. */
    private fun periodLabel(from: String, to: String): String {
        fun dayOf(raw: String): String? =
            raw.take(10).takeIf { it.length == 10 }?.substring(8, 10)?.trimStart('0')?.takeIf { it.isNotBlank() }
        val a = dayOf(from) ?: return ""
        val b = dayOf(to) ?: return a
        return "$a إلى $b"
    }

    suspend fun payslip(month: String): ServerPayslip {
        val body = api.getJson("/payroll/$month/me")
        val slip = Wire.obj(body["payslip"]) ?: JsonObject(emptyMap())
        return ServerPayslip(
            month = Wire.strOf(slip, "month") ?: month,
            monthStatus = Wire.strOf(body, "month_status").orEmpty(),
            frozen = Wire.boolOf(body, "frozen") ?: false,
            baseSalaryPiasters = Wire.longOf(slip, "base_salary_piasters"),
            salaryPiasters = Wire.longOf(slip, "salary_piasters"),
            bonusesPiasters = Wire.longOf(slip, "bonuses_piasters"),
            extraShiftsPiasters = Wire.longOf(slip, "extra_shifts_piasters"),
            penaltiesPiasters = Wire.longOf(slip, "penalties_piasters"),
            expensesPiasters = Wire.longOf(slip, "expenses_piasters"),
            netPiasters = Wire.longOf(slip, "net_piasters"),
            paidAmountTotalPiasters =
                Wire.longOf(slip, "paid_amount_total_piasters")
                    ?: Wire.longOf(slip, "paid_amount_total"),
            netEgp = Wire.egp(slip, "net_egp").orEmpty(),
            dayWageEgp = Wire.egp(slip, "day_wage_egp").orEmpty(),
            currency = Wire.strOf(slip, "currency") ?: "EGP",
            attendanceDays = Wire.intOf(slip, "attendance_days"),
            reviewDays = Wire.intOf(slip, "review_days"),
            paidDays = Wire.intOf(slip, "paid_days"),
            // 23 Dec 2026 — الحقول المفردة و`days_breakdown`، والأولوية للـbreakdown.
            leavePaidDays = Wire.intOf(slip, "leave_paid_days"),
            restPaidDays = Wire.intOf(slip, "rest_paid_days"),
            breakdownTotal =
                Wire.intOf(Wire.obj(slip["days_breakdown"]), "total")
                    ?: Wire.intOf(slip, "total_days"),
            absenceDays = Wire.intOf(slip, "absence_days"),
            negative = Wire.boolOf(slip, "negative") ?: false,
            engineVersion = Wire.strOf(slip, "engine_version").orEmpty(),
            dayWageMixed = Wire.boolOf(slip, "day_wage_mixed") ?: false,
            // 23 Dec 2026 — أجر اليوم لكل فترة، من الشكل الحقيقي بس: `day_wage_egp` (نص جاهز)
            // أو `day_wage_piasters`، و`from`/`to`، و`paid_days`. مفيش أسماء بديلة: السيرفر
            // مابيبعتش `label` ولا `name` ولا `title` ولا `days` ولا `total_days` ولا `wage_egp`.
            basicPeriods =
                Wire.arr(slip["basic_periods"]).mapNotNull { element ->
                    val row = Wire.obj(element) ?: return@mapNotNull null
                    val wage =
                        Wire.egp(row, "day_wage_egp").orEmpty().takeIf { it.isNotBlank() }
                            ?: Wire.longOf(row, "day_wage_piasters")
                                ?.let { piasters -> Money.egpText(Money.pounds(piasters)) }
                            ?: return@mapNotNull null
                    BasicPeriod(
                        // «22 إلى 23» من تاريخي الفترة نفسها.
                        label = periodLabel(Wire.strOf(row, "from").orEmpty(), Wire.strOf(row, "to").orEmpty()),
                        dayWageEgp = wage,
                        days = Wire.intOf(row, "paid_days"),
                    )
                },
            basicUsedNote = Wire.strOf(slip, "basic_used_note").orEmpty(),
        )
    }

    /**
     * The person's own employee file. No parameter on purpose: the server reads the employee from the
     * session, and any id in the url is ignored, so this can only ever return his own file.
     */
    data class MyFile(
        val code: String,
        val legalName: String,
        val phone: String,
        val job: String,
        val status: String,
        val nationalId: String,
        val baseSalaryPiasters: Long,
        val dayOffWeekday: Int?,
        val hasFront: Boolean,
        val hasBack: Boolean,
        val photoUrl: String,
        val supervisorName: String,
        val shiftName: String,
        val siteNames: List<String>,
        /** 23 Dec 2026 — `hired_at` من `/me/file`: الأيام قبله مش غياب. */
        val hiredAt: String = "",
    )

    /** 22 Dec 2026 — `POST /me/photo` (base64) و`DELETE /me/photo`. */
    suspend fun uploadPhoto(bytes: ByteArray, contentType: String = "image/jpeg"): ParsedReply =
        api.postJsonRaw(
            "/me/photo",
            buildJsonObject {
                put("data_base64", android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP))
                put("content_type", contentType)
            },
        )

    suspend fun deletePhoto(): ParsedReply = api.deleteJsonRaw("/me/photo")

    /** `GET /me` — الشخص المسجّل، بصلاحياته ومواقعه ويوم راحته. */
    suspend fun me(): Me = api.me()

    /**
     * 23 Dec 2026 — `GET /sites`: الموظف بياخد الاسم والمعرّف بس (`name_only`)، فمفيش إحداثيات
     * بتتخترع. الشاشة بتستخدم المعرّف، و«فين أنا» بتسأل `/attendance/preview`.
     */
    suspend fun sites(): List<com.goldenshine.employee.domain.Site> {
        val body = api.getJson("/sites")
        return Wire.arr(body["sites"]).mapNotNull { element ->
            val row = Wire.obj(element) ?: return@mapNotNull null
            val id = Wire.longOf(row, "id") ?: return@mapNotNull null
            com.goldenshine.employee.domain.Site(
                id = id.toString(),
                name = Wire.strOf(row, "name").orEmpty(),
                // 23 Dec 2026 — جدول `sites` مفيهوش عنوان ولا مدينة؛ مفيش حقل نقراه ولا سطر نعرضه.
                city = "",
                status = "active",
                lat = 0.0,
                lon = 0.0,
                radiusMeters = 0.0,
                p2Name = "",
                p2Lat = null,
                p2Lon = null,
                p2RadiusMeters = null,
            )
        }
    }

    suspend fun myFile(): MyFile {
        val file = Wire.obj(api.getJson("/me/file")["file"]) ?: JsonObject(emptyMap())
        val documents = Wire.obj(file["documents"])
        return MyFile(
            code = Wire.strOf(file, "code").orEmpty(),
            legalName = Wire.strOf(file, "name").orEmpty(),
            phone = Wire.strOf(file, "phone").orEmpty(),
            job = Wire.strOf(file, "job").orEmpty(),
            status = Wire.strOf(file, "status").orEmpty(),
            nationalId = Wire.strOf(file, "national_id").orEmpty(),
            baseSalaryPiasters = Wire.longOf(file, "base_salary_piasters") ?: 0L,
            // Null when it was never set: it is not filled in with a default weekday.
            dayOffWeekday = Wire.intOf(file, "day_off_weekday"),
            hiredAt = Wire.strOf(file, "hired_at").orEmpty().take(10),
            hasFront = documents?.get("front").let { it != null && it !is JsonNull },
            hasBack = documents?.get("back").let { it != null && it !is JsonNull },
            photoUrl = Wire.strOf(file, "photo_url").orEmpty(),
            supervisorName = Wire.strOf(Wire.obj(file["supervisor"]), "name").orEmpty(),
            shiftName = Wire.strOf(Wire.obj(file["shift"]), "name").orEmpty(),
            siteNames = Wire.arr(file["sites"]).mapNotNull { Wire.strOf(Wire.obj(it), "name") },
        )
    }

    suspend fun notifications(): Inbox {
        val body = api.getJson("/notifications")
        return Inbox(
            unreadCount = Wire.intOf(body, "unread_count") ?: 0,
            items = Wire.arr(body["notifications"]).mapNotNull { element ->
                val row = Wire.obj(element) ?: return@mapNotNull null
                AppNotification(
                    id = Wire.longOf(row, "id") ?: 0L,
                    type = Wire.strOf(row, "type").orEmpty(),
                    title = Wire.strOf(row, "title").orEmpty(),
                    body = Wire.strOf(row, "body").orEmpty(),
                    refType = Wire.strOf(row, "ref_type").orEmpty(),
                    refId = Wire.strOf(row, "ref_id").orEmpty(),
                    readAt = Wire.strOf(row, "read_at").orEmpty(),
                    createdAt = Wire.strOf(row, "created_at").orEmpty(),
                )
            },
        )
    }

    suspend fun markRead(id: Long) {
        api.postJson("/notifications/$id/read", buildJsonObject { })
    }

    suspend fun markAllRead() {
        api.postJson("/notifications/read-all", buildJsonObject { })
    }

    suspend fun rooms(): List<ChatRoom> {
        val body = api.getJson("/chat/rooms")
        return Wire.arr(body["rooms"]).mapNotNull { element ->
            val row = Wire.obj(element) ?: return@mapNotNull null
            ChatRoom(
                id = Wire.longOf(row, "id") ?: 0L,
                kind = Wire.strOf(row, "kind").orEmpty(),
                name = Wire.strOf(row, "name").orEmpty(),
                unread = Wire.intOf(row, "unread") ?: 0,
                lastMessage = messageOf(Wire.obj(row["last_message"])),
            )
        }
    }

    /** `room_id` is required: without it the server answers 400, so it is never optional here. */
    suspend fun messages(roomId: Long): List<ChatMessage> {
        val body = api.getJson("/chat/messages?room_id=$roomId")
        return Wire.arr(body["messages"]).mapNotNull { messageOf(Wire.obj(it)) }
    }

    suspend fun sendMessage(roomId: Long, body: String): ChatMessage? {
        val reply = api.postJson(
            "/chat/messages",
            buildJsonObject {
                put("room_id", roomId)
                put("body", body)
            },
        )
        return messageOf(Wire.obj(reply["message"]) ?: reply)
    }

    /**
     * A month's money list: penalties, bonuses or extra shifts, with the server's own total and its
     * paging flag. The rows are typed from the shapes the test worker actually returned.
     */
    data class MoneyList<T>(
        val count: Int,
        val totalPiasters: Long,
        val currency: String,
        val visible: Boolean,
        val hasMore: Boolean,
        val rows: List<T>,
    )

    /**
     * One penalty. `valueDays` is the size the server priced (`value_hundredths` is the same number in
     * hundredths of a day) and `amountPiasters` is what it worked out; the app shows both and computes
     * neither.
     */
    data class Penalty(
        val id: Long,
        val workDate: String,
        val title: String,
        val reason: String,
        val source: String,
        val status: String,
        val valueDays: Double,
        val amountPiasters: Long,
        val appliedAt: String,
        val voidedAt: String,
        val voidReason: String,
        /** Who applied it, as a name the server resolved. Null when the account was deleted. */
        val appliedByName: String = "",
        val voidedByName: String = "",
    )

    data class Bonus(
        val id: Long,
        val workDate: String,
        val reason: String,
        val status: String,
        val amountPiasters: Long,
        val createdAt: String,
        val voidedAt: String,
        val voidReason: String,
        val createdByName: String = "",
        val voidedByName: String = "",
    )

    data class ExtraShift(
        val id: Long,
        val siteId: Long,
        val workDate: String,
        val status: String,
        val pricePiasters: Long,
        val requestedBy: Long,
        val approvedAt: String,
        val rejectReason: String,
        val requestedByName: String = "",
        val approvedByName: String = "",
    )

    private suspend fun <T> moneyList(
        path: String,
        key: String,
        month: String?,
        parse: (JsonObject) -> T?,
    ): MoneyList<T> {
        val body = api.getJson(path + (month?.let { "?month=$it" } ?: ""))
        return MoneyList(
            count = Wire.intOf(body, "count") ?: 0,
            totalPiasters = Wire.longOf(body, "total_piasters") ?: 0L,
            currency = Wire.strOf(body, "currency") ?: "EGP",
            visible = Wire.boolOf(body, "money_visible") ?: false,
            hasMore = Wire.boolOf(body, "has_more") ?: false,
            rows = Wire.arr(body[key]).mapNotNull { element -> Wire.obj(element)?.let(parse) },
        )
    }

    suspend fun penalties(month: String? = null): MoneyList<Penalty> =
        moneyList("/penalties", "penalties", month) { row ->
            Penalty(
                id = Wire.longOf(row, "id") ?: 0L,
                workDate = Wire.strOf(row, "work_date").orEmpty(),
                title = Wire.strOf(row, "title").orEmpty(),
                // 23 Dec 2026 — السيرفر بيبعت `reason` (وسبب الإلغاء في `void_reason`)،
                // ومابيبعتش `reject_reason` خالص؛ ده كان بيخلي سبب كل جزاء فاضي.
                reason = (Wire.strOf(row, "reason")?.takeIf { it.isNotBlank() } ?: Wire.strOf(row, "void_reason")).orEmpty(),
                source = Wire.strOf(row, "source").orEmpty(),
                status = Wire.strOf(row, "status").orEmpty(),
                valueDays = Wire.str(row["value_days"])?.toDoubleOrNull() ?: 0.0,
                amountPiasters = Wire.longOf(row, "amount_piasters") ?: 0L,
                appliedAt = Wire.strOf(row, "applied_at").orEmpty(),
                voidedAt = Wire.strOf(row, "voided_at").orEmpty(),
                voidReason = Wire.strOf(row, "void_reason").orEmpty(),
                appliedByName = Wire.strOf(row, "applied_by_name").orEmpty(),
                voidedByName = Wire.strOf(row, "voided_by_name").orEmpty(),
            )
        }

    suspend fun bonuses(month: String? = null): MoneyList<Bonus> =
        moneyList("/bonuses", "bonuses", month) { row ->
            Bonus(
                id = Wire.longOf(row, "id") ?: 0L,
                workDate = Wire.strOf(row, "work_date").orEmpty(),
                reason = Wire.strOf(row, "reason").orEmpty(),
                status = Wire.strOf(row, "status").orEmpty(),
                amountPiasters = Wire.longOf(row, "amount_piasters") ?: 0L,
                createdAt = Wire.strOf(row, "created_at").orEmpty(),
                voidedAt = Wire.strOf(row, "voided_at").orEmpty(),
                voidReason = Wire.strOf(row, "void_reason").orEmpty(),
                createdByName = Wire.strOf(row, "created_by_name").orEmpty(),
                voidedByName = Wire.strOf(row, "voided_by_name").orEmpty(),
            )
        }

    suspend fun extraShifts(month: String? = null): MoneyList<ExtraShift> =
        moneyList("/extra-shifts", "extra_shifts", month) { row ->
            ExtraShift(
                id = Wire.longOf(row, "id") ?: 0L,
                siteId = Wire.longOf(row, "site_id") ?: 0L,
                workDate = Wire.strOf(row, "work_date").orEmpty(),
                status = Wire.strOf(row, "status").orEmpty(),
                pricePiasters = Wire.longOf(row, "price_piasters") ?: 0L,
                requestedBy = Wire.longOf(row, "requested_by") ?: 0L,
                approvedAt = Wire.strOf(row, "approved_at").orEmpty(),
                rejectReason = Wire.strOf(row, "reject_reason").orEmpty(),
                requestedByName = Wire.strOf(row, "requested_by_name").orEmpty(),
                approvedByName = Wire.strOf(row, "approved_by_name").orEmpty(),
            )
        }

    /** A leave request for one day. The server decides whether it counts against the month. */
    /** One leave request as `GET /leave-requests/my` returns it. */
    data class Leave(
        val id: Long,
        val workDate: String,
        val type: String,
        val status: String,
        /** 22 Dec 2026 — النص العربي جاهز من السيرفر (`status_label`). بيتعرض زي ما هو. */
        val statusLabel: String = "",
        val reason: String,
        val decidedAt: String,
        val decidedByName: String,
    )

    /** 22 Dec 2026 — `GET /leave-requests/my?month=`: إجازات الموظف في الشهر، بحالتها من السيرفر. */
    suspend fun myLeaves(month: String? = null): List<Leave> {
        val body = api.getJson("/leave-requests/my" + (month?.let { "?month=$it" } ?: ""))
        return Wire.arr(body["leaves"]).mapNotNull { element ->
            val row = Wire.obj(element) ?: return@mapNotNull null
            Leave(
                id = Wire.longOf(row, "id") ?: 0L,
                workDate = Wire.strOf(row, "work_date").orEmpty(),
                type = Wire.strOf(row, "type").orEmpty(),
                status = Wire.strOf(row, "status").orEmpty(),
                statusLabel = Wire.strOf(row, "status_label").orEmpty(),
                // 23 Dec 2026 — السيرفر بيسمي سبب الرفض/الإلغاء `reject_reason`، مش `reason`.
                reason = Wire.strOf(row, "reject_reason").orEmpty(),
                decidedAt = Wire.strOf(row, "decided_at").orEmpty(),
                decidedByName = Wire.strOf(row, "decided_by_name").orEmpty(),
            )
        }
    }

    /**
     * 23 Dec 2026 — `GET /leave-requests/my` كامل: الطلبات ومعاها أرقام السيرفر نفسها
     * (`month_limit` · `used_this_month` · `remaining_this_month` · `day_off_weekday`).
     * التطبيق بيعرضها زي ما هي، ومابيحسبش حد ولا متبقي.
     */
    data class LeaveMonth(
        val month: String,
        val leaves: List<Leave>,
        val dayOffWeekday: Int?,
        val canRequestLeave: Boolean,
        val monthLimit: Int,
        val usedThisMonth: Int,
        val remainingThisMonth: Int?,
        val limitReached: Boolean,
        val requestBlockedReason: String,
        /** 23 Dec 2026 — عدّادات السيرفر: الأيام المعلّقة وتواريخها، وإجمالي أيام الشهر. */
        val pendingDaysCount: Int? = null,
        val pendingDates: List<String> = emptyList(),
        val leaveDaysTotal: Int? = null,
    )

    suspend fun leaveMonth(month: String? = null): LeaveMonth {
        val body = api.getJson("/leave-requests/my" + (month?.let { "?month=$it" } ?: ""))
        val leaves =
            Wire.arr(body["leaves"]).mapNotNull { element ->
                val row = Wire.obj(element) ?: return@mapNotNull null
                Leave(
                    id = Wire.longOf(row, "id") ?: 0L,
                    workDate = Wire.strOf(row, "work_date").orEmpty(),
                    type = Wire.strOf(row, "type").orEmpty(),
                    status = Wire.strOf(row, "status").orEmpty(),
                    statusLabel = Wire.strOf(row, "status_label").orEmpty(),
                    // السيرفر بيسميه `reject_reason` (وهو سبب الرفض أو سبب الإلغاء).
                    reason = Wire.strOf(row, "reject_reason").orEmpty(),
                    decidedAt = Wire.strOf(row, "decided_at").orEmpty(),
                    decidedByName = Wire.strOf(row, "decided_by_name").orEmpty(),
                )
            }
        return LeaveMonth(
            month = Wire.strOf(body, "month").orEmpty(),
            leaves = leaves,
            dayOffWeekday = Wire.intOf(body, "day_off_weekday"),
            canRequestLeave = Wire.boolOf(body, "can_request_leave") ?: false,
            monthLimit = Wire.intOf(body, "month_limit") ?: 0,
            usedThisMonth = Wire.intOf(body, "used_this_month") ?: 0,
            remainingThisMonth = Wire.intOf(body, "remaining_this_month"),
            limitReached = Wire.boolOf(body, "limit_reached") ?: false,
            requestBlockedReason = Wire.strOf(body, "request_blocked_reason").orEmpty(),
            // 23 Dec 2026 — العدّادات دي السيرفر بيبعتها والتطبيق مكنش بيقراها خالص.
            pendingDaysCount = Wire.intOf(body, "pending_leave_days_count"),
            pendingDates =
                Wire.arr(body["pending_leave_dates"]).mapNotNull { element -> Wire.str(element)?.take(10) },
            leaveDaysTotal = Wire.intOf(body, "leave_days_total_count"),
        )
    }

    suspend fun requestLeave(workDate: String, type: String, reason: String): ParsedReply =
        api.postJsonRaw(
            "/leave-requests",
            buildJsonObject {
                put("work_date", workDate)
                if (type.isNotBlank()) put("type", type)
                if (reason.isNotBlank()) put("reason", reason)
            },
        )

    /** Asks for an extra shift on a day the person is not scheduled. */
    /**
     * «نسيت كلمة المرور» — الخطوة الأولى: `POST /auth/forgot-password {mobile, device_id}`.
     * الرد دايمًا عام: السيرفر مابيقولش إذا كان الرقم أو الجهاز مسجلين، والكود ٦ أرقام على الجهاز،
     * صالح ٣٠ دقيقة ومرة واحدة.
     */
    suspend fun forgotPassword(
        mobile: String,
        deviceId: String,
    ): ParsedReply =
        api.postJsonRaw(
            "/auth/forgot-password",
            buildJsonObject {
                put("mobile", mobile)
                put("device_id", deviceId)
            },
        )

    /** `POST /change-password {current_password, new_password}` — تغيير كلمة السر من داخل الجلسة. */
    suspend fun changePassword(
        currentPassword: String,
        newPassword: String,
    ): ParsedReply =
        api.postJsonRaw(
            "/change-password",
            buildJsonObject {
                put("current_password", currentPassword)
                put("new_password", newPassword)
            },
        )

    /**
     * الخطوة التانية: `POST /auth/reset-password {mobile, device_id, code, new_password}`.
     * السيرفر بيرفض الكود الغلط أو المنتهي أو المستعمل، وبيرفض كلمة سر زي القديمة، وبيلغي كل الجلسات
     * بعد النجاح (`reauth_required`).
     */
    suspend fun resetPassword(
        mobile: String,
        deviceId: String,
        code: String,
        newPassword: String,
    ): ParsedReply =
        api.postJsonRaw(
            "/auth/reset-password",
            buildJsonObject {
                put("mobile", mobile)
                put("device_id", deviceId)
                put("code", code)
                put("new_password", newPassword)
            },
        )

    /** One objection the employee filed against one of his own days. */
    data class Objection(
        val id: Long,
        val workDate: String,
        val body: String,
        val status: String,
        val createdAt: String,
        /** 23 Dec 2026 — نوع الحركة اللي اتعترض عليها، والحالة العربية، وسبب القرار وتاريخه. */
        val type: String = "",
        val statusLabel: String = "",
        val reason: String = "",
        val decidedAt: String = "",
    )

    /**
     * «اعتراض على يوم» — `POST /me/objections {work_date, body, attendance_id?, idempotency_key?}`.
     * الموظف من الجلسة، والشروط كلها على السيرفر: شهر مفتوح، مفيش مستقبل، اعتراض واحد لكل يوم،
     * و`body` لحد ١٠٠٠ حرف. جانب الإدارة (قراءة وdecide) لسه مش موجود، فالشاشة بتكتب وتقرا بس.
     */
    suspend fun submitObjection(
        workDate: String,
        body: String,
        attendanceId: Long? = null,
        idempotencyKey: String? = null,
        /** 23 Dec 2026 — الحركة اللي الاعتراض عليها: اسم الجدول ورقم الصف، مش اليوم بس. */
        refTable: String? = null,
        refId: String? = null,
    ): ParsedReply =
        api.postJsonRaw(
            "/me/objections",
            buildJsonObject {
                put("work_date", workDate)
                put("body", body)
                attendanceId?.let { put("attendance_id", it) }
                idempotencyKey?.let { put("idempotency_key", it) }
                refTable?.takeIf { it.isNotBlank() }?.let { put("ref_table", it) }
                refId?.takeIf { it.isNotBlank() }?.let { put("ref_id", it) }
            },
        )

    /** `GET /me/objections?month=YYYY-MM` — اعتراضاته هو بس. */
    suspend fun myObjections(month: String? = null): List<Objection> {
        val body = api.getJson("/me/objections" + (month?.let { "?month=$it" } ?: ""))
        return Wire.arr(body["objections"]).mapNotNull { element ->
            runCatching {
                val o = element.jsonObject
                Objection(
                    id = o["id"]?.jsonPrimitive?.longOrNull ?: 0L,
                    workDate = Wire.str(o["work_date"]).orEmpty(),
                    body = Wire.str(o["body"]).orEmpty(),
                    status = Wire.str(o["status"]).orEmpty(),
                    createdAt = Wire.str(o["created_at"]).orEmpty(),
                    // السيرفر بيسميها `ref_table` أو `type`؛ بنقرا الاتنين وبنسيب اللي يجي.
                    type = Wire.strOf(o, "ref_table", "type", "target").orEmpty(),
                    statusLabel = Wire.strOf(o, "status_label").orEmpty(),
                    reason = Wire.strOf(o, "decision_note", "reason", "reject_reason").orEmpty(),
                    decidedAt = Wire.strOf(o, "decided_at").orEmpty(),
                )
            }.getOrNull()
        }
    }

    /** One phone registered to this employee, as `GET /me/devices` reports it. Read only. */
    data class MyDevice(
        val id: Long,
        val deviceId: String,
        val name: String,
        val platform: String,
        val approved: Boolean,
        val blocked: Boolean,
        /** 23 Dec 2026 — `status` من السيرفر (`approved` / `pending` / `blocked`) — الشيب بيقرا منها. */
        val status: String = "",
        val isCurrent: Boolean,
        val firstSeenAt: String,
        val lastSeenAt: String,
        val approvedAt: String,
    )

    /** `GET /me/devices` — عرض بس: الموظف مابيعتمدش جهاز بنفسه. */
    suspend fun myDevices(): List<MyDevice> {
        val body = api.getJson("/me/devices")
        return Wire.arr(body["devices"]).mapNotNull { element ->
            runCatching {
                val o = element.jsonObject
                MyDevice(
                    id = o["id"]?.jsonPrimitive?.longOrNull ?: 0L,
                    deviceId = Wire.str(o["device_id"]).orEmpty(),
                    name = Wire.str(o["name"]).orEmpty(),
                    platform = Wire.str(o["platform"]).orEmpty(),
                    approved = o["approved"]?.jsonPrimitive?.booleanOrNull == true,
                    blocked = o["blocked"]?.jsonPrimitive?.booleanOrNull == true,
                    status = Wire.str(o["status"]).orEmpty(),
                    isCurrent = o["is_current"]?.jsonPrimitive?.booleanOrNull == true,
                    firstSeenAt = Wire.str(o["first_seen_at"]).orEmpty(),
                    lastSeenAt = Wire.str(o["last_seen_at"]).orEmpty(),
                    approvedAt = Wire.str(o["approved_at"]).orEmpty(),
                )
            }.getOrNull()
        }
    }

    /**
     * 23 Dec 2026 — `DELETE /me/devices/:id`: الموظف بيحذف جهازه هو بس، والسيرفر بيرد 404 لو الجهاز
     * مش بتاعه. بيرجع كود الرد عشان الشاشة تعرف تفرّق بين «اتحذف» و«مش قادرين».
     */
    suspend fun deleteMyDevice(id: Long): Int = api.deleteJsonRaw("/me/devices/$id").status

    private fun messageOf(row: JsonObject?): ChatMessage? = row?.let {
        ChatMessage(
            id = Wire.longOf(it, "id") ?: 0L,
            roomId = Wire.longOf(it, "room_id") ?: 0L,
            senderUserId = Wire.longOf(it, "sender_user_id") ?: 0L,
            body = Wire.strOf(it, "body").orEmpty(),
            hasImage = Wire.boolOf(it, "has_image") ?: false,
            createdAt = Wire.strOf(it, "created_at").orEmpty(),
        )
    }

    /** The fix as the server wants it. The app sends what the sensor said and nothing more. */
    private fun fixJson(fix: Fix, idempotencyKey: String? = null): JsonObject = buildJsonObject {
        put("lat", fix.lat)
        put("lon", fix.lon)
        put("accuracy_m", fix.accuracy)
        // 23 Dec 2026 — السيرفر هو اللي يقرر: بنبعت له إن القراءة ممكن تكون مزيفة، وعمرها بالمللي ثانية.
        put("mocked", fix.mocked)
        put("age_ms", fix.ageMillis)
        if (idempotencyKey != null) put("idempotency_key", idempotencyKey)
    }
}
