package com.goldenshine.employee.data.payroll

import com.goldenshine.employee.domain.AttendanceRow
import com.goldenshine.employee.domain.GsRole
import com.goldenshine.employee.domain.ChainRow
import com.goldenshine.employee.domain.DayWagePeriod
import com.goldenshine.employee.domain.EmployeeFile
import com.goldenshine.employee.domain.InboxRow
import com.goldenshine.employee.domain.PenaltyRow
import com.goldenshine.employee.domain.AppUpdateRow
import com.goldenshine.employee.domain.Profile
import com.goldenshine.employee.domain.ServerPay

/**
 * The worker's answers as the models the screens already draw.
 *
 * Nothing here decides anything: it renames, and where the worker does not send a field the app draws,
 * it leaves it empty rather than inventing a value. The fields the worker does not send at all are
 * listed in [MissingFromServer] so they can be added there instead of guessed here.
 */
object MissingFromServer {
    /**
     * `city` has no column in the new schema at all, so the screen hides the line instead of drawing
     * an empty one. `day_off` and `job_title` are now in `/me`.
     */
    val fromMe = listOf("city")
}

/**
 * The worker's role word as the app's own enum.
 *
 * The server's `users.role` column is a CHECK with exactly four values, so anything else is a broken
 * answer, not a new role: it maps to null and the caller treats that as an error rather than picking
 * the nearest label. `ops` reads «مدير التشغيل» in the admin app and «مدير النظام» in the employee app;
 * that is a label decision made where the text is drawn, not here.
 */
fun roleOf(serverRole: String?): GsRole? = when (serverRole?.trim()?.lowercase()) {
    // 22 Dec 2026 — تطبيق الموظف عنده دور واحد: `GsRole.EMPLOYEE`. السيرفر ليه أربع أدوار،
    // وكلها بتدخل هنا كموظف؛ اللي بيتغير هو الصلاحيات اللي السيرفر بيبعتها، مش الدور.
    "employee", "gs", "ops", "gm" -> GsRole.EMPLOYEE
    else -> null
}

/**
 * The signed-in person. `siteId` is the primary site, because the app draws one site per person and the
 * server's list is ordered with the primary first.
 */
fun Me.toProfile(mustChangePassword: Boolean): Profile = Profile(
    // 22 Dec 2026 — `id` هو صف الموظف مش حساب الدخول: `/me` بيرجّع الاتنين منفصلين، وأي استعلام
    // بالموظف لازم ياخد `employee_id`. الحساب بيتحفظ في `accountId`.
    id = (employeeId ?: userId).toString(),
    accountId = userId.toString(),
    employeeNo = code,
    name = name,
    phone = loginMobile,
    role = roleOf(role),
    city = "",
    // 23 Dec 2026 — السيرفر لسه مابيبعتش حالة الموظف في `/me`؛ لما يضيف `employee_status`
    // بنقراها هنا. لحد ساعتها الحساب اللي دخل شغال، والشيب «موقوف» مش هتظهر.
    active = employeeStatus.isBlank() || employeeStatus == "active",
    // 22 Dec 2026 — الموقع الأساسي زي ما السيرفر معلّمه، والاسم للعرض بس؛ الـid هو المرجع.
    siteId = (primarySiteId ?: sites.firstOrNull())?.toString(),
    siteName = primarySiteId?.let { siteNames[it] }.orEmpty(),
    jobTitle = jobTitle,
    shift = shift?.name.orEmpty(),
    shiftStart = shift?.start.orEmpty(),
    hasPhoto = hasPhoto,
    avatarUpdatedAt = photoUpdatedAt,
    // 23 Dec 2026 — السيرفر بيرقّم 0 = الأحد … 6 = السبت، والتطبيق بيرقّم 1 = الإثنين … 7 = الأحد.
    // التحويل هنا مرة واحدة: 0 → 7، و«مفيش يوم راحة» → -1.
    dayOff = dayOff?.let { if (it == 0) 7 else it } ?: -1,
    mustChangePassword = mustChangePassword,
    // 23 Dec 2026 — حالة اليوم من السيرفر زي ما هي؛ فاضية معناها «السيرفر مابعتش».
    todayDate = todayDate,
    employeeStatus = employeeStatus,
    todayStatus = todayStatus,
    canCheckIn = canCheckIn,
    canCheckInReason = canCheckInReason,
)

/**
 * One day of attendance. The server already decided the status, the lateness and the distance; this
 * only puts them where the screen reads them.
 */
