package com.goldenshine.admin

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/**
 * Sign-in, built to the approved render of 14 Dec 2026 (spec_v2 §1) instead of a generic form.
 *
 * Every number below is dp on Mohammed's 360x800 phone, measured from that render: logo, the rule
 * that carries the "تطبيق الأدمن" label, the gold avatar with its welcome card, the sign-in card with
 * its two fields and button, the hint line under the button, and the STARK mark at the bottom.
 *
 * The call behind the button is the same one the app already made ([AdminRepository.signIn]: phone
 * mapped to the account address, GoTrue password grant, then the role gate), so this is a new face on
 * the working sign-in, not a decorative screen.
 */
@Composable
fun AdminLoginScreen(
    repository: AdminRepository,
    onSignedIn: (AdminProfile) -> Unit,
) {
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    fun submit() {
        if (busy) return
        val cleaned = cleanPhone(phone)
        if (cleaned.isBlank() || password.isBlank()) {
            error = "اكتب رقم الموبايل وكلمة المرور"
            return
        }
        error = null
        busy = true
        keyboard?.hide()
        focus.clearFocus()
        scope.launch {
            try {
                onSignedIn(repository.signIn(cleaned, password))
            } catch (e: Exception) {
                error = e.message ?: "تعذر تسجيل الدخول. جرّب تاني."
            } finally {
                busy = false
            }
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(Modifier.fillMaxSize().background(Color.White)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                Box(Modifier.fillMaxWidth().height(L.H.dp)) {
                    Box(Modifier.width(L.W.dp).height(L.H.dp).align(Alignment.TopCenter)) {
                        LoginContent(
                            phone = phone,
                            password = password,
                            error = error,
                            busy = busy,
                            onPhone = { phone = it },
                            onPassword = { password = it },
                            onSubmit = { submit() },
                        )
                    }
                }
            }
        }
    }
}

