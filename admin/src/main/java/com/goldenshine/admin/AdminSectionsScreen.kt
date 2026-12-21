package com.goldenshine.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The sections screen (قسم الموظفون), from the approved render `section_employees_final`.
 * Every number in [S] is that render measured in dp: it is 450x1000 px for a 360x800 dp canvas.
 */
private object S {
    const val HEADER_H = 53.6f
    const val HEADER_END = 20f
    const val TITLE_SIZE = 18.6f
    const val ARROW = 18f
    const val ARROW_GAP = 8f
    const val PILL_H = 28f
    const val PILL_START = 16f
    const val PILL_PAD = 10.4f
    const val PILL_TOP = 12.8f

    const val CARD_X = 20f
    const val CARD_H = 48f
    const val CARD_RADIUS = 12.8f
    const val CARD_GAP = 5.6f
    const val ICON_BOX = 33.6f
    const val ICON_BOX_RADIUS = 10f
    const val ICON_END = 12f
    const val ICON_GLYPH = 20f
    const val TITLE_GAP = 12f
    const val CHEVRON = 20f
    const val CHEVRON_START = 19.2f

    const val LABEL_END = 24f
    const val LABEL_FIRST_TOP = 5.6f
    const val LABEL_TOP = 11.2f
    const val LABEL_BOTTOM = 4f
}

/** One tappable row: its label and the icon in the tinted square. */
data class AdminSectionRow(val title: String, val icon: ImageVector)

/** A titled group of rows, e.g. «الفريق». */
data class AdminSectionGroup(val label: String, val rows: List<AdminSectionRow>)

/** The الموظفون section, exactly the ten rows of the approved render. */
fun adminEmployeesGroups(): List<AdminSectionGroup> = listOf(
    AdminSectionGroup(
        "الفريق",
        listOf(
            AdminSectionRow("الإداريين", Icons.Filled.Group),
            AdminSectionRow("المشرفون العامون", Icons.Filled.Groups),
            AdminSectionRow("تعيين الفنيين تحت المشرف العام", Icons.Filled.PersonAdd),
        ),
    ),
    AdminSectionGroup(
        "الحسابات والأجهزة",
        listOf(
            AdminSectionRow("المستخدمون والصلاحيات", Icons.Filled.AdminPanelSettings),
            AdminSectionRow("الأجهزة وإيقاف الحسابات", Icons.Filled.Devices),
            AdminSectionRow("إعادة تعيين كلمة المرور", Icons.Filled.LockReset),
        ),
    ),
    AdminSectionGroup(
        "التواصل",
        listOf(
            AdminSectionRow("إعلان للموظفين", Icons.Filled.Campaign),
            AdminSectionRow("محادثة خاصة", Icons.Filled.Chat),
            AdminSectionRow("محادثة الفريق", Icons.Filled.Forum),
        ),
    ),
    AdminSectionGroup(
        "الطلبات",
        listOf(
            AdminSectionRow("طلبات الخامات", Icons.Filled.Inventory2),
            AdminSectionRow("إبلاغ عن ماكينة معطلة", Icons.Filled.Build),
        ),
    ),
    AdminSectionGroup(
        "الإجازات",
        listOf(
            AdminSectionRow("أنواع الإجازات", Icons.Filled.EventAvailable),
        ),
    ),
)

@Composable
fun AdminSectionsScreen(
    title: String,
    itemCount: Int,
    groups: List<AdminSectionGroup>,
    onBack: () -> Unit,
    onRow: (AdminSectionRow) -> Unit,
    unread: Int = 0,
    onAccount: () -> Unit = {},
    onGold: () -> Unit = {},
    onInbox: () -> Unit = {},
    onMore: () -> Unit = {},
) {
    Box(modifier = Modifier.fillMaxSize().background(GsAdmin.Warm)) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                SectionsHeader(title, itemCount, onBack)
                groups.forEachIndexed { index, group ->
                    GroupLabel(group.label, first = index == 0)
                    group.rows.forEachIndexed { rowIndex, row ->
                        SectionRow(row, last = rowIndex == group.rows.lastIndex) { onRow(row) }
                    }
                }
                Spacer(Modifier.height(16.dp))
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
private fun SectionsHeader(title: String, itemCount: Int, onBack: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth().height(S.HEADER_H.dp)) {
            // The way back and the title sit on the trailing edge, as the approved render has them.
            Row(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = S.HEADER_END.dp)
                    .clickable { onBack() },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "رجوع",
                    tint = GsAdmin.Navy,
                    modifier = Modifier.size(S.ARROW.dp),
                )
                Spacer(Modifier.width(S.ARROW_GAP.dp))
                Text(
                    title,
                    color = GsAdmin.Navy,
                    fontSize = S.TITLE_SIZE.sp,
                    fontWeight = FontWeight.ExtraBold,
                    style = cairo,
                )
            }
            // «١٠ بنود»: how many rows this section holds, on the leading edge.
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = S.PILL_START.dp, top = S.PILL_TOP.dp)
                    .height(S.PILL_H.dp)
                    .clip(RoundedCornerShape(S.PILL_H.dp))
                    .background(Color.White)
                    .border(1.dp, GsAdmin.Hairline, RoundedCornerShape(S.PILL_H.dp))
                    .padding(horizontal = S.PILL_PAD.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "$itemCount بنود",
                    color = GsAdmin.Muted,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    style = cairo,
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(GsAdmin.Divider))
    }
}

@Composable
private fun GroupLabel(label: String, first: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                top = (if (first) S.LABEL_FIRST_TOP else S.LABEL_TOP).dp,
                bottom = S.LABEL_BOTTOM.dp,
                start = S.LABEL_END.dp,
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            label,
            color = GsAdmin.Muted,
            fontSize = 11.2.sp,
            fontWeight = FontWeight.Bold,
            style = cairo,
        )
    }
}

@Composable
private fun SectionRow(row: AdminSectionRow, last: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = S.CARD_X.dp,
                end = S.CARD_X.dp,
                bottom = if (last) 0.dp else S.CARD_GAP.dp,
            )
            .height(S.CARD_H.dp)
            .shadow(
                elevation = 4.dp, shape = RoundedCornerShape(S.CARD_RADIUS.dp), clip = false,
                ambientColor = GsAdmin.Navy.copy(alpha = 0.05f),
                spotColor = GsAdmin.Navy.copy(alpha = 0.05f),
            )
            .clip(RoundedCornerShape(S.CARD_RADIUS.dp))
            .background(Color.White)
            .clickable { onClick() }
            .padding(start = S.ICON_END.dp, end = S.CHEVRON_START.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // In RTL the first child sits on the right: the tinted icon, then the title, then the chevron.
        Box(
            modifier = Modifier
                .size(S.ICON_BOX.dp)
                .clip(RoundedCornerShape(S.ICON_BOX_RADIUS.dp))
                .background(GsAdmin.TintTeal),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                row.icon,
                contentDescription = null,
                tint = GsAdmin.TealInk,
                modifier = Modifier.size(S.ICON_GLYPH.dp),
            )
        }
        Text(
            row.title,
            color = GsAdmin.Navy,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f).padding(start = S.TITLE_GAP.dp),
            textAlign = TextAlign.Start,
            style = cairo,
        )
        Icon(
            Icons.Filled.ChevronLeft,
            contentDescription = null,
            tint = GsAdmin.Chevron,
            modifier = Modifier.size(S.CHEVRON.dp),
        )
    }
}
