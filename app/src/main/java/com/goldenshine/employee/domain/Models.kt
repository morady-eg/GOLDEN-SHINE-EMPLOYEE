package com.goldenshine.employee.domain

import com.goldenshine.employee.core.GsClock
import com.goldenshine.employee.core.bool
import com.goldenshine.employee.core.dbl
import com.goldenshine.employee.core.int
import com.goldenshine.employee.core.intList
import com.goldenshine.employee.core.str
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.LocalDate
import java.util.Locale

/** The seven server roles, spelled exactly as `profiles.role` stores them. */
/**
 * 20 Dec 2026 — المسمى الوظيفي عربي على الشاشة. السيرفر بيبعت كود إنجليزي (`glass_worker`)،
 * والتحويل هنا في مكان واحد. الكود غير المعروف بيتعرض بمسافات بدل الشرطة السفلية، مش صيني ولا إنجليزي خام.
 */
fun jobTitleAr(raw: String): String =
    when (raw.trim().lowercase()) {
        "" -> ""
        "glass_worker" -> "عامل زجاج"
        // 23 Dec 2026, محمد: الكلمة في التطبيق «موظف»، مش «فني».
        "technician" -> "موظف"
        "driver" -> "سواق"
        "accountant" -> "محاسب"
        "supervisor" -> "مشرف"
        "storekeeper" -> "أمين مخزن"
        "installer" -> "مركّب"
        "helper" -> "مساعد"
        else -> raw.trim().replace('_', ' ')
    }

/** نوع العقد عربي، والشرطة بس لما السيرفر مايبعتش حاجة. */
fun contractTypeAr(raw: String): String =
    when (raw.trim().lowercase()) {
        "" -> "—"
        "full_time", "fulltime" -> "دوام كامل"
        "part_time", "parttime" -> "دوام جزئي"
        "temporary", "temp" -> "مؤقت"
        "daily" -> "يومية"
        "contract" -> "عقد"
        else -> raw.trim().replace('_', ' ')
    }

enum class GsRole(
    val serverKey: String,
    val labelAr: String,
) {
    /**
     * 20 Dec 2026 — السيرفر الجديد بيسمي الفني `employee` (`app_role()` بتقرا `app_metadata.role`).
     * أسماء الأدوار القديمة (`technician` · `admin` · `general_supervisor` · `supervisor` ·
     * `storekeeper`) اتشالت من التطبيق، والقرار كله من `my_permissions()`.
     */
    EMPLOYEE("employee", "موظف"),
    ;

    companion object {
        fun from(server: String?): GsRole? = entries.firstOrNull { it.serverKey == server }
    }
}

