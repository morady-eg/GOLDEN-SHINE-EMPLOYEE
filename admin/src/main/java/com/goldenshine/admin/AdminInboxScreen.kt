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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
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

/** One row of the notifications inbox, as the admin app reads it today. */
data class InboxRow(
    val id: String,
    val title: String,
    val body: String,
    val createdAt: String,
    val unread: Boolean,
)

/**
 * الإشعارات: newest first, an unread one carries a gold dot, a tap marks it read. A failed read says
 * so instead of drawing an empty list, because an empty inbox and an unreachable server are not the
 * same thing.
 */
@Composable
fun AdminInboxScreen(
    load: suspend () -> List<InboxRow>,
    markRead: suspend (String) -> Unit,
    onBack: () -> Unit,
    unread: Int = 0,
    onAccount: () -> Unit = {},
    onGold: () -> Unit = {},
    onInbox: () -> Unit = {},
    onMore: () -> Unit = {},
) {
    var rows by remember { mutableStateOf<List<InboxRow>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        try {
            rows = load()
        } catch (e: Exception) {
            error = e.message ?: "تعذر تحميل الإشعارات"
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(GsAdmin.Warm)) {
        Column(modifier = Modifier.fillMaxSize()) {
            InboxHeader(count = rows?.count { it.unread } ?: 0, onBack = onBack)
            when {
                error != null -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(error!!, color = GsAdmin.Muted, fontSize = 13.sp, textAlign = TextAlign.Center, style = cairo)
                }
                rows == null -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = GsAdmin.Navy)
                }
                rows!!.isEmpty() -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("مفيش إشعارات", color = GsAdmin.Muted, fontSize = 13.sp, style = cairo)
                }
                else -> LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(start = I.PAGE_X.dp, end = I.PAGE_X.dp, top = 8.dp, bottom = I.PAGE_X.dp),
                    verticalArrangement = Arrangement.spacedBy(I.ROW_GAP.dp),
                ) {
                    items(rows!!, key = { it.id }) { row ->
                        InboxCard(row) {
                            if (row.unread) {
                                scope.launch {
                                    runCatching { markRead(row.id) }
                                    rows = rows?.map { if (it.id == row.id) it.copy(unread = false) else it }
                                }
                            }
                        }
                    }
                }
            }
            AdminBottomBar(unread = unread, onAccount = onAccount, onGold = onGold, onInbox = onInbox, onMore = onMore)
        }
    }
}

@Composable
private fun InboxHeader(count: Int, onBack: () -> Unit) {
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
                Text("الإشعارات", color = GsAdmin.Navy, fontSize = A.TITLE_SIZE.sp, fontWeight = FontWeight.ExtraBold, style = cairo)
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
            Text("$count جديد", color = GsAdmin.Navy, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, style = cairo)
        }
    }
}

@Composable
private fun InboxCard(row: InboxRow, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(I.ROW_RADIUS.dp))
            .background(Color.White)
            .clickable { onClick() }
            .padding(horizontal = I.ROW_PAD.dp, vertical = I.ROW_PAD.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier.padding(top = 5.dp).size(I.DOT.dp).clip(CircleShape)
                .background(if (row.unread) GsAdmin.Gold else Color.Transparent),
        )
        Spacer(Modifier.width(9.dp))
        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
            Text(
                row.title.ifBlank { "إشعار" },
                color = GsAdmin.Navy,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                style = cairo,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (row.body.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    row.body,
                    color = GsAdmin.Muted,
                    fontSize = 11.5.sp,
                    style = cairo,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(adminStamp(row.createdAt, withYear = false), color = GsAdmin.Chevron, fontSize = 10.5.sp, style = cairo)
        }
    }
}

/** The inbox screen's own measurements, in dp. */
internal object I {
    const val PAGE_X = 19.2f
    const val ROW_GAP = 6.4f
    const val ROW_RADIUS = 14f
    const val ROW_PAD = 12f
    const val DOT = 8f
}