/** The approved layout, laid out in the design's own 360x800 dp canvas. */
@Composable
private fun LoginContent(
    phone: String,
    password: String,
    error: String?,
    busy: Boolean,
    onPhone: (String) -> Unit,
    onPassword: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    // Logo, top centre.
    Image(
        painter = painterResource(R.drawable.logo_full),
        contentDescription = null,
        modifier = Modifier.absoluteOffset(x = L.LOGO_X.dp, y = L.LOGO_TOP.dp).width(L.LOGO_W.dp),
    )

    // The rule with the app name sitting on it.
    Box(
        Modifier.absoluteOffset(x = L.RULE_X.dp, y = L.RULE_Y.dp)
            .width(L.RULE_W.dp)
            .height(1.dp)
            .background(GsLogin.Rule),
    )
    Box(
        Modifier.absoluteOffset(x = 0.dp, y = (L.TITLE_CY - L.TITLE_BAND / 2).dp)
            .fillMaxWidth()
            .height(L.TITLE_BAND.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "تطبيق الأدمن",
            style = TextStyle(
                fontFamily = CairoFamily,
                textDirection = androidx.compose.ui.text.style.TextDirection.Rtl,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = GsAdmin.Navy,
            ),
            modifier = Modifier.background(Color.White).padding(horizontal = 11.dp),
        )
    }

    // Gold, and the welcome card beside it.
    Box(
        Modifier.absoluteOffset(x = L.GOLD_X.dp, y = L.GOLD_TOP.dp)
            .size(L.GOLD_SIZE.dp)
            .shadow(elevation = 3.dp, shape = CircleShape, clip = false)
            .clip(CircleShape),
    ) {
        GoldAvatar(Modifier.fillMaxSize())
    }

    Box(
        Modifier.absoluteOffset(x = L.WELCOME_X.dp, y = L.WELCOME_TOP.dp)
            .size(L.WELCOME_W.dp, L.WELCOME_H.dp)
            .shadow(elevation = 8.dp, shape = RoundedCornerShape(14.dp), clip = false,
                ambientColor = GsAdmin.Navy.copy(alpha = 0.07f),
                spotColor = GsAdmin.Navy.copy(alpha = 0.07f))
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White)
            .border(1.dp, GsLogin.WelcomeBorder, RoundedCornerShape(14.dp)),
    ) {
        Band(
            text = "أهلاً بيك",
            centerY = 21f,
            style = TextStyle(
                fontFamily = CairoFamily,
                textDirection = androidx.compose.ui.text.style.TextDirection.Rtl,
                fontSize = 13.8.sp,
                fontWeight = FontWeight.Bold,
                color = GsAdmin.Navy,
            ),
            endPad = 16f,
        )
        Band(
            text = "GOLDEN SHINE للرخام",
            centerY = 41.5f,
            style = TextStyle(
                fontFamily = CairoFamily,
                textDirection = androidx.compose.ui.text.style.TextDirection.Rtl,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = GsAdmin.Muted,
            ),
            endPad = 16f,
        )
    }

    // The sign-in card.
    Box(
        Modifier.absoluteOffset(x = L.CARD_X.dp, y = L.CARD_TOP.dp)
            .size(L.CARD_W.dp, L.CARD_H.dp)
            .shadow(elevation = 10.dp, shape = RoundedCornerShape(16.dp), clip = false,
                ambientColor = GsAdmin.Navy.copy(alpha = 0.05f),
                spotColor = GsAdmin.Navy.copy(alpha = 0.05f))
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .border(1.dp, GsLogin.CardBorder, RoundedCornerShape(16.dp)),
    ) {
        Band(
            text = "تسجيل الدخول",
            centerY = 26.4f,
            style = TextStyle(
                fontFamily = CairoFamily,
                textDirection = androidx.compose.ui.text.style.TextDirection.Rtl,
                fontSize = 12.9.sp,
                fontWeight = FontWeight.ExtraBold,
                color = GsAdmin.Navy,
            ),
            endPad = 15.8f,
        )

        LoginField(
            value = phone,
            onValueChange = onPhone,
            hint = "رقم الموبايل",
            top = L.FIELD1_TOP,
            keyboardType = KeyboardType.Phone,
        )
        LoginField(
            value = password,
            onValueChange = onPassword,
            hint = "كلمة المرور",
            top = L.FIELD2_TOP,
            keyboardType = KeyboardType.Password,
            isPassword = true,
        )

        Box(
            Modifier.absoluteOffset(x = L.FIELD_X.dp, y = L.BUTTON_TOP.dp)
                .size(L.FIELD_W.dp, L.BUTTON_H.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(GsLogin.Button)
                .clickable(enabled = !busy) { onSubmit() },
            contentAlignment = Alignment.Center,
        ) {
            if (busy) {
                CircularProgressIndicator(
                    color = GsAdmin.Gold,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(20.dp),
                )
            } else {
                Text(
                    text = "دخول",
                    style = TextStyle(
                        fontFamily = CairoFamily,
                textDirection = androidx.compose.ui.text.style.TextDirection.Rtl,
                        fontSize = 15.8.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    ),
                )
            }
        }

        // The hint under the button. An error takes its place rather than pushing the card open,
        // so a refusal never moves the approved layout.
        Band(
            text = error ?: "نسيت كلمة المرور؟ كلّم مدير التشغيل ليعيد ضبطها لك",
            centerY = L.NOTE_CY,
            align = Alignment.Center,
            style = TextStyle(
                fontFamily = CairoFamily,
                textDirection = androidx.compose.ui.text.style.TextDirection.Rtl,
                fontSize = 10.4.sp,
                fontWeight = FontWeight.Normal,
                color = if (error != null) GsLogin.Error else GsAdmin.Muted,
            ),
        )
    }

    // STARK mark, bottom.
    Image(
        painter = painterResource(R.drawable.stark_logo),
        contentDescription = null,
        modifier = Modifier.absoluteOffset(x = L.STARK_X.dp, y = L.STARK_TOP.dp).width(L.STARK_W.dp),
    )
}

