package com.goldenshine.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.time.OffsetDateTime
import java.time.ZoneId
import java.util.Locale

/**
 * The approvals screen of the admin app: the pending expense/advance requests, one request on its
 * own screen, and a confirmation sheet before anything is decided.
 *
 * Everything on it comes from `chain_requests` (kind = advance, stage 0 or 1) and from the people
 * and sites named in those rows. Nothing is invented: an empty list draws the empty state, and a tap
 * reports «تم» only when the server's own row came back the way the tap asked for.
 */
@Composable
fun AdminApprovalsScreen(
    load: suspend () -> List<ApprovalRow>,
    decide: suspend (String, Boolean) -> DecisionOutcome,
    onBack: () -> Unit,
    unread: Int = 0,
    onAccount: () -> Unit = {},
    onGold: () -> Unit = {},
    onInbox: () -> Unit = {},
    onMore: () -> Unit = {},
) {
    var rows by remember { mutableStateOf<List<ApprovalRow>?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var openId by remember { mutableStateOf<String?>(null) }
    var sheetFor by remember { mutableStateOf<String?>(null) }
    var outcome by remember { mutableStateOf<DecisionOutcome?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        try {
            rows = load()
        } catch (e: Exception) {
            loadError = e.message ?: "تعذر تحميل الطلبات"
        }
    }

    val list = rows
    val open = list?.firstOrNull { it.id == openId }

    Box(modifier = Modifier.fillMaxSize().background(GsAdmin.Warm)) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (open == null) {
                ApprovalsHeader(title = "الموافقات", pill = "${list?.size ?: 0} بانتظار", onBack = onBack)
                when {
                    loadError != null -> CenterNote(loadError!!, Modifier.weight(1f))
                    list == null -> CenterProgress(Modifier.weight(1f))
                    list.isEmpty() -> CenterNote("مفيش طلبات معلقة دلوقتي", Modifier.weight(1f))
                    else -> LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(
                            start = A.LIST_X.dp,
                            end = A.LIST_X.dp,
                            top = A.LIST_TOP.dp,
                            bottom = A.LIST_X.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(A.CARD_GAP.dp),
                    ) {
                        items(list, key = { it.id }) { row ->
                            ApprovalCard(row = row) { openId = row.id }
                        }
                    }
                }
            } else {
                ApprovalDetail(
                    row = open,
                    outcome = outcome,
                    busy = busy,
                    onBack = { openId = null; outcome = null },
                    onApprove = { sheetFor = open.id },
                    onReject = {
                        busy = true
                        scope.launch {
                            outcome = runCatching { decide(open.id, false) }
                                .getOrElse { DecisionOutcome.REFUSED }
                            busy = false
                            if (outcome == DecisionOutcome.APPLIED) {
                                rows = rows?.filterNot { it.id == open.id }
                            }
                        }
                    },
                )
            }
            AdminBottomBar(
                unread = unread,
                onAccount = onAccount,
                onGold = onGold,
                onInbox = onInbox,
                onMore = onMore,
            )
        }

        val sheetRow = list?.firstOrNull { it.id == sheetFor }
        if (sheetRow != null) {
            ConfirmSheet(
                row = sheetRow,
                onDismiss = { sheetFor = null },
                onConfirm = {
                    busy = true
                    scope.launch {
                        outcome = runCatching { decide(sheetRow.id, true) }
                            .getOrElse { DecisionOutcome.REFUSED }
                        busy = false
                        sheetFor = null
                        if (outcome == DecisionOutcome.APPLIED) {
                            rows = rows?.filterNot { it.id == sheetRow.id }
                        }
                    }
                },
            )
        }
    }
}

// --------------------------------------------------------------------------------- the list screen

