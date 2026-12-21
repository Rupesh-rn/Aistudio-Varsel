package com.varsel.expensetracker.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import androidx.annotation.VisibleForTesting
import com.varsel.expensetracker.data.local.AppDatabase
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Thrown when the existing encrypted database passphrase cannot be safely unlocked
 * or is missing for an already-existing database file.
 *
 * Throwing this exception intentionally prevents generating a replacement key that
 * would overwrite the original key or make existing user data unrecoverable.
 */
class DatabaseKeyException(
    message: String,
    cause: Throwable? = null
) : IllegalStateException(message, cause)

/**
 * Manages the SQLCipher encryption passphrase using the hardware-backed Android KeyStore.
 *
 * Safety invariants:
 * - All reads/writes are synchronized and committed synchronously.
 * - An existing [ENCRYPTED_PASSPHRASE_KEY] is NEVER overwritten with a newly generated key.
 * - A transient KeyStore decryption failure NEVER generates a replacement key in legacy storage.
 * - If [ENCRYPTED_PASSPHRASE_KEY] and [LEGACY_PASSPHRASE_KEY] both exist, [ENCRYPTED_PASSPHRASE_KEY]
 *   takes precedence so a stale fallback key from older builds cannot overwrite the real wrapped key.
 * - If a non-empty database file already exists on disk without any stored key, this manager fails
 *   loudly instead of minting a random key that hides or breaks access to user data.
 */
object SecurePassphraseManager {

    private const val TAG = "SecurePassphraseManager"
    internal const val PREFS_NAME = "encrypted_db_secure_prefs"
    internal const val LEGACY_PASSPHRASE_KEY = "db_passphrase_key"
    internal const val ENCRYPTED_PASSPHRASE_KEY = "db_passphrase_encrypted"
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "varsel_db_master_key"
    private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_IV_LENGTH_BYTES = 12
    private const val GCM_TAG_LENGTH_BITS = 128

    internal interface PassphraseCipher {
        fun encrypt(plainText: String): String
        fun decrypt(encryptedPayload: String): String
    }

    private object AndroidKeyStoreCipher : PassphraseCipher {
        override fun encrypt(plainText: String): String {
            val secretKey = getOrCreateMasterKey()
            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)

