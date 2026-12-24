package com.goldenshine.employee.domain

/**
 * 18 Dec 2026, his request: an objection on a day in السجل.
 *
 * This file holds the rules the phone may decide on its own, and nothing else. Whether the objection
 * is accepted, refused, or refused for being a repeat is the server's answer: the app sends
 * `rec_create` with `kind = 'objection'` and reads what comes back.
 *
 * Why the ref is the day: the server's only guard against two objections on one day is
 * `records` unique (kind, ref). Naming the record after the day it objects to makes that guard the
 * one the owner asked for — a second objection on the same day inserts nothing and the call comes
 * back null. The day travels in `data` as well, so the panel still reads a date, not a key.
 */
object Objection {
    /**
     * 23 Dec 2026 — أسماء الجداول اللي السيرفر بيقبلها في الاعتراض. كلها في مكان واحد: لو الوركر
     * غيّر اسم، التغيير سطر واحد هنا. متفق عليها مع السيرفر: attendance · payroll_penalties ·
     * payroll_bonuses · payroll_expenses · extra_shifts.
     */
    object RefTable {
        const val ATTENDANCE = "attendance"
        const val PENALTIES = "payroll_penalties"
        const val BONUSES = "payroll_bonuses"
        const val EXPENSES = "payroll_expenses"
        const val EXTRA_SHIFTS = "extra_shifts"
    }

    /** The longest reason the sheet accepts; longer than this is not a reason, it is a paste. */
    // 23 Dec 2026 — السيرفر بيقبل 1000 حرف. كان 300، فأي سبب أطول كان بيتقص من غير ما حد يعرف.
    const val MAX_REASON = 1000

    /**
     * The record's ref. `records` carries one unique (kind, ref) across the whole company, so the ref
     * must name the employee as well as the day: two technicians objecting on the same day are two
     * records, and one technician objecting twice on one day is the repeat the server refuses.
     */
    fun refFor(
        employeeId: String,
        day: String,
    ): String = "OB-" + employeeId.take(8) + "-" + day

    /**
     * The day's own key, the shape the old records use: a letter for the kind of day, then the date.
     * Nothing on the server reads it yet, so it keeps that shape rather than inventing a new one.
     */
    fun dayRef(
        letter: Char,
        day: String,
    ): String = "$letter|$day"

    /** A = غياب, H = حضور, R = راحة, P = جزاء, B = مكافأة, E = مصروف. */
    fun letterFor(status: String): Char =
        when (status) {
            "present" -> 'H'
            "rest_paid", "rest_pending" -> 'R'
            else -> 'A'
        }

    /** The label the panel reads: the kind of day in Arabic, then its date. */
    fun label(
        kindAr: String,
        day: String,
    ): String = "$kindAr $day"

    fun reason(text: String): String = text.trim()

    fun tooLong(text: String): Boolean = reason(text).length > MAX_REASON

    /** An empty reason is never sent: the server would take it and management would read nothing. */
    fun canSend(
        text: String,
        busy: Boolean = false,
    ): Boolean = !busy && reason(text).isNotEmpty() && !tooLong(text)

    /** The sheet's title, in his words: «اعتراض على يوم 10 ديسمبر». */
    fun title(dayLabel: String): String = "اعتراض على يوم $dayLabel"

    /** Said when the server took the objection. The server decided; this only reports it. */
    const val SENT = "اتسجل اعتراضك"

    /**
     * Said when `rec_create` came back with no row: the unique (kind, ref) did nothing, so an
     * objection on that day is already on the server.
     */
    const val DUPLICATE = "السيرفر رفض: عندك اعتراض مسجل على اليوم ده بالفعل"

    /** Said when the server refused for any other reason and named none the app can print. */
    const val REFUSED = "السيرفر رفض الاعتراض. جرّب تاني"

    /**
     * 20 Dec 2026: الاعتراض على السيرفر الجديد بيتبعت برقم الحركة نفسها. لو الحركة اللي في الشاشة
     * مش معانا برقمها (صف قديم أو محسوب في التطبيق) مفيش حاجة تتبعت — والجملة دي هي اللي بتظهر.
     */
    const val NO_ROW = "مش قادرين نحدد الحركة دي على السيرفر. حدّث الشاشة وجرّب تاني"

    /**
     * What the sheet says after `rec_create` answers. A returned id means the server took the
     * objection; a null means the unique (kind, ref) did nothing, which is the repeat refusal.
     */
    fun answerFor(returnedId: String?): String? = if (returnedId == null) DUPLICATE else null

    /** One objection as the screen builds it: the day, its key, the label and the reason. */
    data class Draft(
        val day: String,
        val dayRef: String,
        val label: String,
        val note: String,
        /**
         * 22 Dec 2026 — الحركة اللي الاعتراض عليها: نوعها (`attendance` · `payroll_penalties` ·
         * `payroll_bonuses` · `payroll_expenses`) ورقمها على السيرفر. الاعتراض مايتبعشش بالتاريخ:
         * الشيت بيمرّر الحركة اللي المستخدم ضغط عليها، ومفيش تخمين.
         */
        val refTable: String = "",
        val refId: String = "",
    )

    /** The line «في انتظار تأكيد الإدارة» prints for a pending objection. */
    fun pendingLine(
        label: String,
        ref: String,
    ): String = label.ifBlank { title(ref) }

    /** A reason that is only spaces is still an empty reason. */
    fun emptyReasonLine(): String = "اكتب سبب الاعتراض الأول"
}
