package com.goldenshine.employee.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

/**
 * #21: the check-in reminder, as a real alarm rather than a hope.
 *
 * One reminder per day, set for the moment his shift starts, and only while he has not checked in. It
 * is cancelled the moment a check-in lands, so a man who was already on site is never told he was not.
 *
 * It does NOT survive a reboot: the boot receiver was removed with the Play Protect fix, so an alarm
 * set before the phone restarts is gone until the app is opened again. The old comment here claimed
 * otherwise, and a comment that lies is how the next bug gets written.
 *
 * The alarm belongs to one account. It records whose shift it is about, and scheduling for a different
 * account cancels the previous one first, so the next person to sign in on this phone can never be
 * reminded about someone else's shift.
 */
object Reminders {
    private const val PREFS = "gs_reminders"
    private const val KEY_AT = "check_in_at"
    private const val KEY_DAY = "check_in_day"
    private const val KEY_OWNER = "check_in_owner"
    private const val REQUEST = 41

    private fun pending(context: Context): PendingIntent {
        val intent =
            Intent(context, ReminderReceiver::class.java).apply {
                action = ReminderReceiver.ACTION_CHECK_IN
            }
        // minSdk is 24 (Android 7), so FLAG_IMMUTABLE (API 23) is always there: no version branch.
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(context, REQUEST, intent, flags)
    }

    /** Schedules the reminder for [atMillis], replacing any earlier one. */
    fun scheduleCheckIn(
        context: Context,
        atMillis: Long,
        day: String,
        ownerId: String,
    ) {
        if (atMillis <= System.currentTimeMillis()) return
        // Another account's alarm is not ours to keep: drop it before scheduling this one.
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val currentOwner = prefs.getString(KEY_OWNER, null)
        if (currentOwner != null && currentOwner != ownerId) cancelCheckIn(context)
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = pending(context)
        try {
            // minSdk 24: setExactAndAllowWhileIdle (API 23) is always available; the else branch was dead code.
            manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pending)
        } catch (_: SecurityException) {
            // No exact-alarm permission on this phone: an inexact alarm is still better than none.
            manager.set(AlarmManager.RTC_WAKEUP, atMillis, pending)
        }
        context
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_AT, atMillis)
            .putString(KEY_DAY, day)
            .putString(KEY_OWNER, ownerId)
            .apply()
    }

    fun cancelCheckIn(context: Context) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        manager.cancel(pending(context))
        context
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }

    /** After a reboot the alarms are gone: put back the one that is still in the future. */
    fun reschedule(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val at = prefs.getLong(KEY_AT, 0L)
        val day = prefs.getString(KEY_DAY, null) ?: return
        val owner = prefs.getString(KEY_OWNER, null) ?: return
        if (at > System.currentTimeMillis()) scheduleCheckIn(context, at, day, owner)
    }
}
