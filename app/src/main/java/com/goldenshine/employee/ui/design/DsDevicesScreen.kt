package com.goldenshine.employee.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldenshine.employee.core.GsText
import com.goldenshine.employee.domain.DeviceRow
import com.goldenshine.employee.ui.components.pressable
import com.goldenshine.employee.ui.theme.CairoFamily
import kotlinx.coroutines.launch

/**
 * «الأجهزة المسجلة» (approved render 90, 16 Dec 2026). The list comes from `my_devices()`, the phone
 * the app is running on is marked «هذا الجهاز», and the other rows carry «إزالة» through
 * `remove_my_device`. «إزالة كل الأجهزة» clears the account's list.
 */
@Composable
fun DsDevicesScreen(
    thisDeviceId: String,
    onLoad: suspend () -> List<DeviceRow>?,
    onRemove: suspend (DeviceRow) -> Int?,
    onRemoveAll: suspend () -> Int?,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var rows by remember { mutableStateOf<List<DeviceRow>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun load() {
        scope.launch { rows = onLoad() }
    }

    LaunchedEffect(Unit) { rows = onLoad() }

    fun remove(row: DeviceRow) {
        if (busy) return
        busy = true
        message = null
        scope.launch {
            val removed = onRemove(row)
            message = if (removed == null) "تعذر إزالة الجهاز، جرّب تاني" else null
            rows = onLoad()
            busy = false
        }
    }

    fun removeAll() {
        if (busy) return
        busy = true
        message = null
        scope.launch {
            val removed = onRemoveAll()
            message = if (removed == null) "تعذر إزالة الأجهزة، جرّب تاني" else null
            rows = onLoad()
            busy = false
        }
    }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(D.page)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        DsTopBar(title = "الأجهزة المسجلة", onBack = onBack)
        Spacer(Modifier.height(14.dp))

        val list = rows
        when {
            list == null ->
                DsCard(modifier = Modifier.fillMaxWidth(), padding = 18.dp) {
                    Text(
                        text = "بنقرا أجهزتك...",
                        color = D.muted,
                        fontFamily = CairoFamily,
                        fontSize = 13.sp,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                    )
                }
            list.isEmpty() ->
                DsCard(modifier = Modifier.fillMaxWidth(), padding = 18.dp) {
                    Text(
                        text = "مفيش أجهزة مسجلة على حسابك.",
                        color = D.muted,
                        fontFamily = CairoFamily,
                        fontSize = 13.sp,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                    )
                }
            else ->
                DsCard(modifier = Modifier.fillMaxWidth(), padding = 14.dp) {
                    list.forEachIndexed { index, row ->
                        if (index > 0) DsHairline()
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (row.deviceId == thisDeviceId) {
                                DsChip("هذا الجهاز", ChipKind.OK, fontSize = 11)
                            } else {
                                Text(
                                    text = "إزالة",
                                    color = D.redInk,
                                    fontFamily = CairoFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Normal,
                                    modifier =
                                        Modifier
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(D.redBg)
                                            .pressable()
                                            .clickable(enabled = !busy) { remove(row) }
                                            .padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = row.label.ifBlank { "جهاز" },
                                    color = D.ink,
                                    fontFamily = CairoFamily,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Normal,
                                )
                                Text(
                                    text = "آخر دخول " + GsText.humanStamp(row.lastSeenAt ?: row.createdAt ?: ""),
                                    color = D.muted,
                                    fontFamily = CairoFamily,
                                    fontSize = 11.sp,
                                )
                            }
                            Spacer(Modifier.width(9.dp))
                            DsIconTile(Icons.Outlined.PhoneAndroid, D.purpleDeep, D.tile)
                        }
                    }
                }
        }

        Spacer(Modifier.height(14.dp))
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(D.card)
                    .border(1.dp, D.redInk.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                    .pressable()
                    .clickable(enabled = !busy) { removeAll() },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "إزالة كل الأجهزة",
                color = D.redInk,
                fontFamily = CairoFamily,
                fontSize = 16.sp,
                fontWeight = FontWeight.Normal,
            )
        }
        val note = message
        if (note != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = note,
                color = D.amberInk,
                fontFamily = CairoFamily,
                fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
        }
    }
}
