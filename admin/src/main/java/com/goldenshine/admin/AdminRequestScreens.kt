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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Inventory2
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/**
 * طلبات الخامات and إبلاغ عن ماكينة معطلة: the two request types that still reach the admin app
 * from the technician app. One list, one request on its own screen, and the two decisions the
 * server already accepts (`mat_step` and `mrep_decide`).
 */
@Composable
fun AdminRequestsScreen(
    title: String,
    isMaterials: Boolean,
    load: suspend () -> List<RequestRow>,
    decide: suspend (String, Boolean, String) -> Unit,
    onBack: () -> Unit,
    unread: Int = 0,
    onAccount: () -> Unit = {},
    onGold: () -> Unit = {},
    onInbox: () -> Unit = {},
    onMore: () -> Unit = {},
) {
    var rows by remember { mutableStateOf<List<RequestRow>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var openId by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    var reasonFor by remember { mutableStateOf<String?>(null) }
    var reasonText by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        try {
            rows = load()
        } catch (e: Exception) {
            error = e.message ?: "تعذر تحميل الطلبات"
        }
    }

    fun settle(id: String, approve: Boolean, reason: String) {
        busy = true
        scope.launch {
            val result = runCatching { decide(id, approve, reason) }
            busy = false
            if (result.isSuccess) {
                note = if (approve) "تم" else "تم الرفض"
                rows = rows?.map {
                    if (it.id == id) it.copy(status = if (approve) "approved" else "rejected") else it
                }
            } else {
                note = "السيرفر رفض العملية، ما اتغيرش حاجة"
            }
        }
    }

    val list = rows
    val open = list?.firstOrNull { it.id == openId }

    Box(modifier = Modifier.fillMaxSize().background(GsAdmin.Warm)) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (open == null) {
                RequestsHeader(title, list?.count { it.pending } ?: 0, onBack)
                when {
                    error != null -> Centre(error!!, Modifier.weight(1f))
                    list == null -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = GsAdmin.Navy)
                    }
                    list.isEmpty() -> Centre("مفيش طلبات دلوقتي", Modifier.weight(1f))
                    else -> LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(start = Q.PAGE_X.dp, end = Q.PAGE_X.dp, top = 8.dp, bottom = Q.PAGE_X.dp),
                        verticalArrangement = Arrangement.spacedBy(Q.ROW_GAP.dp),
                    ) {
                        items(list, key = { it.id }) { row ->
                            RequestCard(row, isMaterials) { openId = row.id; note = null }
                        }
                    }
                }
            } else {
                RequestDetail(
                    row = open,
                    isMaterials = isMaterials,
                    busy = busy,
                    note = note,
                    onBack = { openId = null; note = null },
                    onApprove = { settle(open.id, true, "") },
                    onReject = {
                        if (isMaterials) {
                            settle(open.id, false, "")
                        } else {
                            reasonText = ""
                            reasonFor = open.id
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
        val askFor = reasonFor
        if (askFor != null) {
            ReasonSheet(
                value = reasonText,
                onValue = { reasonText = it },
                onCancel = { reasonFor = null },
                onConfirm = {
                    reasonFor = null
                    settle(askFor, false, reasonText)
                },
            )
        }
    }
}

/** The reason a broken-machine report is rejected with: the server refuses a rejection without one. */
@Composable
private fun ReasonSheet(
    value: String,
    onValue: (String) -> Unit,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize().background(Color(0x66101B2B)).clickable { onCancel() })
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 22.4.dp, topEnd = 22.4.dp))
                .background(Color.White)
                .padding(horizontal = Q.PAGE_X.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            Text("سبب الرفض", color = GsAdmin.Navy, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, style = cairo)
            Spacer(Modifier.height(4.dp))
            Text("السيرفر بيرفض البلاغ من غير سبب، فاكتب السبب الأول.", color = GsAdmin.Muted, fontSize = 11.5.sp, style = cairo)
            Spacer(Modifier.height(10.dp))
            androidx.compose.material3.OutlinedTextField(
                value = value,
                onValueChange = onValue,
                modifier = Modifier.fillMaxWidth(),
                textStyle = cairo.copy(fontSize = 13.sp, color = GsAdmin.Navy),
                placeholder = { Text("مثال: الماكينة اتصرفت خلاص", color = GsAdmin.Chevron, fontSize = 12.sp, style = cairo) },
                shape = RoundedCornerShape(14.dp),
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(Q.BUTTON_GAP.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(Q.BUTTON_H.dp)
                        .clip(RoundedCornerShape(Q.BUTTON_RADIUS.dp))
                        .background(Color.White)
                        .border(1.dp, GsAdmin.RejectLine, RoundedCornerShape(Q.BUTTON_RADIUS.dp))
                        .clickable { onCancel() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("رجوع", color = GsAdmin.Muted, fontSize = 14.sp, fontWeight = FontWeight.Bold, style = cairo)
                }
                Box(
                    modifier = Modifier
                        .weight(1.4f)
                        .height(Q.BUTTON_H.dp)
                        .clip(RoundedCornerShape(Q.BUTTON_RADIUS.dp))
                        .background(if (value.trim().length >= 2) GsAdmin.Navy else GsAdmin.Disabled)
                        .clickable(enabled = value.trim().length >= 2) { onConfirm() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("تأكيد الرفض", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, style = cairo)
                }
            }
        }
    }
}

