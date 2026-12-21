package com.goldenshine.employee.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldenshine.employee.ui.components.pressable
import com.goldenshine.employee.ui.theme.CairoFamily
import kotlinx.coroutines.launch

/**
 * «تغيير كلمة المرور» (approved render 84, 16 Dec 2026). The three fields, the rules as chips, one
 * green button. The call is the same one the old screen made (`changeOwnPassword` → GoTrue), so
 * nothing about the server changes. The render's «آخر تغيير لكلمة المرور» row is left out: the
 * server keeps no such date.
 */
@Composable
fun DsChangePasswordScreen(
    onChange: suspend (current: String, next: String) -> String?,
    onDone: () -> Unit,
    onBack: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var current by remember { mutableStateOf("") }
    var next by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var reveal by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var done by remember { mutableStateOf(false) }

    fun submit() {
        if (busy) return
        if (next.length < 8) {
            error = "كلمة المرور الجديدة ٨ حروف على الأقل"
            return
        }
        if (next != confirm) {
            error = "كلمتا المرور الجديدتان مش زي بعض"
            return
        }
        busy = true
        error = null
        scope.launch {
            val failure = onChange(current, next)
            busy = false
            if (failure == null) done = true else error = failure
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(D.page)) {
        DsTopBar(title = "تغيير كلمة المرور", onBack = onBack)
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.height(12.dp))
            DsCard(modifier = Modifier.fillMaxWidth(), padding = 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DsIconTile(Icons.Outlined.Lock, D.okInk, D.tileGreen)
                    Spacer(Modifier.width(9.dp))
                    Text(
                        text = "كلمة مرور جديدة",
                        color = D.ink,
                        fontFamily = CairoFamily,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(12.dp))
                PwField("كلمة المرور الحالية", current, reveal) { current = it }
                Spacer(Modifier.height(10.dp))
                PwField("كلمة المرور الجديدة", next, reveal) { next = it }
                Spacer(Modifier.height(10.dp))
                PwField("تأكيد كلمة المرور", confirm, reveal) { confirm = it }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("الحد الأدنى 8 حروف", "رقم", "رمز").forEach { rule ->
                        DsChip(rule, ChipKind.SOFT, fontSize = 11)
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = if (reveal) "إخفاء" else "إظهار",
                        color = D.pillInk,
                        fontFamily = CairoFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .pressable()
                                .clickable { reveal = !reveal }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
                DsPrimaryButton(text = if (busy) "بنحفظ..." else "حفظ كلمة المرور", enabled = !busy) { submit() }
            }
            val note = error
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
            if (done) {
                Spacer(Modifier.height(12.dp))
                DsCard(modifier = Modifier.fillMaxWidth(), padding = 16.dp) {
                    Text(
                        text = "كلمة المرور اتغيرت. سجّل دخولك تاني بكلمة المرور الجديدة.",
                        color = D.okInk,
                        fontFamily = CairoFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    DsPrimaryButton(text = "تم") { onDone() }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun PwField(
    label: String,
    value: String,
    reveal: Boolean,
    onChange: (String) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = label,
            color = D.muted,
            fontFamily = CairoFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(6.dp))
        TextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            // 18 Dec 2026, his rule: in every text box the caret and the text start on the right.
            textStyle =
                androidx.compose.ui.text
                    .TextStyle(textAlign = TextAlign.Right),
            visualTransformation = if (reveal) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            leadingIcon = {
                Icon(
                    imageVector = if (reveal) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = null,
                    tint = D.muted,
                )
            },
            colors =
                TextFieldDefaults.colors(
                    focusedContainerColor = D.pill,
                    unfocusedContainerColor = D.pill,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedTextColor = D.ink,
                    unfocusedTextColor = D.ink,
                ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
