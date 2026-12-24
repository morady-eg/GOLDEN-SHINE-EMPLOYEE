package com.goldenshine.employee.notify

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.graphics.drawable.toBitmap
import com.goldenshine.employee.R

/**
 * 23 Dec 2026 — مكان واحد لأيقونات الإشعارات.
 *
 * أيقونة الإشعار الصغيرة لازم تكون أحادية اللون (أندرويد بياخد قناة الألفا بس ويصبغها)، فمش ينفع
 * أيقونة التطبيق الملوّنة — كانت بتطلع مربع أبيض في شريط الحالة. الكبيرة على الكارت هي أيقونة
 * التطبيق الملوّنة نفسها.
 */
internal object GsNotificationIcon {
    /** الشريط: الفيكتور الأحادي اللون. */
    const val SMALL = R.drawable.ic_notification

    /** الكارت: أيقونة التطبيق الملوّنة، بمقاس 128dp. */
    fun large(context: Context): Bitmap? =
        runCatching {
            val size = (128 * context.resources.displayMetrics.density).toInt().coerceAtLeast(96)
            androidx.core.content.ContextCompat
                .getDrawable(context, R.mipmap.ic_launcher)
                ?.toBitmap(size, size, Bitmap.Config.ARGB_8888)
                ?: BitmapFactory.decodeResource(context.resources, R.mipmap.ic_launcher)
        }.getOrNull()
}
