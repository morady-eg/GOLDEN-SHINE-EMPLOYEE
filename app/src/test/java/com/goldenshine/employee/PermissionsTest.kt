package com.goldenshine.employee

import com.goldenshine.employee.domain.Permissions
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 18 Dec 2026, the owner's decision: every permission decision comes from the server. This reads the
 * reply exactly as `my_permissions()` sends it and answers from it, and nothing else.
 */
class PermissionsTest {
    private val granted =
        """
        {"role":"technician","role_label":"فني","app_access":true,"reason":null,
         "perms":{"الاعتراضات":{"view":true,"create":true,"approve":false},
                  "حسابي":{"create":true},
                  "المهام والبلاغات":{"view":true,"create":false}}}
        """.trimIndent()

    private fun parse(text: String) = Permissions.from(Json.parseToJsonElement(text).jsonObject)

    @Test
    fun `a granted action reads as granted`() {
        val p = parse(granted)
        assertTrue(p.allows("الاعتراضات", "create"))
        assertTrue(p.allows("حسابي", "create"))
    }

    @Test
    fun `a refused action reads as refused`() {
        val p = parse(granted)
        assertFalse(p.allows("الاعتراضات", "approve"))
        assertFalse(p.allows("المهام والبلاغات", "create"))
    }

    @Test
    fun `a module the server did not send is not granted`() {
        assertFalse(parse(granted).allows("المالية", "view"))
    }

    @Test
    fun `an action the server did not send is not granted`() {
        assertFalse(parse(granted).allows("حسابي", "edit"))
    }

    @Test
    fun `app access and the reason are the server's`() {
        val p = parse(granted)
        assertTrue(p.appAccess)
        assertNull(p.refusal)
        assertEquals("technician", p.role)
        assertEquals("فني", p.roleLabel)
    }

    @Test
    fun `a refused account carries the server's own sentence`() {
        val p = parse("""{"role":null,"role_label":null,"app_access":false,"reason":"الجهاز مش معتمد","perms":{}}""")
        assertFalse(p.appAccess)
        assertEquals("الجهاز مش معتمد", p.refusal)
        assertFalse(p.allows("تسجيل الحضور", "create"))
    }

    @Test
    fun `before the answer arrives nothing is granted`() {
        assertFalse(Permissions.EMPTY.allows("حسابي", "create"))
        assertFalse(Permissions.EMPTY.appAccess)
        assertNull(Permissions.EMPTY.refusal)
    }

    @Test
    fun `a one-element array reply is read the same way`() {
        val element = Json.parseToJsonElement("[$granted]")
        assertTrue(Permissions.of(element)!!.allows("الاعتراضات", "create"))
    }
}
