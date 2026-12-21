package com.goldenshine.employee

import com.goldenshine.employee.data.PushTokenDedup
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** N2: the token is registered when it is new, and not again on every refresh. */
class PushTokenDedupTest {
    @Test
    fun `a first token registers`() {
        assertTrue(PushTokenDedup.shouldRegister(null, "tok-1"))
    }

    @Test
    fun `the same token does not register twice`() {
        assertFalse(PushTokenDedup.shouldRegister("tok-1", "tok-1"))
    }

    @Test
    fun `a changed token registers`() {
        assertTrue(PushTokenDedup.shouldRegister("tok-1", "tok-2"))
    }

    @Test
    fun `no token registers nothing`() {
        assertFalse(PushTokenDedup.shouldRegister("tok-1", null))
        assertFalse(PushTokenDedup.shouldRegister("tok-1", "  "))
    }
}
