package com.goldenshine.employee.data

import com.goldenshine.employee.domain.MonthCalc
import android.content.Context
import android.graphics.pdf.PdfDocument
import android.webkit.WebView
import android.webkit.WebViewClient
import com.goldenshine.employee.core.GsClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.text.DecimalFormat
import java.util.Locale

/**
 * 20 Dec 2026 — كشف الحساب الشهري كـ PDF بالتصميم اللي محمد اعتمده.
 *
 * الطريقة: نفس الـHTML اللي اتعمل منه النموذج المعتمد (اتشاف بعينه قبل الاعتماد)، والتطبيق بيعرضه
 * جوه WebView ويطبع الصفحة في PDF. كده تشكيل الحروف العربية والاتجاه من محرّك العرض نفسه، ومفيش
 * أي رسم نص يدوي على Canvas.
 *
 * الأرقام كلها من السيرفر: صفوف الشهر من `my_month_days` (المخزّنة في `MonthCalc.days`) والمبالغ من
 * `my_payslip` (المخزّنة في `ServerPay`). التطبيق مابيجمعش ومابيطرحش؛ أي رقم السيرفر مابعتهوش بيتطبع «—».
 */
object StatementPdf {
    private val thousands = DecimalFormat("#,##0.00", DecimalFormatSymbolsHolder.symbols)

    private object DecimalFormatSymbolsHolder {
        val symbols = java.text.DecimalFormatSymbols(Locale.US)
    }

    /** «EGP 6,000.00» أو «EGP -150.00» — ملفوفة LTR عشان الاتجاه مايقلبش مكان العلامة. */
    private fun money(value: Double?): String =
        if (value == null) "—" else "<span dir=\"ltr\">EGP ${thousands.format(value)}</span>"

    private fun net(value: Double?): String =
        if (value == null) "—" else "<span dir=\"ltr\">${thousands.format(value)} EGP</span>"

    private fun esc(text: String?): String =
        (text ?: "").replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    private fun dayNumber(day: String): Int =
        day.takeLast(2).trimStart('0').toIntOrNull() ?: day.substringAfterLast('-').toIntOrNull() ?: 0

