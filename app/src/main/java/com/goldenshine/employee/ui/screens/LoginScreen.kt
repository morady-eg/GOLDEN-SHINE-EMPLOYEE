package com.goldenshine.employee.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldenshine.employee.BuildConfig
import com.goldenshine.employee.core.GsText
import com.goldenshine.employee.data.AppState
import com.goldenshine.employee.data.GsRepository
import com.goldenshine.employee.ui.components.AssetImage
import com.goldenshine.employee.ui.components.pressable
import com.goldenshine.employee.ui.theme.LocalGsDark
import kotlinx.coroutines.launch

/**
 * Sign-in, redrawn on 16 December 2026 to the screen the owner approved («التوزيع المركزي»):
 * a green hero with the company wordmark and «بوابة الموظفين», then a sheet that carries the form.
 *
 * The identity rule is unchanged from the Flutter app: the employee code becomes `<digits>@gs.local`
 * on the server, so a leading 0, 0020 or +20 all reach the same account. A first-login password
 * change stays a second step on this same screen, so a person who closes the app mid-way comes back
 * to the same place.
 */
@Composable
fun LoginScreen(
    state: AppState,
    /**
     * 18 Dec 2026, the owner's rule: the app opens on this screen and restores the session behind it,
     * so there is no waiting screen at all. While the restore runs the sign-in button spins and cannot
     * be pressed — the indicator lives inside the button, with no line of text explaining it.
     */
    booting: Boolean = false,
    onSignIn: suspend (String, String) -> String?,
    onChangeFirstPassword: suspend (String, String) -> String?,
    onForgot: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val dark = LocalGsDark.current
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var reveal by remember { mutableStateOf(false) }
    // 23 Dec 2026 — لو السيرفر قال must_change_password، الشاشة بتفتح على الخانة الجديدة على طول.
    var changing by remember { mutableStateOf(state.mustChangePasswordFirst) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun submit() {
        if (busy) return
        error = null
        // 23 Dec 2026, محمد: شكل الرقم قاعدة السيرفر — التطبيق يسأل بس إن الخانة مش فاضية.
        if (phone.isBlank()) {
            error = "اكتب رقم الموبايل"
            return
        }
        if (password.isBlank()) {
            error = "اكتب كلمة المرور"
            return
        }
        busy = true
        scope.launch {
            // 23 Dec 2026 — الرقم وكلمة السر بيتحوّلوا لأرقام إنجليزي (٠-٩) قبل الإرسال.
            val result = onSignIn(GsText.latinDigits(phone.trim()), GsText.latinDigits(password))
            if (result == GsRepository.NEEDS_PASSWORD_CHANGE) {
                changing = true
            } else if (result != null) {
                error = result
            }
            busy = false
        }
    }

    fun submitNewPassword() {
        if (busy) return
        error = null
        val clean = GsText.latinDigits(newPassword.trim())
        // 23 Dec 2026, محمد: «كل حاجة تكون سيرفر» — التطبيق مابيفرضش طول كلمة السر ولا شكلها.
        // اللي بيفرض القاعدة هو السيرفر، ورسالته هي اللي تتعرض. اللي بيفضل هنا حاجتين السيرفر
        // مايعرفهمش: خانة فاضية، والتأكيد مش مطابق.
        if (clean.isBlank()) {
            error = "اكتب كلمة المرور"
            return
        }
        if (clean != GsText.latinDigits(confirm.trim())) {
            error = "كلمتا المرور غير متطابقتين"
            return
        }
        busy = true
        scope.launch {
            val result = onChangeFirstPassword(GsText.latinDigits(phone.trim()), clean)
            if (result != null) error = result
            busy = false
        }
    }

    // 19 Dec 2026, his reference: the sign-in screen is the white page he sent — the company's logo at
    // the top, «تسجيل الدخول» on the right, two grey fields, the green action, «نسيت كلمة المرور», and
    // the version at the end. No green banner, no sheet, no purple: the field plate is a neutral light
    // grey and the one link wears the app's green.
    val sheet = if (dark) Color(0xFF14111C) else Color.White
    val fieldBg = if (dark) Color(0xFF241F36) else Color(0xFFF1F1F3)
    val ink = if (dark) Color(0xFFF3F0FA) else Color(0xFF14110C)
    val muted = if (dark) Color(0xFF9C96B4) else Color(0xFF8B8B93)
    val accent = Color(0xFF2DB35C)
    val link = accent

    Column(modifier = Modifier.fillMaxSize().background(sheet)) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp),
        ) {
            Spacer(Modifier.height(30.dp))
            // 19 Dec 2026: the official file he sent, whole and uncropped, no box behind it and no border.
            AssetImage(
                path = "images/golden_shine_logo.png",
                modifier = Modifier.height(84.dp).align(Alignment.CenterHorizontally),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "بوابة الموظفين",
                color = muted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Normal,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(28.dp))
            // 19 Dec 2026, his note: «خلي كلمة تسجيل الدخول بخط أصغر شوية وفي منتصف الشاشة».
            Text(
                text = if (changing) "تغيير كلمة المرور" else "تسجيل الدخول",
                color = ink,
                fontSize = 21.sp,
                fontWeight = FontWeight.Normal,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(18.dp))

            val boot = state.bootMessage ?: state.lastError
            if (boot != null && error == null) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(accent.copy(alpha = 0.12f))
                            .padding(12.dp),
                ) {
                    Text(boot, color = if (dark) Color(0xFFB8E6C6) else Color(0xFF1D6B3C), fontSize = 12.sp, fontWeight = FontWeight.Normal)
                }
                Spacer(Modifier.height(12.dp))
            }

            if (!changing) {
                GsLoginField(
                    label = "رقم الموبايل",
                    value = phone,
                    onValueChange = { phone = it },
                    placeholder = "رقم الموبايل",
                    icon = null,
                    fieldBg = fieldBg,
                    ink = ink,
                    muted = muted,
                    accent = accent,
                    keyboardType = KeyboardType.Phone,
                )
                Spacer(Modifier.height(14.dp))
                GsLoginField(
                    label = "كلمة المرور",
                    value = password,
                    onValueChange = { password = it },
                    placeholder = "كلمة المرور",
                    icon = null,
                    fieldBg = fieldBg,
                    ink = ink,
                    muted = muted,
                    accent = accent,
                    keyboardType = KeyboardType.Password,
                    secret = !reveal,
                    trailing = {
                        Icon(
                            imageVector = if (reveal) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = null,
                            tint = muted,
                            modifier = Modifier.size(20.dp).clickable { reveal = !reveal },
                        )
                    },
                )
            } else {
                GsLoginField(
                    label = "كلمة المرور الجديدة",
                    value = newPassword,
                    onValueChange = { newPassword = it },
                    placeholder = "كلمة المرور الجديدة",
                    icon = null,
                    fieldBg = fieldBg,
                    ink = ink,
                    muted = muted,
                    accent = accent,
                    keyboardType = KeyboardType.Password,
                    secret = !reveal,
                )
                Spacer(Modifier.height(14.dp))
                GsLoginField(
                    label = "تأكيد كلمة المرور",
                    value = confirm,
                    onValueChange = { confirm = it },
                    placeholder = "تأكيد كلمة المرور",
                    icon = null,
                    fieldBg = fieldBg,
                    ink = ink,
                    muted = muted,
                    accent = accent,
                    keyboardType = KeyboardType.Password,
                    secret = !reveal,
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(fieldBg)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    // 23 Dec 2026, محمد: مفيش قاعدة طول في التطبيق — السيرفر هو اللي يقرر.
                    Text("مختلفة عن الحالية", color = muted, fontSize = 11.5.sp, fontWeight = FontWeight.Normal)
                }
            }

            Spacer(Modifier.height(18.dp))
            Button(
                onClick = { if (changing) submitNewPassword() else submit() },
                enabled = !busy && !booting,
                modifier = Modifier.fillMaxWidth().height(56.dp).pressable(),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
            ) {
                if (busy || booting) {
                    // The restore's spinner sits on the disabled grey button, so it takes the green;
                    // a sign-in in flight keeps it white on the green button.
                    CircularProgressIndicator(
                        color = if (booting && !busy) accent else Color.White,
                        strokeWidth = 2.4.dp,
                        modifier = Modifier.size(22.dp),
                    )
                } else {
                    Text(
                        text = if (changing) "حفظ كلمة المرور" else "تسجيل الدخول",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Normal,
                    )
                }
            }

            if (!changing) {
                Spacer(Modifier.height(12.dp))
                Text(
                    // 19 Dec 2026, his note: «بلاش علامة الاستفهام دي» — the link carries no question mark.
                    text = "نسيت كلمة المرور",
                    color = link,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable { onForgot() },
                )
            }

            val shown = error
            if (shown != null) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (dark) Color(0xFF3A2030) else Color(0xFFFDECEC))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = Color(0xFFE04A4A), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = shown,
                        color = Color(0xFFE04A4A),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Normal,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(Modifier.height(22.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box(Modifier.weight(1f).height(1.dp).background(if (dark) Color(0xFF3A3350) else Color(0xFFEDEAF4)))
                Text(
                    text = "الإصدار ${BuildConfig.VERSION_NAME}",
                    color = muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Normal,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
                Box(Modifier.weight(1f).height(1.dp).background(if (dark) Color(0xFF3A3350) else Color(0xFFEDEAF4)))
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

/** One labelled field: the label sits above, the box is the design's rounded lavender plate. */
@Composable
internal fun GsLoginField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    fieldBg: Color,
    ink: Color,
    muted: Color,
    accent: Color,
    keyboardType: KeyboardType,
    secret: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            color = muted,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Normal,
            textAlign = TextAlign.Right,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(fieldBg)
                    .border(
                        width = if (focused) 1.6.dp else 1.dp,
                        color = if (focused) accent else fieldBg,
                        shape = RoundedCornerShape(16.dp),
                    ).padding(horizontal = 14.dp),
        ) {
            // 19 Dec 2026, his reference: the field carries no icon, only its grey plate and its word.
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = muted, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                // 23 Dec 2026 — محمد: أي خانة أرقام، النص في النص والمؤشر على يمين الرقم.
                textStyle =
                    TextStyle(
                        color = ink,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Normal,
                        textAlign = if (keyboardType == androidx.compose.ui.text.input.KeyboardType.Number) TextAlign.Center else TextAlign.Right,
                        textDirection =
                            if (keyboardType == androidx.compose.ui.text.input.KeyboardType.Number) {
                                androidx.compose.ui.text.style.TextDirection.Rtl
                            } else {
                                androidx.compose.ui.text.style.TextDirection.Content
                            },
                    ),
                visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterEnd) {
                        if (value.isEmpty() && placeholder.isNotEmpty()) {
                            Text(placeholder, color = muted, fontSize = 14.sp)
                        }
                        inner()
                    }
                },
            )
            if (trailing != null) {
                Spacer(Modifier.width(10.dp))
                trailing()
            }
        }
    }
}
