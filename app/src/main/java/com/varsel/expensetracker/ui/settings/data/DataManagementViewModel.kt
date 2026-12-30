package com.varsel.expensetracker.ui.settings.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.varsel.expensetracker.data.export.BackupInspectionResult
import com.varsel.expensetracker.data.export.BackupRestoreEngine
import com.varsel.expensetracker.data.export.CsvExportEngine
import com.varsel.expensetracker.data.export.PdfReportGenerator
import com.varsel.expensetracker.data.local.entity.TransactionEntity
import com.varsel.expensetracker.data.repository.toEntity
import com.varsel.expensetracker.domain.model.Transaction
import com.varsel.expensetracker.domain.repository.TransactionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

enum class ExportPeriod(val label: String) {
    CURRENT_MONTH("Current Month"),
    LAST_3_MONTHS("Last 3 Months"),
    LAST_6_MONTHS("Last 6 Months"),
    LAST_12_MONTHS("Last 12 Months"),
    ALL_TIME("All Time")
}

data class DataManagementUiState(
    val selectedPeriod: ExportPeriod = ExportPeriod.CURRENT_MONTH,
    val totalTransactionsCount: Int = 0,
    val filteredTransactionsCount: Int = 0,
    val isGenerating: Boolean = false,
    val isRestoring: Boolean = false,
    val isUnlocking: Boolean = false,
    val pendingShareIntent: Intent? = null,
    val pendingEncryptedBackup: BackupInspectionResult.NeedsPassword? = null,
    val unlockErrorMessage: String? = null,
    val inspectedBackup: BackupInspectionResult.Valid? = null,
    val successMessage: String? = null,
    val errorMessage: String? = null
)

