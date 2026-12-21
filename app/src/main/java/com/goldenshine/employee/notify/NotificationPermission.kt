package com.goldenshine.employee.notify

/**
 * N1: the notification permission on Android 13 and later.
 *
 * The manifest declares POST_NOTIFICATIONS, but from Android 13 that is not enough: the user has to
 * grant it, and until they do, a notification is silently dropped. Push was wired and could never
 * display on most staff phones for exactly this reason.
 *
 * The rule kept here: ask once, with a reason in plain words, and if he says no, never ask again —
 * the app keeps working, the screen stays honest about it, and he can turn it on from the phone's
 * settings when he wants.
 */
object NotificationPermission {
    /** Where the "we already asked" answer lives, in the same prefs file the theme uses. */
    const val ASKED_KEY = "notify_asked"

    /** The permission only exists from Android 13 (API 33). */
    const val MIN_SDK = 33

    /**
     * Ask only when the system has the permission at all, it is not already granted, and this phone
     * has not been asked before. A second ask after a refusal is nagging, so it never happens.
     */
    fun shouldAsk(
        sdkInt: Int,
        granted: Boolean,
        askedBefore: Boolean,
    ): Boolean = sdkInt >= MIN_SDK && !granted && !askedBefore

    /** The line shown above the two buttons, in the words the technician reads. */
    const val WHY =
        "عايزين نبلّغك لما طلب وردية يتوافق عليه أو يترفض، ولما يوصلك طلب أو رسالة. " +
            "لو رفضت الإذن، التنبيهات مش هتظهر على الأندرويد 13 وأحدث، والتطبيق هيشتغل عادي."
}