data class Profile(
    val id: String,
    val name: String,
    val phone: String,
    val role: GsRole?,
    val city: String,
    val active: Boolean,
    val siteId: String?,
    /** 20 Dec 2026: اسم الموقع جاهز من `employee_self().site_name`. */
    val siteName: String = "",
    val jobTitle: String,
    val shift: String,
    val dayOff: Int,
    val mustChangePassword: Boolean,
    val pwVersion: String? = null,
    /**
     * The file's own details, read when the server has them and blank when it does not. The profile
     * screen prints «—» for a blank one instead of inventing a value: the admin panel owns these, and
     * a screen that guesses an employee number or a national ID is worse than a screen with a gap.
     */
    val employeeNo: String = "",
    val nationalId: String = "",
    val hiredAt: String = "",
    val age: String = "",
    val birthDate: String = "",
    val contractType: String = "",
    val managerName: String = "",
    val email: String = "",
    /**
     * The profile photo. `avatarPath` is the object inside the private avatars bucket
     * (`<id>/avatar.jpg`), never a URL; `avatarUpdatedAt` is the server's stamp for the current file
     * and is what makes a cached copy stale. Both blank until the person sets a photo.
     */
    val avatarPath: String = "",
    val avatarUpdatedAt: String = "",
    /**
     * 22 Dec 2026 — حساب الدخول (`users.id`) منفصل عن صف الموظف (`employees.id`). `id` هنا هو
     * **الموظف**، لأنه هو اللي كل الاستعلامات بتستخدمه؛ والحساب بيتحفظ في `accountId` للعرض والمراجعة.
     */
    val accountId: String = "",
    /** 22 Dec 2026 — `shift.start_minute` من `/me` كـ`HH:MM`: الوردية بتيجي من السيرفر مش من محرك محلي. */
    val shiftStart: String = "",
    /** 22 Dec 2026 — `has_photo` من `/me`: الشاشة تعرض الصورة على أساسه، مش على أساس الرابط. */
    val hasPhoto: Boolean = false,
    /**
     * 23 Dec 2026 — حالة اليوم وسببها من السيرفر (`/me`). الشيب و«النهاردة إجازتك» بيقروا من هنا،
     * مش من ساعة الجهاز ولا من `day_off`.
     */
    val todayDate: String = "",
    /** 23 Dec 2026 — `employee_status` (`active` / `suspended` / `left`) زي ما السيرفر بعتها. */
    val employeeStatus: String = "",
    val todayStatus: String = "",
    val canCheckIn: Boolean? = null,
    val canCheckInReason: String = "",
) {
    companion object {
        fun from(row: JsonObject): Profile =
            Profile(
                id = row.str("id"),
                name = row.str("name"),
                phone = row.str("phone"),
                role = GsRole.from(row.str("role")),
                city = row.str("city"),
                // 20 Dec 2026: `employee_self` بيسمّي الحقول بأسماء مختلفة (status · job · code ·
                // created_at · photo_path). كل حقل بياخد اسمه في الشكلين، فمفيش بيانات بتضيع.
                active = row.bool("active", row.str("status") == "active"),
                siteId = row.str("site_id").ifBlank { null },
                siteName = row.str("site_name").ifBlank { row.str("site") },
                jobTitle = row.str("job_title").ifBlank { row.str("job") },
                shift = row.str("shift").ifBlank { row.str("shift_id") },
                dayOff = row.int("day_off"),
                mustChangePassword = row.bool("must_change_password"),
                pwVersion = row.str("pw_version").ifBlank { null },
                employeeNo = row.str("employee_no").ifBlank { row.str("code") },
                nationalId = row.str("national_id"),
                hiredAt = row.str("hired_at").ifBlank { row.str("created_at") },
                age = row.str("age"),
                birthDate = row.str("birth_date"),
                contractType = row.str("contract_type"),
                managerName = row.str("manager_name"),
                email = row.str("email"),
                avatarPath = row.str("avatar_path").ifBlank { row.str("photo_path") },
                avatarUpdatedAt = row.str("avatar_updated_at"),
            )
    }
}

data class Site(
    val id: String,
    val name: String,
    val city: String,
    val status: String,
    val lat: Double,
    val lon: Double,
    val radiusMeters: Double,
    val p2Name: String,
    val p2Lat: Double?,
    val p2Lon: Double?,
    val p2RadiusMeters: Double?,
) {
    val active: Boolean get() = status == "active" || status == "نشط"

    companion object {
        fun from(row: JsonObject): Site =
            Site(
                id = row.str("id"),
                name = row.str("name"),
                city = row.str("city"),
                status = row.str("status"),
                lat = row.dbl("lat"),
                lon = row.dbl("lon"),
                radiusMeters = row.dbl("radius_m", 200.0),
                p2Name = row.str("p2_name"),
                p2Lat = row["p2_lat"]?.let { row.dbl("p2_lat") },
                p2Lon = row["p2_lon"]?.let { row.dbl("p2_lon") },
                p2RadiusMeters = row["p2_radius_m"]?.let { row.dbl("p2_radius_m") },
            )
    }
}

/** One `employee_sites` row: which site, for which dates, on which weekdays (1 = Monday). */
data class EmployeeSiteLink(
    val siteId: String,
    val from: LocalDate?,
    val to: LocalDate?,
    val weekdays: List<Int>,
) {
    fun covers(day: LocalDate): Boolean {
        if (from != null && day.isBefore(from)) return false
        if (to != null && day.isAfter(to)) return false
        if (weekdays.isNotEmpty() && day.dayOfWeek.value !in weekdays) return false
        return true
    }

    companion object {
        fun from(row: JsonObject): EmployeeSiteLink =
            EmployeeSiteLink(
                siteId = row.str("site_id"),
                from = row.str("from_date").takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
                to = row.str("to_date").takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
                weekdays = row.intList("weekdays"),
            )
    }
}

