package com.goldenshine.employee.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldenshine.employee.domain.Objection
import com.goldenshine.employee.ui.theme.CairoFamily

/**
 * One line of the day's summary inside the objection sheet. Built from the card that was pressed, so
 * the sheet can never say a figure the card did not say.
 */
data class ObjectionLine(
    val icon: ImageVector,
    val label: String,
    val value: String,
    val valueColor: Color,
)

/**
 * 18 Dec 2026, his approved render (نسخة أ): a long press on a day card opens this sheet from the
 * bottom — the day in the title, the day's own figures in a grey block, a box for the reason, one
 * green button «إرسال الاعتراض» and «إلغاء» under it.
 *
 * It draws only. The reason is the caller's state, and the send is the caller's call to the server;
 * a refusal comes back here as [error] and the sheet stays open with the reason still in the box.
 */
@Composable
fun DsObjectionSheet(
    title: String,
    lines: List<ObjectionLine>,
    note: String,
    onNote: (String) -> Unit,
    busy: Boolean,
    error: String?,
    onSubmit: () -> Unit,
    onCancel: () -> Unit,
) {
    val green = Color(0xFF2DB35C)
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 22.dp),
    ) {
        Text(
            text = title,
            color = D.ink,
            fontFamily = CairoFamily,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(14.dp))

        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    // 18 Dec 2026: the block is a plain grey, never the lavender the rest of the design
                    // uses for pills — his rule is no purple anywhere.
                    .background(if (D.dark) Color(0xFF232326) else Color(0xFFF4F4F5))
                    .padding(horizontal = 12.dp, vertical = 4.dp),
        ) {
            lines.forEach { line ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(line.icon, contentDescription = null, tint = D.muted, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = line.label,
                        color = D.ink,
                        fontFamily = CairoFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = line.value,
                        color = line.valueColor,
                        fontFamily = CairoFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 110.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(D.card)
                    .border(1.dp, green, RoundedCornerShape(16.dp))
                    .padding(12.dp),
        ) {
            if (note.isEmpty()) {
                Text(
                    text = "اكتب سبب الاعتراض",
                    color = D.muted,
                    fontFamily = CairoFamily,
                    fontSize = 13.sp,
                )
            }
            BasicTextField(
                value = note,
                onValueChange = onNote,
                textStyle =
                    TextStyle(
                        color = D.ink,
                        fontFamily = CairoFamily,
                        fontSize = 13.sp,
                    ),
                cursorBrush = SolidColor(green),
                modifier = Modifier.fillMaxWidth().heightIn(min = 90.dp),
            )
        }

        if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = error,
                color = D.redInk,
                fontFamily = CairoFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(14.dp))

        val enabled = Objection.canSend(note, busy)
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (enabled) green else green.copy(alpha = 0.45f))
                    .clickable(enabled = enabled) { onSubmit() }
                    .padding(vertical = 15.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (busy) "بيتبعت…" else "إرسال الاعتراض",
                color = Color.White,
                fontFamily = CairoFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        Spacer(Modifier.height(10.dp))
        Text(
            text = "إلغاء",
            color = D.muted,
            fontFamily = CairoFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clickable(enabled = !busy) { onCancel() }.padding(vertical = 6.dp),
        )
    }
}

/** «١٠ ديسمبر» — the day as the rest of the design writes it, never 12/12/2026. */
fun objectionDayLabel(day: String): String {
    val parts = day.split("-")
    if (parts.size != 3) return day
    val months =
        listOf(
            "يناير",
            "فبراير",
            "مارس",
            "أبريل",
            "مايو",
            "يونيو",
            "يوليو",
            "أغسطس",
            "سبتمبر",
            "أكتوبر",
            "نوفمبر",
            "ديسمبر",
        )
    val month = parts[1].toIntOrNull()?.takeIf { it in 1..12 } ?: return day
    val number = parts[2].toIntOrNull() ?: return day
    val arabic = number.toString().map { if (it in '0'..'9') '٠' + (it - '0') else it }.joinToString("")
    return "$arabic ${months[month - 1]}"
}
