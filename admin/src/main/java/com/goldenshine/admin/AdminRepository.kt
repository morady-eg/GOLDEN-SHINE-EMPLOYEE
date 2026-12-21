package com.goldenshine.admin

import com.goldenshine.employee.core.AuthApi
import com.goldenshine.employee.core.GsError
import com.goldenshine.employee.core.GsHttp
import com.goldenshine.employee.core.GsText
import com.goldenshine.employee.core.Postgrest
import com.goldenshine.employee.core.bool
import com.goldenshine.employee.core.int
import com.goldenshine.employee.core.str
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** The admin roles slice 1 lets in. Everything else is refused with a plain sentence. */
enum class AdminRole(val serverKey: String, val labelAr: String) {
    OPS_MANAGER("ops_manager", "مدير التشغيل"),
    GENERAL_MANAGER("general_manager", "المدير العام");

    companion object {
        fun from(server: String?): AdminRole? = entries.firstOrNull { it.serverKey == server }
    }
}

data class AdminProfile(
    val id: String,
    val name: String,
    val phone: String,
    val role: AdminRole,
)

/** What one approval row is, as the approvals screen shows it. */
data class ApprovalRow(
    val id: String,
    val employeeName: String,
    val kind: String,
    val amount: Double?,
    val detail: String,
    val stage: Int,
    val createdAt: String,
    /** The employee's site, as `sites.name`; blank when he has no site. */
    val siteName: String = "",
    /** `profiles.shift`, the string the office already uses («وردية 11 م»); blank when unset. */
    val shift: String = "",
    /** The request's own reference, e.g. `EXP-261209-00045`. */
    val ref: String = "",
    /** Who approved it at the general-supervisor step; blank when the employee has no supervisor. */
    val gsByName: String = "",
    /** When the employee confirmed he took the money; blank until he does. */
    val receivedAt: String = "",
)

/** One materials request or broken-machine report, as the admin app lists and opens it. */
data class RequestRow(
    val id: String,
    val kind: String,
    val employeeName: String,
    val siteName: String,
    /** The items, one per line, for a materials request; the fault text for a machine report. */
    val detail: String,
    val quantity: String,
    val photoPath: String,
    val status: String,
    val createdAt: String,
) {
    val pending: Boolean get() = status == "pending"
}

/** One page of the employees list and how many people the office keeps on file. */
data class EmployeePage(val total: Int, val rows: List<EmployeeRow>)

/** One person in the employees list and on his file screen. */
data class EmployeeRow(
    val id: String,
    val name: String,
    val phone: String,
    val roleKey: String,
    val roleLabel: String,
    val jobTitle: String,
    val shift: String,
    val siteName: String,
    val active: Boolean,
    val presentDaysThisMonth: Int = 0,
)

/** One person on the attendance screen: his row, his site, and whether he has checked in today. */
data class AttendancePerson(
    val id: String,
    val name: String,
    val shift: String,
    val siteName: String,
    /** When he checked in, in the server's own timestamp; blank when he has not. */
    val atIso: String,
)

/** One day of attendance: who is in and who is not, for the people the office counts. */
data class AttendanceToday(
    val day: String,
    val present: List<AttendancePerson>,
    val absent: List<AttendancePerson>,
    /** How many people the office counts for attendance, from the server's own count. */
    val total: Int = 0,
)

/** The outcome of one decision tap. Never "applied" unless the server's own row says so. */
enum class DecisionOutcome { APPLIED, ALREADY_DECIDED, NOT_FOUND, REFUSED }

/**
 * A site as the admin app shows it. The exhibition site and the storekeeper role were removed by
 * Mohammed's order, so a site carrying that name is shown as no site at all.
 */
internal fun adminShownSite(name: String): String =
    if (name.contains("معرض")) "" else name