@HiltViewModel
class DataManagementViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val csvExportEngine: CsvExportEngine,
    private val pdfReportGenerator: PdfReportGenerator,
    private val backupRestoreEngine: BackupRestoreEngine,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(DataManagementUiState())
    val uiState: StateFlow<DataManagementUiState> = _uiState.asStateFlow()

    private var allTransactions: List<TransactionEntity> = emptyList()

    init {
        loadTransactions()
    }

    private fun loadTransactions() {
        viewModelScope.launch {
            transactionRepository.getAllTransactions().collect { list ->
                val entities = list.map { it.toEntity() }
                allTransactions = entities
                updateCounts()
            }
        }
    }

    fun onSelectPeriod(period: ExportPeriod) {
        _uiState.update { it.copy(selectedPeriod = period) }
        updateCounts()
    }

    private fun updateCounts() {
        val filtered = filterTransactionsByPeriod(allTransactions, _uiState.value.selectedPeriod)
        _uiState.update {
            it.copy(
                totalTransactionsCount = allTransactions.size,
                filteredTransactionsCount = filtered.size
            )
        }
    }

    private fun filterTransactionsByPeriod(
        list: List<TransactionEntity>,
        period: ExportPeriod
    ): List<TransactionEntity> {
        if (period == ExportPeriod.ALL_TIME) return list

        val now = LocalDate.now()
        val zone = ZoneId.systemDefault()

        val startInclusive = when (period) {
            ExportPeriod.CURRENT_MONTH -> now.withDayOfMonth(1)
            ExportPeriod.LAST_3_MONTHS -> now.minusMonths(2).withDayOfMonth(1)
            ExportPeriod.LAST_6_MONTHS -> now.minusMonths(5).withDayOfMonth(1)
            ExportPeriod.LAST_12_MONTHS -> now.minusMonths(11).withDayOfMonth(1)
            ExportPeriod.ALL_TIME -> LocalDate.MIN
        }

        val startTimestamp = startInclusive.atStartOfDay(zone).toInstant().toEpochMilli()

        return list.filter { it.dateTimestamp >= startTimestamp }
    }

    fun exportCsv() {
        viewModelScope.launch {
            _uiState.update { it.copy(isGenerating = true, errorMessage = null) }
            try {
                val targets = filterTransactionsByPeriod(allTransactions, _uiState.value.selectedPeriod)
                if (targets.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            isGenerating = false,
                            errorMessage = "No transactions found for the selected period."
                        )
                    }
                    return@launch
                }

                val exportResult = csvExportEngine.exportToCacheAndGetUri(context, targets)
                val shareIntent = csvExportEngine.createShareIntent(context, exportResult)

                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        pendingShareIntent = shareIntent,
                        successMessage = "CSV generated: ${exportResult.fileName} (${exportResult.recordCount} rows)"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        errorMessage = "Failed to export CSV: ${e.localizedMessage}"
                    )
                }
            }
        }
    }

    fun exportPdf() {
        viewModelScope.launch {
            _uiState.update { it.copy(isGenerating = true, errorMessage = null) }
            try {
                val period = _uiState.value.selectedPeriod
                val targets = filterTransactionsByPeriod(allTransactions, period)
                if (targets.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            isGenerating = false,
                            errorMessage = "No transactions found for the selected period."
                        )
                    }
                    return@launch
                }

                val exportResult = pdfReportGenerator.generateReportToCacheAndGetUri(context, targets, period.label)
                val shareIntent = pdfReportGenerator.createShareIntent(context, exportResult)

                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        pendingShareIntent = shareIntent,
                        successMessage = "PDF statement generated: ${exportResult.fileName}"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        errorMessage = "Failed to generate PDF: ${e.localizedMessage}"
                    )
                }
            }
        }
    }

    fun createBackup(password: String? = null) {
        if (password == null) {
            viewModelScope.launch {
                _uiState.update { it.copy(isGenerating = true, errorMessage = null) }
                try {
                    val exportResult = backupRestoreEngine.exportBackupToCacheAndGetUri(context)
                    val shareIntent = backupRestoreEngine.createShareIntent(context, exportResult)

                    _uiState.update {
                        it.copy(
                            isGenerating = false,
                            pendingShareIntent = shareIntent,
                            successMessage = "Backup generated (unencrypted): ${exportResult.fileName}"
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _uiState.update {
                        it.copy(
                            isGenerating = false,
                            errorMessage = "Failed to create backup: ${e.localizedMessage}"
                        )
                    }
                }
            }
            return
        }

        val passwordChars = password.toCharArray()
        if (passwordChars.size < BackupRestoreEngine.MIN_PASSWORD_LENGTH) {
            passwordChars.fill('\u0000')
            _uiState.update {
                it.copy(
                    errorMessage = "Backup password must be at least ${BackupRestoreEngine.MIN_PASSWORD_LENGTH} characters."
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isGenerating = true, errorMessage = null) }
            try {
                val exportResult = backupRestoreEngine.exportEncryptedBackupToCacheAndGetUri(
                    context = context,
                    password = passwordChars
                )
                val shareIntent = backupRestoreEngine.createShareIntent(context, exportResult)

                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        pendingShareIntent = shareIntent,
                        successMessage = "Encrypted backup generated: ${exportResult.fileName}"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        errorMessage = "Failed to create backup: ${e.localizedMessage}"
                    )
                }
            } finally {
                passwordChars.fill('\u0000')
            }
        }
    }

    fun onBackupFileSelected(uri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGenerating = true,
                    errorMessage = null,
                    unlockErrorMessage = null,
                    pendingEncryptedBackup = null
                )
            }
            try {
                val inputStream = context.contentResolver.openInputStream(uri)
                if (inputStream == null) {
                    _uiState.update {
                        it.copy(
                            isGenerating = false,
                            errorMessage = "Unable to open selected file."
                        )
                    }
                    return@launch
                }

                when (val result = backupRestoreEngine.inspectBackupStream(inputStream)) {
                    is BackupInspectionResult.Valid -> {
                        _uiState.update {
                            it.copy(
                                isGenerating = false,
                                inspectedBackup = result
                            )
                        }
                    }
                    is BackupInspectionResult.NeedsPassword -> {
                        _uiState.update {
                            it.copy(
                                isGenerating = false,
                                pendingEncryptedBackup = result,
                                unlockErrorMessage = null
                            )
                        }
                    }
                    is BackupInspectionResult.Invalid -> {
                        _uiState.update {
                            it.copy(
                                isGenerating = false,
                                errorMessage = "Invalid backup: ${result.reason}"
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        errorMessage = "Error inspecting backup: ${e.localizedMessage}"
                    )
                }
            }
        }
    }

    fun unlockEncryptedBackup(password: String) {
        val pending = _uiState.value.pendingEncryptedBackup ?: return
        val passwordChars = password.toCharArray()
        if (passwordChars.isEmpty()) {
            _uiState.update { it.copy(unlockErrorMessage = "Please enter the backup password.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isUnlocking = true, unlockErrorMessage = null) }
            try {
                when (val result = backupRestoreEngine.inspectEncryptedBackup(pending.rawEnvelope, passwordChars)) {
                    is BackupInspectionResult.Valid -> {
                        _uiState.update {
                            it.copy(
                                isUnlocking = false,
                                pendingEncryptedBackup = null,
                                unlockErrorMessage = null,
                                inspectedBackup = result
                            )
                        }
                    }
                    is BackupInspectionResult.Invalid -> {
                        _uiState.update {
                            it.copy(
                                isUnlocking = false,
                                unlockErrorMessage = result.reason
                            )
                        }
                    }
                    is BackupInspectionResult.NeedsPassword -> {
                        _uiState.update {
                            it.copy(
                                isUnlocking = false,
                                unlockErrorMessage = "Please enter the backup password."
                            )
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isUnlocking = false,
                        unlockErrorMessage = e.localizedMessage ?: "Failed to unlock backup."
                    )
                }
            } finally {
                passwordChars.fill('\u0000')
            }
        }
    }

    fun dismissUnlockDialog() {
        _uiState.update {
            it.copy(
                pendingEncryptedBackup = null,
                unlockErrorMessage = null,
                isUnlocking = false
            )
        }
    }

    fun confirmRestore() {
        val inspection = _uiState.value.inspectedBackup ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isRestoring = true, errorMessage = null) }
            try {
                val success = backupRestoreEngine.restoreDatabase(inspection.rawJson)
                if (success) {
                    _uiState.update {
                        it.copy(
                            isRestoring = false,
                            inspectedBackup = null,
                            successMessage = "Database restored successfully! (${inspection.transactionCount} transactions)"
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isRestoring = false,
                            errorMessage = "Restore failed. Existing database was left unchanged."
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isRestoring = false,
                        errorMessage = "Restore error: ${e.localizedMessage}"
                    )
                }
            }
        }
    }

    fun dismissRestoreDialog() {
        _uiState.update { it.copy(inspectedBackup = null) }
    }

    fun onShareIntentHandled() {
        _uiState.update { it.copy(pendingShareIntent = null) }
    }

    fun dismissSuccessMessage() {
        _uiState.update { it.copy(successMessage = null) }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }
}
