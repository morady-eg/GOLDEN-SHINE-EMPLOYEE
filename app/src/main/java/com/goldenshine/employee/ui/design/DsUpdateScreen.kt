package com.goldenshine.employee.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldenshine.employee.data.ApkUpdater
import com.goldenshine.employee.domain.AppUpdateRow
import com.goldenshine.employee.ui.theme.CairoFamily
import kotlinx.coroutines.launch
import java.io.File

/**
 * التحديث, inside the app: the new build's number, its notes, one button that downloads the APK here
 * with a percentage, then Android's own installer. No browser, no external page.
 */
@Composable
fun DsUpdateScreen(
    update: AppUpdateRow?,
    installedBuild: Int,
    onBack: () -> Unit,
    /** Screenshot only: shows the download at this percentage without touching the network. */
    initialProgress: Float? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var progress by remember { mutableStateOf(initialProgress) }
    var file by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    fun start() {
        val row = update ?: return
        error = null
        progress = 0f
        scope.launch {
            val result =
                ApkUpdater.download(context, row.url, "goldenshine-${row.version.replace('.', '-')}.apk", row.sha256) { p ->
                    progress = p
                }
            result
                .onSuccess { saved ->
                    file = saved
                    progress = 1f
                    error = ApkUpdater.install(context, saved)
                }.onFailure {
                    progress = null
                    error = "التنزيل وقف قبل ما يخلص. جرّب تاني"
                }
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(D.page)) {
        DsTopBar(title = "التحديث", onMenu = null, onBack = onBack, unread = 0)
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            DsCard(padding = 16.dp) {
                Text(
                    text = if (update == null) "التطبيق محدّث" else "نسخة جديدة متاحة",
                    color = D.ink,
                    fontFamily = CairoFamily,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Normal,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text =
                        if (update == null) {
                            "إنت على أحدث نسخة ($installedBuild)."
                        } else {
                            // LRM marks keep the Latin version from jumping to the other side of the line.
                            "الإصدار \u200E${update.version}\u200E — عندك $installedBuild والجديد ${update.build}."
                        },
                    color = D.muted,
                    fontFamily = CairoFamily,
                    fontSize = 12.5.sp,
                )
                if (!update?.notes.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = update!!.notes,
                        color = D.ink,
                        fontFamily = CairoFamily,
                        fontSize = 12.5.sp,
                    )
                }
            }

            val p = progress
            if (p != null) {
                Spacer(Modifier.height(12.dp))
                DsCard(padding = 16.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("بننزّل التحديث", color = D.ink, fontFamily = CairoFamily, fontSize = 13.sp, fontWeight = FontWeight.Normal)
                        Spacer(Modifier.weight(1f))
                        Text(
                            "${(p * 100).toInt()}%",
                            color = D.purpleDeep,
                            fontFamily = CairoFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Normal,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(D.pill),
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth(p.coerceIn(0f, 1f))
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(D.green),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (p >= 1f) "خلص التنزيل، بفتح شاشة التثبيت" else "سيب التطبيق مفتوح لحد ما يخلص",
                        color = D.muted,
                        fontFamily = CairoFamily,
                        fontSize = 11.5.sp,
                    )
                }
            }

            error?.let {
                Spacer(Modifier.height(12.dp))
                DsNotice(it)
            }

            Spacer(Modifier.height(16.dp))
            when {
                p != null && p < 1f -> Unit
                file != null -> DsPrimaryButton("ثبّت التحديث", true, null) { ApkUpdater.install(context, file!!) }
                update != null -> DsPrimaryButton(if (error == null) "حدّث الآن" else "حاول تاني", true, null) { start() }
                else -> DsPrimaryButton("رجوع", true, null) { onBack() }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "التنزيل والتثبيت بيتم جوه التطبيق. مفيش متصفح ولا لينك خارجي.",
                color = D.muted,
                fontFamily = CairoFamily,
                fontSize = 11.sp,
            )
        }
    }
}
