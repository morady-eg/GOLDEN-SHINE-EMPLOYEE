package com.goldenshine.employee

import com.goldenshine.employee.data.registerPushTokenBesideLoad
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * R25: the push token must not sit in front of the first screen.
 *
 * `loadLive` starts the token fetch beside the load instead of awaiting it. These cases hold the
 * helper on its own, with a real scope and a fake fetch, so no Firebase and no device is needed.
 */
class PushTokenBesideLoadTest {
    @Test
    fun `a token that has not arrived yet does not hold the caller`() {
        val seen = mutableListOf<String>()
        val gate = CompletableDeferred<String?>()
        CoroutineScope(Dispatchers.Unconfined)
            .registerPushTokenBesideLoad({ gate.await() }, { seen += it })
        assertTrue("the caller returned before the token arrived", seen.isEmpty())
    }

    @Test
    fun `a token that arrives is registered`() {
        val seen = mutableListOf<String>()
        CoroutineScope(Dispatchers.Unconfined)
            .registerPushTokenBesideLoad({ "tok-1" }, { seen += it })
        assertEquals(listOf("tok-1"), seen)
    }

    @Test
    fun `no token registers nothing`() {
        val seen = mutableListOf<String>()
        CoroutineScope(Dispatchers.Unconfined)
            .registerPushTokenBesideLoad({ null }, { seen += it })
        assertTrue(seen.isEmpty())
    }

    @Test
    fun `a fetch that throws is not the caller's problem`() {
        val seen = mutableListOf<String>()
        CoroutineScope(Dispatchers.Unconfined)
            .registerPushTokenBesideLoad({ throw IllegalStateException("no Play services") }, { seen += it })
        assertTrue(seen.isEmpty())
    }
}