    fun html(
        state: AppState,
        month: String,
    ): String {
        val me = state.profile
        val calc = state.monthCalc[month]
        val pay = state.serverPay[month]
        // 22 Dec 2026 — `monthCalc.days` مبقاش بيتغذى من ٢٠ ديسمبر، فالكشف كان بينزل فاضي.
        // الأيام بتيجي من نفس الصفوف اللي السجل بيعرضها (`state.attendance`)، ولو السيرفر القديم
        // رجّع `monthCalc` بنستخدمه زي ما هو. مفيش حساب هنا: الحالة والوقت والصافي من الصف.
        val days: List<MonthCalc.DayRow> =
            calc?.days?.takeIf { it.isNotEmpty() }
                ?: state.attendance
                    .filter { it.day.take(7) == month.take(7) }
                    .map { row ->
                        MonthCalc.DayRow(
                            day = row.day,
                            status =
                                when {
                                    row.needsReview -> "review"
                                    row.statusAr.startsWith("راحة") -> "rest_paid"
                                    row.statusAr.startsWith("غائب") || row.statusAr.startsWith("غياب") -> "absent"
                                    row.statusAr.contains("مراجعة") -> "review"
                                    else -> "present"
                                },
                            at = row.time,
                            siteName = row.siteName.ifBlank { null },
                            value = row.dayValue,
                            lateMinutes = row.lateMinutes,
                            lateCharged = (row.lateAmount ?: 0.0) > 0.0,
                            net = row.dayNet,
                            notes = row.reviewReason.ifBlank { null },
                            review = row.needsReview,
                        )
                    }
        val byDay = days.groupBy { dayNumber(it.day) }.mapValues { it.value.first() }

        val nowDate = GsClock.nowDate()
        val today = nowDate.take(7) == month.take(7)
        val todayDay = if (today) dayNumber(nowDate) else 0
        val lastDay = java.time.YearMonth.parse(month.take(7)).lengthOfMonth()

        fun statusOf(d: Int): String {
            val row = byDay[d] ?: return if (d <= lastDay) "future" else "future"
            return when {
                row.review -> "review"
                row.status == "absent" -> "absent"
                row.status.startsWith("rest") -> "rest"
                row.status == "present" -> "present"
                else -> "future"
            }
        }

        val label = mapOf(
            "present" to "حضور", "rest" to "راحة", "absent" to "غياب", "review" to "مراجعة", "future" to "",
        )
        val bar = mapOf(
            "present" to "#0D876B", "rest" to "#98A2A8", "absent" to "#D93A32", "review" to "#E8A33D", "future" to "transparent",
        )
        val bg = mapOf(
            "present" to "#EAF6F0", "rest" to "#F3F5F6", "absent" to "#FDECEA", "review" to "#FFF6E5", "future" to "#FBFBFA",
        )
        val ink = mapOf(
            "present" to "#12352A", "rest" to "#12352A", "absent" to "#B3261E", "review" to "#8A5A12", "future" to "#C9D3CE",
        )

        // الشهر اللي لسه مفتوح: الأيام اللي بعد النهاردة باهتة زي المرجع.
        fun isFuture(d: Int): Boolean = today && d > todayDay

        val cells = StringBuilder()
        val first = java.time.LocalDate.parse(month.take(7) + "-01")
        val startCol = (first.dayOfWeek.value + 1) % 7 // الاثنين = 0 في java، والسبت أول عمود عندنا
        repeat(startCol) { cells.append("<td class=\"c empty\"></td>") }
        for (d in 1..lastDay) {
            val st = if (isFuture(d)) "future" else statusOf(d)
            val row = byDay[d]
            val amount =
                if (st == "future" || row == null) "" else "<div class=\"amt\">${money(row.value)}</div>"
            val tag = if (today && d == todayDay) "<div class=\"tag\">اليوم</div>" else ""
            cells.append(
                "<td class=\"c $st${if (today && d == todayDay) " today" else ""}\" " +
                    "style=\"background:${bg[st]};border-bottom:4px solid ${bar[st]}\">$tag" +
                    "<div class=\"num\" style=\"color:${ink[st]}\">$d</div>" +
                    "<div class=\"st\" style=\"color:${ink[st]}\">${label[st]}</div>$amount</td>",
            )
            if ((startCol + d) % 7 == 0) cells.append("</tr><tr>")
        }
        val tail = (startCol + lastDay) % 7
        if (tail != 0) repeat(7 - tail) { cells.append("<td class=\"c empty\"></td>") }

        // 22 Dec 2026 — مفيش عدّ في التطبيق: أعداد الأيام من كشف السيرفر نفسه، واللي مش مرسل يظهر «—».
        val counts: Map<String, Int?> =
            mapOf(
                "present" to pay?.daysPresent,
                "absent" to pay?.daysAbsent,
                "rest" to pay?.daysRest,
                "review" to pay?.reviewHoldDays,
            )

        val legend = buildString {
            for (s in listOf("present", "absent", "rest", "review")) {
                append("<span class=\"lg\"><i style=\"background:${bar[s]}\"></i>${label[s]} <b>${counts[s] ?: "—"}</b></span>")
            }
        }

        val rows = buildString {
            for (d in 1..lastDay) {
                if (isFuture(d)) continue
                val row = byDay[d] ?: continue
                val st = statusOf(d)
                val site = row.siteName?.takeIf { it.isNotBlank() } ?: me?.siteName?.takeIf { it.isNotBlank() } ?: "—"
                // 20 Dec 2026 — وقت البصمة بتوقيت مصر، مش الطابع الخام UTC.
                val punch = row.at?.takeIf { it.isNotBlank() }?.let { GsClock.clockText(it) ?: it } ?: "—"
                val late = row.lateMinutes?.let { "$it د" } ?: "—"
                val cls = if (st == "absent") "n neg" else "n"
                append(
                    "<tr><td>$d ${monthName(month)}</td><td>${esc(site)}</td><td>—</td><td>$punch</td>" +
                        "<td>$late</td><td style=\"color:${ink[st]};font-weight:700\">${label[st]}</td>" +
                        "<td class=\"$cls\">${money(row.net ?: row.value)}</td></tr>",
                )
            }
        }

        val cards = listOf(
            "الأساس" to pay?.baseAmount,
            "أجر الأيام المدفوعة" to pay?.paidAmountTotal,
            "الراحة" to pay?.amountRest,
            "المكافآت" to pay?.bonuses,
            "التطبيقات" to pay?.extras,
            "الجزاءات" to pay?.penalties,
            "خصم التأخير" to pay?.latenessDeduction,
            "المصاريف" to pay?.expenses,
        ).joinToString("") { (k, v) ->
            val neg = v != null && v < 0
            "<div class=\"card\"><div class=\"k\">$k</div><div class=\"v${if (neg) " neg" else ""}\">${money(v)}</div></div>"
        }

        val moves = calc?.movements.orEmpty()
        val moveRows =
            moves.joinToString("") { m ->
                val d = dayNumber(m.day)
                val kind = m.kind.ifBlank { "—" }
                val reason = (m.statusLabel?.takeIf { it.isNotBlank() } ?: m.reason?.takeIf { it.isNotBlank() }) ?: "—"
                val cls = if (m.value < 0) "n neg" else "n"
                "<tr><td>$d ${monthName(month)}</td><td>${esc(kind)}</td><td>${esc(reason)}</td>" +
                    "<td class=\"$cls\">${money(m.value)}</td></tr>"
            }
        // 20 Dec 2026 — ممنوع جمع في التطبيق: مجموع كل نوع ييجي من السيرفر.
        val moveTotals = ""

        // الشهر «غير مقفل» تظهر بس لما السيرفر يقول إنه لسه مفتوح (أو ما قالش حالته).
        // 20 Dec 2026 — تظهر بس لما السيرفر يقول مفتوح صريح.
        val monthOpen = pay?.status == "open"
        val name = me?.name.orEmpty().ifBlank { "—" }
        val code = me?.employeeNo.orEmpty().ifBlank { "—" }
        val job = me?.jobTitle.orEmpty().ifBlank { "—" }
        val site = me?.siteName.orEmpty().ifBlank { "—" }
        val range = if (today) "1 - $todayDay" else "1 - $lastDay"

        return TEMPLATE
            .replace("__MONTHNAME__", monthName(month))
            .replace("__YEAR__", month.take(4))
            .replace("__RANGE__", range)
            .replace("__NAME__", esc(name))
            .replace("__CODE__", esc(code))
            .replace("__JOB__", esc(job))
            .replace("__SITE__", esc(site))
            .replace("__CELLS__", cells.toString())
            .replace("__LEGEND__", legend)
            .replace("__ROWS__", rows)
            .replace("__CARDS__", cards)
            .replace("__MOVES__", moveRows)
            .replace("__MOVETOTALS__", moveTotals)
            .replace("__NET__", net(pay?.net))
            .replace("__WARN__", if (monthOpen) "الشهر غير مقفل: الأرقام غير نهائية حتى إغلاق الشهر" else "")
    }