@Composable
private fun ApprovalsHeader(title: String, pill: String, onBack: () -> Unit) {
    Box(modifier = Modifier.fillMaxWidth().height(A.HEADER_H.dp)) {
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = A.HEADER_END.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable { onBack() },
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "رجوع",
                    tint = GsAdmin.Navy,
                    modifier = Modifier.size(A.ARROW.dp),
                )
                Spacer(Modifier.width(A.ARROW_GAP.dp))
                Text(
                    title,
                    color = GsAdmin.Navy,
                    fontSize = A.TITLE_SIZE.sp,
                    fontWeight = FontWeight.ExtraBold,
                    style = cairo,
                )
            }
            Spacer(Modifier.height(A.RULE_TOP.dp))
            Box(
                modifier = Modifier
                    .padding(start = A.RULE_INSET.dp)
                    .width(A.RULE_W.dp)
                    .height(A.RULE_H.dp)
                    .background(GsAdmin.Gold, RoundedCornerShape(A.RULE_H.dp)),
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = A.PILL_START.dp, top = A.PILL_TOP.dp)
                .height(A.PILL_H.dp)
                .clip(RoundedCornerShape(A.PILL_H.dp))
                .background(Color.White)
                .border(1.dp, GsAdmin.Hairline, RoundedCornerShape(A.PILL_H.dp))
                .padding(horizontal = A.PILL_PAD.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(pill, color = GsAdmin.Navy, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, style = cairo)
        }
    }
}

@Composable
private fun ApprovalCard(row: ApprovalRow, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(A.CARD_H.dp)
            .clip(RoundedCornerShape(A.CARD_RADIUS.dp))
            .background(Color.White)
            .clickable { onClick() }
            .padding(horizontal = A.CARD_PAD.dp, vertical = A.CARD_PAD_V.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(A.ROW1.dp)) {
            Box(
                modifier = Modifier
                    .size(A.TILE.dp)
                    .clip(RoundedCornerShape(A.TILE_RADIUS.dp))
                    .background(GsAdmin.GoldTile),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.ReceiptLong,
                    contentDescription = null,
                    tint = GsAdmin.GoldGlyph,
                    modifier = Modifier.size(A.TILE_GLYPH.dp),
                )
            }
            Spacer(Modifier.width(A.TILE_GAP.dp))
            Text(
                kindLabel(row.kind),
                color = GsAdmin.Navy,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                style = cairo,
                modifier = Modifier.weight(1f),
            )
            StatusPill("بانتظار")
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                row.employeeName.ifBlank { "موظف" },
                color = GsAdmin.Navy,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                style = cairo,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                adminStamp(row.createdAt, withYear = false),
                color = GsAdmin.Muted,
                fontSize = 11.sp,
                style = cairo,
                maxLines = 1,
                softWrap = false,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                row.detail,
                color = GsAdmin.Muted,
                fontSize = 11.5.sp,
                style = cairo,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                adminAmount(row.amount),
                color = GsAdmin.Navy,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.ExtraBold,
                style = cairo,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun StatusPill(text: String) {
    Box(
        modifier = Modifier
            .height(A.STATUS_H.dp)
            .clip(RoundedCornerShape(A.STATUS_H.dp))
            .background(GsAdmin.GoldPill)
            .padding(horizontal = A.STATUS_PAD.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = GsAdmin.GoldInk, fontSize = 11.sp, fontWeight = FontWeight.Bold, style = cairo)
    }
}

// ------------------------------------------------------------------------------- one request

@Composable
internal fun ApprovalDetail(
    row: ApprovalRow,
    outcome: DecisionOutcome?,
    busy: Boolean,
    onBack: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        ApprovalsHeader(
            title = kindLabel(row.kind),
            pill = if (outcome == null) "بانتظار قرارك" else outcomeText(outcome),
            onBack = onBack,
        )
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = A.LIST_X.dp),
            verticalArrangement = Arrangement.spacedBy(A.CARD_GAP.dp),
        ) {
            Spacer(Modifier.height(A.DETAIL_TOP.dp))
            WhoCard(row)
            AmountCard(row)
            PathCard(row)
            WarningBanner("لو وافقت، هيتخصم ${adminAmount(row.amount)} من الراتب الأساسي مرة واحدة، ومش هينفع تعدّله بعد كده.")
            Spacer(Modifier.height(A.BUTTON_TOP.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(A.BUTTON_GAP.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(A.BUTTON_H.dp)
                        .clip(RoundedCornerShape(A.BUTTON_RADIUS.dp))
                        .background(Color.White)
                        .border(1.dp, GsAdmin.RejectLine, RoundedCornerShape(A.BUTTON_RADIUS.dp))
                        .clickable(enabled = !busy) { onReject() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("رفض", color = GsAdmin.RejectInk, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, style = cairo)
                }
                Box(
                    modifier = Modifier
                        .weight(A.APPROVE_WEIGHT)
                        .height(A.BUTTON_H.dp)
                        .clip(RoundedCornerShape(A.BUTTON_RADIUS.dp))
                        .background(if (busy) GsAdmin.Disabled else GsAdmin.Navy)
                        .clickable(enabled = !busy) { onApprove() },
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("موافقة", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, style = cairo)
                    }
                }
            }
        }
    }
}