/** One `attendance` row. `day` is the day the shift STARTED, so a night shift after midnight keeps yesterday's date. */
data class AttendanceRow(
    /** 20 Dec 2026: رقم صف الحضور على السيرفر (`supervisor_attendance.id`) — الاعتراض بيتبعت بيه. */
    val id: String = "",
    val employeeId: String,
    val siteId: String,
    val day: String,
    val at: String,
    val viaGps: Boolean,
    val accuracy: Double?,
    val pointName: String,
    val siteName: String = "",
    /**
     * 15 Dec 2026: the shift the server recorded with this check-in (`attendance.shift_id`), resolved
     * from the check-in time and the site's own shifts. Blank on a row written before that column
     * existed, and on the optimistic row the card adds while the write is still in the queue.
     */
    val shiftId: String = "",
    /**
     * 15 Dec 2026: the server flags a check-in taken outside every shift window. Such a row has no
     * `shift_id` and must not be priced: the technician sees «محتاج مراجعة», not a lateness figure he
     * would have to argue with. `reviewReason` carries the server's own sentence when it sent one.
     */
    val needsReview: Boolean = false,
    val reviewReason: String = "",
    /** 20 Dec 2026: حالة السيرفر العربية زي ما هي (`supervisor_attendance.status`): حاضر · راحة · محتاج مراجعة … */
    val statusAr: String = "",
    /**
     * 22 Dec 2026 — حالة السيرفر بالإنجليزي (`accepted` / `review` / `absent`). **دي اللي التطبيق
     * بيقرر بيها**؛ العربي (`statusAr`) للعرض بس، لأن النص بيتغير والسقوط عليه كان بيطلع «غياب».
     */
    val statusCode: String = "",
    /** 22 Dec 2026 — «الصافي» نص جاهز من السيرفر (`day_net_egp`). بيتعرض كما هو، من غير تنسيق. */
    val dayNetText: String = "",
    /** 22 Dec 2026 — ملاحظة اليوم من السيرفر (`note`) — «تأخير 18 د». */
    val serverNote: String = "",
    /** 22 Dec 2026 — اليوم من شهر قفله السيرفر. */
    val frozen: Boolean = false,
    /** 20 Dec 2026: السيرفر بيقول إن موقع البصمة مش موقع الملف / وردية اليوم مش ورديته. */
    val siteMismatch: Boolean = false,
    val shiftMismatch: Boolean = false,
    /** 20 Dec 2026: اسم الوردية زي ما السيرفر بعته (`shift_name`) — الكارت يعرض الاسم مش الـid. */
    val shiftName: String = "",
    val shiftStart: String = "",
    val dayValue: Double? = null,
    val dayNet: Double? = null,
    val lateMinutes: Int? = null,
    val lateAmount: Double? = null,
) {
    /** «7:58 ص» في توقيت القاهرة، من الطابع الزمني المخزَّن. */
    val time: String
        get() {
            val parsed = GsClock.toLocalDateTime(at) ?: return ""
            return GsClock.clockText(parsed)
        }

    companion object {
        fun from(row: JsonObject): AttendanceRow =
            AttendanceRow(
                id = row.str("id"),
                employeeId = row.str("employee_id"),
                siteId = row.str("site_id"),
                day = row.str("day"),
                at = row.str("at"),
                viaGps = row.bool("via_gps"),
                accuracy = if (row.containsKey("accuracy_m") && row.str("accuracy_m").isNotBlank()) row.dbl("accuracy_m") else null,
                pointName = row.str("point_name"),
                shiftId = row.str("shift_id"),
                shiftName = row.str("shift_name"),
                needsReview = row.bool("needs_review"),
                reviewReason = row.str("review_reason"),
            )
    }
}

/** One shift priced for one row: the name it resolved to, and the start and grace in force for it. */
data class PricedShift(
    val name: String,
    val start: String?,
)

data class ShiftDef(
    val name: String,
    val start: String,
    val grace: Int,
    val id: String = "",
) {
    companion object {
        fun from(row: JsonObject): ShiftDef =
            ShiftDef(
                name = row.str("name"),
                start = row.str("start"),
                grace = row.int("grace"),
                id = row.str("id"),
            )
    }
}

