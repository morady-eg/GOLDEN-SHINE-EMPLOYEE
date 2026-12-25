package com.goldenshine.employee.data

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Forced updates are downloaded by Android's DownloadManager (not by an app-managed APK stream),
 * then verified by this app before the system package installer is opened.
 *
 * The DownloadManager completion notification is intentionally suppressed: an unverified APK must
 * never be installable by tapping a notification before the app checks its SHA-256 and signing cert.
 */
object UpdateInstaller {
    suspend fun downloadAndVerify(
        context: Context,
        url: String,
        fileName: String,
        expectedSha256: String,
    ): Result<Uri> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(url.startsWith("https://", ignoreCase = true)) { "رابط التحديث لازم يكون HTTPS" }
                require(expectedSha256.matches(Regex("^[0-9a-fA-F]{64}$"))) {
                    "ملف التحديث لا يحتوي على بصمة SHA-256 صالحة"
                }

                val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                val request =
                    DownloadManager.Request(Uri.parse(url)).apply {
                        setTitle("تحديث تطبيق جولدن شاين")
                        setMimeType("application/vnd.android.package-archive")
                        setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
                        setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, fileName)
                        setAllowedOverMetered(true)
                        setAllowedOverRoaming(false)
                    }
                val downloadId = manager.enqueue(request)

                try {
                    var complete = false
                    while (!complete) {
                        var status = -1
                        var reason = 0
                        manager.query(DownloadManager.Query().setFilterById(downloadId)).use { cursor ->
                            if (!cursor.moveToFirst()) error("التنزيل اختفى قبل ما يكتمل")
                            status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                            reason = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                        }
                        when (status) {
                            DownloadManager.STATUS_SUCCESSFUL -> complete = true
                            DownloadManager.STATUS_FAILED -> error("فشل تنزيل التحديث (رمز $reason)")
                            else -> delay(400)
                        }
                    }

                    val downloadedUri =
                        manager.getUriForDownloadedFile(downloadId)
                            ?: error("ملف التحديث غير موجود بعد اكتمال التنزيل")

                    // PackageManager needs a file path to inspect the APK signature. Copy only for
                    // verification, delete the temporary copy immediately, and install the original
                    // DownloadManager content URI only after both checks pass.
                    val verificationCopy = File(context.cacheDir, "update-verify-$downloadId.apk")
                    try {
                        val input =
                            context.contentResolver.openInputStream(downloadedUri)
                                ?: error("تعذر قراءة ملف التحديث للتحقق")
                        input.use { source ->
                            verificationCopy.outputStream().use { target -> source.copyTo(target) }
                        }
                        ApkUpdater.verifySha256(verificationCopy, expectedSha256)
                        ApkUpdater.verifySignature(context, verificationCopy)
                    } finally {
                        verificationCopy.delete()
                    }

                    downloadedUri
                } catch (error: Throwable) {
                    manager.remove(downloadId)
                    throw error
                }
            }
        }

    /** Opens Android's installer only for a DownloadManager file already verified by downloadAndVerify. */
    fun installVerified(context: Context, uri: Uri): String? =
        try {
            val intent =
                Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            context.startActivity(intent)
            null
        } catch (_: Exception) {
            "الملف اتفحص، لكن مش قادر أفتح شاشة التثبيت. جرّب تاني"
        }
}