@Composable
private fun WhoCard(row: ApprovalRow) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(A.WHO_H.dp)
            .clip(RoundedCornerShape(A.CARD_RADIUS.dp))
            .background(Color.White)
            .padding(horizontal = A.CARD_PAD.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(A.WHO_AVATAR.dp).clip(CircleShape).background(GsAdmin.Navy),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.PriorityHigh, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(A.TILE_GAP.dp))
        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
            Text("مقدم الطلب", color = GsAdmin.Muted, fontSize = 11.sp, style = cairo)
            Spacer(Modifier.height(2.dp))
            Text(
                row.employeeName.ifBlank { "موظف" },
                color = GsAdmin.Navy,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                style = cairo,
            )
            val sub = listOf(row.siteName, row.shift).filter { it.isNotBlank() }.joinToString(" · ")
            if (sub.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    sub,
                    color = GsAdmin.Muted,
                    fontSize = 11.sp,
                    style = cairo,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun AmountCard(row: ApprovalRow) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(A.AMOUNT_H.dp)
            .clip(RoundedCornerShape(A.CARD_RADIUS.dp))
            .background(Color.White)
            .padding(horizontal = A.CARD_PAD.dp, vertical = A.CARD_PAD.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(horizontalAlignment = Alignment.Start) {
            Text("المبلغ المطلوب", color = GsAdmin.Muted, fontSize = 11.sp, style = cairo)
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    adminNumber(row.amount),
                    color = GsAdmin.Navy,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Black,
                    style = cairo,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    "ج.م",
                    color = GsAdmin.Navy,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    style = cairo,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(GsAdmin.Hairline))
        KeyValue("نوع الطلب", row.detail)
        KeyValue("تاريخ الطلب", adminStamp(row.createdAt, withYear = true))
        if (row.ref.isNotBlank()) KeyValue("رقم الطلب", row.ref)
    }
}

@Composable
private fun KeyValue(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = GsAdmin.Muted, fontSize = 12.sp, style = cairo, modifier = Modifier.weight(1f))
        Text(value, color = GsAdmin.Navy, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, style = cairo)
    }
}

@Composable
private fun PathCard(row: ApprovalRow) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(A.CARD_RADIUS.dp))
            .background(Color.White)
            .padding(horizontal = A.CARD_PAD.dp, vertical = A.CARD_PAD.dp),
    ) {
        Text("مسار الطلب", color = GsAdmin.Muted, fontSize = 11.sp, style = cairo)
        Spacer(Modifier.height(8.dp))
        PathStep("قدّمه ${row.employeeName.ifBlank { "الموظف" }}", adminStamp(row.createdAt, withYear = false), done = true)
        if (row.gsByName.isNotBlank()) {
            PathStep("اعتمده المشرف العام ${row.gsByName}", "", done = true)
        }
        PathStep("محتاج اعتمادك", "", done = false, last = true)
    }
}