    /**
     * 20 Dec 2026 — تقارير المصاريف/المكافآت/الجزاءات: نفس هوية الكشف من غير تقويم —
     * هيدر، إجماليات في كروت، جدول تفاصيل، والإجمالي في كارت أخضر.
     */
    fun simpleHtml(
        state: AppState,
        month: String,
        title: String,
        totals: List<Pair<String, Double?>>,
        headers: List<String>,
        rows: List<List<String>>,
        totalLabel: String,
        totalValue: Double?,
    ): String {
        val me = state.profile
        val cards =
            totals.joinToString("") { (k, v) ->
                val neg = v != null && v < 0
                "<div class=\"card\"><div class=\"k\">$k</div><div class=\"v${if (neg) " neg" else ""}\">${money(v)}</div></div>"
            }
        val head = headers.joinToString("") { "<th>${esc(it)}</th>" }
        val body =
            rows.joinToString("") { row ->
                "<tr>" + row.joinToString("") { "<td>${esc(it)}</td>" } + "</tr>"
            }
        return SIMPLE_TEMPLATE
            .replace("__TITLE__", esc(title))
            .replace("__MONTHNAME__", monthName(month))
            .replace("__YEAR__", month.take(4))
            .replace("__NAME__", esc(me?.name.orEmpty().ifBlank { "—" }))
            .replace("__CODE__", esc(me?.employeeNo.orEmpty().ifBlank { "—" }))
            .replace("__SITE__", esc(me?.siteName.orEmpty().ifBlank { "—" }))
            .replace("__CARDS__", cards)
            .replace("__HEAD__", head)
            .replace("__ROWS__", body)
            .replace("__TOTAL_LABEL__", esc(totalLabel))
            .replace("__TOTAL__", net(totalValue))
    }

