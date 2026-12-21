package com.goldenshine.employee

import com.goldenshine.employee.data.SingleFlight
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The outbox guard: a second flush must not run while one is in flight, or an entry is sent twice. */
class SingleFlightTest {
    @Test
    fun `a second caller is refused while the first holds the run`() {
        val guard = SingleFlight()
        assertTrue(guard.tryEnter())
        assertFalse(guard.tryEnter())
        guard.leave()
        assertTrue(guard.tryEnter())
        guard.leave()
    }
}
