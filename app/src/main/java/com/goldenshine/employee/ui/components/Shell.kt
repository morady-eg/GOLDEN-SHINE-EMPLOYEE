package com.goldenshine.employee.ui.components

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Facebook
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreTime
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldenshine.employee.BuildConfig
import com.goldenshine.employee.data.AppState
import com.goldenshine.employee.ui.components.pressable
import com.goldenshine.employee.ui.theme.Gs
import com.goldenshine.employee.ui.theme.LocalGsDark
import kotlinx.coroutines.launch

/**
 * The shell the Flutter app has and this build did not: a five-item bottom bar with the raised gold
 * mascot button in the middle, and the drawer behind «المزيد».
 *
 * Numbers are Flutter's, not approximations: the bar is 70 dp plus the system inset, the mascot ring
 * is 58 dp sitting 18 dp above the bar, the label is 10.5 sp, and the active item carries a 4 dp gold
 * dot. On the bar حسابي and الإشعارات are destinations, so they are no longer tiles on home.
 */
enum class BarItem { HOME, ACCOUNT, DAHAB, NOTIFICATIONS, MORE }

/** Wraps every signed-in screen: the bar stays under it, and «المزيد» opens the drawer. */
@Composable
fun GsShell(
    current: BarItem,
    unread: Int,
    drawerContent: @Composable (() -> Unit) -> Unit,
    onHome: () -> Unit,
    onAccount: () -> Unit,
    onNotifications: () -> Unit,
    bottomInset: Int = 0,
    content: @Composable () -> Unit,
) {
    val drawerState = androidx.compose.material3.rememberDrawerState(androidx.compose.material3.DrawerValue.Closed)
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    androidx.compose.material3.ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = { drawerContent { scope.launch { drawerState.close() } } },
    ) {
        Column(modifier = Modifier.fillMaxWidth().background(Gs.Bg)) {
            Box(modifier = Modifier.weight(1f)) { content() }
            GsBottomBar(
                current = current,
                unread = unread,
                onHome = onHome,
                onAccount = onAccount,
                onNotifications = onNotifications,
                onMore = { scope.launch { drawerState.open() } },
                bottomInset = bottomInset,
            )
        }
    }
}

@Composable
fun GsBottomBar(
    current: BarItem,
    unread: Int,
    onHome: () -> Unit,
    onAccount: () -> Unit,
    onNotifications: () -> Unit,
    onMore: () -> Unit,
    bottomInset: Int = 0,
) {
    Column(modifier = Modifier.fillMaxWidth().background(Gs.Surface)) {
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Gs.Line))
        Row(
            modifier = Modifier.fillMaxWidth().height((70 + bottomInset).dp).padding(bottom = bottomInset.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BarSlot(
                "الرئيسية",
                if (current ==
                    BarItem.HOME
                ) {
                    Icons.Filled.Home
                } else {
                    Icons.Outlined.Home
                },
                current == BarItem.HOME,
                Modifier.weight(1f),
                onHome,
            )
            BarSlot(
                "حسابي",
                if (current ==
                    BarItem.ACCOUNT
                ) {
                    Icons.Filled.AccountCircle
                } else {
                    Icons.Outlined.AccountCircle
                },
                current == BarItem.ACCOUNT,
                Modifier.weight(1f),
                onAccount,
            )
            BarSlot(
                "الإشعارات",
                if (current == BarItem.NOTIFICATIONS) Icons.Filled.Notifications else Icons.Outlined.Notifications,
                current == BarItem.NOTIFICATIONS,
                Modifier.weight(1f),
                onNotifications,
                badge = unread,
            )
            BarSlot("المزيد", Icons.Filled.Menu, current == BarItem.MORE, Modifier.weight(1f), onMore)
        }
    }
}

/**
 * All five slots are built the same way: one 24 dp icon row, one label row, one 4 dp dot row. Two
 * things used to break that symmetry and are fixed here:
 *  - the label carries an explicit lineHeight, so the ExtraBold active label and the Normal inactive
 *    ones measure the same height and sit on the same baseline (before, the active label sat lower);
 *  - the raised Dahab ring is drawn from the same 24 dp icon row and only *offset* upwards, so its
 *    column is exactly as tall as its neighbours. Before, the ring added 58 dp to that column, the
 *    column grew past the 70 dp bar and «جولد» was pushed into the bottom edge and cut.
 */

