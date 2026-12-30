package com.varsel.expensetracker.data.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import androidx.room.withTransaction
import com.varsel.expensetracker.BuildConfig
import com.varsel.expensetracker.data.local.AppDatabase
import com.varsel.expensetracker.data.local.entity.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupRestoreEngine @Inject constructor(
    private val database: AppDatabase
) {

    private fun formatFileNameTimestamp(date: Date = Date()): String =
        SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(date)

    /**
     * Serializes all Room database tables into a structured JSON string.
     */
    suspend fun createBackupPayload(): String = withContext(Dispatchers.IO) {
        val transactions = database.transactionDao().getAllTransactionsList()
        val categories = database.categoryDao().getAllCategoriesSnapshot()
        val budgets = database.budgetDao().getAllBudgetsList()
        val recurringItems = database.recurringItemDao().getAllRecurringItemsList()
        val loanAccounts = database.loanAccountDao().getAllLoanAccountsList()
        val loanPayments = database.loanPaymentDao().getAllPaymentsList()
        val snapshots = database.statementSnapshotDao().getAllSnapshots()
        val allocations = database.financialEventAllocationDao().getAllAllocationsList()
        val rules = database.customRuleDao().getAllRulesList()
        val groups = database.transactionLinkGroupDao().getAllGroupsList()
        val goalAllocations = database.goalAllocationDao().getAllAllocationsList()
        val payeeRules = database.payeeRuleDao().getAllRulesList()

        val root = JSONObject()
        root.put("format", "VARSEL_BACKUP")
        root.put("version", 1)
        root.put("timestamp", System.currentTimeMillis())
        root.put("appVersion", BuildConfig.VERSION_NAME)
        root.put("appVersionCode", BuildConfig.VERSION_CODE)
        root.put("dbSchemaVersion", AppDatabase.DATABASE_VERSION)
        root.put("device", Build.MODEL ?: "Android")

        val dataObj = JSONObject()

        // Transactions
        val txArray = JSONArray()
        for (t in transactions) {
            val obj = JSONObject().apply {
                put("id", t.id)
                put("amount", t.amount)
                put("type", t.type)
                put("description", t.description)
                put("category", t.category)
                put("dateTimestamp", t.dateTimestamp)
                putOpt("referenceNumber", t.referenceNumber)
                putOpt("transactionFingerprint", t.transactionFingerprint)
                putOpt("accountId", t.accountId)
                putOpt("accountLast4", t.accountLast4)
                putOpt("recurringItemId", t.recurringItemId)
                putOpt("transactionLinkId", t.transactionLinkId)
                putOpt("transferLinkId", t.transferLinkId)
                put("role", t.role)
                putOpt("bankName", t.bankName)
                putOpt("rawDescription", t.rawDescription)
                putOpt("notes", t.notes)
                putOpt("statementSnapshotId", t.statementSnapshotId)
            }
            txArray.put(obj)
        }
        dataObj.put("transactions", txArray)

        // Categories
        val catArray = JSONArray()
        for (c in categories) {
            val obj = JSONObject().apply {
                put("id", c.id)
                put("name", c.name)
                put("colorHex", c.colorHex)
                put("iconName", c.iconName)
                put("budgetLimit", c.budgetLimit)
                put("keywords", c.keywords)
                put("type", c.type)
                putOpt("spendingBucket", c.spendingBucket)
            }
            catArray.put(obj)
        }
        dataObj.put("categories", catArray)

        // Budgets
        val budgetArray = JSONArray()
        for (b in budgets) {
            val obj = JSONObject().apply {
                put("id", b.id)
                put("name", b.name)
                put("categoryName", b.categoryName)
                put("amount", b.amount)
                put("period", b.period)
                put("startDayOfMonth", b.startDayOfMonth)
                put("limitTotalType", b.limitTotalType)
                put("spendingLimitType", b.spendingLimitType)
                put("budgetType", b.budgetType)
                putOpt("colorHex", b.colorHex)
                putOpt("iconName", b.iconName)
                put("createdAt", b.createdAt)
                putOpt("matchKeywords", b.matchKeywords)
                putOpt("goalTrackingMode", b.goalTrackingMode)
                putOpt("targetDateMillis", b.targetDateMillis)
            }
            budgetArray.put(obj)
        }
        dataObj.put("budgets", budgetArray)

        // Recurring Items
        val recArray = JSONArray()
        for (r in recurringItems) {
            val obj = JSONObject().apply {
                put("id", r.id)
                put("title", r.title)
                putOpt("notes", r.notes)
                put("amount", r.amount)
                put("isVariableAmount", r.isVariableAmount)
                put("type", r.type)
                put("frequency", r.frequency)
                put("startDateTimestamp", r.startDateTimestamp)
                put("nextOccurrenceTimestamp", r.nextOccurrenceTimestamp)
                putOpt("endDateTimestamp", r.endDateTimestamp)
                put("isActive", r.isActive)
                putOpt("accountId", r.accountId)
                putOpt("accountLast4", r.accountLast4)
                putOpt("bankName", r.bankName)
                put("category", r.category)
                putOpt("lastGeneratedTimestamp", r.lastGeneratedTimestamp)
                put("createdAt", r.createdAt)
                put("updatedAt", r.updatedAt)
            }
            recArray.put(obj)
        }
        dataObj.put("recurringItems", recArray)

        // Loan Accounts
        val loanArray = JSONArray()
        for (l in loanAccounts) {
            val obj = JSONObject().apply {
                put("id", l.id)
                put("name", l.name)
                put("loanType", l.loanType)
                put("principal", l.principal)
                put("annualInterestRate", l.annualInterestRate)
                put("emiAmount", l.emiAmount)
                put("totalTenureMonths", l.totalTenureMonths)
                put("startDateTimestamp", l.startDateTimestamp)
                putOpt("collateralOrNotes", l.collateralOrNotes)
                put("status", l.status)
                putOpt("linkedBankAccountId", l.linkedBankAccountId)
                putOpt("bankAccountLast4", l.bankAccountLast4)
                putOpt("lenderName", l.lenderName)
                putOpt("loanAccountNumber", l.loanAccountNumber)
                put("interestType", l.interestType)
                put("repaymentType", l.repaymentType)
                putOpt("benchmarkRate", l.benchmarkRate)
                putOpt("spreadRate", l.spreadRate)
                putOpt("matchKeywords", l.matchKeywords)
                put("autoLinkEnabled", l.autoLinkEnabled)
                put("createdAt", l.createdAt)
            }
            loanArray.put(obj)
        }
        dataObj.put("loanAccounts", loanArray)

        // Loan Payments
        val paymentArray = JSONArray()
        for (p in loanPayments) {
            val obj = JSONObject().apply {
                put("id", p.id)
                put("loanId", p.loanId)
                put("paymentDateTimestamp", p.paymentDateTimestamp)
                put("amount", p.amount)
                put("principalComponent", p.principalComponent)
                put("interestComponent", p.interestComponent)
                put("paymentType", p.paymentType)
                putOpt("linkedTransactionId", p.linkedTransactionId)
                putOpt("notes", p.notes)
                put("createdAt", p.createdAt)
            }
            paymentArray.put(obj)
        }
        dataObj.put("loanPayments", paymentArray)

        // Snapshots
        val snapArray = JSONArray()
        for (s in snapshots) {
            val obj = JSONObject().apply {
                put("id", s.id)
                putOpt("accountId", s.accountId)
                putOpt("accountLast4", s.accountLast4)
                putOpt("statementStartDate", s.statementStartDate)
                putOpt("statementEndDate", s.statementEndDate)
                putOpt("openingBalance", s.openingBalance)
                putOpt("totalCredits", s.totalCredits)
                putOpt("totalDebits", s.totalDebits)
                putOpt("endingBalance", s.endingBalance)
                put("importedAt", s.importedAt)
                putOpt("bankName", s.bankName)
                putOpt("ifscCode", s.ifscCode)
            }
            snapArray.put(obj)
        }
        dataObj.put("statementSnapshots", snapArray)

        // Allocations
        val allocArray = JSONArray()
        for (a in allocations) {
            val obj = JSONObject().apply {
                put("id", a.id)
                put("transactionId", a.transactionId)
                put("transactionLinkId", a.transactionLinkId)
                put("allocatedAmount", a.allocatedAmount)
                put("createdAt", a.createdAt)
            }
            allocArray.put(obj)
        }
        dataObj.put("financialEventAllocations", allocArray)

        // Goal Allocations
        val goalAllocArray = JSONArray()
        for (ga in goalAllocations) {
            val obj = JSONObject().apply {
                put("id", ga.id)
                put("goalId", ga.goalId)
                put("transactionId", ga.transactionId)
                put("allocatedAmount", ga.allocatedAmount)
                put("createdAt", ga.createdAt)
            }
            goalAllocArray.put(obj)
        }
        dataObj.put("goalAllocations", goalAllocArray)

        // Custom Rules
        val ruleArray = JSONArray()
        for (r in rules) {
            val obj = JSONObject().apply {
                put("id", r.id)
                put("pattern", r.pattern)
                put("displayDescription", r.displayDescription)
                put("categoryName", r.categoryName)
            }
            ruleArray.put(obj)
        }
        dataObj.put("customRules", ruleArray)

        // Transaction Link Groups
        val grpArray = JSONArray()
        for (g in groups) {
            val obj = JSONObject().apply {
                put("transactionLinkId", g.transactionLinkId)
                put("groupName", g.groupName)
                put("category", g.category)
                put("createdAt", g.createdAt)
                put("isManuallySettled", g.isManuallySettled)
                putOpt("expectedReimbursement", g.expectedReimbursement)
            }
            grpArray.put(obj)
        }
        dataObj.put("transactionLinkGroups", grpArray)

        // Payee Rules (aliases, merges, Merchant/People overrides)
        val payeeRulesArray = JSONArray()
        for (rule in payeeRules) {
            val obj = JSONObject().apply {
                put("patternKey", rule.patternKey)
                putOpt("displayName", rule.displayName)
                putOpt("payeeType", rule.payeeType)
                put("updatedAt", rule.updatedAt)
            }
            payeeRulesArray.put(obj)
        }
        dataObj.put("payeeRules", payeeRulesArray)

        root.put("data", dataObj)

        val rawDataString = dataObj.toString()
        val checksum = computeSha256(rawDataString)
        root.put("checksum", checksum)

        root.toString(2)
    }

    /**
     * Encrypts a serialized VARSEL_BACKUP JSON payload into a password-protected
     * v2 envelope using AES-256-GCM with a key derived via PBKDF2-HMAC-SHA256.
     */
    fun encryptBackupPayload(plainJson: String, password: CharArray): String {
        require(password.size >= MIN_PASSWORD_LENGTH) {
            "Backup password must be at least $MIN_PASSWORD_LENGTH characters."
        }

        val secureRandom = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { secureRandom.nextBytes(it) }

        val keyBytes = deriveAesKeyBytes(password, salt, KDF_ITERATIONS)
        val ciphertext = try {
            val cipher = Cipher.getInstance(CIPHER_ALGORITHM)
            val keySpec = SecretKeySpec(keyBytes, "AES")
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))
        } finally {
            keyBytes.fill(0)
        }

        val plainRoot = JSONObject(plainJson)
        val encoder = Base64.getEncoder()

        return JSONObject().apply {
            put("format", FORMAT_ENCRYPTED)
            put("version", ENCRYPTED_VERSION)
            put("timestamp", plainRoot.optLong("timestamp", System.currentTimeMillis()))
            put("appVersion", plainRoot.optString("appVersion", BuildConfig.VERSION_NAME))
            put("kdf", KDF_ALGORITHM)
            put("iterations", KDF_ITERATIONS)
            put("salt", encoder.encodeToString(salt))
            put("iv", encoder.encodeToString(iv))
            put("ciphertext", encoder.encodeToString(ciphertext))
        }.toString(2)
    }

    /**
     * Decrypts a password-protected v2 backup envelope back into its inner VARSEL_BACKUP JSON.
     */
    fun decryptBackupPayload(envelopeJson: String, password: CharArray): String {
        require(password.isNotEmpty()) { "Please enter the backup password." }

        val root = JSONObject(envelopeJson)
        val format = root.optString("format")
        require(format == FORMAT_ENCRYPTED) { "Not an encrypted Varsel backup file." }

        val version = root.optInt("version", -1)
        require(version == ENCRYPTED_VERSION) { "Unsupported encrypted backup version." }

        val kdf = root.optString("kdf")
        require(kdf == KDF_ALGORITHM) { "Unsupported backup encryption algorithm." }

        val iterations = root.optInt("iterations", -1)
        require(iterations in MIN_KDF_ITERATIONS..MAX_KDF_ITERATIONS) {
            "Invalid backup encryption parameters."
        }

        val decoder = Base64.getDecoder()
        val salt = decoder.decode(root.getString("salt"))
        val iv = decoder.decode(root.getString("iv"))
        val ciphertext = decoder.decode(root.getString("ciphertext"))

        require(salt.size == SALT_BYTES && iv.size == IV_BYTES && ciphertext.isNotEmpty()) {
            "Encrypted backup metadata is corrupted."
        }

        val keyBytes = deriveAesKeyBytes(password, salt, iterations)
        val plaintextBytes = try {
            val cipher = Cipher.getInstance(CIPHER_ALGORITHM)
            val keySpec = SecretKeySpec(keyBytes, "AES")
            cipher.init(Cipher.DECRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.doFinal(ciphertext)
        } catch (e: AEADBadTagException) {
            throw IllegalArgumentException("Incorrect password or corrupted backup file.", e)
        } finally {
            keyBytes.fill(0)
        }

        return String(plaintextBytes, Charsets.UTF_8)
    }

    suspend fun exportBackupToStream(outputStream: OutputStream) = withContext(Dispatchers.IO) {
        val payload = createBackupPayload()
        outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
            writer.write(payload)
            writer.flush()
        }
    }

    suspend fun exportEncryptedBackupToStream(
        outputStream: OutputStream,
        password: CharArray
    ) = withContext(Dispatchers.IO) {
        val plainPayload = createBackupPayload()
        val encryptedEnvelope = encryptBackupPayload(plainPayload, password)
        outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
            writer.write(encryptedEnvelope)
            writer.flush()
        }
    }

    suspend fun exportBackupToCacheAndGetUri(context: Context): FileExportResult = withContext(Dispatchers.IO) {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val fileName = "varsel_backup_${formatFileNameTimestamp()}.varsel"
        val file = File(exportDir, fileName)

        FileOutputStream(file).use { fos ->
            exportBackupToStream(fos)
        }

        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)

        FileExportResult(
            file = file,
            uri = uri,
            fileName = fileName,
            mimeType = "application/json",
            recordCount = 1
        )
    }

    suspend fun exportEncryptedBackupToCacheAndGetUri(
        context: Context,
        password: CharArray
    ): FileExportResult = withContext(Dispatchers.IO) {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val fileName = "varsel_backup_${formatFileNameTimestamp()}.varsel"
        val file = File(exportDir, fileName)

        FileOutputStream(file).use { fos ->
            exportEncryptedBackupToStream(fos, password)
        }

        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)

        FileExportResult(
            file = file,
            uri = uri,
            fileName = fileName,
            mimeType = "application/octet-stream",
            recordCount = 1
        )
    }

    fun createShareIntent(context: Context, result: FileExportResult): Intent {
        val isEncrypted = result.mimeType == "application/octet-stream"
        return Intent(Intent.ACTION_SEND).apply {
            type = result.mimeType
            putExtra(Intent.EXTRA_STREAM, result.uri)
            putExtra(
                Intent.EXTRA_SUBJECT,
                if (isEncrypted) "Varsel Encrypted Database Backup" else "Varsel Database Backup"
            )
            putExtra(
                Intent.EXTRA_TEXT,
                if (isEncrypted) {
                    "Here is your password-encrypted database backup (.varsel) from Varsel."
                } else {
                    "Here is your database backup (.varsel) from Varsel."
                }
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    /**
     * Inspects a backup input stream with a strict size limit and checksum verification
     * without mutating the database. Encrypted v2 backups return [BackupInspectionResult.NeedsPassword].
     */
    suspend fun inspectBackupStream(inputStream: InputStream): BackupInspectionResult = withContext(Dispatchers.IO) {
        try {
            val content = inputStream.use { readStreamBounded(it, MAX_BACKUP_BYTES) }
            inspectBackupContent(content)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            BackupInspectionResult.Invalid(e.localizedMessage ?: "Failed to read backup file.")
        }
    }

    /**
     * Inspects a backup string directly (supports both v2 encrypted envelopes and legacy v1 plaintext).
     */
    fun inspectBackupContent(content: String): BackupInspectionResult {
        return try {
            if (content.toByteArray(Charsets.UTF_8).size > MAX_BACKUP_BYTES) {
                return BackupInspectionResult.Invalid("Backup file exceeds the 50 MB safety limit.")
            }

            val root = JSONObject(content)
            when (root.optString("format")) {
                FORMAT_ENCRYPTED -> {
                    val version = root.optInt("version", -1)
                    if (version != ENCRYPTED_VERSION) {
                        return BackupInspectionResult.Invalid("Unsupported encrypted backup version.")
                    }
                    BackupInspectionResult.NeedsPassword(
                        rawEnvelope = content,
                        timestamp = root.optLong("timestamp", 0L),
                        appVersion = root.optString("appVersion", "Unknown")
                    )
                }
                FORMAT_PLAINTEXT -> inspectPlaintextBackup(content, isEncrypted = false)
                else -> BackupInspectionResult.Invalid("Not a valid Varsel backup file format.")
            }
        } catch (e: Exception) {
            BackupInspectionResult.Invalid(e.localizedMessage ?: "Failed to parse backup file.")
        }
    }

    /**
     * Decrypts and validates a password-protected backup envelope without mutating the database.
     */
    suspend fun inspectEncryptedBackup(
        rawEnvelope: String,
        password: CharArray
    ): BackupInspectionResult = withContext(Dispatchers.IO) {
        try {
            val decryptedJson = decryptBackupPayload(rawEnvelope, password)
            inspectPlaintextBackup(decryptedJson, isEncrypted = true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            BackupInspectionResult.Invalid(e.localizedMessage ?: "Unable to unlock backup file.")
        }
    }

    private fun inspectPlaintextBackup(
        content: String,
        isEncrypted: Boolean
    ): BackupInspectionResult {
        val root = JSONObject(content)
        val format = root.optString("format")
        if (format != FORMAT_PLAINTEXT) {
            return BackupInspectionResult.Invalid("Not a valid Varsel backup file format.")
        }

        val timestamp = root.optLong("timestamp", 0L)
        val appVersion = root.optString("appVersion", "Unknown")
        val device = root.optString("device", "Unknown")

        val dataObj = root.optJSONObject("data")
            ?: return BackupInspectionResult.Invalid("Missing backup database records.")

        val checksumVerified = verifyChecksumIfPresent(root, dataObj)
        if (checksumVerified == false) {
            return BackupInspectionResult.Invalid(
                "Backup integrity check failed. The file may be corrupted or modified."
            )
        }

        val txCount = dataObj.optJSONArray("transactions")?.length() ?: 0
        val catCount = dataObj.optJSONArray("categories")?.length() ?: 0
        val budgetCount = dataObj.optJSONArray("budgets")?.length() ?: 0
        val recurringCount = dataObj.optJSONArray("recurringItems")?.length() ?: 0
        val loanCount = dataObj.optJSONArray("loanAccounts")?.length() ?: 0

        return BackupInspectionResult.Valid(
            timestamp = timestamp,
            appVersion = appVersion,
            device = device,
            transactionCount = txCount,
            categoryCount = catCount,
            budgetCount = budgetCount,
            recurringCount = recurringCount,
            loanCount = loanCount,
            rawJson = content,
            isEncrypted = isEncrypted,
            checksumVerified = checksumVerified == true
        )
    }

    /**
     * Restores database atomically from a validated JSON string.
     */
    suspend fun restoreDatabase(rawJson: String): Boolean = withContext(Dispatchers.IO) {
        val root = JSONObject(rawJson)
        val dataObj = root.getJSONObject("data")

        if (verifyChecksumIfPresent(root, dataObj) == false) {
            throw IllegalStateException(
                "Backup integrity check failed. The file may be corrupted or modified."
            )
        }

        database.withTransaction {
            // Step 1: Wipe existing tables
            database.clearAllTables()

            // Step 2: Restore Categories
            val catArray = dataObj.optJSONArray("categories")
            if (catArray != null) {
                val list = mutableListOf<CategoryEntity>()
                for (i in 0 until catArray.length()) {
                    val o = catArray.getJSONObject(i)
                    list.add(
                        CategoryEntity(
                            id = o.optLong("id", 0L),
                            name = o.getString("name"),
                            colorHex = o.getString("colorHex"),
                            iconName = o.getString("iconName"),
                            budgetLimit = o.optDouble("budgetLimit", 0.0),
                            keywords = o.optString("keywords", ""),
                            type = o.optString("type", "EXPENSE"),
                            spendingBucket = if (o.has("spendingBucket") && !o.isNull("spendingBucket")) {
                                o.optString("spendingBucket").ifBlank { null }
                            } else {
                                null
                            }
                        )
                    )
                }
                database.categoryDao().insertCategories(list)
            }

            // Step 3: Restore Transactions
            val txArray = dataObj.optJSONArray("transactions")
            if (txArray != null) {
                val list = mutableListOf<TransactionEntity>()
                for (i in 0 until txArray.length()) {
                    val o = txArray.getJSONObject(i)
                    list.add(
                        TransactionEntity(
                            id = o.optLong("id", 0L),
                            amount = o.getDouble("amount"),
                            type = o.getString("type"),
                            description = o.getString("description"),
                            category = o.getString("category"),
                            dateTimestamp = o.getLong("dateTimestamp"),
                            referenceNumber = o.optStringOrNull("referenceNumber"),
                            transactionFingerprint = o.optStringOrNull("transactionFingerprint"),
                            accountId = o.optStringOrNull("accountId"),
                            accountLast4 = o.optStringOrNull("accountLast4"),
                            recurringItemId = if (o.has("recurringItemId") && !o.isNull("recurringItemId")) o.getLong("recurringItemId") else null,
                            transactionLinkId = o.optStringOrNull("transactionLinkId"),
                            transferLinkId = o.optStringOrNull("transferLinkId"),
                            role = o.optString("role", "NORMAL"),
                            bankName = o.optStringOrNull("bankName"),
                            rawDescription = o.optStringOrNull("rawDescription"),
                            notes = o.optStringOrNull("notes"),
                            statementSnapshotId = if (o.has("statementSnapshotId") && !o.isNull("statementSnapshotId")) o.getLong("statementSnapshotId") else null
                        )
                    )
                }
                database.transactionDao().insertTransactions(list)
            }

            // Step 4: Restore Budgets
            val budgetArray = dataObj.optJSONArray("budgets")
            if (budgetArray != null) {
                val list = mutableListOf<BudgetEntity>()
                for (i in 0 until budgetArray.length()) {
                    val o = budgetArray.getJSONObject(i)
                    list.add(
                        BudgetEntity(
                            id = o.optLong("id", 0L),
                            name = o.getString("name"),
                            categoryName = o.getString("categoryName"),
                            amount = o.getDouble("amount"),
                            period = o.optString("period", "MONTHLY"),
                            startDayOfMonth = o.optInt("startDayOfMonth", 1),
                            limitTotalType = o.optString("limitTotalType", "CONTRIBUTED"),
                            spendingLimitType = o.optString("spendingLimitType", "FIXED"),
                            budgetType = o.optString("budgetType", "EXPENSE"),
                            colorHex = o.optStringOrNull("colorHex"),
                            iconName = o.optStringOrNull("iconName"),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                            matchKeywords = o.optStringOrNull("matchKeywords"),
                            goalTrackingMode = o.optStringOrNull("goalTrackingMode"),
                            targetDateMillis = if (o.has("targetDateMillis") && !o.isNull("targetDateMillis")) o.getLong("targetDateMillis") else null
                        )
                    )
                }
                database.budgetDao().insertBudgets(list)
            }

            // Step 5: Restore Recurring Items
            val recArray = dataObj.optJSONArray("recurringItems")
            if (recArray != null) {
                val list = mutableListOf<RecurringItemEntity>()
                for (i in 0 until recArray.length()) {
                    val o = recArray.getJSONObject(i)
                    list.add(
                        RecurringItemEntity(
                            id = o.optLong("id", 0L),
                            title = o.getString("title"),
                            notes = o.optStringOrNull("notes"),
                            amount = o.getDouble("amount"),
                            isVariableAmount = o.optBoolean("isVariableAmount", false),
                            type = o.getString("type"),
                            frequency = o.getString("frequency"),
                            startDateTimestamp = o.getLong("startDateTimestamp"),
                            nextOccurrenceTimestamp = o.getLong("nextOccurrenceTimestamp"),
                            endDateTimestamp = if (o.has("endDateTimestamp") && !o.isNull("endDateTimestamp")) o.getLong("endDateTimestamp") else null,
                            isActive = o.optBoolean("isActive", true),
                            accountId = o.optStringOrNull("accountId"),
                            accountLast4 = o.optStringOrNull("accountLast4"),
                            bankName = o.optStringOrNull("bankName"),
                            category = o.optString("category", "Other"),
                            lastGeneratedTimestamp = if (o.has("lastGeneratedTimestamp") && !o.isNull("lastGeneratedTimestamp")) o.getLong("lastGeneratedTimestamp") else null,
                            createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                        )
                    )
                }
                database.recurringItemDao().insertRecurringItems(list)
            }

            // Step 6: Restore Loan Accounts
            val loanArray = dataObj.optJSONArray("loanAccounts")
            if (loanArray != null) {
                val list = mutableListOf<LoanAccountEntity>()
                for (i in 0 until loanArray.length()) {
                    val o = loanArray.getJSONObject(i)
                    list.add(
                        LoanAccountEntity(
                            id = o.optLong("id", 0L),
                            name = o.getString("name"),
                            loanType = o.getString("loanType"),
                            principal = o.getDouble("principal"),
                            annualInterestRate = o.getDouble("annualInterestRate"),
                            emiAmount = o.getDouble("emiAmount"),
                            totalTenureMonths = o.getInt("totalTenureMonths"),
                            startDateTimestamp = o.getLong("startDateTimestamp"),
                            collateralOrNotes = o.optStringOrNull("collateralOrNotes"),
                            status = o.optString("status", "ACTIVE"),
                            linkedBankAccountId = o.optStringOrNull("linkedBankAccountId"),
                            bankAccountLast4 = o.optStringOrNull("bankAccountLast4"),
                            lenderName = o.optStringOrNull("lenderName"),
                            loanAccountNumber = o.optStringOrNull("loanAccountNumber"),
                            interestType = o.optString("interestType", "FIXED"),
                            repaymentType = o.optString("repaymentType", "MONTHLY_EMI"),
                            benchmarkRate = if (o.has("benchmarkRate") && !o.isNull("benchmarkRate")) o.getDouble("benchmarkRate") else null,
                            spreadRate = if (o.has("spreadRate") && !o.isNull("spreadRate")) o.getDouble("spreadRate") else null,
                            matchKeywords = o.optStringOrNull("matchKeywords"),
                            autoLinkEnabled = o.optBoolean("autoLinkEnabled", true),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
                database.loanAccountDao().insertLoanAccounts(list)
            }

            // Step 7: Restore Loan Payments
            val paymentArray = dataObj.optJSONArray("loanPayments")
            if (paymentArray != null) {
                val list = mutableListOf<LoanPaymentEntity>()
                for (i in 0 until paymentArray.length()) {
                    val o = paymentArray.getJSONObject(i)
                    list.add(
                        LoanPaymentEntity(
                            id = o.optLong("id", 0L),
                            loanId = o.getLong("loanId"),
                            paymentDateTimestamp = o.getLong("paymentDateTimestamp"),
                            amount = o.getDouble("amount"),
                            principalComponent = o.getDouble("principalComponent"),
                            interestComponent = o.getDouble("interestComponent"),
                            paymentType = o.optString("paymentType", "REGULAR_EMI"),
                            linkedTransactionId = if (o.has("linkedTransactionId") && !o.isNull("linkedTransactionId")) o.getLong("linkedTransactionId") else null,
                            notes = o.optStringOrNull("notes"),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
                database.loanPaymentDao().insertPayments(list)
            }

            // Step 8: Restore Statement Snapshots
            val snapArray = dataObj.optJSONArray("statementSnapshots")
            if (snapArray != null) {
                val list = mutableListOf<StatementSnapshotEntity>()
                for (i in 0 until snapArray.length()) {
                    val o = snapArray.getJSONObject(i)
                    list.add(
                        StatementSnapshotEntity(
                            id = o.optLong("id", 0L),
                            accountId = o.optStringOrNull("accountId"),
                            accountLast4 = o.optStringOrNull("accountLast4"),
                            statementStartDate = if (o.has("statementStartDate") && !o.isNull("statementStartDate")) o.getLong("statementStartDate") else null,
                            statementEndDate = if (o.has("statementEndDate") && !o.isNull("statementEndDate")) o.getLong("statementEndDate") else null,
                            openingBalance = if (o.has("openingBalance") && !o.isNull("openingBalance")) o.getDouble("openingBalance") else null,
                            totalCredits = if (o.has("totalCredits") && !o.isNull("totalCredits")) o.getDouble("totalCredits") else null,
                            totalDebits = if (o.has("totalDebits") && !o.isNull("totalDebits")) o.getDouble("totalDebits") else null,
                            endingBalance = if (o.has("endingBalance") && !o.isNull("endingBalance")) o.getDouble("endingBalance") else null,
                            importedAt = o.getLong("importedAt"),
                            bankName = o.optStringOrNull("bankName"),
                            ifscCode = o.optStringOrNull("ifscCode")
                        )
                    )
                }
                database.statementSnapshotDao().insertSnapshots(list)
            }

            // Step 9: Restore Financial Event Allocations
            val allocArray = dataObj.optJSONArray("financialEventAllocations")
            if (allocArray != null) {
                val list = mutableListOf<FinancialEventAllocationEntity>()
                for (i in 0 until allocArray.length()) {
                    val o = allocArray.getJSONObject(i)
                    list.add(
                        FinancialEventAllocationEntity(
                            id = o.optLong("id", 0L),
                            transactionId = o.getLong("transactionId"),
                            transactionLinkId = o.getString("transactionLinkId"),
                            allocatedAmount = o.getDouble("allocatedAmount"),
                            createdAt = o.getLong("createdAt")
                        )
                    )
                }
                database.financialEventAllocationDao().insertAllocations(list)
            }

            // Step 10: Restore Custom Rules
            val ruleArray = dataObj.optJSONArray("customRules")
            if (ruleArray != null) {
                val list = mutableListOf<CustomRuleEntity>()
                for (i in 0 until ruleArray.length()) {
                    val o = ruleArray.getJSONObject(i)
                    list.add(
                        CustomRuleEntity(
                            id = o.optLong("id", 0L),
                            pattern = o.getString("pattern"),
                            displayDescription = o.getString("displayDescription"),
                            categoryName = o.getString("categoryName")
                        )
                    )
                }
                database.customRuleDao().insertCustomRules(list)
            }

            // Step 11: Restore Transaction Link Groups
            val grpArray = dataObj.optJSONArray("transactionLinkGroups")
            if (grpArray != null) {
                val list = mutableListOf<TransactionLinkGroupEntity>()
                for (i in 0 until grpArray.length()) {
                    val o = grpArray.getJSONObject(i)
                    list.add(
                        TransactionLinkGroupEntity(
                            transactionLinkId = o.getString("transactionLinkId"),
                            groupName = o.getString("groupName"),
                            category = o.getString("category"),
                            createdAt = o.getLong("createdAt"),
                            isManuallySettled = o.optBoolean("isManuallySettled", false),
                            expectedReimbursement = if (o.has("expectedReimbursement") && !o.isNull("expectedReimbursement")) {
                                o.optDouble("expectedReimbursement").takeIf { !it.isNaN() }
                            } else {
                                null
                            }
                        )
                    )
                }
                database.transactionLinkGroupDao().insertGroups(list)
            }

            // Step 12: Restore Goal Allocations (filtered to existing goal & transaction IDs for FK integrity)
            val goalAllocArray = dataObj.optJSONArray("goalAllocations")
            if (goalAllocArray != null) {
                val validGoalIds = database.budgetDao().getAllBudgetsList().map { it.id }.toSet()
                val validTxIds = database.transactionDao().getAllTransactionsList().map { it.id }.toSet()
                val list = mutableListOf<GoalAllocationEntity>()
                for (i in 0 until goalAllocArray.length()) {
                    val o = goalAllocArray.getJSONObject(i)
                    val goalId = o.getLong("goalId")
                    val txId = o.getLong("transactionId")
                    if (goalId in validGoalIds && txId in validTxIds) {
                        list.add(
                            GoalAllocationEntity(
                                id = o.optLong("id", 0L),
                                goalId = goalId,
                                transactionId = txId,
                                allocatedAmount = o.getDouble("allocatedAmount"),
                                createdAt = o.optLong("createdAt", System.currentTimeMillis())
                            )
                        )
                    }
                }
                if (list.isNotEmpty()) {
                    database.goalAllocationDao().insertAllocations(list)
                }
            }

            // Step 13: Restore Payee Rules atomically inside the Room transaction
            val payeeRulesArray = dataObj.optJSONArray("payeeRules")
            if (payeeRulesArray != null) {
                val list = mutableListOf<PayeeRuleEntity>()
                for (i in 0 until payeeRulesArray.length()) {
                    val o = payeeRulesArray.getJSONObject(i)
                    val patternKey = o.optString("patternKey", "").trim().lowercase(Locale.ENGLISH)
                    if (patternKey.isBlank()) continue
                    val displayName = o.optStringOrNull("displayName")?.trim()?.takeIf { it.isNotBlank() }
                    val rawType = o.optStringOrNull("payeeType")?.trim()?.uppercase(Locale.ENGLISH)
                    val payeeType = rawType?.takeIf { it == "MERCHANT" || it == "PERSON" }
                    if (displayName == null && payeeType == null) continue
                    list.add(
                        PayeeRuleEntity(
                            patternKey = patternKey,
                            displayName = displayName,
                            payeeType = payeeType,
                            updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                        )
                    )
                }
                if (list.isNotEmpty()) {
                    database.payeeRuleDao().upsertRules(list)
                }
            }
        }

        true
    }

    private fun JSONObject.optStringOrNull(key: String): String? {
        return if (has(key) && !isNull(key)) {
            val str = optString(key)
            if (str.isEmpty()) null else str
        } else null
    }

    private fun deriveAesKeyBytes(password: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password, salt, iterations, KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(KDF_ALGORITHM)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun verifyChecksumIfPresent(root: JSONObject, dataObj: JSONObject): Boolean? {
        if (!root.has("checksum") || root.isNull("checksum")) return null
        val expected = root.optString("checksum", "").trim().lowercase(Locale.ROOT)
        if (expected.isEmpty()) return null
        val actual = computeSha256(dataObj.toString())
        return MessageDigest.isEqual(
            expected.toByteArray(Charsets.UTF_8),
            actual.toByteArray(Charsets.UTF_8)
        )
    }

    private fun readStreamBounded(inputStream: InputStream, maxBytes: Long): String {
        val buffer = ByteArray(8192)
        val output = ByteArrayOutputStream()
        var totalBytes = 0L
        while (true) {
            val read = inputStream.read(buffer)
            if (read == -1) break
            totalBytes += read
            if (totalBytes > maxBytes) {
                throw IllegalArgumentException("Backup file exceeds the 50 MB safety limit.")
            }
            output.write(buffer, 0, read)
        }
        return String(output.toByteArray(), Charsets.UTF_8)
    }

    private fun computeSha256(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(text.toByteArray(Charsets.UTF_8))
        return hash.joinToString("") { "%02x".format(Locale.ROOT, it) }
    }

    companion object {
        const val FORMAT_PLAINTEXT = "VARSEL_BACKUP"
        const val FORMAT_ENCRYPTED = "VARSEL_ENCRYPTED_BACKUP"
        const val ENCRYPTED_VERSION = 2
        const val MAX_BACKUP_BYTES = 50L * 1024 * 1024
        const val MIN_PASSWORD_LENGTH = 6

        private const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
        private const val CIPHER_ALGORITHM = "AES/GCM/NoPadding"
        private const val KDF_ITERATIONS = 120_000
        private const val MIN_KDF_ITERATIONS = 10_000
        private const val MAX_KDF_ITERATIONS = 1_000_000
        private const val SALT_BYTES = 16
        private const val IV_BYTES = 12
        private const val KEY_BITS = 256
        private const val GCM_TAG_BITS = 128
    }
}

sealed class BackupInspectionResult {
    data class Valid(
        val timestamp: Long,
        val appVersion: String,
        val device: String,
        val transactionCount: Int,
        val categoryCount: Int,
        val budgetCount: Int,
        val recurringCount: Int,
        val loanCount: Int,
        val rawJson: String,
        val isEncrypted: Boolean = false,
        val checksumVerified: Boolean = false
    ) : BackupInspectionResult()

    data class NeedsPassword(
        val rawEnvelope: String,
        val timestamp: Long,
        val appVersion: String
    ) : BackupInspectionResult()

    data class Invalid(val reason: String) : BackupInspectionResult()
}
