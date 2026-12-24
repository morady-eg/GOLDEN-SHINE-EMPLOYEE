package com.goldenshine.employee.ui.design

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldenshine.employee.core.GsText
import com.goldenshine.employee.domain.ChainRow
import com.goldenshine.employee.ui.components.pressable
import com.goldenshine.employee.ui.theme.CairoFamily

/**
 * «تأكيد استلام المصاريف» — 17 Dec 2026, his decision: the window appears the moment an advance reaches
 * stage 2 with `received_at` empty, sits in the middle of a dimmed screen (not a bottom sheet), and has
 * one green button and nothing else — no cancel, no X, no «بعدين».
 *
 * The screen computes nothing: the amount, the reference and the counter all come from the server rows
 * the caller passes in, and the confirm goes straight to `advance_confirm_receipt(p_id)`.
 */
@Composable
fun DsAckDialog(
    row: ChainRow,
    index: Int,
    total: Int,
    busy: Boolean,
    error: String?,
    onConfirm: () -> Unit,
) {
    val dark = D.dark
    val card = if (dark) Color(0xFF1B1B1B) else Color.White
    val ink = if (dark) Color(0xFFF2F2F2) else Color(0xFF14110C)
    val muted = if (dark) Color(0xFF9C9C9C) else Color(0xFF8C8779)
    val green = Color(0xFF2DB35C)
    val softGreen = if (dark) Color(0xFF13301E) else Color(0xFFE3F4E9)
    val pill = if (dark) Color(0xFF262626) else Color(0xFFF1F6EE)

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.62f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 26.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(card)
                    .padding(horizontal = 22.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (total > 1) {
                Text(
                    // RLM first: without it the two numbers and «من» come out in the wrong order in RTL.
                    text = "\u200F$index من $total",
                    color = muted,
                    fontFamily = CairoFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(10.dp))
            }
            Box(
                modifier = Modifier.size(64.dp).clip(CircleShape).background(softGreen),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.ReceiptLong,
                    contentDescription = null,
                    tint = green,
                    modifier = Modifier.size(30.dp),
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "تأكيد استلام المصاريف",
                color = ink,
                fontFamily = CairoFamily,
                fontSize = 17.sp,
                fontWeight = FontWeight.Normal,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                // 17 Dec 2026, his correction: the currency is «EGP» everywhere, never «ج.م».
                text = GsText.egpOrDash(if (row.amountKnown) row.amount else null),
                color = ink,
                fontFamily = CairoFamily,
                fontSize = 30.sp,
                fontWeight = FontWeight.Normal,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.Center) {
                Box(
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(pill)
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    Text(
                        // 20 Dec 2026: «مصاريف معتمدة — اختيار» كانت بتطلع بزيادة «اختيار» من نص السيرفر.
                        // البيل بياخد الاسم الأول بس.
                        text =
                            if (row.detail.isBlank()) {
                                "مصاريف"
                            } else {
                                row.detail.substringBefore("—").substringBefore(" - ").trim().ifBlank { "مصاريف" }
                            },
                        color = green,
                        fontFamily = CairoFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Normal,
                    )
                }
            }
            val ref = row.ref
            if (!ref.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = ref,
                    color = muted,
                    fontFamily = CairoFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
            val message = error
            if (message != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = message,
                    color = Color(0xFFD14343),
                    fontFamily = CairoFamily,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(20.dp))
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(green)
                        .pressable()
                        // 20 Dec 2026, تقرير محمد: «أكدت الاستلام» مابيعملش حاجة. كان الشكل بس بدون
                        // نداء — الزرار بقى بينادي تأكيد الاستلام فعلاً، ومقفول وهو بيرسل.
                        .clickable(enabled = !busy) { onConfirm() },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (busy) "بنأكد..." else "أكدت الاستلام",
                    color = Color.White,
                    fontFamily = CairoFamily,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Normal,
                )
            }
        }
    }
}
