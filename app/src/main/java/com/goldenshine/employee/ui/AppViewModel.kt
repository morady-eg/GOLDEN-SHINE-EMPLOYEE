package com.goldenshine.employee.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.goldenshine.employee.data.GsRepository
import com.goldenshine.employee.domain.Fix
import com.goldenshine.employee.domain.SiteHere
import kotlinx.coroutines.launch

/**
 * The one ViewModel: it owns nothing but the calls. All state lives in the repository's StateFlow,
 * so a screen that is recreated (rotation, process death) shows the same data without re-reading.
 */
class AppViewModel(
    private val repository: GsRepository,
) : ViewModel() {
    val state = repository.state

    /** 22 Dec 2026 — معرّف الجهاز زي ما التطبيق بيبعته مع الدخول؛ شاشة «أجهزتي» بتعلّم عليه. */
    val deviceId: String get() = repository.deviceId

    /** 22 Dec 2026 — `GET /me/devices` من السيرفر الجديد: عرض بس. */
    suspend fun myDevices() = repository.myDevices()

    /** 23 Dec 2026 — حذف جهاز من `/me/devices/:id`، وبيرجع كود الرد. */
    suspend fun deleteDevice(id: Long) = repository.deleteDevice(id)

    fun boot() {
        viewModelScope.launch { repository.restore() }
    }

    suspend fun signIn(
        phone: String,
        password: String,
    ): String? = repository.signIn(phone, password)

    /** 2.2: dismiss the refusal notice once it has been read. */
    fun clearLastError() = repository.clearLastError()

    /** 20 Dec 2026 — رسالة فشل واضحة بدل الفشل الصامت. */
    fun note(message: String) = repository.note(message)

    /** 23 Dec 2026 — اعتراضاته من السيرفر لشاشة «اعتراضاتي». */
    suspend fun loadMyObjections() = repository.loadMyObjections()

    suspend fun changeFirstPassword(
        phone: String,
        newPassword: String,
    ): String? = repository.changeFirstPassword(phone, newPassword)

    suspend fun changeOwnPassword(
        phone: String,
        current: String,
        newPassword: String,
    ): String? = repository.changeOwnPassword(phone, current, newPassword)

    suspend fun retryDeviceApproval(): String? = repository.retryDeviceApproval()

    /** 17 Dec 2026, the approved weekly-leave screen: this week's day, read and confirmed. */
    suspend fun loadWeeklyDayOff() = repository.loadWeeklyDayOff()

    suspend fun confirmWeeklyDayOff(day: Int): String? = repository.setWeeklyDayOff(day)

    /** 17 Dec 2026: the approved advances waiting for the employee's own receipt confirmation. */
    val pendingReceipts get() = repository.pendingReceipts

    suspend fun confirmReceipt(id: String): String? = repository.confirmAdvanceReceipt(id)

    // Approved render 77: the server's leave types, the submit call and the employee's own requests.

    val thisDeviceId: String get() = repository.deviceId

    suspend fun loadPenalties(): String? = repository.loadPenalties()

    /** Pull-to-refresh: the same full read the app does on resume, awaited so the spinner stays until it lands. */
    suspend fun refreshNow() = repository.refresh()

    suspend fun ensureMonthRules(month: String) = repository.ensureMonthRules(month)

    // #12: an extra-shift request for one day; null when the server took it.

    /** B1: a month opened in سجل الحضور needs its own days as well as its own rules. */
    suspend fun ensureMonth(month: String) {
        repository.ensureMonthRules(month)
        repository.ensureMonthAttendance(month)
        // 17 Dec 2026, his order: picking a month re-reads every tab from the server, not the days
        // alone. The payslip read carries the month's deductions, extra shifts and penalties, and the
        // bonus read is separate; nothing here reaches into another month.
        repository.loadMonthCalc(month)
        repository.loadPenalties()
        repository.loadBonuses()
    }

    /** راتبي: reads the month's pay inputs. Returns a message for the screen, or null when it all came back. */
    suspend fun loadPayroll(month: String): String? = repository.loadMonthCalc(month).let { null }

    /** 18 Dec 2026: null when the server took the request, otherwise the sentence it sent back. */
    suspend fun requestPasswordReset(phone: String): com.goldenshine.employee.domain.ResetRequest =
        repository.requestPasswordReset(phone)

    suspend fun completePasswordReset(
        phone: String,
        code: String,
        next: String,
    ): String? = repository.completePasswordReset(phone, code, next)

    suspend fun checkIn(
        fix: Fix,
        siteId: String? = null,
    ): String? = repository.checkIn(fix, siteId)

    /** Uploads the cropped photo and reports the refusal, if any, on the main thread. */
    fun uploadAvatar(
        bytes: ByteArray,
        onDone: (String?) -> Unit,
    ) {
        viewModelScope.launch {
            val error = repository.uploadAvatar(bytes)
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { onDone(error) }
        }
    }

    /** Removes the photo: the profile row first, then the file. */
    fun removeAvatar(onDone: (String?) -> Unit) {
        viewModelScope.launch {
            val error = repository.removeAvatar()
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { onDone(error) }
        }
    }

    /** 117: the site under the person's feet and that site's shift, for the card's line. */
    suspend fun siteHere(
        lat: Double,
        lon: Double,
        acc: Double?,
    ): SiteHere? = repository.siteHere(lat, lon, acc)

    fun checkInPreflight(): String? = repository.checkInPreflight()

    fun refresh() {
        viewModelScope.launch { repository.refresh() }
    }

    fun retrySync() {
        viewModelScope.launch { repository.syncOutbox() }
    }

    fun signOut() {
        viewModelScope.launch { repository.signOut() }
    }

    suspend fun requestAdvance(amount: Double) = repository.requestAdvance(amount)

    suspend fun editAdvance(
        id: String,
        amount: Double,
    ): String? = repository.editAdvance(id, amount)

    suspend fun cancelAdvance(id: String): String? = repository.cancelAdvance(id)

    /** 18 Dec 2026: an objection on a day; the server decides and the sheet prints its answer. */
    suspend fun submitObjection(draft: com.goldenshine.employee.domain.Objection.Draft): String? = repository.submitObjection(draft)

    suspend fun loadPendingObjections(): String? = repository.loadPendingObjections()

    // #16: the employee file the office keeps for him.
    suspend fun employeeFile(id: String) = repository.employeeFile(id)

    fun loadLocalRejections() = repository.loadLocalRejections()

    fun acknowledgeLocalRejections(ids: Set<String>) = repository.acknowledgeLocalRejections(ids)

    fun markRead(id: String) {
        viewModelScope.launch { repository.markInboxRead(id) }
    }

    fun markAllRead() {
        viewModelScope.launch { repository.markAllRead() }
    }

}
