package com.goldenshine.admin

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PrecisionManufacturing
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar

/**
 * The admin home screen, option ج, approved by Mohammed on 14 Dec 2026 and rendered in
 * `home_final_C`. The numbers in [H] are that render measured in dp: it is 450x1000 px for a
 * 360x800 dp canvas, so 1 dp = 1.25 px there.
 */
internal object H {
    // Header: the notification bell on the leading edge, the company logo on the trailing one.
    const val HEADER_H = 58.4f
    const val BELL_SIZE = 33.6f
    const val BELL_X = 16.8f
    const val BELL_Y = 12.8f
    const val BADGE_SIZE = 17.6f
    const val BADGE_DX = 3f
    const val BADGE_DY = -3.2f
    const val LOGO_W = 71.2f
    const val LOGO_H = 49.6f
    const val LOGO_END = 11.2f
    const val LOGO_Y = 8f

    // Greeting block, exactly as the design agent measured it: the card at 58.4dp from the top,
    // 21.6dp from the left and 90.4dp from the right; Gold at 70.4dp from the top, 10.4dp from the
    // right, 65dp across the ring and 59dp across the orange circle inside it.
    const val GREET_BLOCK_H = 89.6f
    const val GREET_TOP = 0f
    const val GREET_LEFT = 21.6f
    const val GREET_RIGHT = 90.4f
    const val GREET_H = 89.6f
    const val GREET_RADIUS = 12f
    const val GOLD_SIZE = 65f
    const val GOLD_INNER = 59f
    const val GOLD_RING = 2.5f
    const val GOLD_TOP = 12f
    const val GOLD_RIGHT = 10.4f
    const val GREET_TEXT_END = 12.8f
    const val GREET_SHIFT = 4.8f
    const val GREET_LINE_GAP = 2.4f

    // The four counters.
    const val COUNTERS_TOP = 8.8f
    const val COUNTERS_H = 104f
    const val COUNTERS_RADIUS = 18f
    const val COUNTERS_SHIFT = 4.8f
    const val PAGE_X = 19.2f

    // «الأقسام» and its gold rule.
    const val TITLE_TOP = 12f
    const val TITLE_END = 19.2f
    const val RULE_W = 24.8f
    const val RULE_H = 2.4f
    const val RULE_END = 19.2f
    const val RULE_TOP = 5.2f
    const val SUB_TOP = 8.8f

    // The two quick cards.
    const val QUICK_TOP = 16.8f
    const val QUICK_H = 92f
    const val QUICK_GAP = 9.6f
    const val QUICK_RADIUS = 20f
    const val QUICK_ICON = 44f
    const val QUICK_ICON_RADIUS = 12f

    // The section panels.
    const val PANEL_TOP = 14.4f
    const val PANEL_TOP_FIRST = 19.2f
    const val PANEL_X = 20f
    const val PANEL_RADIUS = 26f
    const val PANEL_PAD = 13.6f
    const val PANEL_ICON = 38.4f
    const val PANEL_ICON_RADIUS = 12f
    const val PANEL_GAP = 12f
    const val INNER_H = 92.8f
    const val INNER_RADIUS = 20f
    const val INNER_ICON = 44f
    const val INNER_ICON_RADIUS = 14f
    const val INNER_TOP = 12f
    const val INNER_SHIFT = 0f
    const val INNER_BOTTOM = 3.2f

    // The bottom bar.
    const val BAR_H = 70f
    const val BAR_SIDE_PAD = 14f
    const val BAR_GOLD = 50f
    const val BAR_GOLD_RING = 5.6f
    const val BAR_GOLD_INSET = 0f
    const val BAR_LABEL_BOTTOM = 6.4f
    const val BAR_GOLD_LABEL_TOP = 46.4f
    const val BAR_GOLD_LIFT = 13f
    const val BAR_DOT = 4f
    const val BAR_ICON = 24f
    const val BAR_ICON_BELL = 28f
}

internal val cairo = TextStyle(fontFamily = CairoFamily, textDirection = TextDirection.Rtl)

/** One tile of the admin app, as the shipped app lists them. */
data class AdminModule(
    val title: String,
    val icon: ImageVector,
    val tint: Color,
    val badge: Int = 0,
    val ready: Boolean = false,
)