class AdminRepository(
    private val http: GsHttp,
    private val auth: AuthApi,
    private val rest: Postgrest,
) {
    /** Signs in with the same GoTrue call the other apps use and then reads the person's row. */
    suspend fun signIn(phone: String, password: String): AdminProfile {
        val session = auth.signIn(phone, password)
        http.accessToken = session.accessToken
        val rows = rest.rows(
            "profiles?select=id,name,phone,role,active&id=eq.${session.userId}",
        )
        val row = rows.firstOrNull() ?: throw GsError("الحساب غير مفعل. تواصل مع مدير التشغيل", permanent = true)
        if (!row.bool("active")) throw GsError("الحساب موقوف أو محذوف. تواصل مع مدير التشغيل", permanent = true)
        val role = AdminRole.from(row.str("role"))
            ?: throw GsError("التطبيق ده لمدير التشغيل والمدير العام بس.", permanent = true)
        return AdminProfile(row.str("id"), row.str("name"), row.str("phone"), role)
    }

    /**
     * Pending expense/advance requests waiting on a decision, newest first.
     *
     * Three reads, not one: the request rows, then the people named in them (the employee and the
     * supervisor who approved the first step), then the sites. Nothing is joined through PostgREST's
     * own embedding here, because a relationship the server does not name the way this query expects
     * would fail at runtime and the screen would show an error instead of the requests.
     */
    suspend fun pendingApprovals(): List<ApprovalRow> {
        val rows = rest.rows(
            "chain_requests?select=id,employee_id,kind,amount,detail,stage,created_at,ref,gs_by,received_at" +
                "&kind=eq.advance&stage=in.(0,1)&order=created_at.desc&limit=100",
        )
        if (rows.isEmpty()) return emptyList()

        val peopleIds = (rows.map { it.str("employee_id") } + rows.map { it.str("gs_by") })
            .filter { it.isNotBlank() }
            .distinct()
        val people = if (peopleIds.isEmpty()) emptyList() else rest.rows(
            "profiles?select=id,name,shift,site_id&id=in.(${peopleIds.joinToString(",")})",
        )
        val peopleById = people.associateBy { it.str("id") }

        val siteIds = people.map { it.str("site_id") }.filter { it.isNotBlank() }.distinct()
        val siteNameById = if (siteIds.isEmpty()) emptyMap() else rest.rows(
            "sites?select=id,name&id=in.(${siteIds.joinToString(",")})",
        ).associate { it.str("id") to it.str("name") }

        return rows.mapNotNull { row ->
            val id = row.str("id").ifBlank { return@mapNotNull null }
            val employee = peopleById[row.str("employee_id")]
            ApprovalRow(
                id = id,
                employeeName = employee?.str("name").orEmpty(),
                kind = row.str("kind"),
                amount = row["amount"]?.toString()?.trim('"')?.toDoubleOrNull(),
                detail = row.str("detail"),
                stage = row.int("stage"),
                createdAt = row.str("created_at"),
                siteName = siteNameById[employee?.str("site_id").orEmpty()].orEmpty(),
                shift = employee?.str("shift").orEmpty(),
                ref = row.str("ref"),
                gsByName = peopleById[row.str("gs_by")]?.str("name").orEmpty(),
                receivedAt = row.str("received_at"),
            )
        }
    }

    /**
     * One decision tap. The server function `decide_chain` returns nothing, so the outcome is read
     * back from the row: a row that moved to the stage this tap asked for is APPLIED, a row that
     * carries someone else's decision is ALREADY_DECIDED, and a row that is gone is NOT_FOUND.
     * Nothing here invents a return contract the server does not have.
     */
    suspend fun decide(id: String, approve: Boolean): DecisionOutcome {
        val wanted = if (approve) 2 else 3
        return try {
            rest.rpc("decide_chain", buildJsonObject { put("p_id", id); put("p_ok", approve) })
            val after = rest.rows("chain_requests?select=id,stage,decided_by&id=eq.$id")
            val row = after.firstOrNull() ?: return DecisionOutcome.NOT_FOUND
            val stage = row.int("stage")
            when {
                stage == wanted -> DecisionOutcome.APPLIED
                stage == 2 || stage == 3 -> DecisionOutcome.ALREADY_DECIDED
                else -> DecisionOutcome.REFUSED
            }
        } catch (e: GsError) {
            if (e.permanent) DecisionOutcome.REFUSED else throw e
        }
    }

    /** The notifications inbox, newest first. */
    suspend fun inbox(): List<InboxRow> = rest.rows(
        "inbox?select=id,title,body,kind,ref,created_at,read_at&order=created_at.desc&limit=100",
    ).mapNotNull { row ->
        val id = row.str("id").ifBlank { return@mapNotNull null }
        InboxRow(
            id = id,
            title = row.str("title"),
            body = row.str("body"),
            createdAt = row.str("created_at"),
            unread = row.str("read_at").isBlank(),
        )
    }

    suspend fun markInboxRead(id: String) {
        rest.rpc("inbox_mark_read", buildJsonObject { put("p_id", id) })
    }

    /**
     * Today's attendance, read from three tables: the people who are counted (active technicians and
     * storekeepers), the attendance rows stamped with today's Cairo date, and the site names.
     *
     * "Today" is the Cairo day, because that is the day the office and the server both use.
     */
    suspend fun attendanceToday(): AttendanceToday {
        val today = java.time.LocalDate.now(java.time.ZoneId.of("Africa/Cairo"))
        val people = rest.rows(
            "profiles?select=id,name,shift,site_id,role,active,left_service" +
                "&role=eq.technician&active=is.true&order=name.asc",
        ).filter { it.str("left_service").isBlank() }
        val stamps = rest.rows("attendance?select=employee_id,at&day=eq.$today")
            .associate { it.str("employee_id") to it.str("at") }
        val siteIds = people.map { it.str("site_id") }.filter { it.isNotBlank() }.distinct()
        val sites = if (siteIds.isEmpty()) emptyList() else rest.rows(
            "sites?select=id,name&id=in.(${siteIds.joinToString(",")})",
        )
        val siteName = sites.associate { it.str("id") to it.str("name") }
        val rows = people.map { row ->
            AttendancePerson(
                id = row.str("id"),
                name = row.str("name"),
                shift = row.str("shift"),
                siteName = adminShownSite(siteName[row.str("site_id")].orEmpty()),
                atIso = stamps[row.str("id")].orEmpty(),
            )
        }
        val total = runCatching {
            rest.rows("profiles?select=count()&role=eq.technician&active=is.true")
                .firstOrNull()?.int("count") ?: -1
        }.getOrDefault(-1)
        return AttendanceToday(
            day = today.toString(),
            present = rows.filter { it.atIso.isNotBlank() }.sortedBy { it.atIso },
            absent = rows.filter { it.atIso.isBlank() },
            total = if (total >= 0) total else rows.size,
        )
    }

    /**
     * One page of the employees list, plus the exact number of people on file.
     *
     * The total comes from the server's own `count()` aggregate, not from the rows that happened to be
     * loaded: the office has about a thousand people and PostgREST caps a plain read at 1000, so a
     * loaded-rows count would be wrong the moment the list is longer than one page.
     */
    suspend fun employeesPage(offset: Int, limit: Int): EmployeePage {
        val total = runCatching {
            rest.rows("profiles?select=count()&role=neq.storekeeper")
                .firstOrNull()?.int("count") ?: -1
        }.getOrDefault(-1)
        val rows = rest.rows(
            "profiles?select=id,name,phone,role,job_title,shift,site_id,active,left_service" +
                "&role=neq.storekeeper&order=name.asc&limit=$limit&offset=$offset",
        )
        val siteIds = rows.map { it.str("site_id") }.filter { it.isNotBlank() }.distinct()
        val sites = if (siteIds.isEmpty()) emptyList() else rest.rows(
            "sites?select=id,name&id=in.(${siteIds.joinToString(",")})",
        )
        val siteName = sites.associate { it.str("id") to it.str("name") }
        val monthStart = java.time.LocalDate.now(java.time.ZoneId.of("Africa/Cairo")).withDayOfMonth(1)
        val ids = rows.map { it.str("id") }.filter { it.isNotBlank() }
        val days = if (ids.isEmpty()) emptyMap() else runCatching {
            rest.rows("attendance?select=employee_id&day=gte.$monthStart&employee_id=in.(${ids.joinToString(",")})")
                .groupingBy { it.str("employee_id") }.eachCount()
        }.getOrDefault(emptyMap())
        return EmployeePage(
            total = if (total >= 0) total else offset + rows.size,
            rows = rows.map { row ->
                EmployeeRow(
                    id = row.str("id"),
                    name = row.str("name"),
                    phone = row.str("phone"),
                    roleKey = row.str("role"),
                    roleLabel = adminRoleLabel(row.str("role")),
                    jobTitle = row.str("job_title"),
                    shift = row.str("shift"),
                    siteName = adminShownSite(siteName[row.str("site_id")].orEmpty()),
                    active = row.bool("active") && row.str("left_service").isBlank(),
                    presentDaysThisMonth = days[row.str("id")] ?: 0,
                )
            },
        )
    }

    /**
     * Materials requests raised from the technician app: `records` rows of kind `material_request`.
     * The items live in the row's `data` object, one line per material.
     */
    suspend fun materialRequests(): List<RequestRow> = requestRows("material_request")

    /** Broken-machine reports: `records` rows of kind `machine_replace`. */
    suspend fun machineReports(): List<RequestRow> = requestRows("machine_replace")

    private suspend fun requestRows(kind: String): List<RequestRow> {
        val rows = rest.rows(
            "records?select=id,kind,employee_id,site_id,data,status,created_at&kind=eq.$kind&order=created_at.desc&limit=100",
        )
        if (rows.isEmpty()) return emptyList()
        val peopleIds = rows.map { it.str("employee_id") }.filter { it.isNotBlank() }.distinct()
        val people = if (peopleIds.isEmpty()) emptyList() else rest.rows(
            "profiles?select=id,name&id=in.(${peopleIds.joinToString(",")})",
        )
        val nameById = people.associate { it.str("id") to it.str("name") }
        return rows.map { row ->
            val data = row["data"] as? JsonObject
            val item = data?.str("item").orEmpty().replace("\n", " · ")
            val fault = data?.str("fault").orEmpty()
            val equipment = data?.str("equipment_label").orEmpty()
            RequestRow(
                id = row.str("id"),
                kind = kind,
                employeeName = nameById[row.str("employee_id")].orEmpty(),
                siteName = adminShownSite(data?.str("site").orEmpty()),
                detail = if (kind == "machine_replace") {
                    listOf(equipment, fault).filter { it.isNotBlank() }.joinToString(" · ")
                } else {
                    item
                },
                quantity = data?.str("quantity").orEmpty(),
                photoPath = data?.str("photo").orEmpty(),
                status = row.str("status"),
                createdAt = row.str("created_at"),
            )
        }
    }

    /** Approve or reject a materials request through the server's own `mat_step`. */
    suspend fun decideMaterial(id: String, approve: Boolean) {
        rest.rpc("mat_step", buildJsonObject {
            put("p_id", id)
            put("p_action", if (approve) "approve" else "reject")
        })
    }

    /** Approve or reject a broken-machine report through the server's own `mrep_decide`. */
    suspend fun decideMachineReport(id: String, approve: Boolean, reason: String) {
        rest.rpc("mrep_decide", buildJsonObject {
            put("p_id", id)
            put("p_approve", approve)
            if (reason.isNotBlank()) put("p_reason", reason) else put("p_reason", kotlinx.serialization.json.JsonNull)
        })
    }

    companion object {
        fun fromBuild(): AdminRepository {
            val http = GsHttp(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_ANON_KEY)
            return AdminRepository(http, AuthApi(http), Postgrest(http))
        }
    }
}

/** Phone digits only, so the field never carries spaces or Arabic-Indic digits into the call. */
fun cleanPhone(raw: String): String = GsText.latinDigits(raw.trim())
