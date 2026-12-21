package com.goldenshine.employee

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.goldenshine.employee.ui.theme.Gs
import com.goldenshine.employee.ui.theme.GsTheme
import org.junit.Rule
import org.junit.Test

/** Three layouts of حسابي for Mohammed to choose from. Test-only: nothing here ships. */
class AccountVariantsTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            deviceConfig = DeviceConfig.PIXEL_6.copy(screenWidth = 1080, screenHeight = 2400, softButtons = false),
        )

    private fun shot(
        name: String,
        content: @Composable () -> Unit,
    ) {
        paparazzi.snapshot(name) {
            GsTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { content() }
            }
        }
    }

    @Composable
    private fun Header(title: String) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Gs.Surface)
                    .border(1.dp, Gs.Line, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text("‹", color = Gs.Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(12.dp))
            Text(title, color = Gs.Ink, fontSize = 22.sp, fontWeight = FontWeight.Black)
        }
    }

    @Composable
    private fun Card(content: @Composable ColumnScopeAlias.() -> Unit) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Gs.Surface)
                    .border(1.dp, Gs.Line, RoundedCornerShape(22.dp))
                    .padding(16.dp),
        ) { ColumnScopeAlias.content() }
    }

    private object ColumnScopeAlias

    @Composable
    private fun ChevronRow(
        label: String,
        value: String?,
        onClick: Boolean = true,
        danger: Boolean = false,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable(enabled = onClick) {}.padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                label,
                color = if (danger) Gs.Danger else Gs.Ink,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            if (value != null) Text(value, color = Gs.Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            if (onClick) {
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = null, tint = Gs.Muted, modifier = Modifier.size(18.dp))
            }
        }
    }

    @Composable
    private fun KV(
        label: String,
        value: String,
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
            Text(label, color = Gs.Muted, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Text(value, color = Gs.Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }

    @Composable
    private fun ProfileCard(compact: Boolean = false) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Gs.Surface)
                    .border(1.dp, Gs.Line, RoundedCornerShape(22.dp)),
        ) {
            Box(Modifier.fillMaxWidth().height(3.dp).background(Gs.Gold))
            Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(52.dp).clip(CircleShape).background(Gs.Navy), contentAlignment = Alignment.Center) {
                    Text("م", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("محمد راضي", color = Gs.Ink, fontSize = 17.sp, fontWeight = FontWeight.Black)
                    Text("فني • موقع سموحة", color = Gs.GoldDeep, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (!compact) Spacer(Modifier.height(0.dp))
        }
    }

    @Composable
    private fun StatTile(
        value: String,
        label: String,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Gs.Surface)
                    .border(1.dp, Gs.Line, RoundedCornerShape(18.dp))
                    .padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value, color = Gs.Ink, fontSize = 20.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(2.dp))
            Text(label, color = Gs.Muted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        }
    }

    @Composable
    private fun Divider() = Box(Modifier.fillMaxWidth().height(1.dp).background(Gs.Line))

    @Composable
    private fun SectionTitle(title: String) {
        Text(
            title,
            color = Gs.Muted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
        )
    }

    @Test
    fun variantA() =
        shot("acc-A") {
            Column(Modifier.fillMaxSize().background(Gs.Bg).verticalScroll(rememberScrollState())) {
                Header("حسابي")
                Column(Modifier.padding(horizontal = 16.dp)) {
                    ProfileCard()
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Box(Modifier.weight(1f)) { StatTile("0", "أيام الحضور") }
                        Box(Modifier.weight(1f)) { StatTile("9", "أيام الغياب") }
                        Box(Modifier.weight(1f)) { StatTile("1", "إجازة مدفوعة") }
                    }
                    Spacer(Modifier.height(14.dp))
                    SectionTitle("بياناتي")
                    Card {
                        KV("الموقع", "موقع سموحة")
                        KV("الموبايل", "01000000000")
                        KV("الوظيفة", "فني")
                        KV("الوردية", "صباحي")
                        KV("الإجازة الأسبوعية", "الجمعة")
                    }
                    Spacer(Modifier.height(14.dp))
                    SectionTitle("فلوسي وشغلي")
                    Card {
                        ChevronRow("راتبي", null)
                        Divider()
                        ChevronRow("ورديات إضافية", "—")
                        Divider()
                        ChevronRow("المصاريف", null)
                        Divider()
                        ChevronRow("بانتظار التأكيد", "0")
                        Divider()
                        ChevronRow("الإشعارات", "0")
                    }
                    Spacer(Modifier.height(14.dp))
                    SectionTitle("الحساب")
                    Card {
                        ChevronRow("تغيير كلمة السر", null)
                        Divider()
                        ChevronRow("الجهاز المرتبط", null)
                        Divider()
                        ChevronRow("تسجيل الخروج", null, danger = true)
                    }
                    Spacer(Modifier.height(20.dp))
                }
            }
        }

    @Test
    fun variantB() =
        shot("acc-B") {
            Column(Modifier.fillMaxSize().background(Gs.Bg).verticalScroll(rememberScrollState())) {
                Header("حسابي")
                Column(Modifier.padding(horizontal = 16.dp)) {
                    ProfileCard()
                    Spacer(Modifier.height(16.dp))
                    SectionTitle("حضوري")
                    Card {
                        ChevronRow("أيام الحضور", "0", onClick = false)
                        Divider()
                        ChevronRow("أيام الغياب", "9", onClick = false)
                        Divider()
                        ChevronRow("إجازة أسبوعية مدفوعة", "1", onClick = false)
                        Divider()
                        ChevronRow("ورديات إضافية", "—")
                        Divider()
                        ChevronRow("راتبي", null)
                    }
                    Spacer(Modifier.height(16.dp))
                    SectionTitle("بياناتي")
                    Card {
                        ChevronRow("الموقع", "موقع سموحة", onClick = false)
                        Divider()
                        ChevronRow("الموبايل", "01000000000", onClick = false)
                        Divider()
                        ChevronRow("الوظيفة", "فني", onClick = false)
                        Divider()
                        ChevronRow("الوردية", "صباحي", onClick = false)
                        Divider()
                        ChevronRow("الإجازة الأسبوعية", "الجمعة", onClick = false)
                    }
                    Spacer(Modifier.height(16.dp))
                    SectionTitle("طلباتي والإعدادات")
                    Card {
                        ChevronRow("المصاريف", null)
                        Divider()
                        ChevronRow("بانتظار تأكيد الاستلام", "0")
                        Divider()
                        ChevronRow("إشعارات غير مقروءة", "0")
                        Divider()
                        ChevronRow("تغيير كلمة السر", null)
                        Divider()
                        ChevronRow("الجهاز المرتبط", null)
                        Divider()
                        ChevronRow("تسجيل الخروج", null, danger = true)
                    }
                    Spacer(Modifier.height(20.dp))
                }
            }
        }

    @Test
    fun variantC() =
        shot("acc-C") {
            Column(Modifier.fillMaxSize().background(Gs.Bg).verticalScroll(rememberScrollState())) {
                Header("حسابي")
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(
                                    RoundedCornerShape(22.dp),
                                ).background(Gs.Surface)
                                .border(1.dp, Gs.Line, RoundedCornerShape(22.dp)),
                    ) {
                        Box(Modifier.fillMaxWidth().height(3.dp).background(Gs.Gold))
                        Column(Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(52.dp).clip(CircleShape).background(Gs.Navy), contentAlignment = Alignment.Center) {
                                    Text("م", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("محمد راضي", color = Gs.Ink, fontSize = 17.sp, fontWeight = FontWeight.Black)
                                    Text("فني • موقع سموحة", color = Gs.GoldDeep, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            Divider()
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("0", color = Gs.Ink, fontSize = 18.sp, fontWeight = FontWeight.Black)
                                    Text("حضور", color = Gs.Muted, fontSize = 11.sp)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("9", color = Gs.Ink, fontSize = 18.sp, fontWeight = FontWeight.Black)
                                    Text("غياب", color = Gs.Muted, fontSize = 11.sp)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("1", color = Gs.Ink, fontSize = 18.sp, fontWeight = FontWeight.Black)
                                    Text("إجازة مدفوعة", color = Gs.Muted, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Card {
                        KV("الموقع", "موقع سموحة")
                        KV("الموبايل", "01000000000")
                        KV("الوظيفة", "فني")
                        KV("الوردية", "صباحي")
                        KV("الإجازة الأسبوعية", "الجمعة")
                    }
                    Spacer(Modifier.height(14.dp))
                    Card {
                        ChevronRow("راتبي", null)
                        Divider()
                        ChevronRow("ورديات إضافية", "—")
                        Divider()
                        ChevronRow("المصاريف", null)
                        Divider()
                        ChevronRow("بانتظار تأكيد الاستلام", "0")
                        Divider()
                        ChevronRow("إشعارات غير مقروءة", "0")
                        Divider()
                        ChevronRow("تغيير كلمة السر", null)
                        Divider()
                        ChevronRow("الجهاز المرتبط", null)
                        Divider()
                        ChevronRow("تسجيل الخروج", null, danger = true)
                    }
                    Spacer(Modifier.height(20.dp))
                }
            }
        }

    // ---------------------------------------------------------------- palette he fixed
    private val navy = Color(0xFF0F2A44)
    private val navyDeep = Color(0xFF17324F)
    private val gold = Color(0xFFC9A227)
    private val goldLight = Color(0xFFD4AF37)
    private val greenBg = Color(0xFFE7F4EC)
    private val greenInk = Color(0xFF1E7A46)
    private val amberBg = Color(0xFFFDF3E1)
    private val amberInk = Color(0xFFA9761B)
    private val blueBg = Color(0xFFEAF0F7)
    private val blueInk = Color(0xFF0F2A44)
    private val redBg = Color(0xFFFDECEA)
    private val redInk = Color(0xFFB3261E)

    @Composable
    private fun IconChip(
        icon: ImageVector,
        bg: Color,
        tint: Color,
    ) {
        Box(Modifier.size(30.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(17.dp))
        }
    }

    @Composable
    private fun TintRow(
        icon: ImageVector,
        label: String,
        value: String?,
        bg: Color,
        tint: Color,
        chevron: Boolean = true,
        danger: Boolean = false,
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(enabled = chevron) {
                    }.padding(vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconChip(icon, bg, tint)
            Spacer(Modifier.width(10.dp))
            Text(
                label,
                color = if (danger) redInk else Gs.Ink,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            if (value != null) Text(value, color = if (danger) redInk else Gs.Ink, fontSize = 14.sp, fontWeight = FontWeight.Black)
            if (chevron) {
                Spacer(Modifier.width(4.dp))
                Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = null, tint = Gs.Muted, modifier = Modifier.size(16.dp))
            }
        }
    }

    @Composable
    private fun GoldRule() =
        Box(
            Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(gold)
                .padding(top = 0.dp),
        )

    @Composable
    private fun D(
        onOpenExpenses: () -> Unit = {},
        onOpenPayslip: () -> Unit = {},
    ) {
        Column(Modifier.fillMaxSize().background(Gs.Bg).verticalScroll(rememberScrollState())) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(Brush.linearGradient(listOf(navy, navyDeep)))
                            .padding(18.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(54.dp).clip(CircleShape).background(goldLight), contentAlignment = Alignment.Center) {
                            Text("م", color = navy, fontSize = 21.sp, fontWeight = FontWeight.Black)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("محمد راضي", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black)
                            Text("فني • موقع سموحة", color = goldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        listOf("0" to "حضور", "9" to "غياب", "1" to "إجازة").forEach { (v, l) ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(v, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
                                Text(l, color = Color(0xFFB9C6D4), fontSize = 11.sp)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Card {
                    TintRow(Icons.Filled.Person, "بياناتي", null, blueBg, blueInk, chevron = false)
                    KV("الموقع", "موقع سموحة")
                    KV("الموبايل", "01000000000")
                    KV("الوظيفة", "فني")
                    KV("الوردية", "صباحي")
                }
                Spacer(Modifier.height(14.dp))
                Card {
                    TintRow(Icons.Filled.Payments, "راتبي", null, amberBg, amberInk)
                    Divider()
                    TintRow(Icons.Filled.Schedule, "ورديات إضافية", "—", blueBg, blueInk)
                    Divider()
                    TintRow(Icons.Filled.ReceiptLong, "المصاريف", null, greenBg, greenInk)
                    Divider()
                    TintRow(Icons.Filled.CalendarMonth, "بانتظار التأكيد", "0", amberBg, amberInk)
                    Divider()
                    TintRow(Icons.Filled.Notifications, "الإشعارات", "0", blueBg, blueInk)
                }
                Spacer(Modifier.height(14.dp))
                Card {
                    TintRow(Icons.Filled.Lock, "تغيير كلمة السر", null, blueBg, blueInk)
                    Divider()
                    TintRow(Icons.Filled.Devices, "الجهاز المرتبط", null, blueBg, blueInk)
                    Divider()
                    TintRow(Icons.Filled.Logout, "تسجيل الخروج", null, redBg, redInk, danger = true)
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    @Test
    fun variantD() = shot("acc-D") { D() }

    @Test
    fun variantE() =
        shot("acc-E") {
            E()
        }

    @Test
    fun variantEWired() =
        shot("acc-E-wired") {
            E(onOpenExpenses = {}, onOpenPayslip = {})
        }

    @Composable
    private fun E(
        onOpenExpenses: () -> Unit = {},
        onOpenPayslip: () -> Unit = {},
    ) {
        Column(Modifier.fillMaxSize().background(Gs.Bg).verticalScroll(rememberScrollState())) {
            Header("حسابي")
            Column(Modifier.padding(horizontal = 16.dp)) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(
                            RoundedCornerShape(22.dp),
                        ).background(Gs.Surface)
                        .border(1.dp, Gs.Line, RoundedCornerShape(22.dp)),
                ) {
                    Box(Modifier.fillMaxWidth().height(4.dp).background(gold))
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(52.dp).clip(CircleShape).background(blueBg), contentAlignment = Alignment.Center) {
                            Text("م", color = navy, fontSize = 20.sp, fontWeight = FontWeight.Black)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("رياض احمد غريب", color = Gs.Ink, fontSize = 17.sp, fontWeight = FontWeight.Black)
                            Text("فني جلي • موقع سموحة", color = amberInk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Box(Modifier.weight(1f)) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(greenBg)
                                .padding(vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("0", color = greenInk, fontSize = 22.sp, fontWeight = FontWeight.Black)
                            Text("حضور", color = greenInk, fontSize = 11.sp)
                        }
                    }
                    Box(Modifier.weight(1f)) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(amberBg)
                                .padding(vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("9", color = amberInk, fontSize = 22.sp, fontWeight = FontWeight.Black)
                            Text("غياب", color = amberInk, fontSize = 11.sp)
                        }
                    }
                    Box(Modifier.weight(1f)) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(blueBg)
                                .padding(vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("1", color = blueInk, fontSize = 22.sp, fontWeight = FontWeight.Black)
                            Text("إجازة", color = blueInk, fontSize = 11.sp)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Box(Modifier.weight(1f)) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(blueBg)
                                .clickable {
                                    onOpenExpenses()
                                }.padding(vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("500 ج.م", color = blueInk, fontSize = 20.sp, fontWeight = FontWeight.Black)
                            Text("إجمالي المصاريف", color = blueInk, fontSize = 11.sp)
                        }
                    }
                    Box(Modifier.weight(1f)) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(redBg)
                                .clickable {
                                    onOpenPayslip()
                                }.padding(vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("50 ج.م", color = redInk, fontSize = 20.sp, fontWeight = FontWeight.Black)
                            Text("الجزاءات", color = redInk, fontSize = 11.sp)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                SectionTitle("بياناتي")
                GoldRule()
                Spacer(Modifier.height(6.dp))
                Card {
                    KV("الموقع", "موقع سموحة")
                    KV("الموبايل", "01000000000")
                    KV("الوظيفة", "فني جلي")
                    KV("الوردية", "صباحي")
                    KV("الإجازة الأسبوعية", "الجمعة")
                }
                Spacer(Modifier.height(16.dp))
                SectionTitle("فلوسي وشغلي")
                GoldRule()
                Spacer(Modifier.height(6.dp))
                Card {
                    TintRow(Icons.Filled.Payments, "راتبي", null, amberBg, amberInk)
                    Divider()
                    TintRow(Icons.Filled.Schedule, "ورديات إضافية", "—", blueBg, blueInk)
                    Divider()
                    TintRow(Icons.Filled.ReceiptLong, "المصاريف", null, greenBg, greenInk)
                    Divider()
                    TintRow(Icons.Filled.CalendarMonth, "بانتظار التأكيد", "0", amberBg, amberInk)
                    Divider()
                    TintRow(Icons.Filled.Notifications, "الإشعارات", "0", blueBg, blueInk)
                }
                Spacer(Modifier.height(16.dp))
                SectionTitle("الحساب")
                GoldRule()
                Spacer(Modifier.height(6.dp))
                Card {
                    TintRow(Icons.Filled.Lock, "تغيير كلمة السر", null, blueBg, blueInk)
                    Divider()
                    TintRow(Icons.Filled.Devices, "الجهاز المرتبط", null, blueBg, blueInk)
                    Divider()
                    TintRow(Icons.Filled.Logout, "تسجيل الخروج", null, redBg, redInk, danger = true)
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    @Test
    fun variantF() =
        shot("acc-F") {
            Column(Modifier.fillMaxSize().background(Gs.Bg).verticalScroll(rememberScrollState())) {
                Column(Modifier.fillMaxWidth().background(navy).padding(horizontal = 16.dp, vertical = 16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(52.dp).clip(CircleShape).background(goldLight), contentAlignment = Alignment.Center) {
                            Text("م", color = navy, fontSize = 20.sp, fontWeight = FontWeight.Black)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("محمد راضي", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black)
                            Text("فني • موقع سموحة", color = Color(0xFFB9C6D4), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        listOf("0" to "حضور", "9" to "غياب", "1" to "إجازة").forEach { (v, l) ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(v, color = goldLight, fontSize = 16.sp, fontWeight = FontWeight.Black)
                                Spacer(Modifier.width(4.dp))
                                Text(l, color = Color(0xFFB9C6D4), fontSize = 11.sp)
                            }
                        }
                    }
                }
                Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(gold)
                            .padding(18.dp),
                    ) {
                        Text("راتبي", color = navy, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text("12,400 ج.م", color = navy, fontSize = 26.sp, fontWeight = FontWeight.Black)
                        Text("الشهر الحالي", color = Color(0xFF3A2F00), fontSize = 11.sp)
                    }
                    Spacer(Modifier.height(14.dp))
                    Card {
                        TintRow(Icons.Filled.Schedule, "ورديات إضافية", "—", blueBg, blueInk)
                        Divider()
                        TintRow(Icons.Filled.ReceiptLong, "المصاريف", null, greenBg, greenInk)
                        Divider()
                        TintRow(Icons.Filled.CalendarMonth, "بانتظار التأكيد", "0", amberBg, amberInk)
                        Divider()
                        TintRow(Icons.Filled.Notifications, "الإشعارات", "0", blueBg, blueInk)
                    }
                    Spacer(Modifier.height(14.dp))
                    Card {
                        KV("الموقع", "موقع سموحة")
                        KV("الموبايل", "01000000000")
                        KV("الوظيفة", "فني")
                        KV("الوردية", "صباحي")
                    }
                    Spacer(Modifier.height(14.dp))
                    Card {
                        TintRow(Icons.Filled.Lock, "تغيير كلمة السر", null, blueBg, blueInk)
                        Divider()
                        TintRow(Icons.Filled.Devices, "الجهاز المرتبط", null, blueBg, blueInk)
                        Divider()
                        TintRow(Icons.Filled.Logout, "تسجيل الخروج", null, redBg, redInk, danger = true)
                    }
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
}
