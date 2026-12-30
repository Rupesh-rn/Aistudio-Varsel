package com.varsel.expensetracker.data.export

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.varsel.expensetracker.data.local.AppDatabase
import com.varsel.expensetracker.data.local.entity.TransactionEntity
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream

@RunWith(RobolectricTestRunner::class)
class BackupRestoreEncryptionTest {

    private lateinit var db: AppDatabase
    private lateinit var engine: BackupRestoreEngine

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        engine = BackupRestoreEngine(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun encryptedBackupRoundTripsAndHidesPlaintext() = runBlocking {
        db.transactionDao().insertTransaction(
            TransactionEntity(
                id = 1L,
                amount = 425.0,
                type = "EXPENSE",
                description = "Secret Coffee Roasters",
                category = "Food",
                dateTimestamp = 1_768_435_200_000L,
                role = "NORMAL"
            )
        )

        val password = "StrongPassword123".toCharArray()
        val out = ByteArrayOutputStream()
        engine.exportEncryptedBackupToStream(out, password)
        val envelopeText = out.toString(Charsets.UTF_8.name())

        // Plaintext descriptions and transaction records must not appear in the encrypted file
        assertFalse(envelopeText.contains("Secret Coffee Roasters"))
        assertFalse(envelopeText.contains("425.0"))

        val initialInspect = engine.inspectBackupStream(ByteArrayInputStream(envelopeText.toByteArray(Charsets.UTF_8)))
        assertTrue(initialInspect is BackupInspectionResult.NeedsPassword)

        val unlocked = engine.inspectEncryptedBackup(
            rawEnvelope = (initialInspect as BackupInspectionResult.NeedsPassword).rawEnvelope,
            password = password
        )
        assertTrue("Expected unlocked encrypted backup to be valid: $unlocked", unlocked is BackupInspectionResult.Valid)
        val valid = unlocked as BackupInspectionResult.Valid
        assertTrue(valid.isEncrypted)
        assertTrue(valid.checksumVerified)
        assertEquals(1, valid.transactionCount)

        // Wipe DB and restore from decrypted payload
        db.clearAllTables()
        assertEquals(0, db.transactionDao().getAllTransactionsList().size)

        assertTrue(engine.restoreDatabase(valid.rawJson))
        val restored = db.transactionDao().getAllTransactionsList()
        assertEquals(1, restored.size)
        assertEquals("Secret Coffee Roasters", restored.first().description)
    }

    @Test
    fun wrongPasswordIsRejected() = runBlocking {
        val plain = engine.createBackupPayload()
        val encrypted = engine.encryptBackupPayload(plain, "CorrectHorse".toCharArray())

        val result = engine.inspectEncryptedBackup(encrypted, "WrongPassword".toCharArray())
        assertTrue(result is BackupInspectionResult.Invalid)
    }

    @Test
    fun shortPasswordIsRejected() = runBlocking {
        val plain = engine.createBackupPayload()
        var threw = false
        try {
            engine.encryptBackupPayload(plain, "12345".toCharArray())
        } catch (_: IllegalArgumentException) {
            threw = true
        }
        assertTrue(threw)
    }

    @Test
    fun legacyPlaintextBackupWithValidChecksumPassesAndTamperedFails() = runBlocking {
        val plain = engine.createBackupPayload()
        val validResult = engine.inspectBackupContent(plain)
        assertTrue(validResult is BackupInspectionResult.Valid)
        assertFalse((validResult as BackupInspectionResult.Valid).isEncrypted)
        assertTrue(validResult.checksumVerified)

        val tampered = JSONObject(plain).apply {
            put("checksum", "0".repeat(64))
        }.toString(2)
        val invalidResult = engine.inspectBackupContent(tampered)
        assertTrue(invalidResult is BackupInspectionResult.Invalid)
    }

    @Test
    fun restoreDatabaseRejectsTamperedChecksumBeforeWiping() = runBlocking {
        db.transactionDao().insertTransaction(
            TransactionEntity(
                id = 1L,
                amount = 100.0,
                type = "EXPENSE",
                description = "Keep Me",
                category = "Food",
                dateTimestamp = 1_768_435_200_000L,
                role = "NORMAL"
            )
        )
        val plain = engine.createBackupPayload()
        val tampered = JSONObject(plain).apply {
            put("checksum", "f".repeat(64))
        }.toString(2)

        var threw = false
        try {
            engine.restoreDatabase(tampered)
        } catch (_: IllegalStateException) {
            threw = true
        }
        assertTrue(threw)
        assertEquals(1, db.transactionDao().getAllTransactionsList().size)
    }

    @Test
    fun oversizedBackupStreamIsRejectedWithoutReadingEntireStream() = runBlocking {
        val oversizedStream = object : InputStream() {
            private var remaining = BackupRestoreEngine.MAX_BACKUP_BYTES + 1024L

            override fun read(): Int {
                return if (remaining > 0) {
                    remaining--
                    'a'.code
                } else -1
            }

            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (remaining <= 0) return -1
                val toWrite = minOf(remaining, len.toLong()).toInt()
                b.fill('a'.code.toByte(), off, off + toWrite)
                remaining -= toWrite
                return toWrite
            }
        }

        val result = engine.inspectBackupStream(oversizedStream)
        assertTrue(result is BackupInspectionResult.Invalid)
    }
}
