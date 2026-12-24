package com.goldenshine.employee.ui.design

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldenshine.employee.R
import com.goldenshine.employee.ui.components.pressable
import com.goldenshine.employee.ui.theme.CairoFamily
import com.goldenshine.employee.ui.theme.LocalGsDark
import java.util.Locale

/**
 * The approved design package, as tokens and parts.
 *
 * Every colour here was sampled from the owner's own PNGs (light and dark), so the two themes are the
 * same screen in two palettes rather than a light screen with a filter over it. Nothing in this file
 * knows about the server: the screens above it pass text and callbacks in.
 */
object D {
    // Light palette, sampled from the design PNGs.
    // 20 Dec 2026 — قرار محمد: مفيش بنفسجي في التطبيق. الخلفية كريمي زي باقي الشاشات،
    // والسطح الرمادي بقى كريمي محايد، والنص الغامق بني هادي بدل البنفسجي.
    private val LPage = Color(0xFFFFFFFF)
    private val LAppBar = Color(0xFFFFFFFF)
    private val LCard = Color(0xFFFFFFFF)
    private val LPill = Color(0xFFF2F4F7)
    private val LPillInk = Color(0xFF4B5563)
    private val LNameChip = Color(0xFFEFF1F5)
    private val LInk = Color(0xFF232426)
    private val LMuted = Color(0xFF8A8D94)
    private val LLine = Color(0xFFE6E8EC)

    // Dark palette, same screens.
    private val DPage = Color(0xFF12101B)
    private val DAppBar = Color(0xFF14111D)
    private val DCard = Color(0xFF1E1A2B)
    private val DPill = Color(0xFF2A2440)
    private val DPillInk = Color(0xFFCBBDF5)
    private val DNameChip = Color(0xFF2F2749)
    private val DInk = Color(0xFFEFEAF9)
    private val DMuted = Color(0xFF9A98A8)
    private val DLine = Color(0xFF241F33)

    val dark: Boolean
        @Composable @ReadOnlyComposable
        get() = LocalGsDark.current

    val page: Color
        @Composable @ReadOnlyComposable
        get() = if (dark) DPage else LPage
    val appBar: Color
        @Composable @ReadOnlyComposable
        get() = if (dark) DAppBar else LAppBar
    val card: Color
        @Composable @ReadOnlyComposable
        get() = if (dark) DCard else LCard
    val pill: Color
        @Composable @ReadOnlyComposable
        get() = if (dark) DPill else LPill
    val pillInk: Color
        @Composable @ReadOnlyComposable
        get() = if (dark) DPillInk else LPillInk
    val nameChip: Color
        @Composable @ReadOnlyComposable
        get() = if (dark) DNameChip else LNameChip
    val ink: Color
        @Composable @ReadOnlyComposable
        get() = if (dark) DInk else LInk
    val muted: Color
        @Composable @ReadOnlyComposable
        get() = if (dark) DMuted else LMuted
    val line: Color
        @Composable @ReadOnlyComposable
        get() = if (dark) DLine else LLine
    val navBar: Color
        @Composable @ReadOnlyComposable
        get() = if (dark) Color(0xFF1A1626) else Color.White

    /** The green the primary buttons and the summary cards carry. */
    val green: Color
        @Composable @ReadOnlyComposable
        get() = if (dark) Color(0xFF0E8F6B) else Color(0xFF2CB45A)
    val deepGreen: Color
        @Composable @ReadOnlyComposable
        get() = if (dark) Color(0xFF0E8F6B) else Color(0xFF008163)

    /** Amber "waiting" chips. */
    val amberBg: Color
        @Composable @ReadOnlyComposable
        get() = if (dark) Color(0xFF3A2F14) else Color(0xFFFFE8B3)
    val amberInk: Color
        @Composable @ReadOnlyComposable
        get() = if (dark) Color(0xFFE8BB52) else Color(0xFFA97A00)

