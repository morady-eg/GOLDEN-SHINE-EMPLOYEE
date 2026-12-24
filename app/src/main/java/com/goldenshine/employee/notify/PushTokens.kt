package com.goldenshine.employee.notify

import android.content.Context

/**
 * 22 Dec 2026 — توكن Firebase كما وصل من `onNewToken`، محفوظ على الجهاز.
 *
 * الفايربيز بيبعت التوكن أول ما التطبيق يشتغل، وساعات قبل ما الموظف يسجل دخول. بيتحفظ هنا عشان
 * يتسجل على السيرفر أول ما تبقى فيه جلسة، مش يضيع.
 */
object PushTokens {
    private const val FILE = "gs_push"
    private const val KEY = "fcm_token"

    private var cached: String? = null

    fun save(context: Context, token: String) {
        cached = token
        runCatching {
            context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, token).apply()
        }
    }

    fun current(): String? = cached

    fun load(context: Context): String? {
        if (cached == null) {
            cached = runCatching {
                context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, null)
            }.getOrNull()
        }
        return cached
    }
}
