package com.goldenshine.employee.data

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment

/**
 * #20, after Play Protect blocked build 91.
 *
 * The first version downloaded the APK inside the app and handed it to the system installer. That is
 * the exact shape of a dropper — a runtime download plus an install intent — and Play Protect blocked
 * build 91 as harmful on the owner's phone. Nothing here installs anything now: the update opens
 * inside the app in its own web view, and when the technician taps the file there, the phone's own
 * download manager fetches it and the phone's own installer installs it. The app writes no APK, holds
 * no installer permission, and never asks Android to install a package.
 */
object UpdateInstaller {
    /**
     * Hands the published file to Android's download manager, which shows its own progress and its own
     * notification; tapping that notification runs the system installer, the same way a browser
     * download does. Returns an Arabic reason when the hand-off fails, or null when it was queued.
     */
    fun enqueueDownload(
        context: Context,
        url: String,
        fileName: String,
    ): String? {
        if (url.isBlank()) return "رابط التحديث مش موجود"
        return try {
            val request =
                DownloadManager.Request(Uri.parse(url)).apply {
                    setTitle("تحديث تطبيق جولدن شاين")
                    setMimeType("application/vnd.android.package-archive")
                    setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                }
            (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
            null
        } catch (_: Exception) {
            // Old Android (before 10) refuses the shared Downloads folder without a storage
            // permission. Rather than ask for one, hand the link to the phone's browser.
            openInBrowser(context, url) ?: "مش قادر أحمّل التحديث من هنا، افتح الرابط في المتصفح"
        }
    }

    /**
     * 119: the phone's own Downloads screen, where the finished update file installs with one tap.
     * The app still installs nothing itself — the installer is the system's, as it has been since Play
     * Protect blocked build 91 — so this is the closest honest step to "install the update".
     */
    fun openDownloads(context: Context): String? =
        try {
            context.startActivity(
                Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            null
        } catch (_: Exception) {
            "مش قادر أفتح التنزيلات. افتحها من شريط الإشعارات أو من تطبيق الملفات."
        }

    /** Last resort only: the phone's own browser. Returns an Arabic reason when no browser took it. */
    fun openInBrowser(
        context: Context,
        url: String,
    ): String? {
        if (url.isBlank()) return "رابط التحديث مش موجود"
        return try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            null
        } catch (_: Exception) {
            "مفيش متصفح على الجهاز يفتح رابط التحديث"
        }
    }
}