    /** Green "done" chips, and the check-in state. */
    val okBg: Color
        @Composable @ReadOnlyComposable
        get() = if (dark) Color(0xFF123A2B) else Color(0xFFE2F7EA)
    val okInk: Color
        @Composable @ReadOnlyComposable
        get() = if (dark) Color(0xFF34D399) else Color(0xFF12864A)

    val redBg: Color
        @Composable @ReadOnlyComposable
        get() = if (dark) Color(0xFF3B1E1E) else Color(0xFFFDE7DD)
    val redInk: Color
        @Composable @ReadOnlyComposable
        get() = if (dark) Color(0xFFF87171) else Color(0xFFD93A31)

    /** The clock's own blue, so «عدد الساعات» never borrows the money colours. */
    val blueInk: Color
        @Composable @ReadOnlyComposable
        get() = if (dark) Color(0xFF7FB2FF) else Color(0xFF2563EB)

    // 17 Dec 2026, his rule: no purple anywhere in the app. Both names stay so no call site breaks,
    // but they now resolve to the brand green — the active tab, the month picker, the icon tiles.
    val purple: Color
        @Composable @ReadOnlyComposable
        get() = Color(0xFF2DB35C)
    val purpleDeep: Color
        @Composable @ReadOnlyComposable
        get() = Color(0xFF2DB35C)

    /** The soft tile behind a row's leading icon. */
    val tile: Color
        @Composable @ReadOnlyComposable
        get() = if (dark) Color(0xFF2A2440) else Color(0xFFF5F2FF)
    val tileGreen: Color
        @Composable @ReadOnlyComposable
        get() = if (dark) Color(0xFF123A2B) else Color(0xFFE2F7EA)
    val tileAmber: Color
        @Composable @ReadOnlyComposable
        get() = if (dark) Color(0xFF3A2F14) else Color(0xFFFFE8B3)
    val tileBlue: Color
        @Composable @ReadOnlyComposable
        get() = if (dark) Color(0xFF1B2A3E) else Color(0xFFE3F0FF)
    val tileRed: Color
        @Composable @ReadOnlyComposable
        get() = if (dark) Color(0xFF3B1E1E) else Color(0xFFFDE7DD)

    /** The calendar's three states. */
    val presentBg: Color
        @Composable @ReadOnlyComposable
        get() = if (dark) Color(0xFF123A2B) else Color(0xFFD9F2E4)
    val presentInk: Color
        @Composable @ReadOnlyComposable
        get() = if (dark) Color(0xFF34D399) else Color(0xFF0B8A4D)
    val absentBg: Color
        @Composable @ReadOnlyComposable
        get() = if (dark) Color(0xFF3B1E1E) else Color(0xFFFBDCD9)
    val absentInk: Color
        @Composable @ReadOnlyComposable
        get() = if (dark) Color(0xFFF87171) else Color(0xFFD93A31)
    val leaveBg: Color
        @Composable @ReadOnlyComposable
        get() = if (dark) Color(0xFF2A2536) else Color(0xFFE8E5F1)
    val leaveInk: Color
        @Composable @ReadOnlyComposable
        get() = if (dark) Color(0xFF9A98A8) else Color(0xFF6B6880)

    val unreadBg: Color
        @Composable @ReadOnlyComposable
        get() = if (dark) Color(0xFF241D38) else Color(0xFFF0EBFF)

    // Numbers and money, in the design's own shape: Latin digits with a thin separator.
    fun money(value: Double): String {
        val n = if (value == value.toLong().toDouble()) value.toLong().toString() else String.format(Locale.ROOT, "%.2f", value)
        val grouped = n.replace(',', '.')
        return grouped
    }

    /**
     * 2026-12-16 -> 16/12/2026. ولو جاله طابع زمني كامل (`2026-12-20T02:58:45+00:00`) بياخد
     * جزء التاريخ بس — ده اللي كان بيطبع «20T02:58:45…/12/2026» على الشاشة.
     */
    fun dayLabel(day: String): String {
        val dateOnly = day.take(10)
        val parts = dateOnly.split("-")
        return if (parts.size == 3) "${parts[2]}/${parts[1]}/${parts[0]}" else day
    }
}

