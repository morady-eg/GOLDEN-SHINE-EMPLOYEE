package com.goldenshine.employee

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityOptionsCompat
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.goldenshine.employee.core.GsClock
import com.goldenshine.employee.domain.ChainRow
import com.goldenshine.employee.ui.components.GsSignOutDialog
import com.goldenshine.employee.ui.components.PhotoSheet
import com.goldenshine.employee.ui.design.CheckInResult
import com.goldenshine.employee.ui.design.DsAckDialog
import com.goldenshine.employee.ui.design.DsCheckInResultBody
import com.goldenshine.employee.ui.design.DsDeleteConfirmDialog
import com.goldenshine.employee.ui.design.DsLeaveSentDialog
import com.goldenshine.employee.ui.design.DsMonthSheet
import com.goldenshine.employee.ui.design.DsObjectionSheet
import com.goldenshine.employee.ui.design.DsShell
import com.goldenshine.employee.ui.design.DsTab
import com.goldenshine.employee.ui.design.DsSentDialog
import com.goldenshine.employee.ui.design.ObjectionLine
import com.goldenshine.employee.ui.theme.GsTheme
import org.junit.Rule
import org.junit.Test
import java.time.YearMonth

/** Batch four: the sheets and dialogs each screen opens, drawn on their own over the scrim. */
class FourthBatchRenderTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            deviceConfig = DeviceConfig.PIXEL_6.copy(screenWidth = 1080, screenHeight = 2400, softButtons = false),
        )

    private class NoLaunchRegistry : ActivityResultRegistry() {
        override fun <I, O> onLaunch(
            requestCode: Int,
            contract: ActivityResultContract<I, O>,
            input: I,
            options: ActivityOptionsCompat?,
        ) = Unit
    }

    private val fakeRegistryOwner =
        object : ActivityResultRegistryOwner {
            override val activityResultRegistry: ActivityResultRegistry = NoLaunchRegistry()
        }

    private fun shot(
        name: String,
        content: @Composable () -> Unit,
    ) {
        paparazzi.snapshot(name) {
            GsTheme {
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    LocalActivityResultRegistryOwner provides fakeRegistryOwner,
                ) { content() }
            }
        }
    }

    @Composable
    private fun sheet(content: @Composable () -> Unit) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f))) {
            Box(
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                        .background(Color.White)
                        .padding(top = 18.dp),
            ) { content() }
        }
    }

    private val row =
        ChainRow(
            id = "req-1",
            kind = "advance",
            employeeId = "emp-fixture-1",
            detail = "مصاريف مواصلات",
            amount = 350.0,
            stage = 1,
            date = GsClock.monthKey() + "-18",
            createdAt = "2026-12-18T10:12:00Z",
            receivedAt = null,
            ref = "ADV-1042-18",
        )

    @Test
    fun checkInDone() =
        shot("19-sheet-check-in-done") {
            sheet {
                DsCheckInResultBody(
                    result = CheckInResult.Done(time = "08:12 ص", shift = "صباحي", review = null),
                    onDismiss = {},
                    onRetry = {},
                )
            }
        }

    @Test
    fun checkInRefused() =
        shot("20-sheet-check-in-refused") {
            sheet {
                DsCheckInResultBody(
                    result = CheckInResult.Refused(reason = "أنت خارج نطاق أي موقع"),
                    onDismiss = {},
                    onRetry = {},
                )
            }
        }

    @Test
    fun objection() =
        shot("21-sheet-objection") {
            sheet {
                DsObjectionSheet(
                    title = "اعتراض على يوم 18 ديسمبر",
                    lines =
                        listOf(
                            ObjectionLine(Icons.Filled.Schedule, "الحضور", "08:40 ص", Color(0xFFB3261E)),
                            ObjectionLine(Icons.Filled.WarningAmber, "الحالة", "متأخر ٤٠ دقيقة", Color(0xFFB3261E)),
                        ),
                    note = "",
                    onNote = {},
                    busy = false,
                    error = null,
                    onSubmit = {},
                    onCancel = {},
                )
            }
        }

    /** 23 Dec 2026 — شاشة «اعتراضاتي» بثلاث حالات: معلّق · مقبول · مرفوض. */
    @Test
    fun myObjections() =
        shot("24-objections-list") {
            DsShell(DsTab.FINGER, {}, { }) {
                com.goldenshine.employee.ui.design.DsMyObjectionsScreen(
                    unread = 0,
                    onBell = {},
                    onMenu = {},
                    rows =
                        listOf(
                            com.goldenshine.employee.domain.MyObjectionRow(
                                id = "1",
                                day = "2026-12-18",
                                kind = "attendance",
                                status = "pending",
                                body = "بصمت 8:05 والسيرفر كتبها متأخر",
                                reason = "",
                                decidedAt = "",
                            ),
                            com.goldenshine.employee.domain.MyObjectionRow(
                                id = "2",
                                day = "2026-12-09",
                                kind = "payroll_penalties",
                                status = "accepted",
                                body = "الجزاء ده اتحسب مرتين",
                                reason = "الجزاء اتشال بعد المراجعة",
                                decidedAt = "2026-12-11",
                            ),
                            com.goldenshine.employee.domain.MyObjectionRow(
                                id = "3",
                                day = "2026-12-02",
                                kind = "attendance",
                                status = "rejected",
                                body = "البصمة مسجلة في نفس الدقيقة",
                                reason = "البصمة مسجلة في نفس الدقيقة، مفيش خطأ",
                                decidedAt = "2026-12-04",
                            ),
                        ),
                    monthLabel = "ديسمبر 2026",
                )
            }
        }

    @Test
    fun myObjectionsEmpty() =
        shot("25-objections-empty") {
            DsShell(DsTab.FINGER, {}, { }) {
                com.goldenshine.employee.ui.design.DsMyObjectionsScreen(
                    unread = 0,
                    onBell = {},
                    onMenu = {},
                    rows = emptyList(),
                    monthLabel = "ديسمبر 2026",
                )
            }
        }

    @Test
    fun monthSheet() =
        shot("22-sheet-month") {
            sheet { DsMonthSheet(month = YearMonth.now(), onPick = {}) }
        }

    @Test
    fun sentDialog() =
        shot("23-dialog-expense-sent") {
            DsSentDialog(amount = 350.0, onDone = {})
        }

    @Test
    fun deleteConfirm() =
        shot("24-dialog-delete-confirm") {
            DsDeleteConfirmDialog(amount = 350.0, onConfirm = {}, onDismiss = {})
        }

    @Test
    fun leaveSent() =
        shot("25-dialog-leave-sent") {
            DsLeaveSentDialog(day = "الخميس 24 ديسمبر", onDone = {})
        }

    @Test
    fun ackDialog() =
        shot("26-dialog-ack") {
            DsAckDialog(row = row, index = 1, total = 1, busy = false, error = null, onConfirm = {})
        }

    @Test
    fun photoSheet() =
        shot("27-sheet-photo") {
            PhotoSheet(hasPhoto = true, onCamera = {}, onGallery = {}, onRemove = {}, onDismiss = {})
        }

    @Test
    fun signOut() =
        shot("28-dialog-sign-out") {
            GsSignOutDialog(onDismiss = {}, onConfirm = {})
        }
}