            val iv = cipher.iv
            val cipherText = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))

            val combined = ByteArray(iv.size + cipherText.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(cipherText, 0, combined, iv.size, cipherText.size)

            return Base64.encodeToString(combined, Base64.NO_WRAP)
        }

        override fun decrypt(encryptedPayload: String): String {
            val secretKey = getOrCreateMasterKey()
            val combined = Base64.decode(encryptedPayload, Base64.NO_WRAP)

            if (combined.size < GCM_IV_LENGTH_BYTES) {
                throw IllegalArgumentException("Invalid encrypted payload size")
            }

            val iv = ByteArray(GCM_IV_LENGTH_BYTES)
            val cipherText = ByteArray(combined.size - GCM_IV_LENGTH_BYTES)

            System.arraycopy(combined, 0, iv, 0, GCM_IV_LENGTH_BYTES)
            System.arraycopy(combined, GCM_IV_LENGTH_BYTES, cipherText, 0, cipherText.size)

            val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
            val spec = GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, spec)

            val decryptedBytes = cipher.doFinal(cipherText)
            return String(decryptedBytes, StandardCharsets.UTF_8)
        }
    }

    @Synchronized
    fun getOrGeneratePassphrase(context: Context): ByteArray {
        val dbFile = context.getDatabasePath(AppDatabase.DATABASE_NAME)
        return getOrGeneratePassphraseInternal(
            context = context,
            cipher = AndroidKeyStoreCipher,
            databaseFile = dbFile
        )
    }

    @VisibleForTesting
    @Synchronized
    internal fun getOrGeneratePassphraseInternal(
        context: Context,
        cipher: PassphraseCipher,
        databaseFile: File
    ): ByteArray {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val encryptedPayload = prefs.getString(ENCRYPTED_PASSPHRASE_KEY, null)
        val legacyKey = prefs.getString(LEGACY_PASSPHRASE_KEY, null)

        // 1. Always prefer an existing KeyStore-wrapped key when present.
        //    Older app versions could mistakenly write a random key to LEGACY_PASSPHRASE_KEY
        //    after a transient KeyStore error; checking ENCRYPTED_PASSPHRASE_KEY first prevents
        //    overwriting the real wrapped passphrase on the subsequent launch.
        if (encryptedPayload != null) {
            val decryptedResult = decryptWithSingleRetry(cipher, encryptedPayload)
            if (decryptedResult.isSuccess) {
                val decryptedKey = decryptedResult.getOrThrow()
                if (legacyKey != null) {
                    if (legacyKey == decryptedKey) {
                        prefs.edit().remove(LEGACY_PASSPHRASE_KEY).commit()
                    } else {
                        Log.w(
                            TAG,
                            "Both encrypted and legacy passphrases exist with different values; keeping encrypted key without deleting legacy entry."
                        )
                    }
                }
                return decryptedKey.toByteArray(StandardCharsets.UTF_8)
            }

            val decryptError = decryptedResult.exceptionOrNull()
            if (legacyKey != null) {
                Log.w(
                    TAG,
                    "KeyStore decryption failed; using existing legacy passphrase without overwriting encrypted payload.",
                    decryptError
                )
                return legacyKey.toByteArray(StandardCharsets.UTF_8)
            }

            throw DatabaseKeyException(
                "Unable to unlock the existing database encryption key from Android KeyStore. " +
                    "Your encrypted data and key were preserved and NOT erased. Please restart the app or device and try again.",
                decryptError
            )
        }

        // 2. If only a legacy plaintext passphrase exists, migrate it safely.
        //    Verify round-trip encryption+decryption in memory before committing,
        //    and remove the legacy entry only after ENCRYPTED_PASSPHRASE_KEY is durably committed.
        if (legacyKey != null) {
            try {
                val wrapped = cipher.encrypt(legacyKey)
                val roundTrip = cipher.decrypt(wrapped)
                if (roundTrip != legacyKey) {
                    throw IllegalStateException("KeyStore round-trip verification mismatch")
                }
                val committedEncrypted = prefs.edit()
                    .putString(ENCRYPTED_PASSPHRASE_KEY, wrapped)
                    .commit()
                if (committedEncrypted) {
                    val removedLegacy = prefs.edit()
                        .remove(LEGACY_PASSPHRASE_KEY)
                        .commit()
                    if (removedLegacy) {
                        Log.i(TAG, "Successfully migrated database passphrase into Android KeyStore.")
                    }
                } else {
                    Log.w(TAG, "Failed to commit wrapped passphrase; keeping legacy key intact.")
                }
            } catch (e: Exception) {
                Log.w(TAG, "KeyStore migration failed, keeping legacy key untouched: ${e.message}")
            }
            return legacyKey.toByteArray(StandardCharsets.UTF_8)
        }

        // 3. Refuse to silently mint a brand-new key if a non-empty database file already exists on disk.
        if (databaseFile.exists() && databaseFile.length() > 0L) {
            throw DatabaseKeyException(
                "An existing encrypted database was found on this device, but its encryption key is missing. " +
                    "Refusing to create a new key to prevent overwriting your data."
            )
        }

        // 4. Genuinely fresh install: generate and durably persist a new 32-byte high-entropy passphrase.
        val newPassphrase = generateHexPassphrase()
        return try {
            val wrapped = cipher.encrypt(newPassphrase)
            val roundTrip = cipher.decrypt(wrapped)
            if (roundTrip != newPassphrase) {
                throw IllegalStateException("KeyStore round-trip verification mismatch on initial key creation")
            }
            val committed = prefs.edit()
                .putString(ENCRYPTED_PASSPHRASE_KEY, wrapped)
                .commit()
            if (!committed) {
                throw IllegalStateException("Failed to durably commit newly generated encrypted passphrase")
            }
            newPassphrase.toByteArray(StandardCharsets.UTF_8)
        } catch (e: Exception) {
            Log.w(TAG, "KeyStore unavailable on fresh install; persisting legacy fallback passphrase.", e)
            val committed = prefs.edit()
                .putString(LEGACY_PASSPHRASE_KEY, newPassphrase)
                .commit()
            if (!committed) {
                throw DatabaseKeyException(
                    "Unable to save a new database encryption key to app storage.",
                    e
                )
            }
            newPassphrase.toByteArray(StandardCharsets.UTF_8)
        }
    }

    private fun decryptWithSingleRetry(
        cipher: PassphraseCipher,
        encryptedPayload: String
    ): Result<String> {
        val firstAttempt = runCatching { cipher.decrypt(encryptedPayload) }
        if (firstAttempt.isSuccess) return firstAttempt

        Log.w(
            TAG,
            "Initial KeyStore decrypt failed; retrying once before surfacing error.",
            firstAttempt.exceptionOrNull()
        )
        return runCatching { cipher.decrypt(encryptedPayload) }
    }

    private fun generateHexPassphrase(): String {
        val randomBytes = ByteArray(32)
        SecureRandom().nextBytes(randomBytes)
        return randomBytes.joinToString("") { "%02x".format(it) }
    }

    private fun getOrCreateMasterKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }

        if (!keyStore.containsAlias(KEY_ALIAS)) {
            val keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                KEYSTORE_PROVIDER
            )

            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()

            keyGenerator.init(spec)
            return keyGenerator.generateKey()
        }

        val entry = keyStore.getEntry(KEY_ALIAS, null) as KeyStore.SecretKeyEntry
        return entry.secretKey
    }
}