// ---------------------------------------------------------------- top bar

/**
 * The bar every signed-in screen wears: the bell on the left, the studio's logo in the middle, and the
 * menu (or a back arrow) on the right. A screen with a name puts it under the logo, centred, which is
 * what the owner asked for on الإشعارات and what every other named screen does.
 */
@Composable
fun DsTopBar(
    title: String? = null,
    onBell: (() -> Unit)? = null,
    onMenu: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    unread: Int = 0,
) {
    Column(modifier = Modifier.fillMaxWidth().background(D.appBar)) {
        Row(
            modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The design's order, in a right-to-left row: the menu (or the back arrow) sits on the
            // right, the bell on the left, the logo in the middle.
            Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                when {
                    onBack != null ->
                        Box(
                            modifier = Modifier.size(40.dp).clip(CircleShape).clickable { onBack() },
                            contentAlignment = Alignment.Center,
                        ) {
                            // The design draws the back arrow pointing left, even in a right-to-left
                            // layout, so this one is deliberately not auto-mirrored.
                            Icon(
                                imageVector = Icons.Filled.ArrowBack,
                                contentDescription = "رجوع",
                                tint = D.ink,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    onMenu != null ->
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
                }
            }
            // 19 Dec 2026, his decision: «شيل اسم ستارك من الشاشات خليها في القائمة الجانبية فقط».
            // The header keeps the menu on the right and the bell on the left, and the middle stays
            // empty. The logo lives in the side menu alone (DsDrawer.kt).
            Spacer(Modifier.weight(1f))
            Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                if (onBell != null) {
                    Box(
                        modifier = Modifier.size(40.dp).clip(CircleShape).clickable { onBell() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsNone,
                            contentDescription = "الإشعارات",
                            tint = D.ink,
                            modifier = Modifier.size(26.dp),
                        )
                        if (unread > 0) {
                            Box(
                                modifier =
                                    Modifier
                                        .align(Alignment.TopStart)
                                        .padding(top = 6.dp, start = 4.dp)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(D.redInk),
                            )
                        }
                    }
                }
            }
        }
        if (title != null) {
            Text(
                text = title,
                color = D.ink,
                fontFamily = CairoFamily,
                fontSize = 18.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.Normal,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
            )
        }
    }
}

// ---------------------------------------------------------------- bottom bar

/** The four destinations of the design's bar, in the order they sit on the screen. */
enum class DsTab { EXPENSE, LEAVES, LOG, FINGER }

/**
 * The four-item bar. The icons are the owner's own artwork, cut out of the design PNG at their exact
 * pixel size and tinted per state, so the fingerprint is the same fingerprint and nothing is stretched.
 */
@Composable
fun DsBottomBar(
    /** 22 Dec 2026 — `null` لشاشة مش تاب (الملف الشخصي، الكشف، الجزاءات): مفيش تاب بيتضيّأ غلط. */
    current: DsTab?,
    onSelect: (DsTab) -> Unit,
    bottomInset: Int = 0,
) {
    Column(modifier = Modifier.fillMaxWidth().background(D.navBar)) {
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(D.line))
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    // 23 Dec 2026 — أسماء التابات كانت بتتقص من تحت. ارتفاع أوسع وسطر أطول.
                    .height((64 + bottomInset).dp)
                    .padding(bottom = bottomInset.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DsBarSlot(
                // 23 Dec 2026, محمد: كلمة واحدة للحضور في التطبيق كله.
                "الحضور",
                R.drawable.ic_finger_glyph,
                22.dp,
                24.dp,
                current == DsTab.FINGER,
                Modifier.weight(1f),
            ) { onSelect(DsTab.FINGER) }
            DsBarSlot("السجل", R.drawable.nav_log, 22.dp, 22.dp, current == DsTab.LOG, Modifier.weight(1f)) { onSelect(DsTab.LOG) }
            DsBarSlot(
                "الأجازات",
                R.drawable.nav_leaves,
                22.dp,
                22.dp,
                current == DsTab.LEAVES,
                Modifier.weight(1f),
            ) { onSelect(DsTab.LEAVES) }
            DsBarSlot(
                // 23 Dec 2026, محمد: نفس كلمة التاب ونفس كلمة الشاشة.
                "المصاريف",
                R.drawable.nav_expense,
                22.dp,
                22.dp,
                current == DsTab.EXPENSE,
                Modifier.weight(1f),
            ) { onSelect(DsTab.EXPENSE) }
        }
    }
}