/** The rules version the server returns for one month (`attend_rules_for`). */
data class AttendanceRules(
    val shifts: List<ShiftDef>,
    val startByShift: Map<String, String>,
    /** Shift overrides: "empId|date" -> shift id, then per employee, then per site. */
    val assignDay: Map<String, String> = emptyMap(),
    val assignEmp: Map<String, String> = emptyMap(),
    val assignSite: Map<String, String> = emptyMap(),
    /**
     * Fix 2a: true only when the server returned an approved version for this month. Flutter computes
     * no lateness for a month without one, so the live rules must never price a past month.
     */
    val versioned: Boolean = false,
) {
    /**
     * 16 Dec 2026, the owner's rule: everything binds by id, and a name is only ever converted to one.
     * A value that is already a shift id stays as it is; a name converts only when exactly one shift
     * carries it. An unknown or repeated name returns null rather than picking one — the row then
     * falls through and shows as needing review instead of being priced against a guess.
     */
    fun resolveShiftId(value: String): String? {
        if (value.isBlank()) return null
        shifts.firstOrNull { it.id == value }?.let { return it.id }
        val sameName = shifts.filter { it.name == value }
        return if (sameName.size == 1) sameName.single().id.takeIf { it.isNotBlank() } else null
    }

    /** The snapshot's own id for a shift name, so a version keyed by id is not missed. */
    private fun idOf(shiftName: String): String? = resolveShiftId(shiftName)

    /**
     * Item 3: a versioned snapshot may key its start and grace by shift name or by shift id, and some
     * versions carry one scalar. The order is Flutter's: name, then id, then the scalar, then the
     * shifts list inside the snapshot.
     */
    fun startOf(shiftName: String): String? {
        val id = idOf(shiftName)
        return id?.let { startByShift[it] }
            ?: startByShift[shiftName]
            ?: id?.let { key -> shifts.firstOrNull { it.id == key }?.start }
    }

    /**
     * W2: which shift applies to a person on a day at a site, in the same order the server and the
     * Flutter app resolve it: that day's override, then the shift named on his profile, then his own
     * assignment, then the site's. The shift decides the start time, so the order is the money.
     */
    fun shiftNameFor(
        employeeId: String,
        profileShift: String,
        date: String,
        siteId: String,
    ): String? {
        fun byId(id: String?): String? = id?.let { key -> shifts.firstOrNull { it.id == key }?.name }
        byId(assignDay["$employeeId|$date"])?.let { return it }
        if (profileShift.isNotBlank()) {
            // 16 Dec 2026: a profile may carry the shift as its id or as its name — the live rules row
            // is keyed by both for the same reason, and a technician whose file says «وردية 9 ص» was
            // losing to the site assignment, which moved his start time and therefore his lateness.
            // Name is matched only against this month's own shift list, so an unknown name changes
            // nothing and falls through to the assignments exactly as before.
            resolveShiftId(profileShift)?.let { byId(it) }?.let { return it }
        }
        byId(assignEmp[employeeId])?.let { return it }
        byId(assignSite[siteId])?.let { return it }
        return profileShift.ifBlank { null }
    }

    /** The shift a stored shift id names, or null when the id is blank or not in this month's list. */
    fun shiftById(shiftId: String?): ShiftDef? = shiftId?.takeIf { it.isNotBlank() }?.let { key -> shifts.firstOrNull { it.id == key } }

    /**
     * Which shift one stored check-in belongs to, for display only (the name and start printed on the
     * card). From 15 December 2026 the server records the shift it resolved with the row
     * (`attendance.shift_id`); a row with no recorded shift falls back to the shift the file resolves
     * to. Nothing is priced from this: the money comes from the server.
     */
    fun pricedShiftFor(
        shiftId: String?,
        employeeId: String,
        profileShift: String,
        date: String,
        siteId: String,
    ): PricedShift? {
        val name = shiftById(shiftId)?.name ?: shiftNameFor(employeeId, profileShift, date, siteId) ?: return null
        return PricedShift(name, startOf(name))
    }

    companion object {
        val EMPTY = AttendanceRules(emptyList(), emptyMap())

        /** This build's own defaults, the same ones the Flutter app carries when the server has none. */
        val DEFAULTS =
            AttendanceRules(
                shifts =
                    listOf(
                        ShiftDef("صباحي", "08:00", 0),
                        ShiftDef("مسائي", "16:00", 0),
                    ),
                startByShift = mapOf("صباحي" to "08:00", "مسائي" to "16:00"),
            )

        fun from(rules: JsonObject?): AttendanceRules {
            if (rules == null) return EMPTY
            val shifts =
                rules["shifts"]?.let { element ->
                    (element as? kotlinx.serialization.json.JsonArray)
                        ?.mapNotNull { it as? JsonObject }
                        ?.map { ShiftDef.from(it) }
                } ?: emptyList()
            val start = rules["start"] as? JsonObject
            val map =
                start?.entries?.associate { (key, value) ->
                    key to ((value as? kotlinx.serialization.json.JsonPrimitive)?.content ?: "")
                } ?: emptyMap()

            fun sub(key: String): Map<String, String> =
                (rules["assign"] as? JsonObject)?.get(key)?.let { part ->
                    (part as? JsonObject)?.entries?.associate { (k, v) ->
                        k to ((v as? kotlinx.serialization.json.JsonPrimitive)?.content ?: "")
                    }
                } ?: emptyMap()
            return AttendanceRules(
                shifts = shifts,
                startByShift = map,
                assignDay = sub("day"),
                assignEmp = sub("emp"),
                assignSite = sub("site"),
            )
        }
    }
}

