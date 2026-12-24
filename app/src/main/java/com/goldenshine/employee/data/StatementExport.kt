package com.goldenshine.employee.data

import com.goldenshine.employee.core.GsClock
import com.goldenshine.employee.core.GsText

/**
 * The month's statement as a file the employee keeps or shares.
 *
 * 16 Dec 2026: the download icon on السجل opened راتبي instead of downloading anything. This builds
 * the file it promised, from the data already on the screen — no read, no server call, so it works
 * with no connection, which is when a technician most wants to keep a copy.
 *
 * CSV, not PDF: an Arabic PDF has to be drawn through a text layout that shapes the letters, and this
 * build environment cannot render a PDF to check that the shaping is right. A file nobody can look at
 * before it reaches a phone is not worth the risk; a CSV opens in Excel, Sheets and any phone's viewer,
 * and its content is unit-tested here.
 */
object StatementExport {
    /** «كشف-ديسمبر-2026.csv»: the month in Arabic, as he asked. */
    fun fileName(month: String): String = "كشف-" + GsClock.monthTitle(month).replace(' ', '-') + ".csv"

    /**
     * One table, four columns, one row per fact: the day's attendance, then the month's money lines.
     * The BOM is what makes Excel show the Arabic correctly instead of mojibake.
     */
    fun csv(
        state: AppState,
        month: String,
    ): String {
        val me = state.profile
        val out = StringBuilder()
        out.append('\uFEFF')
        out.append("النوع,التاريخ,البيان,المبلغ\r\n")
        if (me != null) {
            out.append("الاسم,").append(cell(me.name)).append(",,\r\n")
            out.append("الشهر,").append(cell(GsClock.monthTitle(month))).append(",,\r\n")
        }
        state
            .attendanceOf(month)
            .filter { it.time.isNotBlank() }
            .sortedBy { it.day }
            .forEach { row ->
                val where = row.pointName.ifBlank { state.siteNameOf(row.siteId) }
                out
                    .append("حضور,")
                    .append(cell(row.day))
                    .append(',')
                    .append(cell(listOf(row.time, where).filter { it.isNotBlank() }.joinToString(" · ")))
                    .append(",\r\n")
            }
        if (me != null) {
            // 17 Dec 2026, his rule: the statement prints the server's month figures as they arrive.
            // 20 Dec 2026 — كشف الشهر من `my_payslip` (السيرفر الجديد).
            val pay = state.serverPay[month]
            val moneyBlock = state.monthCalc[month]?.money

            // 18 Dec 2026, his rule after the review: a figure the server did not send prints «—», never
            // a zero. A zero in a statement reads as «you had nothing this month», which is a claim the
            // phone is not allowed to make.
            fun line(
                name: String,
                total: Double?,
            ) {
                if (total == null) {
                    out
                        .append(name)
                        .append(",,")
                        .append("إجمالي الشهر,")
                        .append("—")
                        .append("\r\n")
                } else if (total > 0) {
                    out
                        .append(name)
                        .append(",,")
                        .append("إجمالي الشهر,")
                        .append(money(total))
                        .append("\r\n")
                }
            }
            line("خصومات", moneyBlock?.deductionsTotal)
            line("جزاءات", moneyBlock?.penaltiesTotal)
            val extras = moneyBlock?.extrasCount
            if (extras == null) {
                out
                    .append("تطبيقات,,")
                    .append("العدد,")
                    .append("—")
                    .append("\r\n")
            } else if (extras > 0) {
                out
                    .append("تطبيقات,,")
                    .append("العدد,")
                    .append(extras)
                    .append("\r\n")
            }
        }
        return out.toString()
    }

    /** A CSV cell: a comma or a quote inside a value must not break the table. */
    private fun cell(value: String): String {
        var clean = value.replace("\r", " ").replace("\n", " ")
        // 23 Dec 2026 — خلية بتبدأ بـ= أو + أو - أو @ بتتنفذ كمعادلة في Excel. بنكسرها بعلامة اقتباس.
        if (clean.isNotEmpty() && clean[0] in charArrayOf('=', '+', '-', '@')) clean = "'" + clean
        return if (clean.contains(',') || clean.contains('"')) "\"" + clean.replace("\"", "\"\"") + "\"" else clean
    }

    private fun money(value: Double): String = GsText.money(value)
}