@Composable
private fun PathStep(title: String, stamp: String, done: Boolean, last: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(18.dp)) {
            Box(
                modifier = Modifier
                    .size(A.DOT.dp)
                    .clip(CircleShape)
                    .background(if (done) GsAdmin.Success else GsAdmin.Gold),
            )
            if (!last) {
                Box(modifier = Modifier.width(1.6.dp).height(A.DOT_LINE.dp).background(GsAdmin.Hairline))
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.Start) {
            Text(
                title,
                color = if (done) GsAdmin.Navy else GsAdmin.GoldInk,
                fontSize = 12.5.sp,
                fontWeight = if (done) FontWeight.Bold else FontWeight.ExtraBold,
                style = cairo,
            )
            if (stamp.isNotBlank()) {
                Text(stamp, color = GsAdmin.Muted, fontSize = 11.sp, style = cairo)
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun WarningBanner(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(A.CARD_RADIUS.dp))
            .background(GsAdmin.GoldPill)
            .padding(horizontal = A.CARD_PAD.dp, vertical = A.CARD_PAD.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.PriorityHigh, contentDescription = null, tint = GsAdmin.GoldInk, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, color = GsAdmin.GoldInk, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, style = cairo)
    }
}

// ---------------------------------------------------------------------------- the confirm sheet

@Composable
internal fun ConfirmSheet(row: ApprovalRow, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x66101B2B))
                .clickable { onDismiss() },
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(A.SHEET_H.dp)
                .clip(RoundedCornerShape(topStart = A.SHEET_RADIUS.dp, topEnd = A.SHEET_RADIUS.dp))
                .background(Color.White)
                .padding(horizontal = A.LIST_X.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(A.SHEET_HANDLE_TOP.dp))
            Box(
                modifier = Modifier
                    .width(A.SHEET_HANDLE_W.dp)
                    .height(A.SHEET_HANDLE_H.dp)
                    .clip(RoundedCornerShape(A.SHEET_HANDLE_H.dp))
                    .background(GsAdmin.Hairline),
            )
            Spacer(Modifier.height(A.SHEET_TITLE_TOP.dp))
            Text(
                "تأكيد الموافقة",
                color = GsAdmin.Navy,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                style = cairo,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Start,
            )
            Spacer(Modifier.height(A.SHEET_ROW_TOP.dp))
            KeyValue("الموظف", row.employeeName.ifBlank { "موظف" })
            SheetDivider()
            KeyValue("المبلغ", adminAmount(row.amount))
            SheetDivider()
            KeyValue("نوع الطلب", row.detail)
            Spacer(Modifier.height(A.SHEET_ROW_TOP.dp))
            WarningBanner("لو وافقت، هيتخصم ${adminAmount(row.amount)} من الراتب الأساسي مرة واحدة، ومش هينفع تعدّله بعد كده.")
            Spacer(Modifier.height(A.SHEET_ROW_TOP.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(A.BUTTON_H.dp)
                    .clip(RoundedCornerShape(A.BUTTON_RADIUS.dp))
                    .background(GsAdmin.Navy)
                    .clickable { onConfirm() },
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("تأكيد الموافقة", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, style = cairo)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "رجوع",
                color = GsAdmin.Muted,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                style = cairo,
                modifier = Modifier.clickable { onDismiss() }.padding(8.dp),
            )
        }
    }
}

@Composable
private fun SheetDivider() {
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(GsAdmin.Hairline))
}

@Composable
private fun CenterNote(text: String, modifier: Modifier = Modifier.fillMaxSize()) {
    Box(modifier.padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, color = GsAdmin.Muted, fontSize = 13.sp, textAlign = TextAlign.Center, style = cairo)
    }
}

@Composable
private fun CenterProgress(modifier: Modifier = Modifier.fillMaxSize()) {
    Box(modifier, contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = GsAdmin.Navy)
    }
}

// -------------------------------------------------------------------------------------- values

/** Every measurement this screen uses, in dp, taken from the approved approvals renders. */
internal object A {
    const val HEADER_H = 72f
    const val HEADER_END = 20f
    const val TITLE_SIZE = 18.6f
    const val ARROW = 18f
    const val ARROW_GAP = 8f
    const val RULE_W = 24.8f
    const val RULE_H = 2.4f
    const val RULE_TOP = 5.2f
    const val RULE_INSET = 0f
    const val PILL_H = 28f
    const val PILL_START = 16f
    const val PILL_PAD = 10.4f
    const val PILL_TOP = 12.8f

