package com.goldenshine.admin

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * The admin palette, taken from the Flutter theme the admin app ships today (`theme.dart`, the
 * non-employee branch): navy and gold on white, brand blue for actions. The technician app
 * deliberately uses a different, lighter palette; this one is the admin look and does not change.
 */
object GsAdmin {
    val Navy = Color(0xFF0D2B45)
    val NavyDark = Color(0xFF081E31)
    val Blue = Color(0xFF1E88E5)
    val BlueDark = Color(0xFF1565C0)
    val Gold = Color(0xFFD4AF37)
    val Silver = Color(0xFFC0C8D2)
    val Bg = Color(0xFFF3F6FA)
    val Card = Color(0xFFFFFFFF)
    val Success = Color(0xFF2E7D32)
    val Warning = Color(0xFFEF6C00)
    val Danger = Color(0xFFC62828)
    val Ink = Color(0xFF0D2B45)
    val Muted = Color(0xFF5B6675)
    val Line = Color(0xFFE8EDF4)
    val Field = Color(0xFFF5F8FC)
    /** Disabled controls: a navy-tinted grey, so a disabled button still reads as part of the palette. */
    val Disabled = Color(0xFF8FA3B8)

    // The approved home screen (option ج, 15 Dec 2026) adds a warm paper ground and a light panel
    // colour behind the section lists; the two tints belong to the section icons and their badges.
    val Warm = Color(0xFFEEEDE9)
    val Panel = Color(0xFFF6F8FB)
    val IconBox = Color(0xFFE9EEF2)
    val TintBlue = Color(0xFFD7E5F6)
    val TintTeal = Color(0xFFD3E8E8)
    val Divider = Color(0xFFE7EAED)
    val Hairline = Color(0xFFE4EAF2)
    val BarIdle = Color(0xFF8D949F)
    /** The count badge on the bell and on the bar: the approved render's red, not the error red. */
    val BadgeRed = Color(0xFFDE3C34)
    /** The pale ring around Gold on the home screen, as the approved render draws it. */
    val GoldPale = Color(0xFFE9D9A6)
    /** The bar ring around Gold: lighter at the top, deeper at the bottom and right. */
    val GoldRingTop = Color(0xFFE9CD71)
    val GoldRingBottom = Color(0xFFC09930)
    /** The section row chevron and the glyph inside a teal row icon. */
    val Chevron = Color(0xFF9AA6B4)
    val TealInk = Color(0xFF00897B)

    // The approvals design (15 Dec 2026): a warm gold pill and tile on the warm ground, the same
    // ink the design uses for every gold surface, and the quiet red of the reject button.
    val GoldPill = Color(0xFFFBF3DF)
    val GoldInk = Color(0xFF8A6A00)
    val GoldTile = Color(0xFFF5EEDD)
    val GoldGlyph = Color(0xFFB8860B)
    val RejectInk = Color(0xFFA5453A)
    val RejectLine = Color(0xFFEFDCD8)
}

val CairoFamily = FontFamily(
    Font(R.font.cairo_regular, FontWeight.Normal),
    Font(R.font.cairo_semibold, FontWeight.SemiBold),
    Font(R.font.cairo_bold, FontWeight.Bold),
    // Cairo's own 800 and 900 instances, cut from the variable font the design pack ships, because
    // the approved screens ask for ExtraBold and Black and the static pack stops at Bold.
    Font(R.font.cairo_extrabold, FontWeight.ExtraBold),
    Font(R.font.cairo_black, FontWeight.Black),
)

private val AdminTypography = Typography(
    titleLarge = TextStyle(fontFamily = CairoFamily, fontWeight = FontWeight.Bold, fontSize = 19.sp),
    titleMedium = TextStyle(fontFamily = CairoFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp),
    bodyLarge = TextStyle(fontFamily = CairoFamily, fontWeight = FontWeight.Normal, fontSize = 15.sp),
    bodyMedium = TextStyle(fontFamily = CairoFamily, fontWeight = FontWeight.Medium, fontSize = 13.5.sp),
    bodySmall = TextStyle(fontFamily = CairoFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp),
    labelLarge = TextStyle(fontFamily = CairoFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp),
)

@Composable
fun AdminTheme(content: @Composable () -> Unit) {
    // The admin app is light-only on purpose: it is a work tool and the current app is light.
    isSystemInDarkTheme()
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = GsAdmin.Navy,
            onPrimary = Color.White,
            secondary = GsAdmin.Gold,
            onSecondary = GsAdmin.Navy,
            background = GsAdmin.Bg,
            onBackground = GsAdmin.Ink,
            surface = GsAdmin.Card,
            onSurface = GsAdmin.Ink,
            error = GsAdmin.Danger,
        ),
        typography = AdminTypography,
        content = content,
    )
}
