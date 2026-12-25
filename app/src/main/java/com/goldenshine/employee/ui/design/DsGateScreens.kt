package com.goldenshine.employee.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldenshine.employee.core.GsText
import com.goldenshine.employee.data.UpdateInstaller
import com.goldenshine.employee.domain.AppUpdateRow
import com.goldenshine.employee.domain.ChainRow
import com.goldenshine.employee.ui.components.AssetImage
import com.goldenshine.employee.ui.components.pressable
import com.goldenshine.employee.ui.theme.CairoFamily
import kotlinx.coroutines.launch

/**
 * «تحديث مطلوب» (approved render 86, 16 Dec 2026): the gate that stands between an old build and the
 * app. The wordmark, one green circle with an arrow, the two version rows and one green button.
 *
 * The render also draws a «الحجم» row. `app_updates` carries no size column, and a size guessed here
 * would be a number nobody can check, so the row is left out until the server has the field.
 */
@Composable
fun DsForceUpdateScreen(
    update: AppUpdateRow,
    installedBuild: Int,
    installedVersion: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fileName = "goldenshine-" + update.version.replace('.', '-') + ".apk"
    val verificationReady = update.sha256.matches(Regex("^[0-9a-fA-F]{64}$")) && update.url.startsWith("https://", ignoreCase = true)
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun download() {
        if (busy) return
        if (!verificationReady) {
            error = "التحديث مش جاهز للتثبيت: بصمة SHA-256 غير موجودة أو غير صحيحة."
            return
        }
        busy = true
        error = null
        scope.launch {
            val result = UpdateInstaller.downloadAndVerify(context, update.url, fileName, update.sha256)
            result
                .onSuccess { uri -> error = UpdateInstaller.installVerified(context, uri) }
                .onFailure { failure -> error = failure.message ?: "فشل تنزيل التحديث أو التحقق منه" }
            busy = false
        }
    }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(D.page)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 34.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AssetImage(path = "images/logo_full_t.png", modifier = Modifier.width(130.dp).height(102.dp))
        Spacer(Modifier.height(30.dp))
        Box(
            modifier = Modifier.size(132.dp).clip(CircleShape).background(D.tileGreen),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.ArrowUpward, contentDescription = null, tint = D.okInk, modifier = Modifier.size(38.dp))
        }
        Spacer(Modifier.height(22.dp))
        Text(
            text = "تحديث مطلوب",
            color = D.ink,
            fontFamily = CairoFamily,
            fontSize = 22.sp,
            fontWeight = FontWeight.Normal,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(22.dp))
        DsCard(modifier = Modifier.fillMaxWidth(), padding = 16.dp) {
            // Version strings are Latin: the LRM keeps «2.28.17-demo» reading in that order inside an RTL row.
            DsRow(Icons.Outlined.SystemUpdate, "الإصدار الحالي", "\u200E$installedVersion\u200E")
            DsHairline()
            DsRow(Icons.Outlined.SystemUpdate, "الإصدار الجديد", "\u200E${update.version}\u200E", valueColor = D.okInk)
            if (update.notes.isNotBlank()) {
                DsHairline()
                DsRow(Icons.Outlined.Schedule, "التفاصيل", update.notes, valueBold = false)
            }
        }
        Spacer(Modifier.height(18.dp))
        // 23 Dec 2026 — محمد: تحديث إجباري. مفيش «بعدين» ولا رجوع: زرار التنزيل وإعادة المحاولة بس.
        DsPrimaryButton(text = when { busy -> "بنتحقق من التحديث..."; !verificationReady -> "التحديث غير جاهز"; else -> "نزّل التحديث" }, enabled = !busy && verificationReady) { download() }
        Spacer(Modifier.height(8.dp))
        androidx.compose.material3.TextButton(
            onClick = { if (!busy) download() },
            enabled = !busy && verificationReady,
            modifier = Modifier.fillMaxWidth().pressable(),
        ) {
            Text("إعادة المحاولة", color = D.muted, fontFamily = CairoFamily, fontSize = 13.sp, fontWeight = FontWeight.Normal)
        }
        if (!verificationReady) {
            Spacer(Modifier.height(10.dp))
            Text(
                "لا يمكن تثبيت إصدار من غير بصمة SHA-256 صالحة. أوقفنا التثبيت لحد ما الإدارة تنشر بصمة الملف الصحيحة.",
                color = D.amberInk,
                fontFamily = CairoFamily,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
            )
        }
        val message = error
        if (message != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = message,
                color = D.amberInk,
                fontFamily = CairoFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(4.dp))
    }
}

/**
 * «في انتظار اعتماد الجهاز» (approved render 85, 16 Dec 2026): the phone is signed in but the
 * operations manager has not approved it yet. The rows show only what the app actually knows: the
 * phone's own model, the employee number from his profile, and the state. The render's «وقت الطلب»
 * row needs a request timestamp the server does not return today.
 */
