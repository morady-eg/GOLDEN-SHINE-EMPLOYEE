package com.goldenshine.employee.data

import java.io.File
import java.security.MessageDigest

/**
 * The profile photo on disk.
 *
 * One file per (avatar_path, avatar_updated_at) pair: a new save on the server changes
 * avatar_updated_at, which changes the key, so a stale photo can never be shown and the picture is
 * not downloaded again on every screen that draws the avatar. The bucket is private, so the bytes
 * always arrive through an authenticated request; this class only owns the local copy.
 */
class AvatarCache(
    private val dir: File,
) {
    private fun key(
        path: String,
        updatedAt: String,
    ): String {
        val raw = path.trim() + "|" + updatedAt.trim()
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }

    fun file(
        path: String,
        updatedAt: String,
    ): File = File(dir, key(path, updatedAt) + ".jpg")

    fun has(
        path: String,
        updatedAt: String,
    ): Boolean = file(path, updatedAt).let { it.isFile && it.length() > 0 }

    fun read(
        path: String,
        updatedAt: String,
    ): ByteArray? = file(path, updatedAt).takeIf { it.isFile && it.length() > 0 }?.readBytes()

    /** Writes through a temp file, so a half-written download is never read as the avatar. */
    fun write(
        path: String,
        updatedAt: String,
        bytes: ByteArray,
    ) {
        if (bytes.isEmpty()) return
        if (!dir.isDirectory && !dir.mkdirs()) return
        val target = file(path, updatedAt)
        val temp = File(dir, target.name + ".part")
        temp.writeBytes(bytes)
        if (!temp.renameTo(target)) {
            target.writeBytes(bytes)
            temp.delete()
        }
        // Anything else is an older version of the same person's photo: keep only the current one.
        dir.listFiles()?.forEach { other ->
            if (other.name != target.name && other.name.startsWith(target.name.substring(0, 8))) other.delete()
        }
    }

    fun clear() {
        dir.listFiles()?.forEach { it.delete() }
    }
}