fun adminModules(profile: AdminProfile, pendingApprovals: Int, attendanceGaps: Int): List<AdminModule> = buildList {
    add(AdminModule("الموافقات", Icons.Filled.Checklist, GsAdmin.Blue, pendingApprovals, ready = true))
    add(AdminModule("طلبات المصاريف", Icons.Filled.Payments, GsAdmin.Gold, pendingApprovals, ready = true))
    add(AdminModule("تسجيل الحضور", Icons.Filled.CalendarMonth, GsAdmin.Success, attendanceGaps, ready = true))
    add(AdminModule("الإشعارات", Icons.Filled.Notifications, GsAdmin.Warning, 0, ready = true))
    add(AdminModule("الموظفون", Icons.Filled.Groups, GsAdmin.BlueDark, ready = true))
    add(AdminModule("المواقع والورديات", Icons.Filled.LocationCity, GsAdmin.Navy))
    add(AdminModule("بحث", Icons.Filled.Search, GsAdmin.Silver))
    add(AdminModule("المهام والبلاغات", Icons.Filled.TaskAlt, GsAdmin.Warning))
    add(AdminModule("الماكينات", Icons.Filled.PrecisionManufacturing, GsAdmin.Blue))
    add(AdminModule("المخازن والمعرض", Icons.Filled.Warehouse, GsAdmin.NavyDark))
    add(AdminModule("التقارير", Icons.Filled.Assessment, GsAdmin.Gold))
    add(AdminModule("المالية", Icons.Filled.AccountBalanceWallet, GsAdmin.Success))
    add(AdminModule("البريد الإلكتروني", Icons.Filled.Mail, GsAdmin.BlueDark))
    add(AdminModule("المستخدمون والصلاحيات", Icons.Filled.Badge, GsAdmin.Navy))
    if (profile.role == AdminRole.OPS_MANAGER) {
        add(AdminModule("الأجهزة وإيقاف الحسابات", Icons.Filled.Notifications, GsAdmin.Danger))
    }
}

/** The four numbers under the greeting. They are live data; the approved render shows zeros. */
data class AdminHomeCounters(
    val waiting: Int = 0,
    val requests: Int = 0,
    val workers: Int = 0,
    val attendance: Int = 0,
    val notifications: Int = 0,
)

/** A child card inside a section panel, like «إدارة الشركة» under الموافقات. */
data class AdminSectionChild(val title: String, val icon: ImageVector)

/** One section row: its icon, title, count, and optionally the single card it opens to. */
data class AdminSection(
    val title: String,
    val icon: ImageVector,
    val tint: Color,
    val badge: Int = 0,
    val child: AdminSectionChild? = null,
)

fun adminSections(counters: AdminHomeCounters): List<AdminSection> = listOf(
    AdminSection(
        "الموافقات",
        Icons.Filled.FactCheck,
        GsAdmin.TintBlue,
        counters.waiting,
        AdminSectionChild("إدارة الشركة", Icons.Filled.Business),
    ),
    AdminSection("الموظفون", Icons.Filled.Groups, GsAdmin.TintTeal, counters.workers),
    AdminSection("الحضور والمواقع", Icons.Filled.CalendarMonth, GsAdmin.TintBlue, counters.attendance),
    AdminSection("الخامات والمعرض", Icons.Filled.Inventory2, GsAdmin.TintTeal),
)

@Composable
fun AdminHomeScreen(
    profile: AdminProfile,
    modules: List<AdminModule>,
    onOpen: (AdminModule) -> Unit,
    onSignOut: () -> Unit,
    counters: AdminHomeCounters = AdminHomeCounters(),
    sections: List<AdminSection> = adminSections(counters),
    onSection: (AdminSection) -> Unit = {},
    onInbox: () -> Unit = {},
    onAccount: () -> Unit = {},
    onMore: () -> Unit = {},
    onGold: () -> Unit = {},
    hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
) {
    Box(modifier = Modifier.fillMaxSize().background(GsAdmin.Warm)) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                HomeHeader(unread = counters.notifications)
                GreetingRow(profile, hourOfDay)
                CountersCard(counters)
                SectionsHeading()
                QuickCards(modules, onOpen)
                sections.forEachIndexed { index, section ->
                    SectionPanel(section, if (index == 0) H.PANEL_TOP_FIRST.dp else H.PANEL_TOP.dp) {
                        onSection(section)
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
            AdminBottomBar(
                unread = counters.notifications,
                onAccount = onAccount,
                onGold = onGold,
                onInbox = onInbox,
                onMore = onMore,
            )
        }
    }
}