    private fun monthName(month: String): String = GsClock.monthTitle(month).substringBefore(' ')

    /**
     * يعرض الـHTML جوه WebView ويطبع الصفحة في ملف PDF. لازم يتنفذ على الـmain thread (WebView).
     * بيرجع false لو الصفحة ما اتحمّلتش في الوقت.
     */
    suspend fun write(
        context: Context,
        file: File,
        html: String,
    ): Boolean =
        withContext(Dispatchers.Main) {
            val web = WebView(context)
            val done = CompletableDeferred<Boolean>()
            web.settings.javaScriptEnabled = false
            web.webViewClient =
                object : WebViewClient() {
                    override fun onPageFinished(
                        view: WebView,
                        url: String,
                    ) {
                        view.post {
                            val ok =
                                runCatching {
                                    // العرض = عرض صفحة A4 بالنقاط، فالرسم بيطلع 1:1 والقص بيبقى على ارتفاع الصفحة.
                                    val pageW = 595
                                    val pageH = 842
                                    view.measure(
                                        android.view.View.MeasureSpec.makeMeasureSpec(pageW, android.view.View.MeasureSpec.EXACTLY),
                                        android.view.View.MeasureSpec.makeMeasureSpec(0, android.view.View.MeasureSpec.UNSPECIFIED),
                                    )
                                    view.layout(0, 0, pageW, view.measuredHeight)
                                    val height = view.measuredHeight.coerceAtLeast(1)
                                    val fit = 1f
                                    val perPage = pageH
                                    val doc = PdfDocument()
                                    var top = 0
                                    var index = 1
                                    while (top < height) {
                                        val page =
                                            doc.startPage(
                                                PdfDocument.PageInfo.Builder(pageW, pageH, index).create(),
                                            )
                                        val canvas = page.canvas
                                        canvas.save()
                                        canvas.scale(fit, fit)
                                        canvas.translate(0f, -top.toFloat())
                                        view.draw(canvas)
                                        canvas.restore()
                                        doc.finishPage(page)
                                        top += perPage
                                        index++
                                    }
                                    file.outputStream().use { doc.writeTo(it) }
                                    doc.close()
                                    true
                                }.getOrDefault(false)
                            done.complete(ok)
                        }
                    }
                }
            web.loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
            val result = withTimeoutOrNull(25_000) { done.await() } ?: false
            runCatching { web.destroy() }
            result
        }

