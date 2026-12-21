package com.goldenshine.employee.domain

/**
 * 20 Dec 2026 — «نسيت كلمة المرور» على السيرفر الجديد، بنتيجتين ممكنتين قبل الكود:
 *
 *  ١) الجهاز معتمد: الكود بيروح إشعار على موبايله هو ([Pushed]) — مفيش كود على الشاشة.
 *  ٢) الجهاز مش معتمد: بيبعت رقم موبايله + رقمه القومي، والسيرفر يطابقهم على ملفه ويرجّع الكود
 *     في نفس الشاشة ([Code]).
 *
 * السيرفر هو اللي بيقرر أي مسار، والتطبيق بيعرض اللي رجع. أي رفض بيوصل كجملة من السيرفر
 * ([Refused]) — منها «٥ محاولات في اليوم خلصوا».
 */
sealed interface ResetRequest {
    /** الكود اتبعت على الموبايل المعتمد في الإشعارات. */
    data class Pushed(val minutes: Int) : ResetRequest

    /** الجهاز مش معتمد، والسيرفر رجّع الكود في الشاشة بعد مطابقة الموبايل والرقم القومي. */
    data class Code(val code: String, val minutes: Int) : ResetRequest

    /** محتاج الرقم القومي الأول: الشاشة تفتح خانته وتعيد الطلب. */
    object NeedNid : ResetRequest

    /** جملة السيرفر كما هي. */
    data class Refused(val message: String) : ResetRequest
}