data class MaterialRequestRow(
    val id: String,
    val ref: String,
    val status: String,
    val item: String,
    val quantity: String,
    val site: String,
    val requestedBy: String,
    val createdBy: String,
    val createdAt: String,
    val data: JsonObject,
) {
    val isDelivered: Boolean get() = status == "delivered"
    val sendOk: Boolean get() = data.bool("send_ok")
    val notArrived: Boolean get() = data.bool("not_arrived")

    companion object {
        fun from(row: JsonObject): MaterialRequestRow {
            val data = row["data"] as? JsonObject ?: JsonObject(emptyMap())
            return MaterialRequestRow(
                id = row.str("id"),
                ref = row.str("ref"),
                status = row.str("status"),
                item = data.str("item"),
                quantity = data.str("quantity"),
                site = data.str("site"),
                requestedBy = data.str("requested_by"),
                createdBy = row.str("created_by"),
                createdAt = row.str("created_at"),
                data = data,
            )
        }
    }
}

// A leave or advance request in the two-stage chain (general supervisor, then operations).

/**
 * One phone registered to the account, as `my_devices()` returns it (17 Dec 2026, render 90).
 * `deviceId` is the app's own installation id, so the screen can tell «هذا الجهاز» from the rest.
 */
data class DeviceRow(
    /** 23 Dec 2026 — `id` بتاع الصف: مسار الحذف `/me/devices/:id` بياخده، و`deviceId` معرّف التثبيت. */
    val rowId: Long = 0L,
    val deviceId: String,
    val label: String,
    val status: String,
    val createdAt: String?,
    val lastSeenAt: String?,
)