/** One field of the card: the box, its hint, and the real text input inside it. */
@Composable
private fun LoginField(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    top: Float,
    keyboardType: KeyboardType,
    isPassword: Boolean = false,
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier.absoluteOffset(x = L.FIELD_X.dp, y = top.dp)
            .size(L.FIELD_W.dp, L.FIELD_H.dp)
            .clip(shape)
            .background(Color.White)
            .border(1.dp, GsLogin.FieldBorder, shape)
            .padding(horizontal = 15.dp),
        contentAlignment = Alignment.CenterEnd,
    ) {
        if (value.isEmpty()) {
            Text(
                text = hint,
                style = TextStyle(
                    fontFamily = CairoFamily,
                textDirection = androidx.compose.ui.text.style.TextDirection.Rtl,
                    fontSize = 13.3.sp,
                    fontWeight = FontWeight.Normal,
                    color = GsLogin.Hint,
                ),
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(
                fontFamily = CairoFamily,
                textDirection = androidx.compose.ui.text.style.TextDirection.Rtl,
                fontSize = 13.3.sp,
                fontWeight = FontWeight.SemiBold,
                color = GsAdmin.Navy,
                textAlign = TextAlign.Right,
            ),
            cursorBrush = SolidColor(GsAdmin.Gold),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            visualTransformation = if (isPassword) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** A full-width band of text, vertically centred on [centerY] inside its parent card. */
@Composable
private fun Band(
    text: String,
    centerY: Float,
    style: TextStyle,
    endPad: Float = 0f,
    align: Alignment = Alignment.CenterEnd,
) {
    Box(
        Modifier.absoluteOffset(x = 0.dp, y = (centerY - L.BAND_H / 2).dp)
            .fillMaxWidth()
            .height(L.BAND_H.dp),
        contentAlignment = align,
    ) {
        Text(
            text = text,
            style = style,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(end = endPad.dp),
        )
    }
}

/** The approved login geometry, in dp on a 360x800 canvas. */
private object L {
    const val W = 360f
    const val H = 800f

    const val LOGO_W = 87f
    const val LOGO_X = (W - LOGO_W) / 2f
    const val LOGO_TOP = 30.3f

    const val RULE_X = 18f
    const val RULE_Y = 131.5f
    const val RULE_W = 324f
    const val TITLE_CY = 133f
    const val TITLE_BAND = 26f

    const val GOLD_X = 17f
    const val GOLD_TOP = 163f
    const val GOLD_SIZE = 72f

    const val WELCOME_X = 96.7f
    const val WELCOME_TOP = 164.3f
    const val WELCOME_W = 245.3f
    const val WELCOME_H = 70.7f

    const val CARD_X = 17.7f
    const val CARD_TOP = 256f
    const val CARD_W = 324.3f
    const val CARD_H = 291f

    const val FIELD_X = 14.3f
    const val FIELD_W = 296f
    const val FIELD_H = 51.2f
    const val FIELD1_TOP = 54.4f
    const val FIELD2_TOP = 122.4f

    const val BUTTON_TOP = 188.8f
    const val BUTTON_H = 47f
    const val NOTE_CY = 254.4f

    const val STARK_W = 96.8f
    const val STARK_X = (W - STARK_W) / 2f
    const val STARK_TOP = 551.1f

    const val BAND_H = 20f
}

/** Colours the approved login render uses that the rest of the admin app does not. */
private object GsLogin {
    val Rule = Color(0xFFE4EAF2)
    val CardBorder = Color(0xFFE5EAEE)
    val WelcomeBorder = Color(0xFFF0F2F5)
    val FieldBorder = Color(0xFFD9E1EC)
    val Hint = Color(0xFF607384)
    val Button = Color(0xFF122E46)
    val Error = Color(0xFFDE3B33)
}
