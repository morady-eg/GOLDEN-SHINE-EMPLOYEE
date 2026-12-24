package com.goldenshine.employee.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * 23 Dec 2026 — تشفير أي سر محفوظ على الجهاز: توكن الوركر وكاش القراءات.
 *
 * المفتاح جوّه Android Keystore (مش في التطبيق، ومش بيتصدّر)، والخوارزمية AES-GCM:
 * كل قيمة بتتشفّر بـIV جديد، والـIV بيتخزن جنب النص المشفّر. أي فشل في الفتح بيرجع null،
 * والنداء اللي بيستخدمه بيتعامل مع null كأن مفيش قيمة — مش كأنها قيمة غلط.
 */
object TokenCrypto {
    private const val ALIAS = "gs_device_secret_v1"
    private const val TRANSFORM = "AES/GCM/NoPadding"
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec
                .Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build(),
        )
        return generator.generateKey()
    }

    /** The sealed form of a value, safe to keep in SharedPreferences or a file. Null when the device cannot. */
    fun seal(plain: String): String? =
        runCatching {
            val cipher = Cipher.getInstance(TRANSFORM)
            cipher.init(Cipher.ENCRYPT_MODE, key())
            val body = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
            Base64.encodeToString(cipher.iv + body, Base64.NO_WRAP)
        }.getOrNull()

    /** The value back. Null when it was never sealed by this device or the key is gone. */
    fun open(sealed: String): String? =
        runCatching {
            val raw = Base64.decode(sealed, Base64.NO_WRAP)
            if (raw.size <= IV_BYTES) return@runCatching null
            val cipher = Cipher.getInstance(TRANSFORM)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, raw, 0, IV_BYTES))
            String(cipher.doFinal(raw, IV_BYTES, raw.size - IV_BYTES), Charsets.UTF_8)
        }.getOrNull()
}
