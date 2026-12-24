package com.goldenshine.employee.ui.design

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 23 Dec 2026 — إثبات إن كل نوع إشعار بيفتح الشاشة الصح. الاختبار بيطبع الجدول وبيتأكد منه،
 * والأنواع دي هي اللي السيرفر بعتها فعلًا على تليفون محمد.
 */
class NoticeRoutingTest {
    private val expected =
        listOf(
            Triple("expense_approved", NoticeTarget.EXPENSES, 5),
            Triple("expense_rejected", NoticeTarget.EXPENSES, 5),
            Triple("expense_carried", NoticeTarget.EXPENSES, 5),
            Triple("auto_confirm", NoticeTarget.EXPENSES, 5),
            Triple("approval_approved", NoticeTarget.EXPENSES, 5),
            Triple("approval_rejected", NoticeTarget.EXPENSES, 5),
            Triple("leave_approved", NoticeTarget.LEAVES, 0),
            Triple("leave_rejected", NoticeTarget.LEAVES, 0),
            Triple("penalty_new", NoticeTarget.LOG, 4),
            Triple("penalty_rejected", NoticeTarget.LOG, 4),
            Triple("bonus_new", NoticeTarget.LOG, 3),
            Triple("extra_shift_approved", NoticeTarget.LOG, 2),
            Triple("extra_shift_rejected", NoticeTarget.LOG, 2),
            Triple("attendance_review", NoticeTarget.LOG, 1),
            Triple("password_changed", NoticeTarget.PROFILE, 0),
            Triple("password_reset", NoticeTarget.PROFILE, 0),
        )

    @Test
    fun everyServerKindOpensItsOwnScreen() {
        println("kind | target | logTab")
        expected.forEach { (kind, target, tab) ->
            val route = noticeRoute(kind)
            println("$kind | ${route.target} | ${route.logTab}")
            assertEquals("target for $kind", target, route.target)
            assertEquals("tab for $kind", tab, route.logTab)
        }
    }

    @Test
    fun unknownKindFallsBackToTheNoticeItself() {
        assertEquals(NoticeTarget.MESSAGE, noticeRoute("something_else").target)
        assertEquals(NoticeTarget.MESSAGE, noticeRoute("").target)
    }
}