    private const val TEMPLATE = """<!doctype html><html lang="ar" dir="rtl"><head><meta charset="utf-8"><style>
@page{size:A4;margin:12mm 10mm 16mm 10mm}
*{box-sizing:border-box}
body{font-family:"Cairo","Noto Naskh Arabic","DejaVu Sans",sans-serif;color:#12352A;margin:0;font-size:11px;zoom:0.68}
.hdr{display:flex;justify-content:space-between;align-items:flex-start}
.hdr .t{text-align:right}
.hdr h1{font-size:21px;margin:0 0 4px;font-weight:800}
.hdr p{margin:1px 0;font-size:10px;color:#7A8C85}
.logo{width:40px;height:40px;border-radius:20px;background:#0D876B;color:#fff;display:flex;align-items:center;justify-content:center;font-weight:800;font-size:13px}
.mon{display:flex;justify-content:space-between;align-items:baseline;margin:10px 0 8px;border-bottom:1px solid #E6EFEA;padding-bottom:6px}
.mon b{font-size:14px}
.mon span{font-size:10px;color:#7A8C85}
table.cal{width:100%;border-collapse:separate;border-spacing:5px}
table.cal th{font-size:9.5px;color:#7A8C85;font-weight:700;padding-bottom:2px}
table.cal td.c{border-radius:9px;padding:5px 7px 7px;height:44px;vertical-align:top;position:relative}
table.cal td.empty{background:transparent}
td.c .num{font-size:15px;font-weight:800;line-height:1.1}
td.c .st{font-size:8.5px;font-weight:700;margin-top:2px}
td.c .amt{font-size:8.5px;color:#5C6F67;margin-top:6px;font-weight:700}
td.c.future .num{color:#C9D3CE}
td.c.today{outline:2px solid #12352A;outline-offset:-2px}
td.c .tag{position:absolute;top:-9px;right:8px;background:#12352A;color:#fff;font-size:7px;font-weight:700;padding:1px 5px;border-radius:6px}
.legend{display:flex;gap:6px;flex-wrap:wrap;justify-content:center;margin:8px 0 8px}
.lg{display:inline-flex;align-items:center;gap:5px;border:1px solid #E6EFEA;border-radius:20px;padding:4px 9px;font-size:9.5px;color:#3E5A50;background:#fff}
.lg i{width:8px;height:8px;border-radius:50%;display:inline-block}
.lg b{font-weight:800}
.lg.pill{background:#F2F8F5;border-color:#D8EBE2}
h2{font-size:12.5px;margin:10px 0 5px;font-weight:800}
table.d{width:100%;border-collapse:collapse;font-size:9.5px}
table.d thead th{background:#0D876B;color:#fff;padding:5px;font-weight:700;text-align:right}
table.d tbody td{padding:3px 6px;border-bottom:1px solid #E6EFEA;text-align:right}
table.d tbody tr:nth-child(even) td{background:#FAFCFB}
td.n{font-weight:700;white-space:nowrap}
td.neg{color:#B3261E}
.cards{display:flex;flex-wrap:wrap;gap:7px;margin-top:4px}
.card{width:23.6%;border:1px solid #E6EFEA;border-radius:9px;padding:6px 9px;background:#fff}
.card .k{font-size:9px;color:#7A8C85}
.card .v{font-size:12px;font-weight:800;margin-top:3px}
.card .v.neg{color:#B3261E}
.net{margin-top:10px;background:#0D876B;border-radius:10px;padding:12px 16px;display:flex;justify-content:space-between;align-items:center;color:#fff}
.net .k{font-size:10px;opacity:.9}
.net .v{font-size:20px;font-weight:800}
.warn{text-align:center;color:#8A5A12;font-size:9.5px;margin-top:12px;font-weight:700}
.foot{margin-top:8px;border-top:1px solid #E6EFEA;padding-top:5px;text-align:center;font-size:8.5px;color:#7A8C85}
</style></head><body>
<div class="hdr"><div class="logo">GS</div><div class="t"><h1>كشف الحساب الشهري</h1>
<p>الموظف: __NAME__ — الكود __CODE__ — الوظيفة: __JOB__</p>
<p>الموقع: __SITE__</p></div></div>
<div class="mon"><b>__MONTHNAME__ __YEAR__</b><span>__RANGE__</span></div>
<table class="cal"><thead><tr><th>السبت</th><th>الأحد</th><th>الاثنين</th><th>الثلاثاء</th><th>الأربعاء</th><th>الخميس</th><th>الجمعة</th></tr></thead>
<tbody><tr>__CELLS__</tr></tbody></table>
<div class="legend">__LEGEND__</div>
<h2>تفاصيل الأيام</h2>
<table class="d"><thead><tr><th>التاريخ</th><th>الموقع</th><th>الوردية</th><th>البصمة</th><th>التأخير</th><th>الحالة</th><th>الصافي</th></tr></thead>
<tbody>__ROWS__</tbody></table>
<h2>المبالغ</h2>
<div class="cards">__CARDS__</div>
<h2>الحركات</h2>
<table class="d"><thead><tr><th>التاريخ</th><th>النوع</th><th>السبب</th><th>المبلغ</th></tr></thead>
<tbody>__MOVES__</tbody></table>
<div class="legend" style="justify-content:flex-start;margin-top:6px">__MOVETOTALS__</div>
<div class="net"><span class="k">الصافي</span><span class="v">__NET__</span></div>
<div class="warn">__WARN__</div>
<div class="foot">صادر من شركة جولدن شاين</div>
</body></html>"""

