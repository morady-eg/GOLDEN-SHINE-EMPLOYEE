package com.goldenshine.employee.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldenshine.employee.core.GsText
import com.goldenshine.employee.domain.PasswordReset
import com.goldenshine.employee.domain.ResetRequest
import com.goldenshine.employee.ui.components.GsBigHeader
import com.goldenshine.employee.ui.components.GsCard
import com.goldenshine.employee.ui.components.gsFieldColors
import com.goldenshine.employee.ui.components.pressable
import com.goldenshine.employee.ui.theme.Gs
import kotlinx.coroutines.launch

/**
 * «نسيت كلمة المرور؟» — بقرار محمد 20 Dec 2026:
 *
 *  • الجهاز المعتمد: الكود بيروح إشعار على موبايله هو، والشاشة تقول له كده وتفتح خانة الكود.
 *  • الجهاز غير المعتمد: السيرفر مابيبعتش كود، والموظف بيكلّم مدير النظام يعمله إعادة تعيين.
 *  • الكود صالح ٣٠ دقيقة، بيتستخدم مرة واحدة، و٥ طلبات كحد أقصى في الساعة.
 *
 * الشكل هو نفس شكل 155 (كارت + حقول + الزرار الأخضر)، واللي اتغير هو المسار والكلام.
 */
@Composable
fun ForgotPasswordScreen(
    initialPhone: String,
    /** الخطوة الأولى: السيرفر يقرر المسار ويرد. */
    onRequest: suspend (String) -> ResetRequest,
    /** الخطوة التانية: الكود اللي وصله + كلمة المرور الجديدة. */
    onFinish: suspend (String, String, String) -> String?,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var phone by remember { mutableStateOf(initialPhone) }
    var code by remember { mutableStateOf("") }
    var next by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    // 0 = الرقم، 2 = الكود وكلمة المرور
    var step by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var minutes by remember { mutableStateOf(PasswordReset.VALID_MINUTES) }

    fun ask() {
        if (busy) return
        // 23 Dec 2026, محمد: شكل الرقم بيتحقق على السيرفر، مش هنا.
        if (phone.isBlank()) {
            message = "اكتب رقم الموبايل"
            return
        }
        message = null
        busy = true
        scope.launch {
            when (val answer = onRequest(phone.trim())) {
                is ResetRequest.Pushed -> {
                    minutes = answer.minutes
                    step = 2
                }
                is ResetRequest.Refused -> message = answer.message
            }
            busy = false
        }
    }

    fun finish() {
        if (busy) return
        val clean = next.trim()
        PasswordReset.refusal(PasswordReset.code(code), PasswordReset.password(clean))?.let {
            message = it
            return
        }
        if (clean != confirm.trim()) {
            message = "الكلمتان غير متطابقتين"
            return
        }
        message = null
        busy = true
        scope.launch {
            message = onFinish(phone.trim(), code.trim(), clean)
            busy = false
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(Gs.Bg)) {
        GsBigHeader(title = "نسيت كلمة المرور", onBack = onBack)
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (step == 0) {
                GsCard {
                    Text(
                        text = "اكتب رقم موبايلك. لو الموبايل ده هو المعتمد بتاعك، الكود هيوصلك في الإشعارات. لو مش معتمد، كلّم مدير النظام يعملك إعادة تعيين.",
                        color = Gs.Muted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Normal,
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        colors = gsFieldColors(),
                        textStyle =
                            androidx.compose.ui.text
                                .TextStyle(textAlign = androidx.compose.ui.text.style.TextAlign.Right),
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("رقم الموبايل") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                GreenButton(text = "إرسال الكود", busy = busy) { ask() }
            } else {
                GsCard {
                    Text(
                        text = "الكود اتبعت على موبايلك المعتمد في الإشعارات. صلاحيته $minutes دقيقة وبعدها اطلب كود جديد.",
                        color = Gs.Muted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Normal,
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        colors = gsFieldColors(),
                        textStyle =
                            androidx.compose.ui.text
                                .TextStyle(textAlign = androidx.compose.ui.text.style.TextAlign.Right),
                        value = code,
                        onValueChange = { code = GsText.latinDigits(it).filter { ch -> ch.isDigit() }.take(PasswordReset.CODE_MAX_DIGITS) },
                        label = { Text("الكود") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        colors = gsFieldColors(),
                        textStyle =
                            androidx.compose.ui.text
                                .TextStyle(textAlign = androidx.compose.ui.text.style.TextAlign.Right),
                        value = next,
                        onValueChange = { next = it },
                        label = { Text("كلمة المرور الجديدة") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        colors = gsFieldColors(),
                        textStyle =
                            androidx.compose.ui.text
                                .TextStyle(textAlign = androidx.compose.ui.text.style.TextAlign.Right),
                        value = confirm,
                        onValueChange = { confirm = it },
                        label = { Text("أعد كتابتها") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                GreenButton(text = "حفظ ودخول", busy = busy) { finish() }
                TextButton(
                    onClick = {
                        step = 0
                        code = ""
                        message = null
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().pressable(),
                ) {
                    Text("ابعت الطلب تاني", color = Gs.Muted, fontSize = 12.5.sp, fontWeight = FontWeight.Normal)
                }
            }

            val shown = message
            if (shown != null) {
                Text(shown, color = Gs.Danger, fontSize = 12.5.sp, fontWeight = FontWeight.Normal, modifier = Modifier.fillMaxWidth())
            }

            Text(
                text = "5 طلبات كحد أقصى في الساعة. بعدها مفيش كود لحد ما الساعة تعدّي — تواصل مع المشرف بتاعك.",
                color = Gs.Muted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Normal,
                modifier = Modifier.fillMaxWidth(),
            )

            TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth().pressable()) {
                Text("رجوع لتسجيل الدخول", color = Gs.Blue, fontSize = 12.5.sp, fontWeight = FontWeight.Normal)
            }
        }
    }
}

@Composable
private fun GreenButton(
    text: String,
    busy: Boolean,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = !busy,
        modifier = Modifier.fillMaxWidth().height(50.dp).pressable(),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2DB35C), contentColor = Color.White),
    ) {
        if (busy) {
            CircularProgressIndicator(color = Gs.Surface, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
        } else {
            Text(text, fontSize = 15.sp, fontWeight = FontWeight.Normal, color = Color.White)
        }
    }
}
