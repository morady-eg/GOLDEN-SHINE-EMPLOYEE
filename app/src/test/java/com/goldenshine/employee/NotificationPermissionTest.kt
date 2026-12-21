package com.goldenshine.employee

import com.goldenshine.employee.notify.NotificationPermission
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * N1: when the app asks for the notification permission, and when it must keep quiet.
 */
class NotificationPermissionTest {
    @Test
    fun `asks on Android 13 and later when not granted and never asked`() {
        assertTrue(NotificationPermission.shouldAsk(33, granted = false, askedBefore = false))
        assertTrue(NotificationPermission.shouldAsk(36, granted = false, askedBefore = false))
    }

    @Test
    fun `does not ask before Android 13`() {
        assertFalse(NotificationPermission.shouldAsk(24, granted = false, askedBefore = false))
        assertFalse(NotificationPermission.shouldAsk(32, granted = false, askedBefore = false))
    }

    @Test
    fun `does not ask once granted`() {
        assertFalse(NotificationPermission.shouldAsk(34, granted = true, askedBefore = false))
    }

    @Test
    fun `never asks twice after a refusal`() {
        assertFalse(NotificationPermission.shouldAsk(34, granted = false, askedBefore = true))
    }
}
