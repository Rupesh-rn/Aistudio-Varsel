package com.varsel.expensetracker.security

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.charset.StandardCharsets

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SecurePassphraseManagerTest {

    private lateinit var context: Context
    private lateinit var tempDbFile: File

    private val prefs
        get() = context.getSharedPreferences(SecurePassphraseManager.PREFS_NAME, Context.MODE_PRIVATE)

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        prefs.edit().clear().commit()
        tempDbFile = File(context.filesDir, "test_encrypted_expense_tracker.db")
        if (tempDbFile.exists()) tempDbFile.delete()
    }

    @After
    fun tearDown() {
        prefs.edit().clear().commit()
        if (tempDbFile.exists()) tempDbFile.delete()
    }

    private class FakeCipher(
        var failEncrypt: Boolean = false,
        var decryptFailuresRemaining: Int = 0,
        var corruptRoundTrip: Boolean = false
    ) : SecurePassphraseManager.PassphraseCipher {

        override fun encrypt(plainText: String): String {
            if (failEncrypt) throw RuntimeException("KeyStore encrypt unavailable")
            return if (corruptRoundTrip) "enc:CORRUPT" else "enc:$plainText"
        }

        override fun decrypt(encryptedPayload: String): String {
            if (decryptFailuresRemaining > 0) {
                decryptFailuresRemaining--
                throw RuntimeException("Transient KeyStore decrypt error")
            }
            if (!encryptedPayload.startsWith("enc:")) {
                throw IllegalArgumentException("Invalid payload")
            }
            return encryptedPayload.removePrefix("enc:")
        }
    }

    @Test
    fun `fresh install with working keystore persists encrypted passphrase and reuses it`() {
        val cipher = FakeCipher()
        val first = SecurePassphraseManager.getOrGeneratePassphraseInternal(context, cipher, tempDbFile)
        val storedEncrypted = prefs.getString(SecurePassphraseManager.ENCRYPTED_PASSPHRASE_KEY, null)
        val storedLegacy = prefs.getString(SecurePassphraseManager.LEGACY_PASSPHRASE_KEY, null)

        assertNotNull(storedEncrypted)
        assertNull(storedLegacy)
        assertEquals(64, first.size)

        val second = SecurePassphraseManager.getOrGeneratePassphraseInternal(context, cipher, tempDbFile)
        assertArrayEquals(first, second)
    }

    @Test
    fun `fresh install with unavailable keystore persists legacy fallback passphrase`() {
        val failingCipher = FakeCipher(failEncrypt = true)
        val first = SecurePassphraseManager.getOrGeneratePassphraseInternal(context, failingCipher, tempDbFile)
        val storedLegacy = prefs.getString(SecurePassphraseManager.LEGACY_PASSPHRASE_KEY, null)
        val storedEncrypted = prefs.getString(SecurePassphraseManager.ENCRYPTED_PASSPHRASE_KEY, null)

        assertNotNull(storedLegacy)
        assertNull(storedEncrypted)

        val second = SecurePassphraseManager.getOrGeneratePassphraseInternal(context, failingCipher, tempDbFile)
        assertArrayEquals(first, second)
    }

    @Test
    fun `transient keystore decrypt failure retries once and preserves encrypted key`() {
        val workingCipher = FakeCipher()
        val original = SecurePassphraseManager.getOrGeneratePassphraseInternal(context, workingCipher, tempDbFile)
        val originalEncrypted = prefs.getString(SecurePassphraseManager.ENCRYPTED_PASSPHRASE_KEY, null)

        val flakyCipher = FakeCipher(decryptFailuresRemaining = 1)
        val recovered = SecurePassphraseManager.getOrGeneratePassphraseInternal(context, flakyCipher, tempDbFile)

        assertArrayEquals(original, recovered)
        assertEquals(originalEncrypted, prefs.getString(SecurePassphraseManager.ENCRYPTED_PASSPHRASE_KEY, null))
        assertNull(prefs.getString(SecurePassphraseManager.LEGACY_PASSPHRASE_KEY, null))
    }

    @Test
    fun `persistent keystore decrypt failure throws and never overwrites encrypted key`() {
        val workingCipher = FakeCipher()
        val original = SecurePassphraseManager.getOrGeneratePassphraseInternal(context, workingCipher, tempDbFile)
        val originalEncrypted = prefs.getString(SecurePassphraseManager.ENCRYPTED_PASSPHRASE_KEY, null)

        val brokenCipher = FakeCipher(decryptFailuresRemaining = 5)
        try {
            SecurePassphraseManager.getOrGeneratePassphraseInternal(context, brokenCipher, tempDbFile)
            fail("Expected DatabaseKeyException when KeyStore decryption fails persistently")
        } catch (e: DatabaseKeyException) {
            assertTrue(e.message.orEmpty().contains("NOT erased"))
        }

        // Original encrypted key is untouched and no bogus legacy key was generated
        assertEquals(originalEncrypted, prefs.getString(SecurePassphraseManager.ENCRYPTED_PASSPHRASE_KEY, null))
        assertNull(prefs.getString(SecurePassphraseManager.LEGACY_PASSPHRASE_KEY, null))

        // Once KeyStore works again on next launch, the exact original key is recovered
        val recovered = SecurePassphraseManager.getOrGeneratePassphraseInternal(context, workingCipher, tempDbFile)
        assertArrayEquals(original, recovered)
    }

    @Test
    fun `existing encrypted key takes precedence over stale different legacy key`() {
        val realKey = "real_database_passphrase_123456"
        val bogusLegacyKey = "bogus_fallback_passphrase_999999"
        prefs.edit()
            .putString(SecurePassphraseManager.ENCRYPTED_PASSPHRASE_KEY, "enc:$realKey")
            .putString(SecurePassphraseManager.LEGACY_PASSPHRASE_KEY, bogusLegacyKey)
            .commit()

        val result = SecurePassphraseManager.getOrGeneratePassphraseInternal(context, FakeCipher(), tempDbFile)
        assertEquals(realKey, String(result, StandardCharsets.UTF_8))
        assertEquals("enc:$realKey", prefs.getString(SecurePassphraseManager.ENCRYPTED_PASSPHRASE_KEY, null))
        assertEquals(bogusLegacyKey, prefs.getString(SecurePassphraseManager.LEGACY_PASSPHRASE_KEY, null))
    }

    @Test
    fun `existing legacy key migrates safely when keystore round-trip succeeds`() {
        val legacyKey = "legacy_passphrase_abc123"
        prefs.edit().putString(SecurePassphraseManager.LEGACY_PASSPHRASE_KEY, legacyKey).commit()

        val result = SecurePassphraseManager.getOrGeneratePassphraseInternal(context, FakeCipher(), tempDbFile)
        assertEquals(legacyKey, String(result, StandardCharsets.UTF_8))
        assertEquals("enc:$legacyKey", prefs.getString(SecurePassphraseManager.ENCRYPTED_PASSPHRASE_KEY, null))
        assertNull(prefs.getString(SecurePassphraseManager.LEGACY_PASSPHRASE_KEY, null))
    }

    @Test
    fun `failed legacy migration round-trip keeps legacy key untouched`() {
        val legacyKey = "legacy_passphrase_keep_me"
        prefs.edit().putString(SecurePassphraseManager.LEGACY_PASSPHRASE_KEY, legacyKey).commit()

        val badRoundTripCipher = FakeCipher(corruptRoundTrip = true)
        val result = SecurePassphraseManager.getOrGeneratePassphraseInternal(context, badRoundTripCipher, tempDbFile)

        assertEquals(legacyKey, String(result, StandardCharsets.UTF_8))
        assertEquals(legacyKey, prefs.getString(SecurePassphraseManager.LEGACY_PASSPHRASE_KEY, null))
        assertNull(prefs.getString(SecurePassphraseManager.ENCRYPTED_PASSPHRASE_KEY, null))
    }

    @Test
    fun `non-empty existing database without any stored key throws instead of minting new key`() {
        tempDbFile.writeBytes(byteArrayOf(1, 2, 3, 4, 5))

        try {
            SecurePassphraseManager.getOrGeneratePassphraseInternal(context, FakeCipher(), tempDbFile)
            fail("Expected DatabaseKeyException when database exists without stored key")
        } catch (e: DatabaseKeyException) {
            assertTrue(e.message.orEmpty().contains("missing"))
        }

        assertNull(prefs.getString(SecurePassphraseManager.ENCRYPTED_PASSPHRASE_KEY, null))
        assertNull(prefs.getString(SecurePassphraseManager.LEGACY_PASSPHRASE_KEY, null))
    }
}
