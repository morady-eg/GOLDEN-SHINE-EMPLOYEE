package com.goldenshine.employee.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldenshine.employee.ui.theme.CairoFamily
import com.goldenshine.employee.ui.theme.Gs
import com.goldenshine.employee.ui.theme.LocalGsDark

/**
 * The approved header, to the Flutter app's numbers: 80 dp, page-coloured (not white), a round 34x34
 * back button alone on the top row, and the page title big (22 sp w800) on its own line under it,
 * start-aligned. No gold line here - the Flutter header has none, and every inner screen in the old
 * app is framed by this, so this one widget is most of what makes the two apps look alike.
 */
@Composable
fun GsBigHeader(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .background(Gs.Bg)
                .padding(start = 16.dp, end = 16.dp, top = 8.dp)
                .heightIn(min = 80.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(34.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                Box(
                    modifier =
                        Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(Gs.Surface)
                            .border(1.dp, if (LocalGsDark.current) Gs.Line else Color(0xFFEDF0F3), RoundedCornerShape(11.dp))
                            .clickable { onBack() },
                    contentAlignment = Alignment.Center,
                ) {
                    // Flutter pins the chevron to the left even in RTL, so this matches it.
                    Icon(
                        Icons.Filled.ChevronLeft,
                        contentDescription = "رجوع",
                        tint = if (LocalGsDark.current) Gs.Ink else Color(0xFF0B2545),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = title,
            color = if (LocalGsDark.current) Gs.Ink else Color(0xFF0B2545),
            fontSize = 22.sp,
            fontWeight = FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
    }
}

/** The Flutter input look: filled #F5F8FC, radius 20, a gold focused border. */
@Composable
fun gsFieldColors(): TextFieldColors {
    val dark = LocalGsDark.current
    val fill = if (dark) Gs.SurfaceAlt else Color(0xFFF5F8FC)
    val text = if (dark) Gs.Ink else Gs.Navy
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = fill,
        unfocusedContainerColor = fill,
        disabledContainerColor = fill,
        focusedBorderColor = Gs.Gold,
        // On the page a filled pill with no edge disappears; the light app keeps a hairline, dark
        // mode gets its own line colour so the field still reads as a field.
        unfocusedBorderColor = if (dark) Gs.Line else Color(0xFFE4EAF2),
        disabledBorderColor = if (dark) Gs.Line else Color(0xFFE4EAF2),
        focusedLabelColor = Gs.GoldDeep,
        unfocusedLabelColor = Gs.Muted,
        cursorColor = text,
        focusedTextColor = text,
        unfocusedTextColor = text,
    )
}

/** The white card with the soft border every screen uses for its sections. */
@Composable
fun GsCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                // Flutter's CardTheme: elevation 1.5 with a soft navy shadow. Without it every card in
                // this build reads flatter than the app he is used to.
                .shadow(1.5.dp, RoundedCornerShape(22.dp), ambientColor = Color(0x1F0D2B45), spotColor = Color(0x1F0D2B45))
                .clip(RoundedCornerShape(22.dp))
                .background(Gs.Surface)
                .border(1.dp, Gs.Line, RoundedCornerShape(22.dp))
                .padding(16.dp),
        content = content,
    )
}

/** A card whose right edge carries the status colour, as in the materials and attendance lists. */
@Composable
fun StatusChip(
    text: String,
    color: Color,
) {
    Box(
        modifier =
            Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(color.copy(alpha = 0.12f))
                .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(text = text, color = color, fontSize = 11.5.sp, fontWeight = FontWeight.Normal, fontFamily = CairoFamily)
    }
}

@Composable
fun GsEmpty(
    icon: ImageVector,
    text: String,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 60.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, tint = Gs.Muted, modifier = Modifier.size(42.dp))
        Spacer(Modifier.height(10.dp))
        Text(text, color = Gs.Muted, fontWeight = FontWeight.Normal, textAlign = TextAlign.Center)
    }
}

/**
 * Shown while the app is reading from the cache, still owes the server a write, or read so much that
 * a paged read hit its documented maximum. The last case is not a network state: it names the read that
 * stopped and says that data is short, so a truncated answer is never mistaken for the whole set.
 */
@Composable
fun OfflineBanner(
    servedFromCache: Boolean,
    pendingSync: Int,
    truncated: List<String> = emptyList(),
) {
    if (!servedFromCache && pendingSync == 0 && truncated.isEmpty()) return
    val text =
        when {
            pendingSync > 0 && servedFromCache -> "بدون اتصال • بانتظار الإرسال: $pendingSync • بتشوف آخر بيانات محفوظة"
            pendingSync > 0 -> "بانتظار الإرسال: $pendingSync • سيُعاد الإرسال تلقائيا عند توفر الإنترنت"
            servedFromCache && truncated.isEmpty() -> "لا يوجد اتصال • بتشوف آخر بيانات محفوظة على الجهاز"
            truncated.isNotEmpty() && !servedFromCache ->
                "قراءة ${truncated.joinToString("، ")} وصلت للحد الأقصى • البيانات ناقصة"
            else ->
                "لا يوجد اتصال • وقراءة ${truncated.joinToString("، ")} ناقصة"
        }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Gs.Warning.copy(alpha = 0.12f))
                .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = text, color = Gs.Warning, fontSize = 12.sp, fontWeight = FontWeight.Normal, textAlign = TextAlign.Center)
    }
}
