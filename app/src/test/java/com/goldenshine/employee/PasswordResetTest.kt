package com.goldenshine.employee

import com.goldenshine.employee.domain.PasswordReset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 18 Dec 2026, the review's finding: the server's reset code is four digits and the app asked for six,
 * so every code the employee was sent was refused before it left the phone.
 */
class PasswordResetTest {
    @Test
    fun `a four-digit code with a valid password is sent`() {
        assertNull(PasswordReset.refusal(PasswordReset.code("1234"), PasswordReset.password("newpass12")))
    }

    @Test
    fun `a six-digit code is accepted too, the server decides its length`() {
        // 20 Dec 2026 — السيرفر بيبعت كود من ٤ لـ٦ أرقام، والشاشة مابقتش تفرض ٤.
        assertNull(PasswordReset.refusal(PasswordReset.code("123456"), PasswordReset.password("newpass12")))
    }

    @Test
    fun `a short code is refused`() {
        // 20 Dec 2026 — نص الرفض بقى «اكتب الكود اللي وصلك».
        assertEquals(
            "اكتب الكود اللي وصلك",
            PasswordReset.refusal(PasswordReset.code("123"), PasswordReset.password("newpass12")),
        )
    }

    @Test
    fun `Arabic-Indic digits are read as the code the server sent`() {
        assertEquals("1234", PasswordReset.code("١٢٣٤"))
    }

    @Test
    fun `a password shorter than eight is refused`() {
        assertEquals("كلمة المرور ٨ حروف على الأقل", PasswordReset.refusal("1234", "1234567"))
    }

    @Test
    fun `a password longer than seventy-two is refused`() {
        assertEquals("كلمة المرور طويلة جدًا", PasswordReset.refusal("1234", "a".repeat(73)))
    }

    @Test
    fun `an empty password is refused`() {
        assertEquals("اكتب كلمة المرور الجديدة", PasswordReset.refusal("1234", ""))
    }
}
