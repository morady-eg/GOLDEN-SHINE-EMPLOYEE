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
import androidx.compose.material.icons.filled.Person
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

/** The role labels the server's seven roles are shown with. */
internal fun adminRoleLabel(key: String): String = when (key) {
    "general_manager" -> "المدير العام"
    "deputy_accounts" -> "نائب المدير ومدير الحسابات"
    "ops_manager" -> "مدير التشغيل"
    "general_supervisor" -> "المشرف العام"
    "supervisor" -> "مشرف"
    "storekeeper" -> "أمين المخزن"
    "technician" -> "فني"
    else -> key.ifBlank { "—" }
}

/**
 * الموظفون: everyone on file, filtered by role, opening each person's file.
 * Reading only; nothing is created or changed from this screen.
 */
@Composable
fun AdminEmployeesScreen(
    load: suspend (offset: Int, limit: Int) -> EmployeePage,
    onOpen: (EmployeeRow) -> Unit,
    onBack: () -> Unit,
    unread: Int = 0,
    onAccount: () -> Unit = {},
    onGold: () -> Unit = {},
    onInbox: () -> Unit = {},
    onMore: () -> Unit = {},
) {
    var rows by remember { mutableStateOf<List<EmployeeRow>?>(null) }
    var total by remember { mutableStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var filter by remember { mutableStateOf(0) }
    var loadingMore by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        try {
            val first = load(0, E.PAGE)
            rows = first.rows
            total = first.total
        } catch (e: Exception) {
            error = e.message ?: "تعذر تحميل الموظفين"
        }
    }

    val all = rows.orEmpty()
    val filters = listOf("الكل", "الفنيين", "المشرفين")
    val shown = when (filter) {
        1 -> all.filter { it.roleKey == "technician" }
        2 -> all.filter { it.roleKey == "supervisor" || it.roleKey == "general_supervisor" }
        else -> all
    }

    Box(modifier = Modifier.fillMaxSize().background(GsAdmin.Warm)) {
        Column(modifier = Modifier.fillMaxSize()) {
            EmployeesHeader(count = total, onBack = onBack)
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = E.PAGE_X.dp, vertical = E.CHIPS_TOP.dp),
                horizontalArrangement = Arrangement.spacedBy(6.4.dp),
            ) {
                filters.forEachIndexed { index, label ->
                    val on = filter == index
                    Box(
                        modifier = Modifier
                            .height(E.CHIP_H.dp)
                            .clip(RoundedCornerShape(E.CHIP_H.dp))
                            .background(if (on) GsAdmin.Navy else Color.White)
                            .border(1.dp, if (on) GsAdmin.Navy else GsAdmin.Hairline, RoundedCornerShape(E.CHIP_H.dp))
                            .clickable { filter = index }
                            .padding(horizontal = E.CHIP_PAD.dp),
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
            when {
                error != null -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(error!!, color = GsAdmin.Muted, fontSize = 13.sp, textAlign = TextAlign.Center, style = cairo)
                }
                rows == null -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = GsAdmin.Navy)
                }
                else -> LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(start = E.PAGE_X.dp, end = E.PAGE_X.dp, top = 4.dp, bottom = E.PAGE_X.dp),
                    verticalArrangement = Arrangement.spacedBy(E.ROW_GAP.dp),
                ) {
                    if (shown.isEmpty()) {
                        item {
                            Text(
                                "مفيش موظفين",
                                color = GsAdmin.Muted,
                                fontSize = 13.sp,
                                style = cairo,
                                modifier = Modifier.fillMaxWidth().padding(top = 40.dp),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    items(shown, key = { it.id }) { person ->
                        EmployeeListRow(person) { onOpen(person) }
                    }
                    if (rows!!.size < total) {
                        item {
                            LaunchedEffect(rows!!.size) {
                                if (!loadingMore) {
                                    loadingMore = true
                                    runCatching { load(rows!!.size, E.PAGE) }.onSuccess { page ->
                                        rows = rows!! + page.rows
                                        total = page.total
                                    }
                                    loadingMore = false
                                }
                            }
                            Box(Modifier.fillMaxWidth().height(56.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = GsAdmin.Navy, modifier = Modifier.size(22.dp))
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
private fun EmployeesHeader(count: Int, onBack: () -> Unit) {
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
                Text("الموظفون", color = GsAdmin.Navy, fontSize = A.TITLE_SIZE.sp, fontWeight = FontWeight.ExtraBold, style = cairo)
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
            Text("$count موظف", color = GsAdmin.Navy, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, style = cairo)
        }
    }
}

@Composable
private fun EmployeeListRow(person: EmployeeRow, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(E.ROW_H.dp)
            .clip(RoundedCornerShape(E.ROW_RADIUS.dp))
            .background(Color.White)
            .clickable { onClick() }
            .padding(horizontal = E.ROW_PAD.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(E.AVATAR.dp).clip(CircleShape).background(GsAdmin.IconBox),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                adminInitials(person.name),
                color = GsAdmin.Navy,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                style = cairo,
            )
        }
        Spacer(Modifier.width(E.AVATAR_GAP.dp))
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
            val sub = listOf(person.jobTitle, person.siteName).filter { it.isNotBlank() }.joinToString(" · ")
            if (sub.isNotBlank()) {
                Text(sub, color = GsAdmin.Muted, fontSize = 11.sp, style = cairo, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .height(E.PILL_H.dp)
                .clip(RoundedCornerShape(E.PILL_H.dp))
                .background(if (person.roleKey == "technician") GsAdmin.TintTeal else GsAdmin.GoldPill)
                .padding(horizontal = 9.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                person.roleLabel,
                color = if (person.roleKey == "technician") GsAdmin.TealInk else GsAdmin.GoldInk,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                style = cairo,
            )
        }
    }
}

/**
 * ملف الموظف: one person's record as the office keeps it, and his attendance days this month.
 * Reading only for now.
 */
@Composable
fun AdminEmployeeFileScreen(
    person: EmployeeRow,
    onBack: () -> Unit,
    unread: Int = 0,
    onAccount: () -> Unit = {},
    onGold: () -> Unit = {},
    onInbox: () -> Unit = {},
    onMore: () -> Unit = {},
) {
    Box(modifier = Modifier.fillMaxSize().background(GsAdmin.Warm)) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxWidth().height(A.HEADER_H.dp)) {
                Column(
                    modifier = Modifier.align(Alignment.CenterStart).padding(start = A.HEADER_END.dp),
                    horizontalAlignment = Alignment.Start,
                ) {
                    Row(
                        modifier = Modifier.clickable { onBack() },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "رجوع",
                            tint = GsAdmin.Navy,
                            modifier = Modifier.size(A.ARROW.dp),
                        )
                        Spacer(Modifier.width(A.ARROW_GAP.dp))
                        Text("ملف الموظف", color = GsAdmin.Navy, fontSize = A.TITLE_SIZE.sp, fontWeight = FontWeight.ExtraBold, style = cairo)
                    }
                    Spacer(Modifier.height(A.RULE_TOP.dp))
                    Box(modifier = Modifier.width(A.RULE_W.dp).height(A.RULE_H.dp).background(GsAdmin.Gold, RoundedCornerShape(A.RULE_H.dp)))
                }
            }
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = E.PAGE_X.dp),
                verticalArrangement = Arrangement.spacedBy(E.CARD_GAP.dp),
            ) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(E.CARD_RADIUS.dp))
                        .background(Color.White)
                        .padding(E.CARD_PAD.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.size(44.dp).clip(CircleShape).background(GsAdmin.Navy),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Person, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                        Text(
                            person.name.ifBlank { "موظف" },
                            color = GsAdmin.Navy,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            style = cairo,
                        )
                        Text(
                            listOf(person.roleLabel, person.jobTitle).filter { it.isNotBlank() }.joinToString(" · "),
                            color = GsAdmin.Muted,
                            fontSize = 11.5.sp,
                            style = cairo,
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(E.CARD_RADIUS.dp))
                        .background(Color.White)
                        .padding(E.CARD_PAD.dp),
                ) {
                    Text("البيانات", color = GsAdmin.Muted, fontSize = 11.sp, style = cairo)
                    Spacer(Modifier.height(8.dp))
                    FileRow("الموقع", person.siteName.ifBlank { "غير مسجل" })
                    FileRow("الوردية", person.shift.ifBlank { "غير مسجلة" })
                    FileRow("التليفون", person.phone.ifBlank { "غير مسجل" })
                    FileRow("الدور", person.roleLabel)
                    FileRow("الحالة", if (person.active) "على رأس العمل" else "ترك الخدمة")
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(E.CARD_RADIUS.dp))
                        .background(Color.White)
                        .padding(E.CARD_PAD.dp),
                ) {
                    Text("الشهر الحالي", color = GsAdmin.Muted, fontSize = 11.sp, style = cairo)
                    Spacer(Modifier.height(8.dp))
                    FileRow("أيام الحضور", "${person.presentDaysThisMonth} يوم")
                }
            }
            AdminBottomBar(unread = unread, onAccount = onAccount, onGold = onGold, onInbox = onInbox, onMore = onMore)
        }
    }
}