@Composable
private fun RequestsHeader(title: String, waiting: Int, onBack: () -> Unit) {
    Box(modifier = Modifier.fillMaxWidth().height(A.HEADER_H.dp)) {
        Column(
            modifier = Modifier.align(Alignment.CenterStart).padding(start = A.HEADER_END.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { onBack() }) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "رجوع",
                    tint = GsAdmin.Navy,
                    modifier = Modifier.size(A.ARROW.dp),
                )
                Spacer(Modifier.width(A.ARROW_GAP.dp))
                Text(title, color = GsAdmin.Navy, fontSize = A.TITLE_SIZE.sp, fontWeight = FontWeight.ExtraBold, style = cairo)
            }
            Spacer(Modifier.height(A.RULE_TOP.dp))
            Box(modifier = Modifier.width(A.RULE_W.dp).height(A.RULE_H.dp).background(GsAdmin.Gold, RoundedCornerShape(A.RULE_H.dp)))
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
            Text("$waiting بانتظار", color = GsAdmin.Navy, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, style = cairo)
        }
    }
}

@Composable
private fun RequestCard(row: RequestRow, isMaterials: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Q.ROW_RADIUS.dp))
            .background(Color.White)
            .clickable { onClick() }
            .padding(horizontal = Q.ROW_PAD.dp, vertical = Q.ROW_PAD.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp))
                .background(if (isMaterials) GsAdmin.GoldTile else GsAdmin.IconBox),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (isMaterials) Icons.Filled.Inventory2 else Icons.Filled.Build,
                contentDescription = null,
                tint = if (isMaterials) GsAdmin.GoldGlyph else GsAdmin.Chevron,
                modifier = Modifier.size(19.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    row.employeeName.ifBlank { "موظف" },
                    color = GsAdmin.Navy,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    style = cairo,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                StatusPill(row.status)
            }
            if (row.siteName.isNotBlank()) {
                Text(row.siteName, color = GsAdmin.Muted, fontSize = 11.sp, style = cairo, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (row.detail.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    row.detail,
                    color = GsAdmin.Muted,
                    fontSize = 11.5.sp,
                    style = cairo,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(adminStamp(row.createdAt, withYear = false), color = GsAdmin.Chevron, fontSize = 10.5.sp, style = cairo)
        }
    }
}

