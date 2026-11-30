package com.nguyenminh.scan

import android.app.Activity
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.nguyenminh.scan.ui.NguyenMinhScanTheme
import com.nguyenminh.scan.ui.ScanHomeScreen

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val repository = ScanRepository(applicationContext)

        val scannerOptions = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setPageLimit(50)
            .setResultFormats(
                GmsDocumentScannerOptions.RESULT_FORMAT_PDF,
                GmsDocumentScannerOptions.RESULT_FORMAT_JPEG
            )
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build()

        val scanner = GmsDocumentScanning.getClient(scannerOptions)

        setContent {
            NguyenMinhScanTheme {
                var documents by remember { mutableStateOf(repository.loadDocuments()) }

                val scannerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartIntentSenderForResult()
                ) { result ->
                    if (result.resultCode == Activity.RESULT_OK) {
                        val scanResult =
                            GmsDocumentScanningResult.fromActivityResultIntent(result.data)
                        val pdfUri = scanResult?.pdf?.uri
                        if (pdfUri != null) {
                            val saved = repository.saveScannedPdf(pdfUri)
                            if (saved != null) {
                                documents = repository.loadDocuments()
                                Toast.makeText(
                                    this,
                                    "Đã lưu tài liệu PDF: ${saved.name}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                Toast.makeText(
                                    this,
                                    "Không thể lưu file PDF. Vui lòng thử lại.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                }

                ScanHomeScreen(
                    documents = documents,
                    onStartScan = {
                        scanner.getStartScanIntent(this)
                            .addOnSuccessListener { intentSender ->
                                scannerLauncher.launch(
                                    IntentSenderRequest.Builder(intentSender).build()
                                )
                            }
                            .addOnFailureListener { e ->
                                Toast.makeText(
                                    this,
                                    "Không mở được trình quét: ${e.localizedMessage}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                    },
                    onOpenDocument = { doc ->
                        repository.openPdf(this, doc)
                    },
                    onShareDocument = { doc ->
                        repository.sharePdf(this, doc)
                    },
                    onSaveToDownloads = { doc ->
                        val ok = repository.saveToDownloads(doc)
                        val msg = if (ok) {
                            "Đã lưu vào thư mục Tải xuống (Downloads/NguyenMinhScan)"
                        } else {
                            "Lưu vào Tải xuống thất bại"
                        }
                        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                    },
                    onRenameDocument = { doc, newName ->
                        if (repository.renameDocument(doc, newName)) {
                            documents = repository.loadDocuments()
                            Toast.makeText(this, "Đã đổi tên tài liệu", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(this, "Tên không hợp lệ hoặc bị trùng", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onDeleteDocument = { doc ->
                        if (repository.deleteDocument(doc)) {
                            documents = repository.loadDocuments()
                            Toast.makeText(this, "Đã xóa tài liệu", Toast.LENGTH_SHORT).show()
                        }
                    },
                    loadThumbnail = { doc ->
                        repository.renderFirstPageThumbnail(doc.file)
                    }
                )
            }
        }
    }
}
