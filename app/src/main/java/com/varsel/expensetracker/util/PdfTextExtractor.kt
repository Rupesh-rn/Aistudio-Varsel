package com.varsel.expensetracker.util

import android.content.Context
import android.net.Uri
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject

sealed class PdfExtractionResult {
    data class Success(val text: String) : PdfExtractionResult()
    object PasswordRequired : PdfExtractionResult()
    object InvalidPassword : PdfExtractionResult()
    data class Error(val message: String? = null) : PdfExtractionResult()
}

class PdfTextExtractor @Inject constructor() {

    suspend fun extractTextFromPdf(
        context: Context,
        uri: Uri,
        password: String? = null
    ): PdfExtractionResult {

        return withContext(Dispatchers.IO) {

            try {

                // --------------------------------------------------------
                // STEP 1 : Try extracting embedded text using PDFBox
                // --------------------------------------------------------

                PDFBoxResourceLoader.init(context)

                context.contentResolver.openInputStream(uri)?.use { input ->

                    val document = try {
                        if (!password.isNullOrEmpty()) {
                            PDDocument.load(input, password)
                        } else {
                            PDDocument.load(input)
                        }
                    } catch (e: InvalidPasswordException) {
                        return@withContext if (password.isNullOrEmpty()) {
                            PdfExtractionResult.PasswordRequired
                        } else {
                            PdfExtractionResult.InvalidPassword
                        }
                    } catch (e: IOException) {
                        val msg = e.message?.lowercase().orEmpty()
                        if (msg.contains("password") || msg.contains("encrypted") || msg.contains("protection")) {
                            return@withContext if (password.isNullOrEmpty()) {
                                PdfExtractionResult.PasswordRequired
                            } else {
                                PdfExtractionResult.InvalidPassword
                            }
                        } else {
                            throw e
                        }
                    } catch (e: Exception) {
                        val msg = e.message?.lowercase().orEmpty()
                        if (msg.contains("password") || msg.contains("encrypted") || msg.contains("protection")) {
                            return@withContext if (password.isNullOrEmpty()) {
                                PdfExtractionResult.PasswordRequired
                            } else {
                                PdfExtractionResult.InvalidPassword
                            }
                        } else {
                            throw e
                        }
                    }

                    document.use { doc ->
                        val stripper = PDFTextStripper()
                        stripper.sortByPosition = true

                        val pdfText = try {
                            stripper.getText(doc)
                        } catch (e: InvalidPasswordException) {
                            return@withContext if (password.isNullOrEmpty()) {
                                PdfExtractionResult.PasswordRequired
                            } else {
                                PdfExtractionResult.InvalidPassword
                            }
                        } catch (e: Exception) {
                            val msg = e.message?.lowercase().orEmpty()
                            if (msg.contains("password") || msg.contains("encrypted") || msg.contains("protection")) {
                                return@withContext if (password.isNullOrEmpty()) {
                                    PdfExtractionResult.PasswordRequired
                                } else {
                                    PdfExtractionResult.InvalidPassword
                                }
                            } else {
                                throw e
                            }
                        }

                        if (pdfText.isNotBlank()) {
                            return@withContext PdfExtractionResult.Success(pdfText.trim())
                        }
                    }

                }

            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: SecurityException) {
                SafeLog.e("PdfTextExtractor", "SecurityException reading PDF file", e)
                return@withContext PdfExtractionResult.Error(
                    "Permission denied: Could not access the selected PDF file."
                )
            } catch (e: Exception) {
                val msg = e.message?.lowercase().orEmpty()
                if (msg.contains("password") || msg.contains("encrypted") || msg.contains("protection")) {
                    return@withContext if (password.isNullOrEmpty()) {
                        PdfExtractionResult.PasswordRequired
                    } else {
                        PdfExtractionResult.InvalidPassword
                    }
                }
                SafeLog.e("PdfTextExtractor", "Exception processing PDF file", e)
                return@withContext PdfExtractionResult.Error(
                    "Unable to process the selected PDF file. Please ensure it is a valid text-based PDF statement."
                )
            }

            PdfExtractionResult.Error(
                "This PDF contains no readable text. Please select a text-based PDF e-statement (scanned image-only PDFs are not supported)."
            )

        }

    }

}
