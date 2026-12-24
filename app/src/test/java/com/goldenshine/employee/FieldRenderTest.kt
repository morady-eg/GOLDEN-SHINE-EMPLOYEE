package com.goldenshine.employee

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.goldenshine.employee.data.AppState
import com.goldenshine.employee.data.Phase
import com.goldenshine.employee.ui.design.DsChangePasswordScreen
import com.goldenshine.employee.ui.design.DsExpenseScreen
import com.goldenshine.employee.ui.design.DsObjectionSheet
import com.goldenshine.employee.ui.design.ObjectionLine
import com.goldenshine.employee.ui.design.ThousandsSeparator
import com.goldenshine.employee.ui.screens.ForgotPasswordScreen
import com.goldenshine.employee.ui.screens.LoginScreen
import com.goldenshine.employee.ui.theme.GsTheme
import org.junit.Rule
import org.junit.Test

/**
 * 23 Dec 2026 — كل شاشة فيها خانة كتابة، ومعاها الخانة اللي كسرت 216 (مبلغ المصاريف).
 * الرسم بيعدي على نفس الكومبوزيبل اللي على الجهاز، فأي OffsetMapping غلط بيرمي هنا.
 */
class FieldRenderTest {
    @get:Rule
    val paparazzi =
        Paparazzi(
            deviceConfig = DeviceConfig.PIXEL_6.copy(screenWidth = 1080, screenHeight = 2400, softButtons = false),
        )

    private fun shot(block: @androidx.compose.runtime.Composable () -> Unit) {
        paparazzi.snapshot {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                GsTheme { block() }
            }
        }
    }

    /** الخانة اللي كسرت: مبلغ المصاريف بالنص اللي المستخدم كتبه. */
    private fun expense(amount: String) {
        shot {
            DsExpenseScreen(
                state = AppState(phase = Phase.SIGNED_IN),
                unread = 0,
                onBell = {},
                onMenu = {},
                onRequest = { com.goldenshine.employee.domain.AdvanceSubmission.Sent },
                onEdit = { _, _ -> null },
                onCancel = { null },
                initialAmount = amount,
            )
        }
    }

    @Test fun expenseEmpty() = expense("")

    @Test fun expenseOneThousand() = expense("1000")

    @Test fun expenseSixDigits() = expense("123456")

    /** 25 Dec 2026 — القرش في الخانة: ٩٩٩٫٩٩ ج. */
    @Test fun expenseWithPiastres() = expense("999.99")

    /** أرقام عربي اتكتبت في الخانة: بتتحوّل لاتيني قبل العرض. */
    @Test fun expenseWithArabicDigitsTyped() = expense(com.goldenshine.employee.ui.design.cleanAmount("١٢٣٤"))

    /** 25 Dec 2026 — عند الحد بالظبط: ٩٬٩٩٩٬٩٩٩٫٩٩ ج، والزرار شغال. */
    @Test fun expenseAtTheLimit() = expense("9999999.99")

    /** فوق الحد: الرقم بيفضل زي ما هو، رسالة تحت الخانة، والزرار مقفول. */
    @Test fun expenseOverTheLimit() = expense("10000000")

    /** أرقام عريضة (０-９) اتلصقت في الخانة. */
    @Test fun expenseWithFullwidthDigitsPasted() = expense(com.goldenshine.employee.ui.design.cleanAmount("１０００"))

    /** نفس الخانة بالظبط، بمجموعة قيم: فاضي، رقم، ٤ أرقام، ٦ أرقام، وأرقام عربي اتحوّلت قبل العرض. */
    @Test
    fun theAmountFieldAtEveryLength() {
        val values = listOf("", "1", "1000", "123456", "1,500,000")
        shot {
            Column(Modifier.fillMaxWidth().background(Color.White).padding(24.dp)) {
                values.forEach { v ->
                    var text by remember { mutableStateOf(v) }
                    BasicTextField(
                        value = text,
                        onValueChange = { text = com.goldenshine.employee.core.GsText.latinDigits(it).filter { c -> c.isDigit() } },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = 18.sp, color = Color.Black),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        visualTransformation = ThousandsSeparator,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    )
                }
            }
        }
    }

    @Test
    fun loginScreenFields() {
        shot {
            LoginScreen(
                state = AppState(phase = Phase.SIGNED_OUT),
                onSignIn = { _, _ -> null },
                onChangeFirstPassword = { _, _ -> null },
            )
        }
    }

    @Test
    fun forgotPasswordFields() {
        shot {
            ForgotPasswordScreen(
                initialPhone = "",
                onRequest = { com.goldenshine.employee.domain.ResetRequest.Pushed(30) },
                onFinish = { _, _, _ -> null },
                onBack = {},
            )
        }
    }

    @Test
    fun changePasswordFields() {
        shot { DsChangePasswordScreen(onChange = { _, _ -> null }, onDone = {}) }
    }

    @Test
    fun objectionNoteField() {
        shot {
            DsObjectionSheet(
                title = "اعتراض على يوم",
                lines =
                    listOf(
                        ObjectionLine(Icons.Filled.Schedule, "اليوم", "23 ديسمبر", Color(0xFF14110C)),
                    ),
                note = "المشرف سجلني غايب وأنا كنت في الشغل",
                onNote = {},
                busy = false,
                error = null,
                onSubmit = {},
                onCancel = {},
            )
        }
    }
}