@Composable
private fun DsBarSlot(
    label: String,
    icon: Int,
    iconWidth: Dp,
    iconHeight: Dp,
    active: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    // 18 Dec 2026, his bar: one calm grey for the four items, green for the selected one.
    val tint = if (active) D.purple else Color(0xFF6E7681)
    Column(
        modifier = modifier.height(64.dp).clickable { onClick() },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = Modifier.height(24.dp), contentAlignment = Alignment.Center) {
            Image(
                painter = painterResource(icon),
                contentDescription = label,
                colorFilter = ColorFilter.tint(tint),
                modifier = Modifier.width(iconWidth).height(iconHeight),
            )
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            color = tint,
            fontFamily = CairoFamily,
            fontSize = 10.5.sp,
            // 23 Dec 2026 — السطر كان بيقص الحروف النازلة (ج، ح، خ، ر). مساحة كافية للخط.
            lineHeight = 17.sp,
            fontWeight = if (active) FontWeight.Normal else FontWeight.Normal,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Visible,
        )
    }
}

// ---------------------------------------------------------------- parts

/** A white (dark: near-black) rounded card, the shape every block on every screen uses. */
@Composable
fun DsCard(
    modifier: Modifier = Modifier,
    padding: Dp = 16.dp,
    radius: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(radius))
                .background(D.card)
                .border(1.dp, D.line, RoundedCornerShape(radius))
                .padding(padding),
        content = content,
    )
}

