package com.goldenshine.employee.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Facebook
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.MoreTime
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Badge
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldenshine.employee.data.AppState
import com.goldenshine.employee.ui.theme.Gs
import com.goldenshine.employee.ui.theme.LocalGsDark

@Composable
fun ShippedDrawerBody(
    state: AppState,
    dark: Boolean,
    onToggleDark: () -> Unit,
    onSignOut: () -> Unit,
    onTeamChat: () -> Unit,
    onExtraShifts: () -> Unit,
    onPrivateMessages: () -> Unit = {},
    onEmployeeFile: () -> Unit = {},
) {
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
        GsDrawerSection("التواصل") {
            GsDrawerRow(
                icon = Icons.Filled.Forum,
                title = "محادثة الفريق",
                subtitle = "مجموعة المشرف العام",
                onClick = onTeamChat,
            )
            GsDrawerRow(
                icon = Icons.Filled.Chat,
                title = "الرسائل الخاصة",
                subtitle = "محادثات فردية",
                onClick = onPrivateMessages,
            )
        }
        GsDrawerSection("الورديات الإضافية") {
            GsDrawerRow(
                icon = Icons.Filled.MoreTime,
                title = "الورديات الإضافية",
                subtitle = "تابع طلباتك",
                onClick = onExtraShifts,
            )
        }
        GsDrawerSection("التطبيق") {
            GsDrawerRow(
                icon = Icons.Filled.Info,
                title = "إصدار التطبيق",
                subtitle = "2.27.13",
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
                ORIGINAL_SOCIAL_LINKS.forEach { link -> OriginalSocialBadge(link) }
            }
        }

        // «حط لوجو ستارك في القائمة الجانبية»: the studio that builds the app, credited at the bottom
        // of the drawer, small and quiet. The artwork is the one the login screen already ships.
        Spacer(Modifier.height(18.dp))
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
        Spacer(Modifier.height(14.dp))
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

private val ORIGINAL_SOCIAL_LINKS =
    listOf(
        SocialLink("فيسبوك", "https://www.facebook.com/GoldenShine.Marble.eg/", Color(0xFF1877F2), icon = Icons.Filled.Facebook),
        SocialLink("لينكدإن", "https://www.linkedin.com/company/golden-shine-marble/", Color(0xFF0A66C2), letters = "in"),
        SocialLink("تيك توك", "https://www.tiktok.com/@golden.shine.marb", Color(0xFF111111), icon = Icons.Filled.MusicNote),
        SocialLink("واتساب", "https://wa.me/2034326988", Color(0xFF25D366), icon = Icons.Filled.Chat),
        SocialLink("الموقع", "https://golden-shine-marble.pages.dev", Color(0xFF0D2B45), icon = Icons.Filled.Language),
    )

/** A 40 dp round badge with the label under it, as the Flutter SocialBadge draws it at size 40. */
@Composable
private fun OriginalSocialBadge(link: SocialLink) {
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