@Composable
fun DsDevicePendingScreen(
    deviceName: String,
    employeeNo: String,
    onRefresh: suspend () -> String?,
    onSignOut: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        if (busy) return
        busy = true
        message = null
        scope.launch {
            message = onRefresh()
            busy = false
        }
    }
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(D.page)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(132.dp).clip(CircleShape).background(D.tileGreen),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.VerifiedUser, contentDescription = null, tint = D.okInk, modifier = Modifier.size(40.dp))
        }
        Spacer(Modifier.height(22.dp))
        Text(
            text = "في انتظار اعتماد الجهاز",
            color = D.ink,
            fontFamily = CairoFamily,
            fontSize = 22.sp,
            fontWeight = FontWeight.Normal,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(22.dp))
        DsCard(modifier = Modifier.fillMaxWidth(), padding = 16.dp) {
            DsRow(Icons.Outlined.PhoneAndroid, "الجهاز", deviceName)
            DsHairline()
            DsRow(Icons.Outlined.PersonOutline, "كود الموظف", employeeNo.ifBlank { "—" })
            DsHairline()
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DsIconTile(Icons.Outlined.VerifiedUser, D.purpleDeep, D.tile)
                Spacer(Modifier.width(9.dp))
                Text(
                    text = "الحالة",
                    color = if (D.dark) D.ink else Color(0xFF3C3C44),
                    fontFamily = CairoFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.weight(1f))
                DsChip("معلق", ChipKind.AMBER, fontSize = 11)
            }
        }
        Spacer(Modifier.height(14.dp))
        // 20 Dec 2026 — الشاشة كانت بتقفل في وش الفني من غير ما تقول يكلم مين.
        Text(
            text = "كلّم المشرف بتاعك يعتمد الجهاز، وبعدها اضغط تحديث الحالة",
            color = D.ink,
            fontFamily = CairoFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(14.dp))
        DsPrimaryButton(text = if (busy) "بنحدّث..." else "تحديث الحالة", enabled = !busy) { refresh() }
        val note = message
        if (note != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = note,
                color = D.amberInk,
                fontFamily = CairoFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "تسجيل الخروج",
            color = D.redInk,
            fontFamily = CairoFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.Normal,
            modifier =
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .pressable()
                    .clickable { onSignOut() }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

/**
 * «في انتظار تأكيد الإدارة» (approved render 91, 16 Dec 2026): a request the employee has sent and
 * management has not acted on yet. The state reads «معلق» like every other pending thing in the app.
 * «تحديث الحالة» re-reads the server; «إلغاء الطلب» is `chain_self_cancel`, the same call the log uses.
 */
@Composable
fun DsAwaitingScreen(
    rows: List<ChainRow>,
    onRefresh: suspend () -> String?,
    onCancel: suspend (String) -> String?,
    onBack: () -> Unit,
    /** 18 Dec 2026: objections on days waiting for management, each one already a sentence. */
    objections: List<String> = emptyList(),
) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        if (busy) return
        busy = true
        message = null
        scope.launch {
            message = onRefresh()
            busy = false
        }
    }

    fun cancel(id: String) {
        if (busy) return
        busy = true
        message = null
        scope.launch {
            message = onCancel(id)
            busy = false
        }
    }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(D.page)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(120.dp).clip(CircleShape).background(D.tileAmber),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Schedule, contentDescription = null, tint = D.amberInk, modifier = Modifier.size(36.dp))
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = "في انتظار تأكيد الإدارة",
            color = D.ink,
            fontFamily = CairoFamily,
            fontSize = 22.sp,
            fontWeight = FontWeight.Normal,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))

        objections.forEach { line ->
            DsCard(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp), padding = 16.dp) {
                DsRow(Icons.Outlined.Description, "الاعتراض", line)
                DsRow(Icons.Outlined.Schedule, "الحالة", "معلق", valueColor = D.amberInk, tileTint = D.amberInk, tileBg = D.tileAmber)
            }
        }

        if (rows.isEmpty() && objections.isEmpty()) {
            DsCard(modifier = Modifier.fillMaxWidth(), padding = 18.dp) {
                Text(
                    text = "مفيش طلبات مستنية الإدارة.",
                    color = D.muted,
                    fontFamily = CairoFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        rows.forEach { row ->
            DsCard(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp), padding = 16.dp) {
                DsRow(Icons.Outlined.Description, "الطلب", row.detail.ifBlank { "مصاريف" })
                DsHairline()
                DsRow(Icons.Outlined.Payments, "المبلغ", GsText.egpOrDash(if (row.amountKnown) row.amount else null))
                DsHairline()
                DsRow(Icons.Outlined.CalendarMonth, "التاريخ", GsText.humanStamp(row.createdAt ?: row.date))
                DsHairline()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DsIconTile(Icons.Outlined.VerifiedUser, D.purpleDeep, D.tile)
                    Spacer(Modifier.width(9.dp))
                    Text(
                        text = "الحالة",
                        color = if (D.dark) D.ink else Color(0xFF3C3C44),
                        fontFamily = CairoFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.weight(1f))
                    DsChip("معلق", ChipKind.AMBER, fontSize = 11)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "إلغاء الطلب",
                    color = D.redInk,
                    fontFamily = CairoFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .pressable()
                            .clickable(enabled = !busy) { cancel(row.id) }
                            .padding(vertical = 8.dp),
                )
            }
        }

        Spacer(Modifier.height(6.dp))
        DsPrimaryButton(text = if (busy) "بنحدّث..." else "تحديث الحالة", enabled = !busy, icon = Icons.Outlined.Refresh) { refresh() }
        val note = message
        if (note != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = note,
                color = D.amberInk,
                fontFamily = CairoFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