@Composable
private fun FileRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = GsAdmin.Muted, fontSize = 12.sp, style = cairo, modifier = Modifier.weight(1f))
        Text(value, color = GsAdmin.Navy, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, style = cairo, maxLines = 1)
    }
}

/** «أس» from «إسلام شريف»: the two first letters the rest of the app shows in a circle. */
internal fun adminInitials(name: String): String {
    val parts = name.trim().split(" ").filter { it.isNotBlank() }
    if (parts.isEmpty()) return "؟"
    val first = parts.first().first().toString()
    val second = parts.getOrNull(1)?.first()?.toString().orEmpty()
    return first + second
}

/** The employees screens' own measurements, in dp. */
internal object E {
    const val PAGE_X = 19.2f
    const val CHIPS_TOP = 4f
    const val CHIP_H = 28f
    const val CHIP_PAD = 11.2f
    const val ROW_H = 62f
    const val ROW_GAP = 6.4f
    const val ROW_RADIUS = 14f
    const val ROW_PAD = 12f
    const val AVATAR = 36f
    const val AVATAR_GAP = 10.4f
    const val PILL_H = 22f
    const val CARD_RADIUS = 16f
    const val CARD_PAD = 14f
    const val CARD_GAP = 11.2f
    /** One page of the employees list. */
    const val PAGE = 100
}
