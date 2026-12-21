package com.goldenshine.employee

import com.goldenshine.employee.domain.materialStatusAr
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The materials status wording, pinned to what the Flutter app shows a technician
 * (`matStatusLabel`). A change here is a change in what a thousand staff read, so it fails a test first.
 */
class MaterialsStatusTest {
    @Test
    fun awaitingApprovalIsTheOpsManager() {
        assertEquals("بانتظار اعتماد مدير النظام", materialStatusAr("pending", false, false))
        assertEquals("بانتظار اعتماد مدير النظام", materialStatusAr("", false, false))
    }

    @Test
    fun approvedAndRejectedAndReceived() {
        assertEquals("تمت الموافقة", materialStatusAr("approved", false, false))
        assertEquals("مرفوض", materialStatusAr("rejected", false, false))
        assertEquals("تم الاستلام", materialStatusAr("received", true, false))
    }

    @Test
    fun deliveredDependsOnTheSendingConfirmation() {
        assertEquals("بانتظار تأكيد إرسال المشرف العام", materialStatusAr("delivered", false, false))
        assertEquals("بانتظار تأكيد الاستلام", materialStatusAr("delivered", true, false))
    }

    @Test
    fun notArrivedWinsOverEveryDeliveredWording() {
        assertEquals("لم تصل", materialStatusAr("delivered", true, true))
        assertEquals("لم تصل", materialStatusAr("delivered", false, true))
    }
}