fun AttendanceDay.toRow(employeeId: String, siteId: String): AttendanceRow = AttendanceRow(
    // 22 Dec 2026 — كل اللي السيرفر بعته بيتحط في مكانه: رقم الصف، والموقع، والوردية برقمها
    // واسمها وبدايتها، والحالة العربية، وعلامة «محتاج مراجعة»، ودقايق التأخير. مفيش حقل بيترمى.
    id = id.toString(),
    employeeId = employeeId,
    siteId = this.siteId.ifBlank { siteId },
    siteName = siteName,
    day = workDate,
    at = checkedAt,
    viaGps = true,
    accuracy = accuracyMetres.toDouble(),
    pointName = siteName,
    shiftId = shiftId,
    shiftName = shiftName,
    shiftStart = shiftStart,
    statusAr = statusLabel,
    statusCode = status,
    needsReview = status == "review",
    reviewReason = if (status == "review") note else "",
    // 22 Dec 2026 — v14: نص الصافي جاهز، والملاحظة نصها زي ما هو، وعلامة الشهر المقفول.
    dayNetText = dayNetEgp,
    serverNote = note,
    frozen = frozen,
    lateMinutes = lateMinutes,
)

/**
 * One penalty as «سجل الجزاءات» draws it: the reason as the title, the day, the amount, and who
 * approved it.
 *
 * The server sends `applied_by` as a user id and no name, and the screen prints «اعتمده: …» only when
 * there is a name, so an id is never shown to him as if it were a person. The amount is the server's
 * own `amount_piasters`, because that is what the card displays.
 */
fun PayrollRepository.Penalty.toRow(employeeId: String): PenaltyRow = PenaltyRow(
    employeeId = employeeId,
    amount = Money.pounds(amountPiasters),
    day = workDate,
    type = title.ifBlank { reason },
    // Only a resolved name: a deleted account sends null, and the card then shows no approver line at
    // all rather than «اعتمده: » with nothing after it.
    by = appliedByName,
)

/**
 * The employee file as the screen draws it.
 *
 * Six lines have no column in the new schema at all — birth date, address, card number and its dates,
 * gender, religion, marital status — so they stay empty and the screen hides them instead of drawing a
 * title with nothing under it. `code` is the internal employee code and is **not** used as a card number.
 */
fun PayrollRepository.MyFile.toEmployeeFile(): EmployeeFile = EmployeeFile(
    legalName = legalName,
    nationalId = nationalId,
    birthDate = "",
    address = "",
    cardNo = "",
    cardIssue = "",
    cardExpiry = "",
    gender = "",
    religion = "",
    marital = "",
    occupation = job,
    hasFront = hasFront,
    hasBack = hasBack,
)

/**
 * An expense as the expenses screen draws it.
 *
 * The screen was built on the old two-stage chain, so the worker's status is carried into the stage it
 * means: `pending` is stage 0 (still editable inside the server's three-minute window), anything else is
 * decided and therefore has no edit and no cancel.
 */
/**
 * 22 Dec 2026 — نوع المصروف بالعربي. في التطبيق ده **السلفة اسمها «مصاريف»**، ومفيش كلمة
 * «advance» ولا «سلفة» تظهر للموظف. أي نوع مش معروف بيتعرض «مصاريف» كمان، مش إنجليزي.
 */
fun expenseKindAr(kind: String): String =
    when (kind.trim().lowercase()) {
        "advance", "expense", "expenses", "" -> "مصاريف"
        "bonus" -> "مكافأة"
        "penalty" -> "جزاء"
        "extra", "extra_shift" -> "تطبيق"
        else -> "مصاريف"
    }

fun Expense.toChainRow(employeeId: String): ChainRow = ChainRow(
    id = id.toString(),
    // 22 Dec 2026 — مفيش مفاتيح إنجليزي في الواجهة: نوع الطلب بيتكتب عربي.
    kind = expenseKindAr(source),
    employeeId = employeeId,
    detail = note.ifBlank { expenseKindAr(source) },
    // 23 Dec 2026 — لو السيرفر مابعتش المبلغ، الشاشة تطبع «—» مش صفر.
    amount = amountPiasters?.let { Money.pounds(it) } ?: 0.0,
    amountKnown = amountPiasters != null,
    stage = if (status == "pending") 0 else 2,
    date = workDate,
    // 22 Dec 2026 — وقت الإنشاء الحقيقي من السيرفر (مش التاريخ) — عليه قاعدة الـ٣ دقايق.
    // 23 Dec 2026 — ممنوع نستبدل وقت الإنشاء بتاريخ اليوم: ده كان بيفتح نافذة التعديل فورًا.
    createdAt = createdAt.ifBlank { null },
    receivedAt = null,
    ref = id.toString(),
    statusLabel = statusLabel.ifBlank { null },
)

