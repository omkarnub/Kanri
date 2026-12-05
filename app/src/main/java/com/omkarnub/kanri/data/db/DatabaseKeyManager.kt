// EncryptedSharedPreferences/MasterKey deprecated in security-crypto 1.1.0; retained intentionally
// so existing installs keep seamless access to stored SQLCipher passphrases without migration loss.
@file:Suppress("DEPRECATION")

package com.omkarnub.kanri.data.db

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.SecureRandom

object DatabaseKeyManager {

    private const val PREFS_FILE = "kanri_secure_db_prefs"
    private const val KEY_DB_PASSPHRASE = "kanri_db_passphrase"

    @Volatile
    private var cachedPassphrase: ByteArray? = null

    // Synchronous commit prevents key loss & DB wipe if process is killed right after background DB creation.
    @android.annotation.SuppressLint("ApplySharedPref")
    @Synchronized
    fun getOrCreatePassphrase(context: Context): ByteArray {
        cachedPassphrase?.let { return it.copyOf() }

        val prefs = getEncryptedPrefs(context)
        val existingHex = prefs.getString(KEY_DB_PASSPHRASE, null)
        if (!existingHex.isNullOrBlank()) {
            val decoded = hexToBytes(existingHex)
            cachedPassphrase = decoded
            return decoded.copyOf()
        }

        val randomBytes = ByteArray(32)
        SecureRandom().nextBytes(randomBytes)
        val newHex = bytesToHex(randomBytes)

        prefs.edit().putString(KEY_DB_PASSPHRASE, newHex).commit()
        cachedPassphrase = randomBytes
        return randomBytes.copyOf()
    }

    // Intentional synchronous disk flush so rotated key survives immediate DB reset/rekey.
    @android.annotation.SuppressLint("ApplySharedPref")
    @Synchronized
    fun rotatePassphrase(context: Context): ByteArray {
        val prefs = getEncryptedPrefs(context)
        val randomBytes = ByteArray(32)
        SecureRandom().nextBytes(randomBytes)
        val newHex = bytesToHex(randomBytes)
        prefs.edit().putString(KEY_DB_PASSPHRASE, newHex).commit()
        cachedPassphrase = randomBytes
        return randomBytes.copyOf()
    }

    private fun getEncryptedPrefs(context: Context): SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        return EncryptedSharedPreferences.create(
            context,
            PREFS_FILE,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun bytesToHex(bytes: ByteArray): String =
        bytes.joinToString("") { "%02x".format(it) }

    fun hexToBytes(hex: String): ByteArray {
        require(hex.length % 2 == 0) { "Invalid hex string length: ${hex.length}" }
        val len = hex.length
        val data = ByteArray(len / 2)
        for (i in 0 until len step 2) {
            val hi = Character.digit(hex[i], 16)
            val lo = Character.digit(hex[i + 1], 16)
            require(hi >= 0 && lo >= 0) { "Invalid hex character at index $i" }
            data[i / 2] = ((hi shl 4) + lo).toByte()
        }
        return data
    }
}