    private const val SIMPLE_TEMPLATE = """<!doctype html><html lang="ar" dir="rtl"><head><meta charset="utf-8"><style>
@page{size:A4;margin:12mm 10mm 16mm 10mm}
*{box-sizing:border-box}
body{font-family:"Cairo","Noto Naskh Arabic","DejaVu Sans",sans-serif;color:#12352A;margin:0;font-size:11px;zoom:0.80}
.hdr{display:flex;justify-content:space-between;align-items:flex-start}
.hdr .t{text-align:right}
.hdr h1{font-size:21px;margin:0 0 4px;font-weight:800}
.hdr p{margin:1px 0;font-size:10px;color:#7A8C85}
.logo{width:40px;height:40px;border-radius:20px;background:#0D876B;color:#fff;display:flex;align-items:center;justify-content:center;font-weight:800;font-size:13px}
.mon{display:flex;justify-content:space-between;align-items:baseline;margin:10px 0 8px;border-bottom:1px solid #E6EFEA;padding-bottom:6px}
.mon b{font-size:14px}
.cards{display:flex;flex-wrap:wrap;gap:7px;margin:6px 0 12px}
.card{width:23.6%;border:1px solid #E6EFEA;border-radius:9px;padding:8px 10px;background:#fff}
.card .k{font-size:9px;color:#7A8C85}
.card .v{font-size:12.5px;font-weight:800;margin-top:3px}
.card .v.neg{color:#B3261E}
table.d{width:100%;border-collapse:collapse;font-size:10px}
table.d thead th{background:#0D876B;color:#fff;padding:6px;font-weight:700;text-align:right}
table.d tbody td{padding:5px 6px;border-bottom:1px solid #E6EFEA;text-align:right}
table.d tbody tr:nth-child(even) td{background:#FAFCFB}
.net{margin-top:12px;background:#0D876B;border-radius:10px;padding:12px 16px;display:flex;justify-content:space-between;align-items:center;color:#fff}
.net .k{font-size:10px;opacity:.9}
.net .v{font-size:20px;font-weight:800}
.foot{margin-top:10px;border-top:1px solid #E6EFEA;padding-top:5px;text-align:center;font-size:8.5px;color:#7A8C85}
</style></head><body>
<div class="hdr"><div class="logo">GS</div><div class="t"><h1>__TITLE__</h1>
<p>الموظف: __NAME__ — الكود __CODE__</p><p>الموقع: __SITE__</p></div></div>
<div class="mon"><b>__MONTHNAME__ __YEAR__</b><span></span></div>
<div class="cards">__CARDS__</div>
<table class="d"><thead><tr>__HEAD__</tr></thead><tbody>__ROWS__</tbody></table>
<div class="net"><span class="k">__TOTAL_LABEL__</span><span class="v">__TOTAL__</span></div>
<div class="foot">صادر من شركة جولدن شاين</div>
</body></html>"""
}