@Composable
private fun HomeHeader(unread: Int) {
    Box(modifier = Modifier.fillMaxWidth().height(H.HEADER_H.dp)) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = H.BELL_X.dp, top = H.BELL_Y.dp)
                .size(H.BELL_SIZE.dp)
                .clip(CircleShape)
                .background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.Notifications,
                contentDescription = "الإشعارات",
                tint = GsAdmin.Navy,
                modifier = Modifier.size(19.dp),
            )
        }
        if (unread > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(
                        end = (H.BELL_X - H.BADGE_DX).dp,
                        top = (H.BELL_Y + H.BADGE_DY).dp,
                    )
                    .size(H.BADGE_SIZE.dp)
                    .clip(CircleShape)
                    .background(GsAdmin.BadgeRed),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    unread.toString(),
                    color = Color.White,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    style = cairo,
                )
            }
        }
        Image(
            painter = painterResource(R.drawable.logo_full),
            contentDescription = "جولدن شاين",
            contentScale = androidx.compose.ui.layout.ContentScale.FillBounds,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = H.LOGO_END.dp, top = H.LOGO_Y.dp)
                .size(H.LOGO_W.dp, H.LOGO_H.dp),
        )
    }
}

@Composable
private fun GreetingRow(profile: AdminProfile, hourOfDay: Int) {
    val hello = if (hourOfDay in 4..11) "صباح الورد" else "مساء الورد"
    val firstName = profile.name.trim().split(" ").firstOrNull().orEmpty()
    Box(modifier = Modifier.fillMaxWidth().height(H.GREET_BLOCK_H.dp)) {
        // Gold on the trailing edge: 10.4dp from the right, 70.4dp from the top.
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = H.GOLD_RIGHT.dp, top = H.GOLD_TOP.dp)
                .size(H.GOLD_SIZE.dp)
                .shadow(elevation = 3.dp, shape = CircleShape, clip = false)
                .clip(CircleShape)
                .border(H.GOLD_RING.dp, GsAdmin.GoldPale, CircleShape)
                .padding(H.GOLD_RING.dp)
                .clip(CircleShape),
        ) {
            GoldAvatar(Modifier.fillMaxSize())
        }
        // The welcome card: 21.6dp from the left, 90.4dp from the right, radius 12dp.
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = H.GREET_LEFT.dp, start = H.GREET_RIGHT.dp, top = H.GREET_TOP.dp)
                .height(H.GREET_H.dp)
                .fillMaxWidth()
                .shadow(
                    elevation = 8.dp, shape = RoundedCornerShape(H.GREET_RADIUS.dp), clip = false,
                    ambientColor = GsAdmin.Navy.copy(alpha = 0.07f),
                    spotColor = GsAdmin.Navy.copy(alpha = 0.07f),
                )
                .clip(RoundedCornerShape(H.GREET_RADIUS.dp))
                .background(Color.White)
                .padding(start = H.GREET_TEXT_END.dp, bottom = H.GREET_SHIFT.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.Start,
        ) {
            Text(
                text = if (firstName.isBlank()) hello else "$hello يا $firstName",
                color = GsAdmin.Navy,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                style = cairo,
            )
            Spacer(Modifier.height(H.GREET_LINE_GAP.dp))
            Text(
                text = "GOLDEN SHINE للرخام",
                color = GsAdmin.Muted,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                style = cairo,
            )
        }
    }
}