data class ChainRow(
    val id: String,
    val kind: String,
    val employeeId: String,
    val detail: String,
    val amount: Double,
    val stage: Int,
    val date: String,
    val createdAt: String?,
    val receivedAt: String?,
    /**
     * `chain_requests.received_auto`: the server wrote the receipt itself after 30 hours, with no
     * person confirming. False means either the employee confirmed it or nobody has yet.
     */
    val receivedAuto: Boolean = false,
    val ref: String?,
    /** `closed_reason` as the server wrote it: «ألغاه صاحب الطلب» when the employee ended it. */
    val closedReason: String? = null,
    /** `data.last_ref`: the reference the closing action got — REJ-… refused, CAN-… cancelled. */
    val lastRef: String? = null,
    /**
     * 20 Dec 2026 — مين رفض الطلب ونص سببه. السيرفر مابعتش حقل واحد: `rejected_by_supervisor` يقول
     * مين، و`supervisor_reason` / `ops_reason` / `decision_reason` فيها النص.
     */
    val rejectedBySupervisor: Boolean = false,
    val rejectionReason: String? = null,
    /** 22 Dec 2026 — نص الحالة جاهز من السيرفر (`status_label`): معلق / مكتمل / مرفوض / ملغي. */
    val statusLabel: String? = null,
    /** 23 Dec 2026 — المبلغ موجود في رد السيرفر؟ لو لأ، الشاشة بتطبع «—» مش صفر. */
    val amountKnown: Boolean = true,
) {
    val open: Boolean get() = stage <= 1
    val isAdvance: Boolean get() = kind == "advance"

    /**
     * N3: the stage as a value. The chip's colour and anything else that needs to know "refused"
     * branches on this, never on the Arabic sentence beside it.
     */
    val status: ChainStatus
        get() =
            when (stage) {
                0 -> ChainStatus.PendingSupervisor
                1 -> ChainStatus.PendingOps
                2 -> ChainStatus.Approved
                else -> ChainStatus.Rejected
            }

    val statusAr: String
        get() =
            when (stage) {
                0 -> "بانتظار المشرف العام"
                1 -> "بانتظار مدير النظام"
                2 -> "معتمد"
                // 20 Dec 2026 — الرفض بقى يقول مين رفض، ونص سببه جنبه.
                else ->
                    when {
                        closedReason?.contains("ألغاه") == true -> "ملغي من الموظف"
                        rejectedBySupervisor -> "مرفوض من المشرف"
                        ended == LogStatus.REJECTED -> "مرفوض من الإدارة"
                        else -> ended?.label ?: ""
                    }
            }

    /** سطر سبب الرفض اللي السيرفر كتبه، جاهز للعرض تحت الحالة. */
    val rejectionLine: String?
        get() {
            val reason = rejectionReason?.takeIf { it.isNotBlank() } ?: return null
            val who = if (rejectedBySupervisor) "مرفوض من المشرف" else "مرفوض من الإدارة"
            return "$who — $reason"
        }

    /**
     * 17 Dec 2026, his report: «كل الطلبات طالعة مرفوض». The old rule read `stage >= 3` as refused, and
     * every closed row is stage 3 — cancelled, refused and finished alike. The server does not carry a
     * single "how it ended" column: it records who decided (`gs_by`/`ops_by`), the closing text in
     * `closed_reason`, and the reference the action produced in `data.last_ref`. So the word is read
     * from those, never from the stage alone:
     *   stage 0/1 still in the chain  -> no status line
     *   stage 2 approved              -> مكتمل
     *   closed, «ألغاه صاحب الطلب»    -> ملغي
     *   closed, closing ref starts REJ -> مرفوض
     * A closed row with neither signal is left blank on purpose: guessing «مرفوض» is the bug.
     */
    val ended: LogStatus?
        get() =
            when {
                stage <= 1 -> null
                stage == 2 -> LogStatus.COMPLETE
                closedReason?.contains("ألغاه") == true -> LogStatus.CANCELLED
                lastRef?.startsWith("REJ", ignoreCase = true) == true -> LogStatus.REJECTED
                lastRef?.startsWith("CAN", ignoreCase = true) == true -> LogStatus.CANCELLED
                else -> null
            }

    companion object {
        fun from(row: JsonObject): ChainRow =
            ChainRow(
                id = row.str("id"),
                kind = row.str("kind"),
                employeeId = row.str("employee_id"),
                detail = row.str("detail"),
                amount = row.dbl("amount"),
                stage = row.int("stage"),
                date = GsClock.toLocalDateTime(row.str("created_at"))?.toLocalDate()?.toString() ?: row.str("day"),
                createdAt = row.str("created_at").ifBlank { null },
                receivedAt = row.str("received_at").ifBlank { null },
                receivedAuto = row.bool("received_auto"),
                ref = row.str("ref").ifBlank { null },
                closedReason = row.str("closed_reason").ifBlank { null },
                lastRef = (row["data"] as? JsonObject)?.str("last_ref")?.ifBlank { null },
            )
    }
}

/**
 * 17 Dec 2026: one week's weekly-leave pick as the server records it now — a state, who decided and
 * when. The screen prints the server's word, never its own guess.
 */
data class WeeklyLeaveRow(
    val weekStart: String,
    val leaveDate: String,
    val day: Int,
    val status: String, // pending / approved / rejected
    val decidedAt: String?,
    val note: String?,
    /** 20 Dec 2026: `status_label` من السيرفر — بيتعرض زي ما هو. */
    val statusLabel: String = "",
) {
    val label: String
        get() =
            // 20 Dec 2026: نص السيرفر الأول، والكلمات المحلية احتياطي بس.
            statusLabel.ifBlank {
                when (status) {
                    "approved" -> "معتمدة"
                    "rejected" -> "مرفوضة"
                    else -> "مستنية موافقة"
                }
            }

    companion object {
        fun from(row: JsonObject) =
            WeeklyLeaveRow(
                weekStart = row.str("week_start"),
                leaveDate = row.str("leave_date"),
                day = row.int("day"),
                status = row.str("status").ifBlank { "pending" },
                decidedAt = row.str("decided_at").ifBlank { null },
                statusLabel = row.str("status_label"),
                note = row.str("decision_note").ifBlank { null },
            )
    }
}

