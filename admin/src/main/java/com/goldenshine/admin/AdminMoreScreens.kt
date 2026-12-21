package com.goldenshine.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** A titled row that opens something: the shape both حسابي and المزيد use. */
private data class MoreRow(val title: String, val subtitle: String, val icon: ImageVector, val key: String)

/**
 * حسابي: who is signed in, his role and phone, the app version, and the way out.
 * This is the only place in the app that signs out.
 */
@Composable
fun AdminAccountScreen(
    profile: AdminProfile,
    version: String,
    onSignOut: () -> Unit,
    onBack: () -> Unit,
    unread: Int = 0,
    onAccount: () -> Unit = {},
    onGold: () -> Unit = {},
    onInbox: () -> Unit = {},
    onMore: () -> Unit = {},
) {
    Box(modifier = Modifier.fillMaxSize().background(GsAdmin.Warm)) {
        Column(modifier = Modifier.fillMaxSize()) {
            SimpleHeader("حسابي", onBack)
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = M.PAGE_X.dp),
                verticalArrangement = Arrangement.spacedBy(M.CARD_GAP.dp),
            ) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(M.CARD_RADIUS.dp)).background(Color.White).padding(M.CARD_PAD.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.size(48.dp).clip(CircleShape).background(GsAdmin.Navy),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Person, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                        Text(
                            profile.name.ifBlank { "—" },
                            color = GsAdmin.Navy,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            style = cairo,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(profile.role.labelAr, color = GsAdmin.Muted, fontSize = 11.5.sp, style = cairo)
                    }
                }
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(M.CARD_RADIUS.dp)).background(Color.White).padding(M.CARD_PAD.dp),
                ) {
                    Text("البيانات", color = GsAdmin.Muted, fontSize = 11.sp, style = cairo)
                    Spacer(Modifier.height(8.dp))
                    InfoLine("التليفون", profile.phone.ifBlank { "—" })
                    InfoLine("الدور", profile.role.labelAr)
                    InfoLine("إصدار التطبيق", version)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(M.BUTTON_H.dp)
                        .clip(RoundedCornerShape(M.BUTTON_RADIUS.dp))
                        .background(Color.White)
                        .border(1.dp, GsAdmin.RejectLine, RoundedCornerShape(M.BUTTON_RADIUS.dp))
                        .clickable { onSignOut() },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Spacer(Modifier.width(14.dp))
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = GsAdmin.RejectInk, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("تسجيل الخروج", color = GsAdmin.RejectInk, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, style = cairo)
                }
            }
            AdminBottomBar(unread = unread, onAccount = onAccount, onGold = onGold, onInbox = onInbox, onMore = onMore)
        }
    }
}

/**
 * المزيد: everything the app can open that the five slots of the bar cannot hold.
 * No sign-out here: it lives on حسابي, once.
 */
@Composable
fun AdminMoreScreen(
    profile: AdminProfile,
    onOpen: (String) -> Unit,
    onBack: () -> Unit,
    unread: Int = 0,
    onAccount: () -> Unit = {},
    onGold: () -> Unit = {},
    onInbox: () -> Unit = {},
    onMore: () -> Unit = {},
) {
    val rows = listOf(
        MoreRow("الأقسام", "كل أقسام الأدمن", Icons.Filled.ViewList, "sections"),
        MoreRow("الموظفون", "الفنيين والمشرفين", Icons.Filled.Groups, "employees"),
        MoreRow("الحضور", "مين حاضر النهارده", Icons.Filled.CalendarMonth, "attendance"),
        MoreRow("طلبات الخامات", "طلبات الفنيين", Icons.Filled.Inventory2, "materials"),
        MoreRow("إبلاغ عن ماكينة معطلة", "بلاغات الأعطال", Icons.Filled.Build, "machines"),
        MoreRow("الإشعارات", "كل اللي وصلك", Icons.Filled.Notifications, "inbox"),
        MoreRow("حسابي", profile.role.labelAr, Icons.Filled.Person, "account"),
    )
    Box(modifier = Modifier.fillMaxSize().background(GsAdmin.Warm)) {
        Column(modifier = Modifier.fillMaxSize()) {
            SimpleHeader("المزيد", onBack)
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = M.PAGE_X.dp),
                verticalArrangement = Arrangement.spacedBy(M.ROW_GAP.dp),
            ) {
                Spacer(Modifier.height(8.dp))
                rows.forEach { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(M.ROW_H.dp)
                            .clip(RoundedCornerShape(M.ROW_RADIUS.dp))
                            .background(Color.White)
                            .clickable { onOpen(row.key) }
                            .padding(horizontal = M.ROW_PAD.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(GsAdmin.IconBox),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(row.icon, contentDescription = null, tint = GsAdmin.Navy, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                            Text(row.title, color = GsAdmin.Navy, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, style = cairo)
                            Text(row.subtitle, color = GsAdmin.Muted, fontSize = 11.sp, style = cairo, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(Icons.Filled.ChevronLeft, contentDescription = null, tint = GsAdmin.Chevron, modifier = Modifier.size(18.dp))
                    }
                }
            }
            AdminBottomBar(unread = unread, onAccount = onAccount, onGold = onGold, onInbox = onInbox, onMore = onMore)
        }
    }
}

@Composable
internal fun SimpleHeader(title: String, onBack: () -> Unit) {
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
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = GsAdmin.Muted, fontSize = 12.sp, style = cairo, modifier = Modifier.weight(1f))
        Text(value, color = GsAdmin.Navy, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, style = cairo, maxLines = 1)
    }
}

/** حسابي and المزيد share these, in dp. */
internal object M {
    const val PAGE_X = 19.2f
    const val CARD_RADIUS = 16f
    const val CARD_PAD = 14f
    const val CARD_GAP = 11.2f
    const val ROW_H = 60f
    const val ROW_GAP = 6.4f
    const val ROW_RADIUS = 14f
    const val ROW_PAD = 12f
    const val BUTTON_H = 50f
    const val BUTTON_RADIUS = 14f
}