@Composable
private fun BarLabel(
    label: String,
    active: Boolean,
) {
    Text(
        text = label,
        color = if (active) Gs.Ink else Gs.Muted,
        fontSize = 10.5.sp,
        lineHeight = 15.sp,
        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Normal,
        maxLines = 1,
        softWrap = false,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun BarSlot(
    label: String,
    icon: ImageVector,
    active: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
    badge: Int = 0,
) {
    val tint = if (active) Gs.Ink else Gs.Muted
    Column(
        modifier = modifier.fillMaxHeight().clickable { onClick() },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = Modifier.height(24.dp), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(24.dp))
            if (badge > 0) {
                Badge(
                    containerColor = Gs.Danger,
                    contentColor = Color.White,
                    // RTL: "end" is the left edge, so the outward nudge is negative x, not positive.
                    modifier = Modifier.align(Alignment.TopEnd).offset(x = (-8).dp, y = (-6).dp),
                ) { Text(if (badge > 9) "9+" else badge.toString(), fontSize = 9.sp, fontWeight = FontWeight.Bold) }
            }
        }
        Spacer(Modifier.height(2.dp))
        BarLabel(label, active)
        Spacer(Modifier.height(3.dp))
        Box(modifier = Modifier.size(4.dp).clip(CircleShape).background(if (active) Gs.Gold else Color.Transparent))
    }
}

/** One row of the drawer: icon, title, optional subtitle, optional trailing switch. */
@Composable
fun GsDrawerRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    color: Color? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .let { if (onClick != null) it.clickable { onClick() } else it }
                .padding(horizontal = 10.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val ink = color ?: Gs.Ink
        Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(21.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, color = Gs.Muted, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun GsDrawerSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
        Text(
            text = title,
            color = Gs.Muted,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
        content()
    }
}

@Composable
fun GsDarkSwitch(
    dark: Boolean,
    onToggle: () -> Unit,
) {
    Switch(
        checked = dark,
        onCheckedChange = { onToggle() },
        colors = SwitchDefaults.colors(checkedThumbColor = Gs.Gold, checkedTrackColor = Gs.Navy),
    )
}

/** A small named sheet for a destination that is not built yet, so no tap opens nothing. */
@Composable
fun GsComingSoon(
    title: String,
    note: String,
    onDismiss: () -> Unit,
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.border(1.2.dp, Gs.Gold, RoundedCornerShape(26.dp)),
        shape = RoundedCornerShape(26.dp),
        containerColor = Gs.Surface,
        title = { Text(title, color = Gs.Ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold) },
        text = { Text(note, color = Gs.Muted, fontSize = 14.sp) },
        confirmButton = {
            androidx.compose.material3.TextButton(modifier = Modifier.pressable(), onClick = onDismiss) {
                Text("تمام", color = Gs.Ink, fontWeight = FontWeight.ExtraBold)
            }
        },
    )
}

/**
 * Signing out throws the stored session away, so it asks first. Nothing on the phone is deleted
 * by it, but the next sign-in needs the password and the offline queue is gone with the session.
 */
@Composable
fun GsSignOutDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.border(1.2.dp, Gs.Gold, RoundedCornerShape(26.dp)),
        shape = RoundedCornerShape(26.dp),
        containerColor = Gs.Surface,
        title = { Text("تسجيل الخروج؟", color = Gs.Ink, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold) },
        text = {
            Text(
                "هتحتاج تسجل دخول تاني بباسوردك.",
                color = Gs.Muted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
        },
        confirmButton = {
            androidx.compose.material3.TextButton(modifier = Modifier.pressable(), onClick = onConfirm) {
                Text("اخرج", color = Color(0xFFB3261E), fontWeight = FontWeight.ExtraBold)
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(modifier = Modifier.pressable(), onClick = onDismiss) { Text("رجوع", color = Gs.Muted) }
        },
    )
}

/**
 * The drawer's content, pulled out of the shell so it can be rendered on its own and inspected.
 * It draws only: every action arrives as a callback, exactly as it did inside GsRoot.
 */
