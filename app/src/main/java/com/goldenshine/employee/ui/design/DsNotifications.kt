package com.goldenshine.employee.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldenshine.employee.core.GsClock
import com.goldenshine.employee.data.AppState
import com.goldenshine.employee.domain.InboxRow
import com.goldenshine.employee.domain.ReadKey
import com.goldenshine.employee.ui.theme.CairoFamily
import java.time.Duration
import java.time.LocalDate

/** Where a notice leads when it is tapped. A message has no screen of its own, so it opens in place. */
enum class NoticeTarget { LEAVES, EXPENSES, LOG, HOME, PAYSLIP, PROFILE, MESSAGE }

/**
 * The screen a notice belongs to, read from its `kind` token only — never from its title, which the
 * admin can reword. A kind the app does not know opens the notice itself.
 */
fun noticeTarget(row: InboxRow): NoticeTarget {
    val k = row.kind.lowercase()
    return when {
        // 17 Dec 2026: the kinds the server writes today, each to its own screen.
        k.startsWith("weekly") -> NoticeTarget.LEAVES
        // 18 Dec 2026, build 152: `advance_auto_received` is the server's own receipt after 30 hours.
        // It is an expense notice, and the expense screen is where the request it talks about lives —
        // so it is read before the generic `auto_received` rule, which sends attendance rows to السجل.
        k.contains("advance_auto") -> NoticeTarget.EXPENSES
        k.contains("auto_received") || k.contains("deduct") -> NoticeTarget.LOG
        k.contains("leave") || k.contains("vacation") || k.contains("dayoff") -> NoticeTarget.LEAVES
        k.contains("expense") || k.contains("advance") || k.contains("reject") || k.contains("refus") -> NoticeTarget.EXPENSES
        k.contains("payslip") || k.contains("salary") -> NoticeTarget.PAYSLIP
        k.contains("place") || k.contains("site") -> NoticeTarget.PROFILE
        k.contains("shift") || k.contains("reminder") -> NoticeTarget.HOME
        k.contains("approve") -> NoticeTarget.LEAVES
        k.contains("message") || k.contains("mail") || k.contains("note") -> NoticeTarget.MESSAGE
        else -> NoticeTarget.MESSAGE
    }
}

/**
 * الإشعارات — the approved design of 20 Dec 2026: the green «علّم الكل كمقروء» pill on one side of the
 * header and the menu on the other, the screen's name under them, then the notices grouped by day
 * («النهارده» / «أمس» / the date). An unread notice sits on the light brand green with a dot; a read one
 * is plain white. His rule: a notice leaves the list the moment he opens it.
 */