/**
 * 23 Dec 2026 — اعتراض واحد من `GET /me/objections`. اليوم ونوعه والحالة من السيرفر،
 * وسبب القرار والتاريخ اللي اتقرر فيه لما يكونوا موجودين. مفيش أي حقل بيتحسب هنا.
 */
data class MyObjectionRow(
    val id: String,
    val day: String,
    /** نوع الحركة اللي اتعترض عليها: حضور · جزاء · مكافأة · مصروف · تطبيقات. */
    val kind: String,
    val status: String,
    /** نص الاعتراض اللي الموظف كتبه (`body`). */
    val body: String = "",
    val reason: String,
    val decidedAt: String,
)

/** N3: what a chain request is waiting on, or how it ended. */
enum class ChainStatus { PendingSupervisor, PendingOps, Approved, Rejected }

/**
 * The status a technician is allowed to read, and the only three there are.
 *
 * 16 Dec 2026, the owner's rule: whatever the internal state is, the screen shows one of three words.
 * The internal detail — that an approved request has not been posted to payroll yet — stays on the
 * server and off his screen, so it never appears in this type.
 */
enum class LogStatus(
    val label: String,
) {
    // 20 Dec 2026, قرار محمد: أربع كلمات بس — معتمد / معلق / مرفوض / ملغي من الموظف.
    COMPLETE("معتمد"),
    CANCELLED("ملغي من الموظف"),
    REJECTED("مرفوض"),

    /** 17 Dec 2026, his order: a request still in the chain is shown, waiting, not hidden. */
    PENDING("معلق"),
    ;

    companion object {
        /**
         * 23 Dec 2026 — الكلمة اللي السيرفر بعتها (`status_label`) هي الحالة. قبل كده كارت في
         * السجل كان بيقول «معتمد» على صف السيرفر بيقول عنه `cancelled`، لأن الحالة كانت بتتقرا
         * من رقم المرحلة مش من كلمة السيرفر.
         */
        fun ofLabel(label: String?): LogStatus? {
            val text = label?.trim().orEmpty()
            if (text.isEmpty()) return null
            return when {
                text.contains("ملغي") || text.contains("ملغى") || text.contains("ملغ") -> CANCELLED
                text.contains("مرفوض") -> REJECTED
                text.contains("معتمد") || text.contains("مكتمل") -> COMPLETE
                text.contains("معلق") || text.contains("انتظار") || text.contains("مستني") -> PENDING
                else -> null
            }
        }

        /**
         * The one place an internal state becomes a word he sees. A request still in the chain is not
         * finished, so it has no status yet ([of] returns null and the card shows no status line); a
         * rejected one is «مرفوض»; an approved one is «مكتمل» whether or not payroll has posted it,
         * because the posting is internal bookkeeping, not something he is shown.
         */
        fun of(
            chain: ChainStatus?,
            cancelled: Boolean = false,
        ): LogStatus? =
            when {
                cancelled -> CANCELLED
                chain == ChainStatus.Rejected -> REJECTED
                chain == ChainStatus.Approved -> COMPLETE
                chain == null -> COMPLETE
                else -> PENDING
            }
    }
}

/**
 * One bonus the admin set for one employee in one month: «مكافأة» is its own thing, not an extra
 * shift. Only an approved row counts, and only for the month it names.
 */
data class BonusRow(
    val id: String,
    val employeeId: String,
    val month: String,
    val amount: Double,
    val reason: String = "",
    val approvedBy: String? = null,
    val approvedAt: String? = null,
) {
    val approved: Boolean get() = !approvedAt.isNullOrBlank()
}