@Composable
fun GsDrawerBody(
    state: AppState,
    dark: Boolean,
    onToggleDark: () -> Unit,
    onSignOut: () -> Unit,
    onExtraShifts: () -> Unit,
    onEmployeeFile: () -> Unit = {},
) {
    // Reserve the footer inside the sheet. On short screens only the menu rows scroll; the logo
    // cannot be squeezed out by the list and remains inside the sheet's safe insets.
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(24.dp))
            Text(
                text = state.profile?.name ?: "",
                color = Gs.Ink,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            Spacer(Modifier.height(10.dp))
            Column(modifier = Modifier.padding(horizontal = 10.dp)) {
                GsDrawerSection("الحساب والإعدادات") {
                    GsDrawerRow(
                        icon = Icons.Filled.DarkMode,
                        title = "الوضع الليلي",
                        trailing = { GsDarkSwitch(dark = dark, onToggle = onToggleDark) },
                    )
                    GsDrawerRow(
                        icon = if (state.pendingSync > 0) Icons.Filled.CloudOff else Icons.Filled.CloudDone,
                        title = "المزامنة",
                        subtitle = if (state.pendingSync > 0) "بانتظار الإرسال: ${state.pendingSync}" else "كل شيء مُرسل",
                        color = if (state.pendingSync > 0) Color(0xFFEF6C00) else Color(0xFF2E7D32),
                    )
                    GsDrawerRow(
                        icon = Icons.Filled.Badge,
                        title = "ملف الموظف",
                        subtitle = "بياناتك الرسمية عند المكتب",
                        onClick = onEmployeeFile,
                    )
                    GsDrawerRow(
                        icon = Icons.Filled.Logout,
                        title = "تسجيل الخروج",
                        color = Color(0xFFC62828),
                        onClick = onSignOut,
                    )
                }
                GsDrawerSection("التطبيقات") {
                    GsDrawerRow(
                        icon = Icons.Filled.MoreTime,
                        title = "التطبيقات",
                        subtitle = "تابع طلباتك",
                        onClick = onExtraShifts,
                    )
                }
                GsDrawerSection("التطبيق") {
                    GsDrawerRow(
                        icon = Icons.Filled.Info,
                        title = "إصدار التطبيق",
                        subtitle = BuildConfig.VERSION_NAME,
                    )
                }
                // «و فين الينكات»: the «تابعنا» block from the Flutter drawer (widgets.dart, kSocialLinks and
                // SocialBadge): same five, same labels, same targets, same behaviour — a tap opens the address
                // in the phone's own browser. Nothing opens a dialog and nothing copies anything.
                GsDrawerSection("تابعنا") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        SOCIAL_LINKS.forEach { link -> SocialBadge(link) }
                    }
                }
            }
        }
        // «حط لوجو ستارك في القائمة الجانبية»: the studio that builds the app, credited at the bottom
        // of the drawer, small and quiet. The artwork is the one the login screen already ships.
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val dark = LocalGsDark.current
            Box(
                modifier =
                    if (dark) {
                        Modifier.clip(RoundedCornerShape(8.dp)).background(Color.White).padding(horizontal = 8.dp, vertical = 4.dp)
                    } else {
                        Modifier
                    },
            ) {
                AssetImage(path = "images/stark_logo.png", modifier = Modifier.height(20.dp).width(64.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

/** One social target, ported verbatim from the Flutter drawer's kSocialLinks. */
private data class SocialLink(
    val title: String,
    val url: String,
    val color: Color,
    val icon: ImageVector? = null,
    val letters: String? = null,
)

private val SOCIAL_LINKS =
    listOf(
        SocialLink("فيسبوك", "https://www.facebook.com/GoldenShine.Marble.eg/", Color(0xFF1877F2), icon = Icons.Filled.Facebook),
        SocialLink("لينكدإن", "https://www.linkedin.com/company/golden-shine-marble/", Color(0xFF0A66C2), letters = "in"),
        SocialLink("تيك توك", "https://www.tiktok.com/@golden.shine.marb", Color(0xFF111111), icon = Icons.Filled.MusicNote),
        SocialLink("واتساب", "https://wa.me/2034326988", Color(0xFF25D366), icon = Icons.Filled.Chat),
        SocialLink("الموقع", "https://golden-shine-marble.pages.dev", Color(0xFF0D2B45), icon = Icons.Filled.Language),
    )

/** A 40 dp round badge with the label under it, as the Flutter SocialBadge draws it at size 40. */
@Composable
private fun SocialBadge(link: SocialLink) {
    val context = LocalContext.current
    Column(
        modifier =
            Modifier
                .widthIn(min = 52.dp)
                .clickable {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(link.url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                }.padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(40.dp).clip(CircleShape).background(link.color),
            contentAlignment = Alignment.Center,
        ) {
            val icon = link.icon
            if (icon != null) {
                Icon(icon, contentDescription = link.title, tint = Color.White, modifier = Modifier.size(20.dp))
            } else {
                Text(link.letters.orEmpty(), color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(link.title, color = Gs.Muted, fontSize = 11.sp, maxLines = 1)
    }
}
