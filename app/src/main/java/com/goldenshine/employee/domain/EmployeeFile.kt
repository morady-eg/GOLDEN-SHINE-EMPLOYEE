package com.goldenshine.employee.domain

import com.goldenshine.employee.core.str
import kotlinx.serialization.json.JsonObject

/**
 * #16: the employee file the office keeps — the same rows the `employee_files` table holds and the
 * `get_employee_file` RPC returns. Read-only in this screen: nothing here writes, because a wrong save
 * would change his official record, and the write path needs its own round of checks.
 */
data class EmployeeFile(
    val legalName: String,
    val nationalId: String,
    val birthDate: String,
    val address: String,
    val cardNo: String,
    val cardIssue: String,
    val cardExpiry: String,
    val gender: String,
    val religion: String,
    val marital: String,
    val occupation: String,
    val hasFront: Boolean,
    val hasBack: Boolean,
) {
    companion object {
        fun from(row: JsonObject) =
            EmployeeFile(
                legalName = row.str("legal_name"),
                nationalId = row.str("national_id"),
                birthDate = row.str("birth_date").take(10),
                address = row.str("address"),
                cardNo = row.str("card_no"),
                cardIssue = row.str("card_issue").take(10),
                cardExpiry = row.str("card_expiry").take(10),
                gender = row.str("gender"),
                religion = row.str("religion"),
                marital = row.str("marital"),
                occupation = row.str("occupation"),
                hasFront = row.str("front_path").isNotBlank(),
                hasBack = row.str("back_path").isNotBlank(),
            )
    }
}
