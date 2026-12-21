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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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

/**
 * الحضور: who is in today and who is not, with each person's site and shift and today's date on top.
 * Reading only; nothing is registered from here.
 *
 * The day is the Cairo day, the same one the server stamps the attendance rows with.
 */
@Composable
fun AdminAttendanceScreen(
    load: suspend () -> AttendanceToday,
    onBack: () -> Unit,
    unread: Int = 0,
    onAccount: () -> Unit = {},
    onGold: () -> Unit = {},
    onInbox: () -> Unit = {},
    onMore: () -> Unit = {},
) {
    var data by remember { mutableStateOf<AttendanceToday?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var filter by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        try {
            data = load()
        } catch (e: Exception) {
            loadError = e.message ?: "تعذر تحميل الحضور"
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(GsAdmin.Warm)) {
        Column(modifier = Modifier.fillMaxSize()) {
            AttendanceHeader(onBack = onBack, count = data?.let { if (it.total > 0) it.total else it.present.size + it.absent.size } ?: 0)
            when {
                loadError != null -> Note(loadError!!, Modifier.weight(1f))
                data == null -> Progress(Modifier.weight(1f))
                else -> {
                    val day = data!!
                    Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = T.PAGE_X.dp, vertical = T.DATE_TOP.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "النهارده · ${adminStampDay(day.day)}",
                                color = GsAdmin.Muted,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                style = cairo,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                "آخر تحديث عند فتح الشاشة",
                                color = GsAdmin.Chevron,
                                fontSize = 10.5.sp,
                                style = cairo,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = T.PAGE_X.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.4.dp),
                        ) {
                            listOf("الكل", "حاضر", "لسه ما سجلش").forEachIndexed { index, label ->
                                val on = filter == index
                                Box(
                                    modifier = Modifier
                                        .height(T.PILL_H.dp + 6.dp)
                                        .clip(RoundedCornerShape(T.PILL_H.dp))
                                        .background(if (on) GsAdmin.Navy else Color.White)
                                        .border(1.dp, if (on) GsAdmin.Navy else GsAdmin.Hairline, RoundedCornerShape(T.PILL_H.dp))
                                        .clickable { filter = index }
                                        .padding(horizontal = 11.2.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        label,
                                        color = if (on) Color.White else GsAdmin.Muted,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        style = cairo,
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = T.PAGE_X.dp),
                            horizontalArrangement = Arrangement.spacedBy(T.COUNTER_GAP.dp),
                        ) {
                            Counter(
                                label = "حاضر",
                                value = day.present.size,
                                tint = GsAdmin.TintTeal,
                                ink = GsAdmin.TealInk,
                                modifier = Modifier.weight(1f),
                            )
                            Counter(
                                label = "لسه ما سجلش",
                                value = day.absent.size,
                                tint = GsAdmin.GoldPill,
                                ink = GsAdmin.GoldInk,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = T.PAGE_X.dp,
                                end = T.PAGE_X.dp,
                                top = T.LIST_TOP.dp,
                                bottom = T.PAGE_X.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(T.ROW_GAP.dp),
                        ) {
                            if (filter != 2 && day.present.isNotEmpty()) {
                                item { GroupLabel("حاضر") }
                                items(day.present, key = { "p-${it.id}" }) { person ->
                                    PersonRow(person, present = true)
                                }
                            }
                            if (filter != 1 && day.absent.isNotEmpty()) {
                                item { GroupLabel("لسه ما سجلش") }
                                items(day.absent, key = { "a-${it.id}" }) { person ->
                                    PersonRow(person, present = false)
                                }
                            }
                        }
                    }
                }
            }
            AdminBottomBar(
                unread = unread,
                onAccount = onAccount,
                onGold = onGold,
                onInbox = onInbox,
                onMore = onMore,
            )
        }
    }
}

@Composable
private fun AttendanceHeader(onBack: () -> Unit, count: Int) {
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
                Text("الحضور", color = GsAdmin.Navy, fontSize = A.TITLE_SIZE.sp, fontWeight = FontWeight.ExtraBold, style = cairo)
            }
            Spacer(Modifier.height(A.RULE_TOP.dp))
            Box(
                modifier = Modifier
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
            Text("$count موظف", color = GsAdmin.Navy, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, style = cairo)
        }
    }
}

