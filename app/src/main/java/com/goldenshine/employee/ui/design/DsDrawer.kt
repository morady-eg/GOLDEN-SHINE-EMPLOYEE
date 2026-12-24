package com.goldenshine.employee.ui.design

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Scale
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldenshine.employee.R
import com.goldenshine.employee.data.AppState
import com.goldenshine.employee.ui.components.AssetImage
import com.goldenshine.employee.ui.theme.CairoFamily

/**
 * The drawer behind the menu button: who he is, five rows, and the studio's credit at the foot.
 *
 * Everything the old drawer could do is still here. ملف الموظف and محادثة الفريق and التطبيقات
 * moved to the profile screen, which is the only place with room for them in this design; nothing was
 * dropped.
 */
@Composable
fun DsDrawerBody(
    state: AppState,
    dark: Boolean,
    onToggleDark: () -> Unit,
    onProfile: () -> Unit,
    onChangePassword: () -> Unit,
    onPenalties: () -> Unit,
    onLeaves: () -> Unit,
    onObjections: () -> Unit = {},
    onPayslip: () -> Unit,
    onSignOut: () -> Unit,
) {
    val me = state.profile
    val site = me?.siteId?.let { state.siteNameOf(it) }.orEmpty()
    Column(modifier = Modifier.fillMaxSize().background(D.appBar)) {
        Spacer(Modifier.height(28.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DsAvatar(me?.name.orEmpty(), size = 60.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = me?.name.orEmpty(),
                    color = D.ink,
                    fontFamily = CairoFamily,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Normal,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = listOf(me?.jobTitle.orEmpty(), site).filter { it.isNotBlank() }.joinToString(" · "),
                    color = D.muted,
                    fontFamily = CairoFamily,
                    fontSize = 11.5.sp,
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .height(1.dp)
                .background(D.line),
        )
        Spacer(Modifier.height(10.dp))
        Column(modifier = Modifier.padding(horizontal = 10.dp)) {
            DrawerRow(Icons.Outlined.Person, "الملف الشخصي", onProfile)
            DrawerRow(Icons.Filled.Lock, "تغيير كلمة المرور", onChangePassword)
            DrawerRow(Icons.Outlined.Scale, "قائمة الجزاءات", onPenalties)
            DrawerRow(Icons.Outlined.CalendarMonth, "الأجازات", onLeaves)
            // 23 Dec 2026, محمد: اعتراضاته وحالة كل واحد، جنب الأجازات.
            DrawerRow(Icons.Outlined.ReportProblem, "اعتراضاتي", onObjections)
            DrawerRow(Icons.Outlined.Description, "كشف المرتب", onPayslip)
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.DarkMode, contentDescription = null, tint = D.ink, modifier = Modifier.size(21.dp))
                Spacer(Modifier.width(12.dp))
                Text("الوضع الليلي", color = D.ink, fontFamily = CairoFamily, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.weight(1f))
                Switch(
                    checked = dark,
                    onCheckedChange = { onToggleDark() },
                    colors =
                        SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = D.purple,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = if (D.dark) Color(0xFF3A3450) else Color(0xFFDCD8EA),
                            uncheckedBorderColor = Color.Transparent,
                        ),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .height(1.dp)
                .background(D.line),
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable { onSignOut() }
                    .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = D.redInk, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text("تسجيل الخروج", color = D.redInk, fontFamily = CairoFamily, fontSize = 14.sp, fontWeight = FontWeight.Normal)
        }
        Spacer(Modifier.weight(1f))
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            AssetImage(
                path = if (D.dark) "images/stark_logo_light.png" else "images/stark_logo.png",
                modifier = Modifier.height(34.dp).width(110.dp),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "جميع الحقوق محفوظة لجولدن شاين 2026",
                color = D.muted,
                fontFamily = CairoFamily,
                fontSize = 10.5.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            // The five marks, right to left as the design draws them: LinkedIn, TikTok,
            // Instagram, Facebook, then the site. In an RTL row the first child is the rightmost.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                SocialSquare(R.drawable.ic_brand_linkedin, "لينكدإن", "https://www.linkedin.com/company/golden-shine-marble/")
                SocialSquare(R.drawable.ic_brand_tiktok, "تيك توك", "https://www.tiktok.com/@golden.shine.marb")
                SocialSquare(R.drawable.ic_brand_instagram, "إنستجرام", "https://golden-shine-marble.pages.dev/")
                SocialSquare(R.drawable.ic_brand_facebook, "فيسبوك", "https://www.facebook.com/GoldenShine.Marble.eg/")
                SocialSquare(R.drawable.ic_brand_globe, "الموقع", "https://golden-shine-marble.pages.dev")
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun DrawerRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { onClick() }
                .padding(horizontal = 10.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = D.ink, modifier = Modifier.size(21.dp))
        Spacer(Modifier.width(12.dp))
        Text(title, color = D.ink, fontFamily = CairoFamily, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun SocialSquare(
    icon: Int,
    label: String,
    url: String,
) {
    val context = LocalContext.current
    Box(
        modifier =
            Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(D.pill)
                .clickable {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(icon),
            contentDescription = label,
            colorFilter = ColorFilter.tint(D.pillInk),
            modifier = Modifier.size(17.dp),
        )
    }
}