/** The soft lavender line the card uses for date, place and shift. */
@Composable
fun DsPill(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(D.okBg)
                .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = D.okInk, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            color = D.okInk,
            fontFamily = CairoFamily,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A status chip. NAME is the employee's own name; the rest are the design's four states. */
/**
 * 23 Dec 2026, محمد: أرقام الأيام والتواريخ في الكروت والتابات كلها بحجم واحد، في مكان واحد —
 * التغيير هنا بيتطبق على السجل والمصاريف والجزاءات والمكافآت والتطبيقات والإجازات والتقويم وكشف الشهر.
 */
object GsType {
    /** تاريخ اليوم في هيدر الكروت. */
    val dayNumber = 14.sp

    /** 23 Dec 2026, محمد: أرقام أيام التقويم أكبر من الهيدر درجة، والخلايا أطول معاها. */
    val calendarDay = 15.sp
    val calendarCellHeight = 38
}

enum class ChipKind { NAME, AMBER, OK, RED, SOFT, GREY, CANCEL }

/**
 * 23 Dec 2026, محمد: أربعة ألوان للحالة بس — نفس ألوان التقويم بالحرف، في مكان واحد:
 * أخضر = حضور · أحمر = غياب · رمادي = راحة/محايد · أمبر = مراجعة.
 * التقويم والدليل وكل شيب حالة بياخدوا من هنا، فمفيش لون خامس يظهر بالغلط.
 */
object StatusPalette {
    val present: Color @Composable get() = D.presentInk
    val absent: Color @Composable get() = D.absentInk
    val rest: Color @Composable get() = if (D.dark) Color(0xFF6F6B80) else Color(0xFFB0ADC0)
    val review: Color @Composable get() = D.amberInk
}

/**
 * 23 Dec 2026, محمد: الكلمة اللي بتتكتب في الشيب هي اللي بتحدد لونه — مهما كان مصدرها
 * (السيرفر أو الشاشة). «ملغي» رمادي، «مرفوض» أحمر، «معتمد» أخضر، «معلق» أمبر.
 */
fun kindOfWord(word: String): ChipKind =
    when {
        word.contains("ملغي") || word.contains("ملغى") || word.contains("ملغ") -> ChipKind.GREY
        word.contains("مرفوض") -> ChipKind.RED
        word.contains("معتمد") || word.contains("مكتمل") -> ChipKind.OK
        word.contains("معلق") || word.contains("انتظار") || word.contains("مستني") -> ChipKind.AMBER
        else -> ChipKind.GREY
    }

@Composable
fun DsChip(
    text: String,
    kind: ChipKind,
    modifier: Modifier = Modifier,
    // 23 Dec 2026 — محمد: الشيبات أصغر شوية، بنفس الشكل واللون في كل الشاشات.
    fontSize: Int = 11,
) {
    val bg =
        when (kind) {
            // 20 Dec 2026 — شيب الاسم بقى كريمي محايد بدل البنفسجي اللي كان غريب عن الشاشة.
            ChipKind.NAME -> D.pill
            ChipKind.AMBER -> D.amberBg
            ChipKind.OK -> D.okBg
            ChipKind.RED -> D.redBg
            ChipKind.SOFT -> D.okBg
            // 20 Dec 2026, محمد: «بانتظار الموافقة» رمادي فاتح، و«ملغي من الموظف» أحمر فاتح.
            ChipKind.GREY -> if (D.dark) Color(0xFF2A2E36) else Color(0xFFF2F4F7)
            ChipKind.CANCEL -> if (D.dark) Color(0xFF3B1E1E) else Color(0xFFFDECEA)
        }
    val fg =
        when (kind) {
            ChipKind.NAME -> D.ink
            ChipKind.AMBER -> D.amberInk
            ChipKind.OK -> D.okInk
            ChipKind.RED -> D.redInk
            ChipKind.SOFT -> D.okInk
            ChipKind.GREY -> if (D.dark) Color(0xFFB9BDC7) else Color(0xFF6B7280)
            ChipKind.CANCEL -> if (D.dark) Color(0xFFF0A8A2) else Color(0xFFD9716A)
        }
    Text(
        text = text,
        color = fg,
        fontFamily = CairoFamily,
        fontSize = fontSize.sp,
        fontWeight = FontWeight.Normal,
        maxLines = 1,
        modifier =
            modifier
                .clip(RoundedCornerShape(9.dp))
                .background(bg)
                .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** A section heading, right aligned, the size the design uses above each block. */
@Composable
fun DsSection(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        color = D.ink,
        fontFamily = CairoFamily,
        fontSize = 15.sp,
        fontWeight = FontWeight.Normal,
        textAlign = TextAlign.Start,
        modifier = modifier.fillMaxWidth().padding(vertical = 8.dp),
    )
}

/** The deep-green summary card the log, leaves and expenses screens open with. */
@Composable
fun DsGreenCard(
    label: String,
    value: String,
    sub: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(D.deepGreen)
                .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 16 Dec 2026, the card he approved: the name on the right, its icon beside it, and the
        // amount alone at the far left.
        // Right to left, exactly as he approved it: the icon first (far right), then the name, then
        // the amount alone at the far left.
        // 18 Dec 2026, his crop: the amount at the far left, then the name, then the icon at the far
        // right. Only the currency changed (IQD → EGP); the card's shape and colours did not.
        if (trailing != null) {
            trailing()
            Spacer(Modifier.width(12.dp))
        }
        Column {
            Text(label, color = Color.White, fontFamily = CairoFamily, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            if (sub != null) {
                Spacer(Modifier.height(2.dp))
                Text(sub, color = Color.White.copy(alpha = 0.85f), fontFamily = CairoFamily, fontSize = 11.5.sp)
            }
        }
        Spacer(Modifier.weight(1f))
        Text(
            text = value,
            color = Color.White,
            fontFamily = CairoFamily,
            fontSize = 20.sp,
            fontWeight = FontWeight.Normal,
        )
    }
}

/** The small rounded square that carries a row's icon. */
@Composable
fun DsIconTile(
    icon: ImageVector,
    tint: Color,
    bg: Color,
    size: Dp = 30.dp,
    iconSize: Dp = 17.dp,
) {
    Box(
        modifier = Modifier.size(size).clip(RoundedCornerShape(9.dp)).background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
    }
}

/**
 * One labelled line inside a card: the tile and the label on the right, the value on the left, which
 * is how every card in the design reads.
 */
@Composable
fun DsRow(
    icon: ImageVector,
    label: String,
    value: String,
    valueColor: Color = D.ink,
    tileTint: Color = D.purpleDeep,
    tileBg: Color = D.tile,
    valueBold: Boolean = true,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DsIconTile(icon, tileTint, tileBg)
        Spacer(Modifier.width(9.dp))
        Text(
            text = label,
            color = if (D.dark) D.ink else Color(0xFF3C3C44),
            fontFamily = CairoFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = value,
            color = valueColor,
            fontFamily = CairoFamily,
            fontSize = 13.sp,
            fontWeight = if (valueBold) FontWeight.Normal else FontWeight.Normal,
            textAlign = TextAlign.End,
            // 20 Dec 2026, تقرير محمد: سطر «ملاحظات» كان بيتقطع («محتاج»). القيمة بتاخد المساحة
            // الفاضية وتلف على أكتر من سطر بدل ما تتقص.
            modifier = Modifier.weight(1f),
        )
    }
}

/** The hairline between rows, inset from both edges as the design draws it. */
@Composable
fun DsHairline(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxWidth().height(1.dp).background(D.line))
}