@Composable
private fun Counter(label: String, value: Int, tint: Color, ink: Color, modifier: Modifier) {
    Row(
        modifier = modifier
            .height(T.COUNTER_H.dp)
            .clip(RoundedCornerShape(T.COUNTER_RADIUS.dp))
            .background(Color.White)
            .padding(horizontal = T.COUNTER_PAD.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(T.COUNTER_DOT.dp).clip(RoundedCornerShape(T.COUNTER_DOT_R.dp)).background(tint),
            contentAlignment = Alignment.Center,
        ) {
            Text("$value", color = ink, fontSize = 15.sp, fontWeight = FontWeight.Black, style = cairo)
        }
        Spacer(Modifier.width(8.dp))
        Text(label, color = GsAdmin.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, style = cairo)
    }
}

@Composable
private fun GroupLabel(text: String) {
    Text(
        text,
        color = GsAdmin.Muted,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Bold,
        style = cairo,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp),
        textAlign = TextAlign.Start,
    )
}

@Composable
private fun PersonRow(person: AttendancePerson, present: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(T.ROW_H.dp)
            .clip(RoundedCornerShape(T.ROW_RADIUS.dp))
            .background(Color.White)
            .padding(horizontal = T.ROW_PAD.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(T.ICON.dp)
                .clip(RoundedCornerShape(T.ICON_RADIUS.dp))
                .background(if (present) GsAdmin.TintTeal else GsAdmin.IconBox),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (present) Icons.Filled.CheckCircle else Icons.Filled.Schedule,
                contentDescription = null,
                tint = if (present) GsAdmin.TealInk else GsAdmin.Chevron,
                modifier = Modifier.size(T.ICON_GLYPH.dp),
            )
        }
        Spacer(Modifier.width(T.ICON_GAP.dp))
        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
            Text(
                person.name.ifBlank { "موظف" },
                color = GsAdmin.Navy,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                style = cairo,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val sub = listOf(person.siteName, person.shift).filter { it.isNotBlank() }.joinToString(" · ")
            if (sub.isNotBlank()) {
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
        Spacer(Modifier.width(8.dp))
        if (present) {
            Text(
                adminClock(person.atIso),
                color = GsAdmin.TealInk,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                style = cairo,
                maxLines = 1,
                softWrap = false,
            )
        } else {
            Box(
                modifier = Modifier
                    .height(T.PILL_H.dp)
                    .clip(RoundedCornerShape(T.PILL_H.dp))
                    .background(GsAdmin.GoldPill)
                    .padding(horizontal = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("لسه", color = GsAdmin.GoldInk, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, style = cairo)
            }
        }
    }
}

@Composable
private fun Note(text: String, modifier: Modifier) {
    Box(modifier.padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, color = GsAdmin.Muted, fontSize = 13.sp, textAlign = TextAlign.Center, style = cairo)
    }
}

@Composable
private fun Progress(modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) { CircularProgressIndicator(color = GsAdmin.Navy) }
}

/** The attendance screen's own measurements, in dp. */
internal object T {
    const val PAGE_X = 19.2f
    const val DATE_TOP = 6f
    const val COUNTER_H = 56f
    const val COUNTER_GAP = 9.6f
    const val COUNTER_RADIUS = 16f
    const val COUNTER_PAD = 12f
    const val COUNTER_DOT = 32f
    const val COUNTER_DOT_R = 10f
    const val LIST_TOP = 10f
    const val ROW_H = 60f
    const val ROW_GAP = 6.4f
    const val ROW_RADIUS = 14f
    const val ROW_PAD = 12f
    const val ICON = 34f
    const val ICON_RADIUS = 10f
    const val ICON_GLYPH = 18f
    const val ICON_GAP = 10f
    const val PILL_H = 22f
}

/** «15 ديسمبر 2026» from a `yyyy-MM-dd` day, the way the rest of the app writes a date. */
internal fun adminStampDay(day: String): String {
    val parts = day.split("-")
    if (parts.size != 3) return day
    val month = parts[1].toIntOrNull() ?: return day
    val number = parts[2].toIntOrNull() ?: return day
    val names = listOf(
        "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
        "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر",
    )
    if (month !in 1..12) return day
    return "$number ${names[month - 1]} ${parts[0]}"
}

/** «9:15 ص» from a server timestamp, Cairo time. */
internal fun adminClock(iso: String): String {
    if (iso.isBlank()) return ""
    val at = runCatching {
        java.time.OffsetDateTime.parse(iso).atZoneSameInstant(java.time.ZoneId.of("Africa/Cairo"))
    }.getOrNull() ?: return ""
    val h = at.hour
    val h12 = when {
        h == 0 -> 12
        h > 12 -> h - 12
        else -> h
    }
    val suffix = if (h < 12) "ص" else "م"
    return "$h12:${String.format(java.util.Locale.US, "%02d", at.minute)} $suffix"
}
