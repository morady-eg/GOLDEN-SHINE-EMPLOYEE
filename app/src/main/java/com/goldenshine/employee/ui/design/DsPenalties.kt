package com.goldenshine.employee.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldenshine.employee.ui.components.GsPullRefreshScreen
import com.goldenshine.employee.ui.theme.CairoFamily
import kotlinx.coroutines.launch

/**
 * الجزاءات: the company's approved ladder, which is what the design shows. The employee's own
 * penalties for the month are money, and money is on السجل; this screen is the rulebook he can point
 * at when one is applied.
 *
 * 20 Dec 2026, قرار محمد: اللائحة كلها من السيرفر (`penalty_items_list`) — مفيش بند مكتوب في التطبيق.
 * والشاشة بتفرّق بين تلات حالات: بتجيب، والنداء فشل (رسالة + إعادة محاولة)، وفاضية فعلًا.
 */
@Composable
fun DsPenaltiesScreen(
    unread: Int,
    onBell: () -> Unit,
    onBack: () -> Unit,
    onRefresh: suspend () -> Unit = {},
    catalog: List<com.goldenshine.employee.domain.PenaltyItem> = emptyList(),
    loading: Boolean = false,
    error: String? = null,
    onRetry: suspend () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var retrying by remember { mutableStateOf(false) }
    GsPullRefreshScreen(
        onRefresh = onRefresh,
        failure = { null },
    ) {
        Column(modifier = Modifier.fillMaxSize().background(D.page)) {
            DsTopBar(onBell = onBell, onBack = onBack, unread = unread)
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp),
            ) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "الجزاءات",
                    color = D.ink,
                    fontFamily = CairoFamily,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Normal,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "اللائحة المعتمدة داخل الشركة، وتتطبق على كل الموظفين.",
                    color = D.muted,
                    fontFamily = CairoFamily,
                    fontSize = 12.5.sp,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(14.dp))
                when {
                    error != null -> {
                        DsCard(modifier = Modifier.fillMaxWidth(), padding = 16.dp) {
                            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "مش قادر أجيب لائحة الجزاءات من السيرفر",
                                    color = D.redInk,
                                    fontFamily = CairoFamily,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Normal,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = error,
                                    color = D.muted,
                                    fontFamily = CairoFamily,
                                    fontSize = 11.5.sp,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Spacer(Modifier.height(12.dp))
                                DsPrimaryButton(
                                    text = if (retrying) "بنحاول..." else "إعادة المحاولة",
                                    enabled = !retrying,
                                    height = 46.dp,
                                    fontSize = 14.sp,
                                    radius = 12.dp,
                                    onClick = {
                                        retrying = true
                                        scope.launch {
                                            onRetry()
                                            retrying = false
                                        }
                                    },
                                )
                            }
                        }
                    }
                    loading && catalog.isEmpty() -> {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "بنجيب اللائحة من السيرفر…",
                                color = D.muted,
                                fontFamily = CairoFamily,
                                fontSize = 12.5.sp,
                            )
                        }
                    }
                    catalog.isEmpty() -> DsNotice("مفيش لائحة جزاءات على السيرفر لحد دلوقتي.")
                    else ->
                        catalog.forEach { item ->
                            DsCard(modifier = Modifier.padding(bottom = 8.dp), padding = 14.dp) {
                                // 20 Dec 2026, تقرير محمد: اسم البند كان بيتصادم مع شيب القيمة ويتقص.
                                // الاسم بياخد السطر كامل ويلف، والشيب على سطر تحته في مساحته.
                                Row(verticalAlignment = Alignment.Top) {
                                    DsIconTile(Icons.Outlined.Gavel, D.purpleDeep, D.tile, size = 34.dp, iconSize = 18.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.titleAr,
                                            color = D.ink,
                                            fontFamily = CairoFamily,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            textAlign = TextAlign.Start,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        DsChip(item.valueText, if (item.fixedValue) ChipKind.AMBER else ChipKind.SOFT, fontSize = 11)
                                    }
                                }
                            }
                        }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "الجزاء بيتخصم من صافي الشهر، وهتلاقيه في السجل بالتاريخ والمبلغ.",
                    color = D.muted,
                    fontFamily = CairoFamily,
                    fontSize = 11.5.sp,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
