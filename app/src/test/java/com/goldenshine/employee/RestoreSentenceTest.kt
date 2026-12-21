package com.goldenshine.employee

import com.goldenshine.employee.core.GsError
import com.goldenshine.employee.data.restoreFailureSentenceOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What the login screen says when a saved session could not be restored. Every branch used to be the
 * same sentence — «لا يوجد اتصال بالإنترنت» — which was untrue whenever the network was fine.
 */
class RestoreSentenceTest {
    @Test
    fun `a real connectivity failure still says there is no internet`() {
        assertTrue(restoreFailureSentenceOf(GsError("x", status = 0)).contains("لا يوجد اتصال"))
    }

    @Test
    fun `a slow server is not called a dead network`() {
        val text = restoreFailureSentenceOf(GsError("x", status = -1))
        assertFalse("a late reply must not be reported as no internet", text.contains("لا يوجد اتصال"))
        assertTrue(text.contains("اتأخر"))
    }

    @Test
    fun `a server error is its own sentence`() {
        assertTrue(restoreFailureSentenceOf(GsError("x", status = 503)).contains("السيرفر مشغول"))
    }

    @Test
    fun `a refused restore shows the server's own Arabic reason`() {
        val reason = "الحساب موقوف أو محذوف. تواصل مع مدير النظام"
        assertEquals(reason, restoreFailureSentenceOf(GsError(reason, permanent = true, status = 403)))
    }

    @Test
    fun `anything else is honest about not knowing`() {
        val text = restoreFailureSentenceOf(IllegalStateException("boom"))
        assertFalse(text.contains("لا يوجد اتصال"))
        assertTrue(text.contains("جرّب تاني"))
    }
}
