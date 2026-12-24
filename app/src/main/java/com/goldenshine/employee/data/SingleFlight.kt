package com.goldenshine.employee.data

import kotlinx.coroutines.sync.Mutex

/**
 * "Only one run at a time, and a second caller does not wait."
 *
 * The outbox is flushed from four places (app resume, the check-in itself, the retry button and the
 * sync loop). Two overlapping passes would read the same queue entry twice and send it twice, and a
 * duplicate material request or expense request is a real row in someone's file. Attendance has a
 * unique key on the server so it would be refused, but the other kinds have none.
 */
class SingleFlight {
    private val mutex = Mutex()

    /** True when this caller owns the run and must call [leave] when it finishes. */
    fun tryEnter(): Boolean = mutex.tryLock()

    fun leave() {
        if (mutex.isLocked) mutex.unlock()
    }
}
