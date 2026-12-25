package com.goldenshine.employee.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.goldenshine.employee.domain.AppUpdateRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * The in-app update, end to end and without leaving the app: ask the host for `version.json`, fetch the
 * APK with a visible progress percentage, then hand the finished file to Android's own installer
 * through a FileProvider.
 *
 * The host is the same Cloudflare Pages project the builds are published to, so a new build is one
 * `version.json` away and no store, browser or link is involved.
 */
object ApkUpdater {
    /** Reads `version.json` next to the published APKs. Null when the host cannot be reached. */
    suspend fun latest(baseUrl: String): AppUpdateRow? =
        withContext(Dispatchers.IO) {
            val base = baseUrl.trimEnd('/')
            if (base.isBlank()) return@withContext null
            runCatching {
                val connection =
                    (URL("$base/version.json").openConnection() as HttpURLConnection).apply {
                        connectTimeout = 10_000
                        readTimeout = 10_000
                        requestMethod = "GET"
                        setRequestProperty("Cache-Control", "no-cache")
                    }
                try {
                    if (connection.responseCode !in 200..299) return@runCatching null
                    val text = connection.inputStream.bufferedReader().use { it.readText() }
                    val json = Json.parseToJsonElement(text).jsonObject
                    val build = json["build"]?.jsonPrimitive?.content?.toIntOrNull() ?: return@runCatching null
                    val file = json["file"]?.jsonPrimitive?.content.orEmpty()
                    val url =
                        json["url"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                            ?: if (file.isNotBlank()) "$base/$file" else ""
                    val sha256 = json["sha256"]?.jsonPrimitive?.content.orEmpty()
                    if (url.isBlank() || !sha256.matches(Regex("^[0-9a-fA-F]{64}$"))) return@runCatching null
                    AppUpdateRow(
                        build = build,
                        version = json["version"]?.jsonPrimitive?.content.orEmpty(),
                        url = url,
                        required = json["required"]?.jsonPrimitive?.booleanOrNull ?: false,
                        notes = json["notes"]?.jsonPrimitive?.content.orEmpty(),
                        sha256 = sha256.lowercase(),
                    )
                } finally {
                    connection.disconnect()
                }
            }.getOrNull()
        }

    /**
     * Streams the APK into the app's own files and reports 0f..1f as it goes. The file is written to
     * `getExternalFilesDir("updates")`, which the FileProvider below shares with the installer.
     */
    suspend fun download(
        context: Context,
        url: String,
        fileName: String,
        expectedSha256: String,
        onProgress: (Float) -> Unit,
    ): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!expectedSha256.matches(Regex("^[0-9a-fA-F]{64}$"))) error("بيانات التحقق من التحديث غير موجودة أو غير صحيحة")
                val dir = File(context.getExternalFilesDir("updates") ?: context.filesDir, "").apply { mkdirs() }
                val target = File(dir, fileName)
                try {
                if (target.exists()) target.delete()
                val connection =
                    (URL(url).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 15_000
                        readTimeout = 30_000
                        requestMethod = "GET"
                        // 23 Dec 2026 — أمن: مفيش تحويلات. الرابط الثابت بس، وأي 3xx = رفض.
                        instanceFollowRedirects = false
                    }
                try {
                    if (connection.responseCode !in 200..299) error("HTTP ${connection.responseCode}")
                    val total = connection.contentLengthLong.takeIf { it > 0 } ?: -1L
                    var written = 0L
                    connection.inputStream.use { input ->
                        target.outputStream().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                output.write(buffer, 0, read)
                                written += read
                                if (total > 0) onProgress((written.toFloat() / total).coerceIn(0f, 1f))
                            }
                            output.flush()
                        }
                    }
                    if (total > 0 && written < total) error("نزل $written من $total بايت")
                    // Verify the exact downloaded bytes before checking the signing certificate.
                    verifySha256(target, expectedSha256)
                    // The APK must also carry the same signing certificate as the installed app.
                    verifySignature(context, target)
                    onProgress(1f)
                    target
                } catch (error: Throwable) {
                    target.delete()
                    throw error
                } finally {
                    connection.disconnect()
                }
            }
        }

    private fun verifySha256(apk: File, expected: String) {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        apk.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it) }
        if (!actual.equals(expected, ignoreCase = true)) {
            apk.delete()
            error("بصمة ملف التحديث غير مطابقة. اتحذف الملف ومفيش حاجة اتثبتت.")
        }
    }

    /**
     * 23 Dec 2026 — تحقق التوقيع قبل التثبيت: شهادة الـAPK المنزّل لازم تطابق شهادة التطبيق الحالي.
     * أي اختلاف = الملف يتمسح والتحميل يفشل برسالة عربية.
     */
    private fun verifySignature(
        context: Context,
        apk: File,
    ) {
        val pm = context.packageManager
        val archive =
            pm.getPackageArchiveInfo(apk.absolutePath, android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES)
                ?: run {
                    apk.delete()
                    error("الملف اللي نزل مش تطبيق صالح. التحديث اتلغى.")
                }
        val incoming = archive.signingInfo?.apkContentsSigners.orEmpty().map { it.toByteArray().contentHash() }.toSet()
        val mine =
            pm.getPackageInfo(context.packageName, android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES)
                .signingInfo
                ?.apkContentsSigners.orEmpty().map { it.toByteArray().contentHash() }.toSet()
        if (incoming.isEmpty() || mine.isEmpty() || incoming != mine) {
            apk.delete()
            error("التحديث مش موقّع بنفس توقيع التطبيق. اتحذف، ومفيش حاجة اتثبتت.")
        }
    }

    private fun ByteArray.contentHash(): String =
        java.security.MessageDigest.getInstance("SHA-256").digest(this).joinToString("") { "%02x".format(it) }

    /** Android's own installer, opened on the file we just wrote. Returns an Arabic reason on failure. */
    fun install(
        context: Context,
        file: File,
    ): String? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            return try {
                context.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + context.packageName),
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
                "سماح التثبيت من التطبيق ده مقفول. فعّله من الشاشة اللي فتحت، وبعدها اضغط «ثبّت» تاني"
            } catch (_: Exception) {
                "سماح التثبيت من التطبيق ده مقفول. فعّله من إعدادات الهاتف"
            }
        }
        return try {
            val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
            val intent =
                Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            context.startActivity(intent)
            null
        } catch (_: Exception) {
            "مش قادر أفتح شاشة التثبيت. جرّب تاني، ولو فضلت المشكلة قول للدعم"
        }
    }
}