/** One notification as the inbox draws it. */
/**
 * 22 Dec 2026 — كشف الشهر من السيرفر الجديد إلى الشكل اللي شاشة «راتبي» بتقراه.
 * كل رقم بيوصل بالقرش وبيتحول في `Money` مرة واحدة؛ مفيش جمع ولا طرح هنا.
 */
fun ServerPayslip.toServerPay(): ServerPay = ServerPay(
    month = month,
    status = monthStatus,
    baseAmount = baseSalaryPiasters?.let { Money.pounds(it) },
    baseDays = paidDays,
    // 23 Dec 2026 — الإجمالي من `days_breakdown.total` أولاً، وبعدها `paid_days`.
    daysTotal = breakdownTotal ?: paidDays,
    amountPresent = salaryPiasters?.let { Money.pounds(it) },
    // 23 Dec 2026, محمد: «أجر الأيام المدفوعة» = `paid_amount_total_piasters`. قبل كده كان
    // بياخد الصافي، فالسطر كان بيعرض رقم مختلف تمامًا. مفيش حقل = «—»، مفيش بديل مخترع.
    paidAmountTotal = paidAmountTotalPiasters?.let { Money.pounds(it) },
    salary = salaryPiasters?.let { Money.pounds(it) },
    amountRest = null,
    amountLeave = null,
    absenceDeduction = null,
    latenessDeduction = null,
    settlementDays = null,
    settlementAmount = null,
    reviewHoldAmount = null,
    carryIn = null,
    carryOut = null,
    baseSalaryAtMonthEnd = baseSalaryPiasters?.let { Money.pounds(it) },
    // 23 Dec 2026 — ممنوع أي قسمة فلوس في التطبيق: اليومية بتيجي من السيرفر (`day_wage`) أو تفضل null
    // والشاشة تكتب «—». قبل كده كان بيقسم المرتب على الأيام هنا.
    dailyRate = dayWageEgp.toDoubleOrNull(),
    // 23 Dec 2026 — فترات أجر اليوم زي ما السيرفر بعتها، من غير أي حساب هنا.
    dayWagePeriods = basicPeriods.map { DayWagePeriod(it.label, it.dayWageEgp, it.days) },
    basicUsedNote = basicUsedNote,
    daysPresent = attendanceDays,
    daysAbsent = absenceDays,
    // 23 Dec 2026 — الأرقام اللي السيرفر بيبعتها، مش null: «أيام الراحة» و«أيام الإجازة».
    daysRest = restPaidDays,
    daysLeave = leavePaidDays,
    penalties = penaltiesPiasters?.let { Money.pounds(it) },
    bonuses = bonusesPiasters?.let { Money.pounds(it) },
    extras = extraShiftsPiasters?.let { Money.pounds(it) },
    expenses = expensesPiasters?.let { Money.pounds(it) },
    reviewHoldDays = reviewDays,
    net = netPiasters?.let { Money.pounds(it) },
    monthNote = if (frozen) "الشهر مقفول" else null,
    noSalary = false,
)

/**
 * 22 Dec 2026 — `GET /app/version?app=employee` إلى كارت التحديث.
 * مفيش كارت لبناء مساوي أو أقدم (أندرويد بيرفض النزول)، ومفيش كارت من غير رابط تحميل.
 */
fun updateRowOf(
    version: AppVersion,
    installedBuild: Int,
): AppUpdateRow? {
    if (!version.updateAvailable && !version.updateRequired) return null
    if (version.versionCode <= installedBuild) return null
    if (version.apkUrl.isBlank()) return null
    return AppUpdateRow(
        build = version.versionCode,
        version = version.versionName,
        url = version.apkUrl,
        required = version.updateRequired,
        notes = version.notes,
        sha256 = version.sha256,
    )
}

fun AppNotification.toInboxRow(): InboxRow = InboxRow(
    id = id.toString(),
    title = title,
    body = body,
    kind = type,
    ref = refId,
    createdAt = createdAt,
    readAt = readAt.ifBlank { null },
)
