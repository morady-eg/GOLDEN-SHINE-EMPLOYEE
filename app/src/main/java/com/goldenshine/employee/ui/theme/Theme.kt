package com.goldenshine.employee.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.goldenshine.employee.R

/**
 * The approved Golden Shine look, transcribed from the Flutter theme so the two apps are the same
 * design and not a redesign: navy ink, gold accent, white cards with a soft border and a 22dp radius,
 * a white app bar with the screen title centred under a gold line, and Cairo for all Arabic text.
 */
object Gs {
    val Navy = Color(0xFF0D2B45)
    val NavyDark = Color(0xFF081E31)
    val Blue = Color(0xFF1E88E5)
    val Gold = Color(0xFFD4AF37)
    val GoldDeep = Color(0xFFB8902E)
    val Success = Color(0xFF2E7D32)
    val Warning = Color(0xFFEF6C00)
    val Danger = Color(0xFFC62828)

    // Light values, kept so anything that reads them directly keeps its meaning.
    val BgLight = Color(0xFFF6F5F2)
    val SurfaceLight = Color(0xFFFFFFFF)
    val SurfaceAltLight = Color(0xFFF1F5FA)
    val LineLight = Color(0xFFE4EAF2)
    val MutedLight = Color(0xFF5B6675)
    val InkLight = Color(0xFF0D2B45)

    // Dark values, the same navy family one step deeper.
    val BgDark = Color(0xFF0C141C)

    // Home's own page tone: the Flutter home background (#EEEDE9) in light, one step deeper than the
    // cards in dark so the cards still read as cards.
    val PageLight = Color(0xFFEEEDE9)
    val PageDark = Color(0xFF0B1219)
    val SurfaceDark = Color(0xFF14202C)
    val SurfaceAltDark = Color(0xFF1B2836)
    val LineDark = Color(0xFF25323F)
    val MutedDark = Color(0xFF9FB0C2)
    val InkDark = Color(0xFFEAF0F7)

    // These six resolve per theme. Before this they were fixed constants: the dark switch changed
    // MaterialTheme while every screen kept painting the light values, which is why dark mode "did not
    // work" on his phone even though the switch was wired.
    val Bg: Color
        @Composable @ReadOnlyComposable
        get() = if (LocalGsDark.current) BgDark else BgLight
    val Page: Color
        @Composable @ReadOnlyComposable
        get() = if (LocalGsDark.current) PageDark else PageLight
    val Surface: Color
        @Composable @ReadOnlyComposable
        get() = if (LocalGsDark.current) SurfaceDark else SurfaceLight
    val SurfaceAlt: Color
        @Composable @ReadOnlyComposable
        get() = if (LocalGsDark.current) SurfaceAltDark else SurfaceAltLight
    val Line: Color
        @Composable @ReadOnlyComposable
        get() = if (LocalGsDark.current) LineDark else LineLight
    val Muted: Color
        @Composable @ReadOnlyComposable
        get() = if (LocalGsDark.current) MutedDark else MutedLight
    val Ink: Color
        @Composable @ReadOnlyComposable
        get() = if (LocalGsDark.current) InkDark else InkLight

    // The check-in card's own palette (marble card, approved for the technician build).
    val MarblePaper = Color(0xFFFAF9F6)
    val MarbleLine = Color(0xFFE6E1D7)
    val MarbleSand = Color(0xFF8A7B4E)
    val MarbleStone = Color(0xFF5F5B50)
    val CheckInGreen = Color(0xFF1E9E5A)
}

val CairoFamily =
    FontFamily(
        Font(R.font.cairo_regular, FontWeight.Normal),
        Font(R.font.cairo_semibold, FontWeight.Normal),
        Font(R.font.cairo_bold, FontWeight.Normal),
    )

/**
 * Built inside the theme, not as a constant: a top-level Typography captured the light ink and every
 * Text that did not pass its own colour stayed navy in dark mode. In light mode Ink resolves to the
 * same #0D2B45 as before, so nothing about the approved light look moves.
 */
@Composable
private fun gsTypography(): Typography =
    Typography(
        titleLarge = TextStyle(fontFamily = CairoFamily, fontWeight = FontWeight.Normal, fontSize = 19.sp, color = Gs.Ink),
        titleMedium = TextStyle(fontFamily = CairoFamily, fontWeight = FontWeight.Normal, fontSize = 16.sp, color = Gs.Ink),
        bodyLarge = TextStyle(fontFamily = CairoFamily, fontWeight = FontWeight.Normal, fontSize = 15.sp, color = Gs.Ink),
        bodyMedium = TextStyle(fontFamily = CairoFamily, fontWeight = FontWeight.Normal, fontSize = 13.sp, color = Gs.Ink),
        bodySmall = TextStyle(fontFamily = CairoFamily, fontWeight = FontWeight.Normal, fontSize = 11.5.sp, color = Gs.Muted),
        labelLarge = TextStyle(fontFamily = CairoFamily, fontWeight = FontWeight.Normal, fontSize = 15.sp),
    )

/** Which palette the six dynamic tokens resolve to. Provided once by [GsTheme]. */
val LocalGsDark = staticCompositionLocalOf { false }

/**
 * C7: the Flutter app starts on ThemeMode.light and only switches when the user asks; following the
 * phone's dark setting made the whole app look different from the one the staff know.
 */
@Composable
fun GsTheme(
    dark: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colors =
        if (dark) {
            darkColorScheme(
                primary = Gs.Gold,
                onPrimary = Gs.Navy,
                background = Color(0xFF0C141C),
                onBackground = Color(0xFFEAF0F7),
                surface = Color(0xFF14202C),
                onSurface = Color(0xFFEAF0F7),
            )
        } else {
            lightColorScheme(
                primary = Gs.Navy,
                onPrimary = Color.White,
                secondary = Gs.Gold,
                onSecondary = Gs.Navy,
                background = Gs.Bg,
                onBackground = Gs.Ink,
                surface = Gs.Surface,
                onSurface = Gs.Ink,
                error = Gs.Danger,
            )
        }
    CompositionLocalProvider(LocalGsDark provides dark) {
        MaterialTheme(colorScheme = colors, typography = gsTypography(), content = content)
    }
}