    const val LIST_X = 19.2f
    const val LIST_TOP = 28f
    const val CARD_H = 104f
    const val CARD_RADIUS = 16f
    const val CARD_PAD = 14f
    const val CARD_PAD_V = 10f
    const val ROW1 = 40f
    const val CARD_GAP = 11.2f
    const val TILE = 40f
    const val TILE_RADIUS = 12f
    const val TILE_GAP = 10.4f
    const val TILE_GLYPH = 22f
    const val STATUS_H = 24f
    const val STATUS_PAD = 9.6f

    const val DETAIL_TOP = 4f
    const val WHO_H = 92f
    const val WHO_AVATAR = 40f
    const val AMOUNT_H = 160f
    const val DOT = 8f
    const val DOT_LINE = 16f
    const val BUTTON_TOP = 4f
    const val BUTTON_GAP = 9.6f
    const val BUTTON_H = 52f
    const val BUTTON_RADIUS = 14f
    const val APPROVE_WEIGHT = 1.55f

    const val SHEET_H = 404f
    const val SHEET_RADIUS = 22.4f
    const val SHEET_HANDLE_TOP = 8f
    const val SHEET_HANDLE_W = 40f
    const val SHEET_HANDLE_H = 4f
    const val SHEET_TITLE_TOP = 14f
    const val SHEET_ROW_TOP = 12f
}

/** «مصاريف» for an advance, spelled the way the approvals design spells it. */
internal fun kindLabel(kind: String): String = when (kind) {
    "advance" -> "طلب مصاريف"
    "material_request" -> "طلب خامات"
    else -> kind.ifBlank { "طلب" }
}

/** The amount's digits with no pointless decimals, in Latin digits as the approved home uses them. */
internal fun adminNumber(value: Double?): String {
    if (value == null) return "—"
    return if (value == value.toLong().toDouble()) {
        value.toLong().toString()
    } else {
        String.format(Locale.US, "%.2f", value)
    }
}

/** The amount and its currency, the way a sentence or a list row writes it. */
internal fun adminAmount(value: Double?): String =
    if (value == null) "—" else "${adminNumber(value)} ج.م"

private val arabicMonths = listOf(
    "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
    "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر",
)

/**
 * The server's timestamp as the design writes it: Cairo wall-clock time, a 12-hour clock with ص/م.
 * «15 ديسمبر · 10:42 م» on the list, «15 ديسمبر 2026 · 10:42 م» on the request screen.
 */
internal fun adminStamp(iso: String, withYear: Boolean): String {
    if (iso.isBlank()) return ""
    val at = runCatching {
        OffsetDateTime.parse(iso).atZoneSameInstant(ZoneId.of("Africa/Cairo"))
    }.getOrNull() ?: return ""
    val hour24 = at.hour
    val hour12 = when {
        hour24 == 0 -> 12
        hour24 > 12 -> hour24 - 12
        else -> hour24
    }
    val suffix = if (hour24 < 12) "ص" else "م"
    val minute = String.format(Locale.US, "%02d", at.minute)
    val year = if (withYear) " ${at.year}" else ""
    return "${at.dayOfMonth} ${arabicMonths[at.monthValue - 1]}$year · $hour12:$minute $suffix"
}

/** The sentence for one tap's outcome. «تم» is reserved for the case the server's row confirms. */
internal fun outcomeText(outcome: DecisionOutcome): String = when (outcome) {
    DecisionOutcome.APPLIED -> "تم"
    DecisionOutcome.ALREADY_DECIDED -> "الطلب ده اتقرر من حد تاني"
    DecisionOutcome.NOT_FOUND -> "الطلب مش موجود خلاص"
    DecisionOutcome.REFUSED -> "السيرفر رفض العملية، ما اتغيرش حاجة"
}

internal fun outcomeColor(outcome: DecisionOutcome): Color = when (outcome) {
    DecisionOutcome.APPLIED -> GsAdmin.Success
    DecisionOutcome.ALREADY_DECIDED -> GsAdmin.Warning
    DecisionOutcome.NOT_FOUND -> GsAdmin.Muted
    DecisionOutcome.REFUSED -> GsAdmin.Danger
}