/**
 * The employee's picture.
 *
 * The bundled default (res/drawable-nodpi/avatar_default.png, 512×512, square with the subject
 * centred) stands in until the person sets a photo of their own, so it is drawn from inside the APK:
 * it appears instantly, needs no network, and is the same everywhere the avatar is drawn. A photo
 * that fails to load falls back to this image — never to a letter and never to an empty frame.
 */
@Composable
fun DsAvatar(
    name: String,
    size: Dp = 64.dp,
    ring: Color = D.purple,
    photo: android.graphics.Bitmap? = null,
) {
    Box(
        modifier =
            Modifier
                .size(size)
                .clip(CircleShape)
                .background(D.pill)
                .border(2.dp, ring.copy(alpha = 0.5f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (photo != null) {
            androidx.compose.foundation.Image(
                bitmap = photo.asImageBitmap(),
                contentDescription = name.ifBlank { "صورة الموظف" },
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            androidx.compose.foundation.Image(
                painter = painterResource(com.goldenshine.employee.R.drawable.avatar_default),
                contentDescription = name.ifBlank { "صورة الموظف" },
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** The one primary button in the design: full width, 46 dp, the design's green. */
@Composable
fun DsPrimaryButton(
    text: String,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    // 18 Dec 2026: his approved expense screen wants this button taller with bigger type; every other
    // caller keeps the original 46dp / 16sp / 14dp shape through these defaults.
    height: androidx.compose.ui.unit.Dp = 46.dp,
    fontSize: androidx.compose.ui.unit.TextUnit = 16.sp,
    radius: androidx.compose.ui.unit.Dp = 14.dp,
    // 18 Dec 2026: the delete button of a confirmation window is red in his approved design.
    color: Color = Color(0xFF2DB35C),
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(height)
                .clip(RoundedCornerShape(radius))
                // 16 Dec 2026, his rule: every primary button is this green — no purple anywhere.
                .background(if (enabled) color else D.muted.copy(alpha = 0.35f))
                .pressable()
                .clickable(enabled = enabled) { onClick() },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = Color.White, fontFamily = CairoFamily, fontSize = fontSize, fontWeight = FontWeight.Normal)
    }
}

/** A row of the log's small chips, used where a card's header carries two of them. */
@Composable
fun RowScope.DsHeaderChip(
    text: String,
    kind: ChipKind,
) {
    DsChip(text, kind, modifier = Modifier.align(Alignment.CenterVertically), fontSize = 11)
}