@Composable
private fun CountersCard(counters: AdminHomeCounters) {
    val items = listOf(
        counters.waiting.toString() to "بانتظارك",
        counters.requests.toString() to "طلبات",
        counters.workers.toString() to "العاملون",
        counters.attendance.toString() to "حضور",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = H.PAGE_X.dp, end = H.PAGE_X.dp, top = H.COUNTERS_TOP.dp)
            .height(H.COUNTERS_H.dp)
            .clip(RoundedCornerShape(H.COUNTERS_RADIUS.dp))
            .background(Color.White),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { index, (value, label) ->
            Column(
                modifier = Modifier.weight(1f).padding(bottom = H.COUNTERS_SHIFT.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    value,
                    color = GsAdmin.Navy,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    style = cairo,
                )
                Text(
                    label,
                    color = GsAdmin.Muted,
                    fontSize = 10.7.sp,
                    fontWeight = FontWeight.Medium,
                    style = cairo,
                )
            }
            if (index < items.lastIndex) {
                Box(Modifier.width(1.dp).height(48.dp).background(GsAdmin.Divider))
            }
        }
    }
}

@Composable
private fun SectionsHeading() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = H.TITLE_TOP.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        Text(
            "الأقسام",
            color = GsAdmin.Navy,
            fontSize = 23.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(start = H.TITLE_END.dp),
            style = cairo,
        )
        Spacer(Modifier.height(H.RULE_TOP.dp))
        Box(
            Modifier
                .padding(start = H.RULE_END.dp)
                .width(H.RULE_W.dp)
                .height(H.RULE_H.dp)
                .background(GsAdmin.Gold),
        )
        Spacer(Modifier.height(H.SUB_TOP.dp))
        Text(
            "الأكثر استخداما",
            color = GsAdmin.Muted,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = H.RULE_END.dp),
            style = cairo,
        )
    }
}

@Composable
private fun QuickCards(modules: List<AdminModule>, onOpen: (AdminModule) -> Unit) {
    // تسجيل الحضور first so it lands on the right, exactly as the approved render has it.
    val cards = listOf(
        "تسجيل الحضور" to Icons.Filled.HowToReg,
        "الموافقات" to Icons.Filled.FactCheck,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = H.PAGE_X.dp, end = H.PAGE_X.dp, top = H.QUICK_TOP.dp),
        horizontalArrangement = Arrangement.spacedBy(H.QUICK_GAP.dp),
    ) {
        cards.forEach { (title, icon) ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(H.QUICK_H.dp)
                    .shadow(
                        elevation = 6.dp, shape = RoundedCornerShape(H.QUICK_RADIUS.dp), clip = false,
                        ambientColor = GsAdmin.Navy.copy(alpha = 0.06f),
                        spotColor = GsAdmin.Navy.copy(alpha = 0.06f),
                    )
                    .clip(RoundedCornerShape(H.QUICK_RADIUS.dp))
                    .background(Color.White)
                    .clickable { modules.firstOrNull { it.title == title }?.let(onOpen) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(H.QUICK_ICON.dp)
                        .clip(RoundedCornerShape(H.QUICK_ICON_RADIUS.dp))
                        .background(GsAdmin.IconBox),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = GsAdmin.Navy, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    title,
                    color = GsAdmin.Navy,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    style = cairo,
                )
            }
        }
    }
}