@Composable
fun DsNotificationsScreen(
    state: AppState,
    unread: Int,
    onBell: () -> Unit,
    onMenu: () -> Unit,
    onBack: () -> Unit,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onLoadLocalRejections: suspend () -> Unit,
    onOpen: (NoticeTarget) -> Unit = {},
    initialOpen: String? = null,
) {
    androidx.compose.runtime.LaunchedEffect(Unit) { onLoadLocalRejections() }
    val open =
        androidx.compose.runtime.remember {
            androidx.compose.runtime.mutableStateOf<InboxRow?>(state.inbox.firstOrNull { it.id == initialOpen })
        }

    // 20 Dec 2026, his rule: as soon as a notice is opened it leaves the list, so only the unread stay.
    val shown = state.inbox.filter { it.readAt == null }
    val groups = groupByDay(shown)

    Column(modifier = Modifier.fillMaxSize().background(D.page)) {
        Column(modifier = Modifier.fillMaxWidth().background(D.appBar)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // A right-to-left row: the menu sits on the right, the pill on the left.
                Box(
                    modifier = Modifier.size(40.dp).clip(CircleShape).clickable { onMenu() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Menu,
                        contentDescription = "القائمة",
                        tint = D.ink,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                MarkAllPill(enabled = state.unreadCount > 0) { onMarkAllRead() }
            }
            Text(
                text = "الإشعارات",
                color = D.ink,
                fontFamily = CairoFamily,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 14.dp),
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(D.line.copy(alpha = 0.10f)))

        if (shown.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyNotices()
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (state.readFailed(ReadKey.PushToken)) {
                    item {
                        Text(
                            text = "مش قادر أسجّل إشعارات الجهاز — جرّب تاني",
                            color = D.amberInk,
                            fontFamily = CairoFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
                groups.forEach { (label, rows) ->
                    item(key = "head-$label") {
                        Spacer(Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = label,
                                color = D.muted,
                                fontFamily = CairoFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Spacer(Modifier.width(10.dp))
                            Box(Modifier.weight(1f).height(1.dp).background(D.line.copy(alpha = 0.10f)))
                        }
                    }
                    items(rows.size, key = { rows[it].id }) { i ->
                        val row = rows[i]
                        NoticeRow(row) {
                            onMarkRead(row.id)
                            // A message has no screen of its own, so it opens here; everything else
                            // goes to the screen it belongs to.
                            if (noticeTarget(row) == NoticeTarget.MESSAGE) open.value = row else onOpen(noticeTarget(row))
                        }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
    open.value?.let { row -> NoticeDetail(row) { open.value = null } }
}

/** The design's green action in the header; grey and dead when there is nothing unread. */
@Composable
private fun MarkAllPill(
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val ink = if (enabled) D.deepGreen else D.muted
    Row(
        modifier =
            Modifier
                .clip(RoundedCornerShape(50))
                .background(if (enabled) D.okBg else D.pill)
                .then(if (enabled) Modifier.clickable { onClick() } else Modifier)
                .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "علّم الكل كمقروء",
            color = ink,
            fontFamily = CairoFamily,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.width(6.dp))
        Icon(
            imageVector = Icons.Filled.DoneAll,
            contentDescription = null,
            tint = ink,
            modifier = Modifier.size(16.dp),
        )
    }
}

/** «مفيش إشعارات لحد دلوقتي» in the light brand-green box. */
@Composable
private fun EmptyNotices() {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(D.okBg)
                .padding(vertical = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Outlined.NotificationsNone,
            contentDescription = null,
            tint = D.deepGreen,
            modifier = Modifier.size(44.dp),
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = "مفيش إشعارات لحد دلوقتي",
            color = D.deepGreen,
            fontFamily = CairoFamily,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun NoticeDetail(
    row: InboxRow,
    onClose: () -> Unit,
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onClose,
        containerColor = D.card,
        title = {
            Text(row.title, color = D.ink, fontFamily = CairoFamily, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        },
        text = {
            Column {
                Text(row.body, color = D.ink, fontFamily = CairoFamily, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Text(ago(row.createdAt), color = D.muted, fontFamily = CairoFamily, fontSize = 11.sp)
            }
        },
        confirmButton = {
            Text(
                text = "تمام",
                color = D.purpleDeep,
                fontFamily = CairoFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { onClose() }.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        },
    )
}

@Composable
private fun NoticeRow(
    row: InboxRow,
    onClick: () -> Unit,
) {
    val (icon, tint, bg) = noticeLook(row.kind)
    val unread = row.unread
    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (unread) D.okBg else D.card)
                    .clickable { onClick() }
                    .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Right-to-left: the words sit on the right, the icon tile on the left.
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = row.title,
                    color = D.ink,
                    fontFamily = CairoFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (row.body.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = row.body,
                        color = D.muted,
                        fontFamily = CairoFamily,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Start,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = clockOf(row.createdAt),
                    color = D.muted,
                    fontFamily = CairoFamily,
                    fontSize = 10.5.sp,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.width(12.dp))
            Box(
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(bg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            }
        }
        if (unread) {
            Box(
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(9.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(D.green),
            )
        }
    }
}

/** The icon each kind of notice wears. Unknown kinds get the bell rather than nothing. */
@Composable
private fun noticeLook(kind: String): Triple<ImageVector, Color, Color> {
    val k = kind.lowercase()
    return when {
        k.contains("expense") || k.contains("advance") || k.contains("pay") -> Triple(Icons.Outlined.Payments, D.amberInk, D.tileAmber)
        // 20 Dec 2026 — السيرفر بيكتب أنواع عربية كمان.
        k.contains("reject") || k.contains("refus") || k.contains("رفض") || k.contains("مرفوض") ->
            Triple(Icons.Filled.Close, D.redInk, D.tileRed)
        k.contains("penal") || k.contains("deduct") || k.contains("late") ||
            k.contains("جزاء") || k.contains("خصم") || k.contains("تأخير") ->
            Triple(Icons.Filled.Warning, D.redInk, D.tileRed)
        k.contains("approve") || k.contains("معتمد") || k.contains("موافقة") ->
            Triple(Icons.Filled.Check, D.okInk, D.tileGreen)
        k.contains("leave") || k.contains("vacation") || k.contains("dayoff") || k.contains("weekly") ->
            Triple(Icons.Outlined.Event, D.blueInk, D.tileBlue)
        k.contains("reminder") || k.contains("shift") || k.contains("attend") ->
            Triple(Icons.Outlined.Schedule, D.deepGreen, D.tileGreen)
        k.contains("message") || k.contains("mail") || k.contains("note") ->
            Triple(Icons.Outlined.ChatBubbleOutline, D.deepGreen, D.tileGreen)
        k.contains("payslip") || k.contains("salary") -> Triple(Icons.Outlined.Description, D.amberInk, D.tileAmber)
        k.contains("site") || k.contains("place") -> Triple(Icons.Outlined.Place, D.deepGreen, D.tileGreen)
        k.contains("announce") || k.contains("admin") -> Triple(Icons.Outlined.Campaign, D.muted, D.pill)
        else -> Triple(Icons.Outlined.NotificationsNone, D.deepGreen, D.tileGreen)
    }
}

/** One section per day: «النهارده», «أمس», then the notice's own date. */
private fun groupByDay(rows: List<InboxRow>): List<Pair<String, List<InboxRow>>> {
    val today = GsClock.now().toLocalDate()
    val out = LinkedHashMap<String, MutableList<InboxRow>>()
    rows.forEach { row ->
        val d = GsClock.toLocalDateTime(row.createdAt)?.toLocalDate()
        val label =
            when {
                d == null -> "أقدم"
                d == today -> "النهارده"
                d == today.minusDays(1) -> "أمس"
                else -> dayLabel(d)
            }
        out.getOrPut(label) { mutableListOf() }.add(row)
    }
    return out.map { (k, v) -> k to v.toList() }
}

private fun dayLabel(d: LocalDate): String {
    val months =
        listOf("يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر")
    return "${d.dayOfMonth} ${months[d.monthValue - 1]}"
}

/** The clock the design prints under a notice: «٨:١٢ ص». */
private fun clockOf(createdAt: String): String {
    val at = GsClock.toLocalDateTime(createdAt) ?: return ""
    val h = at.hour
    val h12 = if (h % 12 == 0) 12 else h % 12
    val m = at.minute.toString().padStart(2, '0')
    return "$h12:$m ${if (h < 12) "ص" else "م"}"
}

/** "منذ 5 دقائق" / "امبارح 3:04 م" / "15 ديسمبر": the design's own relative times. */
private fun ago(createdAt: String): String {
    val at = GsClock.toLocalDateTime(createdAt) ?: return createdAt
    val now = GsClock.now()
    val minutes = Duration.between(at, now).toMinutes()
    return when {
        minutes in 0..1 -> "الآن"
        minutes in 2..59 -> "منذ $minutes دقيقة"
        minutes in 60..1439 -> "منذ ${minutes / 60} ساعة"
        minutes in 1440..2879 -> "امبارح"
        else -> dayLabel(at.toLocalDate())
    }
}
