package com.goldenshine.employee.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldenshine.employee.core.GsClock
import com.goldenshine.employee.core.GsText
import com.goldenshine.employee.data.AppState
import com.goldenshine.employee.domain.AdvanceSubmission
import com.goldenshine.employee.domain.ChainRow
import com.goldenshine.employee.domain.LogStatus
import com.goldenshine.employee.domain.Permissions
import com.goldenshine.employee.domain.ReadKey
import com.goldenshine.employee.domain.failedLine
import com.goldenshine.employee.ui.components.GsPullRefreshScreen
import com.goldenshine.employee.ui.components.pressable
import com.goldenshine.employee.ui.theme.CairoFamily
import kotlinx.coroutines.launch
import java.time.Duration

/**
 * طلب مصاريف, the design's version: the month's approved total, the amount, and the history under it.
 *
 * The request itself is the same call the old screen made, including the three-minute window in which
 * a request he just sent can still be edited or cancelled. That window is the server's own rule, so
 * the buttons are here rather than dropped with the old layout.
 */
@Composable
fun DsExpenseScreen(
    state: AppState,
    unread: Int,
    onBell: () -> Unit,
    onMenu: () -> Unit,
    onRequest: suspend (Double) -> AdvanceSubmission,
    onEdit: suspend (String, Double) -> String?,
    onCancel: suspend (String) -> String?,
    onRefresh: suspend () -> Unit = {},
    /** 16 Dec 2026: the request form is a pushed screen now, so it carries its own back arrow. */
    onBack: (() -> Unit)? = null,
    /** 17 Dec 2026: the full month's list, opened from the previous-requests section. */
    onOpenList: (() -> Unit)? = null,
    /** 23 Dec 2026 — للرسم فقط: الشاشة تفتح والمبلغ مكتوب، عشان الحالة اللي كسرت 216 تتجرّب. */
    initialAmount: String = "",
) {
    val scope = rememberCoroutineScope()
    var amount by remember { mutableStateOf(initialAmount) }
    var error by remember { mutableStateOf<String?>(null) }
    var flash by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ChainRow?>(null) }
    // 18 Dec 2026, his order: a sent request answers with a confirmation window, not a small line.
    var confirm by remember { mutableStateOf<DsExpenseResult?>(null) }
    // 18 Dec 2026, his order: deleting a request asks «متأكد؟» first — it cannot be undone.
    var pendingDelete by remember { mutableStateOf<ChainRow?>(null) }

    val month = GsClock.monthKey()
    // 20 Dec 2026: صف من غير employee_id مازال صف صاحبه (النداء محصور عليه أصلًا).
    val mine =
        state.chain.filter {
            it.employeeId.isBlank() || it.employeeId == state.profile?.id
        }
    val monthRows = mine.filter { it.date.startsWith(month) || it.createdAt.orEmpty().startsWith(month) }
    // 17 Dec 2026, his rule: the approved total comes from the server (gs_my_month_pay).
    // 18 Dec 2026: the server's figure, and only when its read came back.
    val approved = state.serverPay[month]?.expenses ?: if (state.readOk(ReadKey.Month)) state.monthCalc[month]?.money?.expensesTotal else null

    /**
     * 20 Dec 2026 — التعديل والإلغاء للسيرفر: `expense_editable(p_id)` هي اللي بترجّع `editable`
     * وسبب الرفض (`window` بعد ٥ دقايق، `decided` بعد ما يتحسم). التطبيق بيعرض الزرار للطلب
     * اللي لسه معلّق، ولو اتأخر السيرفر بيرفض بجملته. مفيش حساب وقت هنا.
     */
    /**
     * 22 Dec 2026 — محمد: «تعديل» و«إلغاء الطلب» يظهروا بس للطلب المعلّق اللي عدّى عليه أقل من
     * ٣ دقايق من `created_at` بتاع السيرفر. الوقت من السيرفر مش من ساعة الموبايل.
     */
    fun withinThreeMinutes(createdAt: String?): Boolean {
        // 23 Dec 2026 — لو الوقت مش معروف، الزرار **ميتفتحش** (fail-closed)، ومقارنة بساعة السيرفر.
        val raw = createdAt?.takeIf { it.contains('T') } ?: return false
        val millis =
            runCatching { java.time.OffsetDateTime.parse(raw).toInstant().toEpochMilli() }.getOrNull()
                ?: runCatching {
                    java.time.LocalDateTime.parse(raw.take(19))
                        .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                }.getOrNull()
                ?: return false
        return GsClock.nowMillis() - millis < 3L * 60L * 1000L
    }
    fun canEdit(row: ChainRow): Boolean =
        row.stage == 0 && withinThreeMinutes(row.createdAt) && (state.editableExpenses[row.id] ?: true)

    GsPullRefreshScreen(
        onRefresh = onRefresh,
        failure = { state.lastError },
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize().background(D.page)) {
                DsTopBar(title = "المصاريف", onBell = onBell, onMenu = onMenu, unread = unread, onBack = onBack)
                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp),
                ) {
                    Spacer(Modifier.height(10.dp))
                    DsGreenCard(label = "مصاريف معتمدة", value = approved?.let { GsText.egp(it) } ?: "—")
                    // 18 Dec 2026, his rule: no answer from the server is «—» and one clear line, like راتبي.
                    if (approved == null &&
                        (state.reads[ReadKey.Month] == com.goldenshine.employee.domain.ReadStatus.Failed || state.reads[ReadKey.Month] == com.goldenshine.employee.domain.ReadStatus.Expired)
                    ) {
                        Text(
                            text = state.reads.failedLine(ReadKey.Month, state.readCodes[ReadKey.Month]),
                            color = D.redInk,
                            fontFamily = CairoFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Normal,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    DsSection("طلب مصاريف جديد")
                    DsCard(padding = 14.dp) {
                        // 22 Dec 2026 — محمد: خانة المبلغ في **سطر واحد** زي «النوع» و«التاريخ»،
                        // و«EGP» جوه الخانة رمادي صغير، و«0» باهت كـplaceholder، وكيبورد أرقام بس.
                        val focus =
                            remember {
                                androidx.compose.ui.focus
                                    .FocusRequester()
                            }
                        var focused by remember { mutableStateOf(false) }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            DsIconTile(Icons.Outlined.Payments, D.purpleDeep, D.tile)
                            Spacer(Modifier.width(9.dp))
                            Text(
                                text = "المبلغ",
                                color = if (D.dark) D.ink else Color(0xFF3C3C44),
                                fontFamily = CairoFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                            )
                            Spacer(Modifier.width(10.dp))
                            // 23 Dec 2026 — محمد (قاعدة لكل خانة أرقام): الرقم في نص الخانة بالظبط،
                            // المؤشر على يمينه، و«EGP» ثابتة على يمين الخانة. الرقم فوق الخانة كلها
                            // (مش فوق الجزء الفاضي جنب EGP)، عشان النص يبان في المنتصف فعلاً.
                            Box(
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(D.card)
                                        .border(
                                            if (focused) 2.dp else 1.dp,
                                            if (focused) Color(0xFF2DB35C) else D.line,
                                            RoundedCornerShape(12.dp),
                                        ),
                            ) {
                                if (amount.isEmpty()) {
                                    Text(
                                        text = "0",
                                        color = Color(0x3390949A),
                                        fontFamily = CairoFamily,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth().align(Alignment.Center),
                                    )
                                }
                                BasicTextField(
                                    value = amount,
                                    onValueChange = { v ->
                                        amount = cleanAmount(v)
                                        error = null
                                    },
                                    singleLine = true,
                                    // النص في النص، والاتجاه LTR عشان المؤشر يقف على يمين الرقم.
                                    textStyle =
                                        TextStyle(
                                            color = Color(0xFF14110C),
                                            fontFamily = CairoFamily,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Normal,
                                            textAlign = TextAlign.Center,
                                            textDirection = androidx.compose.ui.text.style.TextDirection.Ltr,
                                        ),
                                    cursorBrush =
                                        androidx.compose.ui.graphics
                                            .SolidColor(Color(0xFF2DB35C)),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    visualTransformation = ThousandsSeparator,
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .align(Alignment.Center)
                                            .padding(start = 44.dp, end = 44.dp)
                                            .focusRequester(focus)
                                            .onFocusChanged { focused = it.isFocused },
                                )
                                Text(
                                    text = "EGP",
                                    color = D.muted,
                                    fontFamily = CairoFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.align(Alignment.CenterStart).padding(start = 12.dp),
                                )
                            }
                        }
                        // 25 Dec 2026 — رقم عدّى الحد: رسالة تحت الخانة والزرار مقفول، مش قص صامت.
                        amountProblem(amount)?.let { problem ->
                            Text(
                                text = problem,
                                color = D.redInk,
                                fontFamily = CairoFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Normal,
                                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                            )
                        }
                        DsRow(Icons.Outlined.ShoppingBag, "النوع", "مصاريف", tileTint = D.purpleDeep)
                        DsRow(Icons.Outlined.CalendarMonth, "التاريخ", D.dayLabel(GsClock.nowDate()), tileTint = D.purpleDeep)
                        Spacer(Modifier.height(10.dp))
                        // 20 Dec 2026 — الزرار ظاهر دايماً (كان مخفي ورا صلاحية `حسابي | create` اللي
                        // السيرفر الجديد مابيرجعهاش للفني، فمحمد مالقاش زرار يبعته). السيرفر هو اللي
                        // يقبل أو يرفض الطلب، والتطبيق بس يعرض رده.
                        run {
                            DsPrimaryButton(
                                text = if (busy) "بنرسل..." else "إرسال الطلب",
                                enabled = !busy && amountProblem(amount) == null && (amount.toDoubleOrNull() ?: 0.0) > 0,
                                height = 46.dp,
                                fontSize = 23.sp,
                                radius = 16.dp,
                            ) {
                                val value = amount.toDoubleOrNull() ?: return@DsPrimaryButton
                                busy = true
                                error = null
                                flash = null
                                scope.launch {
                                    val result =
                                        runCatching { onRequest(value) }
                                            .getOrElse { AdvanceSubmission.Refused("تعذر إرسال الطلب — جرّب تاني") }
                                    busy = false
                                    when (result) {
                                        AdvanceSubmission.Sent -> {
                                            amount = ""
                                            confirm = DsExpenseResult("تم إرسال الطلب بنجاح", value)
                                        }
                                        AdvanceSubmission.Queued -> {
                                            amount = ""
                                            flash = "طلبك محفوظ على التليفون ولسه مستني الإرسال"
                                        }
                                        is AdvanceSubmission.Refused -> error = result.message
                                    }
                                }
                            }
                        }
                        val message = error ?: flash
                        if (message != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = message,
                                color = if (error != null) D.amberInk else D.okInk,
                                fontFamily = CairoFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DsSection("طلبات سابقة", modifier = Modifier.weight(1f))
                        if (onOpenList != null) {
                            Text(
                                text = "كل المصاريف",
                                color = D.pillInk,
                                fontFamily = CairoFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Normal,
                                modifier =
                                    Modifier
                                        .clip(RoundedCornerShape(9.dp))
                                        .pressable()
                                        .clickable { onOpenList() }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                    if (monthRows.isEmpty()) {
                        DsNotice("مفيش طلبات الشهر ده.")
                    }
                    monthRows.sortedByDescending { it.createdAt ?: it.date }.forEach { row ->
                        DsCard(modifier = Modifier.padding(bottom = 8.dp), padding = 14.dp) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Outlined.CalendarMonth,
                                    contentDescription = null,
                                    tint = D.muted,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = D.dayLabel(row.date),
                                    color = D.ink,
                                    fontFamily = CairoFamily,
                                    fontSize = GsType.dayNumber,
                                    fontWeight = FontWeight.Normal,
                                )
                                Spacer(Modifier.weight(1f))
                                DsChip(
                                    // 22 Dec 2026 — النص من السيرفر (`status_label`) زي ما هو؛ اللي تحت احتياطي.
                                    text =
                                        row.statusLabel ?: run {
                                        when (row.ended) {
                                            LogStatus.COMPLETE -> "معتمد"
                                            LogStatus.REJECTED -> "مرفوض"
                                            LogStatus.CANCELLED -> "ملغي"
                                            LogStatus.PENDING -> "مستني موافقة"
                                            null -> if (row.stage <= 1) "معلق" else ""
                                        }
                                        },
                                    // 23 Dec 2026 — نفس قاعدة السجل: الكلمة اللي بتتكتب هي اللي بتحدد اللون.
                                    // «ملغي» رمادي مهما كانت المرحلة، عشان الشاشتين ما يختلفوش على نفس الصف.
                                    kind =
                                        (row.statusLabel?.takeIf { it.isNotBlank() }?.let { kindOfWord(it) })
                                            ?: when (row.ended) {
                                                LogStatus.COMPLETE -> ChipKind.OK
                                                LogStatus.REJECTED -> ChipKind.RED
                                                LogStatus.CANCELLED -> ChipKind.GREY
                                                LogStatus.PENDING -> ChipKind.AMBER
                                                null -> ChipKind.AMBER
                                            },
                                    fontSize = 11,
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            DsHairline()
                            Spacer(Modifier.height(6.dp))
                            // 23 Dec 2026 — الأحمر للمعتمد بس. المعلق أمبر، والملغي/المرفوض رمادي.
                            val status = LogStatus.ofLabel(row.statusLabel) ?: row.ended
                            DsRow(
                                Icons.Outlined.Payments,
                                "المبلغ",
                                GsText.egpOrDash(if (row.amountKnown) row.amount else null),
                                valueColor =
                                    when (status) {
                                        LogStatus.COMPLETE -> Color(0xFFD93A3A)
                                        LogStatus.PENDING -> D.amberInk
                                        else -> D.muted
                                    },
                                tileTint = D.purpleDeep,
                            )
                            DsRow(
                                Icons.Outlined.ShoppingBag,
                                "النوع",
                                row.detail.ifBlank {
                                    "مصاريف"
                                },
                                valueColor = D.muted,
                                tileTint = D.purpleDeep,
                                valueBold = false,
                            )
                            if (row.stage == 2 && row.receivedAt != null) {
                                // 18 Dec 2026, his rule for build 152: the server now records the receipt
                                // itself 30 hours after approval. One small line says how it happened, in
                                // place of the «أكدت الاستلام» the ack window used to say — that window is
                                // gone the moment `received_at` is set, whoever set it.
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text =
                                        if (row.receivedAuto) {
                                            "اتسجل استلام تلقائي بعد 30 ساعة"
                                        } else {
                                            "أكدت الاستلام"
                                        },
                                    color = D.muted,
                                    fontFamily = CairoFamily,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            if (canEdit(row)) {
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "تعديل",
                                        color = D.purpleDeep,
                                        fontFamily = CairoFamily,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Normal,
                                        modifier =
                                            Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(D.card)
                                                .clickable { editing = row }
                                                .padding(horizontal = 14.dp, vertical = 8.dp),
                                    )
                                    Text(
                                        text = "إلغاء الطلب",
                                        color = D.redInk,
                                        fontFamily = CairoFamily,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Normal,
                                        modifier =
                                            Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(D.redBg)
                                                .clickable { pendingDelete = row }
                                                .padding(horizontal = 14.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
            confirm?.let { r ->
                DsSentDialog(title = r.title, amount = r.amount, onDone = { confirm = null })
            }
        }

        val deletingRow = pendingDelete
        if (deletingRow != null) {
            DsDeleteConfirmDialog(
                amount = deletingRow.amount,
                onConfirm = {
                    pendingDelete = null
                    busy = true
                    scope.launch {
                        error = runCatching { onCancel(deletingRow.id) }.getOrElse { "تعذر إلغاء الطلب." }
                        busy = false
                        if (error == null) {
                            confirm = DsExpenseResult("تم حذف الطلب", deletingRow.amount)
                        }
                    }
                },
                onDismiss = { pendingDelete = null },
            )
        }

        val editingRow = editing
        if (editingRow != null) {
            var value by remember(editingRow.id) { mutableStateOf(com.goldenshine.employee.data.payroll.Money.egpText(editingRow.amount)) }
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { editing = null },
                containerColor = D.card,
                title = { Text("تعديل المبلغ", color = D.ink, fontFamily = CairoFamily, fontSize = 15.sp, fontWeight = FontWeight.Normal) },
                text = {
                    Column {
                        Text("المبلغ (جنيه)", color = D.muted, fontFamily = CairoFamily, fontSize = 11.5.sp)
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(D.card)
                                    .border(1.dp, D.line, RoundedCornerShape(16.dp)),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            BasicTextField(
                                value = value,
                                onValueChange = { v -> value = cleanAmount(v) },
                                singleLine = true,
                                textStyle =
                                    TextStyle(
                                        color = D.ink,
                                        fontFamily = CairoFamily,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Normal,
                                        textAlign = TextAlign.Right,
                                    ),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.width(120.dp),
                            )
                            Text("EGP", color = D.pillInk, fontFamily = CairoFamily, fontSize = 14.sp, fontWeight = FontWeight.Normal)
                        }
                    }
                },
                confirmButton = {
                    androidx.compose.material3.TextButton(modifier = Modifier.pressable(), onClick = {
                        val target = editingRow
                        editing = null
                        // 25 Dec 2026 — نفس القاعدة: مفيش قص صامت ومفيش حفظ لرقم عدّى الحد.
                        if (amountProblem(value) != null) return@TextButton
                        val next = value.toDoubleOrNull() ?: return@TextButton
                        busy = true
                        scope.launch {
                            error = runCatching { onEdit(target.id, next) }.getOrElse { "تعذر تعديل الطلب." }
                            busy = false
                            if (error == null) confirm = DsExpenseResult("تم تعديل الطلب", next)
                        }
                    }) { Text("احفظ", color = D.purpleDeep, fontFamily = CairoFamily, fontWeight = FontWeight.Normal) }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(modifier = Modifier.pressable(), onClick = { editing = null }) {
                        Text("رجوع", color = D.muted, fontFamily = CairoFamily)
                    }
                },
            )
        }
    }
}

/**
 * «تم إرسال الطلب بنجاح» — 18 Dec 2026, his order: after a request leaves the phone the worker gets a
 * window, in the app's own card style (same card, colours and type as the receipt window), that says the
 * request went, names the amount, and says it is waiting for the admin. One button, «تمام», closes it;
 * the form behind it is already empty. Nothing here is computed — the amount is the one he typed.
 */
@Composable
fun DsSentDialog(
    amount: Double,
    onDone: () -> Unit,
    title: String = "تم إرسال الطلب بنجاح",
) {
    val dark = D.dark
    val card = if (dark) Color(0xFF1B1B1B) else Color.White
    val ink = if (dark) Color(0xFFF2F2F2) else Color(0xFF14110C)
    val muted = if (dark) Color(0xFF9C9C9C) else Color(0xFF8C8779)
    val green = Color(0xFF2DB35C)
    val softGreen = if (dark) Color(0xFF13301E) else Color(0xFFE3F4E9)
    val pillBg = if (dark) Color(0xFF262626) else Color(0xFFF1F6EE)

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.62f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 26.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(card)
                    .padding(horizontal = 22.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.size(64.dp).clip(CircleShape).background(softGreen),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = green,
                    modifier = Modifier.size(32.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = title,
                color = ink,
                fontFamily = CairoFamily,
                fontSize = 17.sp,
                fontWeight = FontWeight.Normal,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = GsText.egp(amount),
                color = ink,
                fontFamily = CairoFamily,
                fontSize = 30.sp,
                fontWeight = FontWeight.Normal,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(18.dp))
            DsPrimaryButton(text = "تمام", enabled = true, onClick = onDone)
        }
    }
}

/** What the worker sees after an action on a request: one short line, the amount, and where it stands. */
data class DsExpenseResult(
    val title: String,
    val amount: Double,
)

/**
 * «متأكد؟» before a request is deleted — 18 Dec 2026, his order: deleting cannot be undone, so it asks
 * first. Same card, colours and type as the confirmation window; two buttons, the red one deletes.
 */
@Composable
fun DsDeleteConfirmDialog(
    amount: Double,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val dark = D.dark
    val card = if (dark) Color(0xFF1B1B1B) else Color.White
    val ink = if (dark) Color(0xFFF2F2F2) else Color(0xFF14110C)
    val muted = if (dark) Color(0xFF9C9C9C) else Color(0xFF8C8779)

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.62f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 26.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(card)
                    .padding(horizontal = 22.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "متأكد إنك عايز تحذف الطلب؟",
                color = ink,
                fontFamily = CairoFamily,
                fontSize = 17.sp,
                fontWeight = FontWeight.Normal,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = GsText.egp(amount),
                color = ink,
                fontFamily = CairoFamily,
                fontSize = 26.sp,
                fontWeight = FontWeight.Normal,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "الحذف مفيش رجوع فيه.",
                color = muted,
                fontFamily = CairoFamily,
                fontSize = 12.5.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(18.dp))
            DsPrimaryButton(text = "احذف الطلب", enabled = true, color = Color(0xFFD93A3A), onClick = onConfirm)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "رجوع",
                color = muted,
                fontFamily = CairoFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Normal,
                textAlign = TextAlign.Center,
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .pressable()
                        .clickable { onDismiss() }
                        .padding(horizontal = 18.dp, vertical = 8.dp),
            )
        }
    }
}