@Composable
private fun RequestDetail(
    row: RequestRow,
    isMaterials: Boolean,
    busy: Boolean,
    note: String?,
    onBack: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        RequestsHeader(if (isMaterials) "طلب خامات" else "إبلاغ عن ماكينة", 0, onBack)
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = Q.PAGE_X.dp),
            verticalArrangement = Arrangement.spacedBy(Q.CARD_GAP.dp),
        ) {
            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(Q.CARD_RADIUS.dp)).background(Color.White).padding(Q.CARD_PAD.dp),
            ) {
                Text("مقدم الطلب", color = GsAdmin.Muted, fontSize = 11.sp, style = cairo)
                Spacer(Modifier.height(4.dp))
                Text(
                    row.employeeName.ifBlank { "موظف" },
                    color = GsAdmin.Navy,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    style = cairo,
                )
                if (row.siteName.isNotBlank()) {
                    Text(row.siteName, color = GsAdmin.Muted, fontSize = 11.5.sp, style = cairo)
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(Q.CARD_RADIUS.dp)).background(Color.White).padding(Q.CARD_PAD.dp),
            ) {
                Text(if (isMaterials) "الأصناف المطلوبة" else "العطل", color = GsAdmin.Muted, fontSize = 11.sp, style = cairo)
                Spacer(Modifier.height(6.dp))
                Text(
                    row.detail.ifBlank { "—" },
                    color = GsAdmin.Navy,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    style = cairo,
                )
                if (row.quantity.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(row.quantity, color = GsAdmin.Muted, fontSize = 12.sp, style = cairo)
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("تاريخ الطلب", color = GsAdmin.Muted, fontSize = 12.sp, style = cairo, modifier = Modifier.weight(1f))
                    Text(adminStamp(row.createdAt, withYear = true), color = GsAdmin.Navy, fontSize = 12.sp, fontWeight = FontWeight.Bold, style = cairo)
                }
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("الحالة", color = GsAdmin.Muted, fontSize = 12.sp, style = cairo, modifier = Modifier.weight(1f))
                    StatusPill(row.status)
                }
            }
            if (note != null) {
                Text(note, color = GsAdmin.Navy, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, style = cairo)
            }
            if (row.pending) {
                Row(horizontalArrangement = Arrangement.spacedBy(Q.BUTTON_GAP.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(Q.BUTTON_H.dp)
                            .clip(RoundedCornerShape(Q.BUTTON_RADIUS.dp))
                            .background(Color.White)
                            .border(1.dp, GsAdmin.RejectLine, RoundedCornerShape(Q.BUTTON_RADIUS.dp))
                            .clickable(enabled = !busy) { onReject() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("رفض", color = GsAdmin.RejectInk, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, style = cairo)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1.55f)
                            .height(Q.BUTTON_H.dp)
                            .clip(RoundedCornerShape(Q.BUTTON_RADIUS.dp))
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
}

@Composable
private fun StatusPill(status: String) {
    val (label, bg, ink) = when (status) {
        "approved", "delivered", "received" -> Triple("معتمد", GsAdmin.TintTeal, GsAdmin.TealInk)
        "rejected" -> Triple("مرفوض", GsAdmin.RejectLine, GsAdmin.RejectInk)
        else -> Triple("بانتظار", GsAdmin.GoldPill, GsAdmin.GoldInk)
    }
    Box(
        modifier = Modifier.height(22.dp).clip(RoundedCornerShape(22.dp)).background(bg).padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = ink, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, style = cairo)
    }
}

@Composable
private fun Centre(text: String, modifier: Modifier) {
    Box(modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, color = GsAdmin.Muted, fontSize = 13.sp, textAlign = TextAlign.Center, style = cairo)
    }
}

/** The two request screens' own measurements, in dp. */
internal object Q {
    const val PAGE_X = 19.2f
    const val ROW_GAP = 6.4f
    const val ROW_RADIUS = 14f
    const val ROW_PAD = 12f
    const val CARD_RADIUS = 16f
    const val CARD_PAD = 14f
    const val CARD_GAP = 11.2f
    const val BUTTON_H = 50f
    const val BUTTON_GAP = 9.6f
    const val BUTTON_RADIUS = 14f
}
