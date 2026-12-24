package com.goldenshine.employee.data.payroll

import android.content.Context
import com.goldenshine.employee.data.TokenCrypto

/**
 * 22 Dec 2026 — جلسة الوركر على الجهاز.
 *
 * السبب: توكن الوركر كان بيتحفظ في الذاكرة بس، فأي إعادة تشغيل للتطبيق (أو موت العملية) كانت
 * بترجّع الموظف لشاشة الدخول من غير أي 401 من السيرفر — الجلسة كانت لسه سارية عنده.
 *
 * ملف لوحده، مش ملف جلسة Supabase: الاتنين مالهمش علاقة ببعض، والقاعدة في
 * [WorkerSessionPolicy] (٣٠ يوم عمر، ٧ أيام سكون، ومفيش refresh token).
 */
data class StoredWorkerSession(
    val token: String,
    val userId: Long,
    val phone: String,
    val expiresAtMillis: Long,
    /** آخر نداء وصل السيرفر فعلاً؛ حد السكون بيتقاس من هنا مش من فتح التطبيق. */
    val lastUsedMillis: Long,
)

class WorkerSessionStore(
    context: Context,
) {
    private val prefs = context.getSharedPreferences("gs_worker_session", Context.MODE_PRIVATE)

    fun save(session: StoredWorkerSession) {
        // 23 Dec 2026 — التوكن مش بيتخزن نص صريح: بيتشفّر بمفتاح جوّه Android Keystore.
        // لو الجهاز مش قادر يشفّر (حالة نادرة)، مابنخزّنش التوكن خالص بدل ما نخزنه مقروء.
        val sealedToken = TokenCrypto.seal(session.token) ?: return
        prefs
            .edit()
            .putString(KEY_TOKEN, sealedToken)
            .putLong(KEY_USER, session.userId)
            .putString(KEY_PHONE, session.phone)
            .putLong(KEY_EXPIRES, session.expiresAtMillis)
            .putLong(KEY_LAST_USED, session.lastUsedMillis)
            .apply()
    }

    fun load(): StoredWorkerSession? {
        val sealed = prefs.getString(KEY_TOKEN, null)?.takeIf { it.isNotBlank() } ?: return null
        val token =
            TokenCrypto.open(sealed)?.takeIf { it.isNotBlank() } ?: run {
                // 23 Dec 2026 — توكن محفوظ بنسخة قديمة كنص صريح: بيتشال، والدخول بيتطلب تاني،
                // بدل ما يفضل مقروء على الجهاز.
                prefs.edit().clear().apply()
                return null
            }
        return StoredWorkerSession(
            token = token,
            userId = prefs.getLong(KEY_USER, 0L),
            phone = prefs.getString(KEY_PHONE, "").orEmpty(),
            expiresAtMillis = prefs.getLong(KEY_EXPIRES, 0L),
            lastUsedMillis = prefs.getLong(KEY_LAST_USED, 0L),
        )
    }

    /** A call that reached the server: the idle limit starts again from here. */
    fun touch(nowMillis: Long) {
        prefs.edit().putLong(KEY_LAST_USED, nowMillis).apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val KEY_TOKEN = "token"
        const val KEY_USER = "user_id"
        const val KEY_PHONE = "phone"
        const val KEY_EXPIRES = "expires_at"
        const val KEY_LAST_USED = "last_used"
    }
}
