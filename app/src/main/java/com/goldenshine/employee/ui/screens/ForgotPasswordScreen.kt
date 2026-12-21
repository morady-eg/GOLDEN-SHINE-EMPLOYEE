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
 *  • الجهاز غير المعتمد: بيكتب رقم موبايله ورقمه القومي في نفس الشاشة، والسيرفر يطابقهم على ملفه
 *    ويرجّع الكود هنا على طول — من غير ما حد يبعت حاجة.
 *  • الكود صالح دقيقتين، بيتستخدم مرة واحدة، و٥ طلبات كحد أقصى في اليوم.
 *
 * الشكل هو نفس شكل 155 (كارت + حقول + الزرار الأخضر)، واللي اتغير هو المسار والكلام.
 */
@Composable
fun ForgotPasswordScreen(
    initialPhone: String,
    /** الخطوة الأولى: السيرفر يقرر المسار ويرد. */
    onRequest: suspend (String, String?) -> ResetRequest,
    /** الخطوة التانية: الرقم القومي (لو الجهاز مش معتمد) + الكود + كلمة المرور الجديدة. */
    onFinish: suspend (String, String?, String, String) -> String?,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var phone by remember { mutableStateOf(initialPhone) }
    var nid by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var next by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    // 0 = الرقم، 2 = الكود وكلمة المرور (والرقم القومي لو الجهاز مش معتمد)
    var step by remember { mutableStateOf(0) }
    // 20 Dec 2026: السيرفر بيرد `channel=identity` لما الجهاز مش معتمد — ساعتها الكود بيظهر هنا
    // والرقم القومي لازم يتبعت مع الخطوة التانية عشان السيرفر يطابقه.
    var identity by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var shownCode by remember { mutableStateOf<String?>(null) }
    var minutes by remember { mutableStateOf(PasswordReset.VALID_MINUTES) }

    fun ask(nationalId: String?) {
        if (busy) return
        if (!GsText.isCompleteMobile(phone)) {
            message = "اكتب رقم الموبايل كامل"
            return
        }
        message = null
        busy = true
        scope.launch {
            when (val answer = onRequest(phone.trim(), nationalId)) {
                is ResetRequest.Pushed -> {
                    minutes = answer.minutes
                    shownCode = null
                    step = 2
                }
                is ResetRequest.Code -> {
                    minutes = answer.minutes
                    shownCode = answer.code
                    identity = true
                    step = 2
                }
                ResetRequest.NeedNid -> {
                    identity = true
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
            message = onFinish(phone.trim(), if (identity) nid.trim() else null, code.trim(), clean)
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
                        text = "اكتب رقم موبايلك. لو الموبايل ده هو المعتمد بتاعك، الكود هيوصلك في الإشعارات. لو مش معتمد، هنطلب منك رقمك القومي ونجيبلك الكود هنا.",
                        color = Gs.Muted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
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
                GreenButton(text = "إرسال الكود", busy = busy) { ask(null) }
            } else {
                GsCard {
                    val shown = shownCode
                    // الجهاز مش معتمد: السيرفر بيطلب الرقم القومي مع الكود عشان يطابقه على الملف.
                    if (identity) {
                        OutlinedTextField(
                            colors = gsFieldColors(),
                            textStyle =
                                androidx.compose.ui.text
                                    .TextStyle(textAlign = androidx.compose.ui.text.style.TextAlign.Right),
                            value = nid,
                            onValueChange = { nid = GsText.latinDigits(it).filter { ch -> ch.isDigit() }.take(14) },
                            label = { Text("الرقم القومي") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    if (shown.isNullOrBlank() && identity) {
                        // جهاز جديد: الكود مش بيتبعت غير لما الرقم القومي يروح مع الطلب.
                        Text(
                            text = "الجهاز ده مش مسجّل. اكتب رقمك القومي واضغط «إرسال الكود».",
                            color = Gs.Muted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(10.dp))
                        GreenButton(text = "إرسال الكود", busy = busy) {
                            if (nid.trim().length != 14) {
                                message = "الرقم القومي 14 رقم"
                            } else {
                                ask(nid.trim())
                            }
                        }
                    } else if (shown.isNullOrBlank()) {
                        Text(
                            text = "الكود اتبعت على موبايلك المعتمد في الإشعارات. صلاحيته $minutes دقيقة وبعدها اطلب كود جديد.",
                            color = Gs.Muted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    } else {
                        Text(
                            text = "الكود بتاعك: $shown",
                            color = Gs.Ink,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            text = "صلاحيته $minutes دقيقة، وبيتستخدم مرة واحدة.",
                            color = Gs.Muted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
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
                        shownCode = null
                        message = null
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().pressable(),
                ) {
                    Text("ابعت الطلب تاني", color = Gs.Muted, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
            }

            val shown = message
            if (shown != null) {
                Text(shown, color = Gs.Danger, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth())
            }

            Text(
                text = "٥ محاولات كحد أقصى في اليوم. بعدها مفيش كود لحد تاني يوم — تواصل مع المشرف بتاعك.",
                color = Gs.Muted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth(),
            )

            TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth().pressable()) {
                Text("رجوع لتسجيل الدخول", color = Gs.Blue, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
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
            Text(text, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
        }
    }
}
