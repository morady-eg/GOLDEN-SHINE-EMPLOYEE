package com.goldenshine.employee.notify

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/**
 * 23 Dec 2026 — الإشعارات لازم تطلع من اليمين للشمال زي أي إشعار عربي على تليفونه.
 *
 * قوالب الإشعارات في أندرويد بتتبني بكانتيكست التطبيق، والاتجاه بييجي من لوكيل هالكانتيكست.
 * لو التطبيق شغال على لوكيل مش عربي (أو النظام نفسه مش عربي) القالب بيطلع من الشمال لليمين:
 * الأيقونة على الشمال والنص على الشمال. عشان كده الإشعار بيتبني بكانتيكست عربي صريح،
 * مش بكانتيكست النظام — النتيجة واحدة على تليفونه ومضمونة على أي تليفون تاني.
 */
internal object GsNotify {
    private val ARABIC = Locale("ar", "EG")

    fun context(base: Context): Context {
        val config = Configuration(base.resources.configuration)
        config.setLocale(ARABIC)
        config.setLayoutDirection(ARABIC)
        return base.createConfigurationContext(config)
    }
}