data class InboxRow(
    val id: String,
    val title: String,
    val body: String,
    val kind: String,
    val ref: String,
    val createdAt: String,
    val readAt: String?,
) {
    val unread: Boolean get() = readAt.isNullOrBlank()

    companion object {
        /**
         * Inbox text reads as coming from Management, once: a body the server already prefixes keeps
         * its own wording, so no path can print the prefix twice (Flutter's `inboxBody`).
         */
        fun inboxBody(body: String): String {
            val text = body.trim()
            if (text.isEmpty()) return text
            return if (text.startsWith("الإدارة")) text else "الإدارة: $text"
        }

        fun from(row: JsonObject): InboxRow =
            InboxRow(
                id = row.str("id"),
                title = row.str("title"),
                body = inboxBody(row.str("body")),
                kind = row.str("kind"),
                ref = row.str("ref"),
                createdAt = row.str("created_at"),
                readAt = row.str("read_at").ifBlank { null },
            )
    }
}

/** The newest published build of the employee app, read from `app_updates` with `app=eq.employee`. */
data class AppUpdateRow(
    val build: Int,
    val version: String,
    val url: String,
    val required: Boolean,
    val notes: String,
    /** SHA-256 of the exact APK bytes; blank means the release is not safe to install. */
    val sha256: String = "",
) {
    /**
     * #20: the card shows only for a build above the one installed, so an older or equal row in
     * `app_updates` can never offer a downgrade — Android would refuse it, and a technician would be
     * stuck on a button that does nothing.
     */
    fun isNewerThan(installedBuild: Int): Boolean = build > installedBuild

    companion object {
        fun from(row: JsonObject): AppUpdateRow =
            AppUpdateRow(
                build = row.int("build"),
                version = row.str("version"),
                url = row.str("url"),
                required = row.bool("required"),
                notes = row.str("notes"),
                sha256 = row.str("sha256"),
            )
    }
}

/** An entry waiting on the phone to reach the server (a check-in made without internet). */
data class OutboxEntry(
    val id: String,
    val kind: String,
    val payload: Map<String, String>,
    val createdAtMillis: Long,
    val attempts: Int = 0,
)

/** One active row of `lookups` for the materials list (list_key = الخامات), with its unit. */
data class MaterialLookup(
    val name: String,
    val unit: String,
) {
    companion object {
        fun from(row: JsonObject): MaterialLookup? {
            if (row.str("list_key") != "الخامات") return null
            if (!row.bool("active", true)) return null
            val name = row.str("name").trim()
            if (name.isEmpty()) return null
            return MaterialLookup(name, row.str("unit").ifBlank { "قطعة" })
        }
    }
}

/**
 * A machine type the breakdown form offers. Read from the same table the Flutter app reads
 * (`machine_types`), so a type added on the server shows up here without a new release.
 */
data class MachineType(
    val id: String,
    val name: String,
) {
    companion object {
        fun from(row: JsonObject): MachineType? {
            val id = row.str("id")
            val name = row.str("name").trim()
            if (id.isBlank() || name.isBlank()) return null
            return MachineType(id, name)
        }
    }
}

/**
 * The words a technician sees for a materials request, taken from `matStatusLabel` in the Flutter app.
 * Kept out of the screen so a test can pin the exact Arabic: this is what "parity" means here.
 */
fun materialStatusAr(
    status: String,
    sendOk: Boolean,
    notArrived: Boolean,
): String =
    when (status) {
        "approved" -> "تمت الموافقة"
        "rejected" -> "مرفوض"
        "delivered" ->
            when {
                notArrived -> "لم تصل"
                sendOk -> "بانتظار تأكيد الاستلام"
                else -> "بانتظار تأكيد إرسال المشرف العام"
            }
        "received" -> "تم الاستلام"
        else -> "بانتظار اعتماد مدير النظام"
    }

/** One line of the team chat (`team_msgs`). */
data class TeamMsg(
    val id: Long,
    val gsId: String,
    val sender: String,
    val senderLabel: String,
    val body: String,
    val createdAt: String,
) {
    companion object {
        fun from(row: JsonObject): TeamMsg? {
            val id = row["id"]?.jsonPrimitive?.content?.toLongOrNull() ?: return null
            return TeamMsg(
                id = id,
                gsId = row.str("gs_id"),
                sender = row.str("sender"),
                senderLabel = row.str("sender_label"),
                body = row.str("body"),
                createdAt = row.str("created_at"),
            )
        }
    }
}