@Composable
private fun SectionPanel(section: AdminSection, topPad: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = H.PANEL_X.dp, end = H.PANEL_X.dp, top = topPad)
            .clip(RoundedCornerShape(H.PANEL_RADIUS.dp))
            .background(GsAdmin.Panel)
            .clickable { onClick() }
            .padding(horizontal = H.PANEL_PAD.dp, vertical = H.PANEL_GAP.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(H.PANEL_ICON.dp)
                    .clip(RoundedCornerShape(H.PANEL_ICON_RADIUS.dp))
                    .background(section.tint),
                contentAlignment = Alignment.Center,
            ) {
                Icon(section.icon, contentDescription = null, tint = GsAdmin.Navy, modifier = Modifier.size(21.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text(
                section.title,
                color = GsAdmin.Navy,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.weight(1f),
                style = cairo,
            )
            if (section.badge > 0) {
                Box(
                    modifier = Modifier
                        .height(28.8.dp)
                        .clip(CircleShape)
                        .background(section.tint)
                        .padding(horizontal = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        section.badge.toString(),
                        color = GsAdmin.Navy,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        style = cairo,
                    )
                }
                Spacer(Modifier.width(10.dp))
            }
            Icon(
                Icons.Filled.ChevronLeft,
                contentDescription = null,
                tint = GsAdmin.BarIdle,
                modifier = Modifier.size(20.dp),
            )
        }
        val child = section.child
        if (child != null) {
            Spacer(Modifier.height(H.INNER_TOP.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(H.INNER_H.dp)
                    .clip(RoundedCornerShape(H.INNER_RADIUS.dp))
                    .background(Color.White)
                    .padding(top = H.INNER_SHIFT.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(H.INNER_ICON.dp)
                        .clip(RoundedCornerShape(H.INNER_ICON_RADIUS.dp))
                        .background(GsAdmin.TintBlue),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(child.icon, contentDescription = null, tint = GsAdmin.Blue, modifier = Modifier.size(25.dp))
                }
                Spacer(Modifier.height(7.dp))
                Text(
                    child.title,
                    color = GsAdmin.Navy,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    style = cairo,
                )
            }
            Spacer(Modifier.height(H.INNER_BOTTOM.dp))
        }
    }
}

@Composable
internal fun AdminBottomBar(
    unread: Int,
    onAccount: () -> Unit,
    onGold: () -> Unit,
    onInbox: () -> Unit,
    onMore: () -> Unit,
) {
    // The bar follows the technician app's own bar: five equal slots centred in a 70dp band, the icon
    // over its label, and Gold's ring rising out of the middle. Equal slots keep the two end items off
    // the screen edges, which a top-aligned overlay did not.
    Box(modifier = Modifier.fillMaxWidth().height(H.BAR_H.dp).background(Color.White)) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = H.BAR_SIDE_PAD.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BarItem(Icons.Filled.Home, "الرئيسية", true, 0, {}, Modifier.weight(1f))
            BarItem(Icons.Filled.AccountCircle, "حسابي", false, 0, onAccount, Modifier.weight(1f))
            GoldSlot(onGold, Modifier.weight(1f))
            BarItem(Icons.Filled.Notifications, "الإشعارات", false, unread, onInbox, Modifier.weight(1f))
            BarItem(Icons.Filled.Menu, "المزيد", false, 0, onMore, Modifier.weight(1f))
        }
    }
}

/** The middle slot: Gold's face inside the gold ring, the ring itself rising out of the bar. */
@Composable
private fun GoldSlot(onGold: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxHeight().clickable { onGold() },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = Modifier.height(24.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .offset(y = (-H.BAR_GOLD_LIFT).dp)
                    .requiredSize(H.BAR_GOLD.dp)
                    .shadow(elevation = 4.dp, shape = CircleShape, clip = false)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(
                        H.BAR_GOLD_RING.dp,
                        Brush.linearGradient(
                            listOf(GsAdmin.GoldRingTop, GsAdmin.GoldRingBottom),
                            start = Offset(0f, 0f),
                            end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
                        ),
                        CircleShape,
                    )
                    .padding(H.BAR_GOLD_RING.dp)
                    .clip(CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                GoldAvatar(Modifier.fillMaxSize(), lift = 0f)
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            "جولد",
            color = GsAdmin.Navy,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.ExtraBold,
            style = cairo,
        )
        Spacer(Modifier.height(3.dp))
        Box(modifier = Modifier.size(4.dp))
    }
}

@Composable
internal fun BarItem(
    icon: ImageVector,
    label: String,
    active: Boolean,
    badge: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxHeight().clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(modifier = Modifier.height(24.dp), contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (active) GsAdmin.Navy else GsAdmin.BarIdle,
                modifier = Modifier.size(if (badge > 0) H.BAR_ICON_BELL.dp else H.BAR_ICON.dp),
            )
            if (badge > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = (-8).dp, y = (-6).dp)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(GsAdmin.BadgeRed),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (badge > 9) "9+" else badge.toString(),
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        style = cairo,
                    )
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            color = if (active) GsAdmin.Navy else GsAdmin.BarIdle,
            fontSize = 11.5.sp,
            fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium,
            style = cairo,
        )
        Spacer(Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .size(H.BAR_DOT.dp)
                .clip(CircleShape)
                .background(if (active) GsAdmin.Gold else Color.Transparent),
        )
    }
}
