package com.nguyenminh.scan

import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import com.nguyenminh.scan.ui.BatchReviewScreen
import com.nguyenminh.scan.ui.ManualCropScreen
import com.nguyenminh.scan.ui.NguyenMinhScanTheme
import com.nguyenminh.scan.ui.PendingScannedPage
import com.nguyenminh.scan.ui.ScanHomeScreen
import java.io.File

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val repository = ScanRepository(applicationContext)

        setContent {
            NguyenMinhScanTheme {
                var documents by remember { mutableStateOf(repository.loadDocuments()) }
                val pendingPages = remember { mutableStateListOf<PendingScannedPage>() }
                var nextPageId by remember { mutableLongStateOf(1L) }

                var cropTargetBitmap by remember { mutableStateOf<Bitmap?>(null) }
                var showBatchReview by remember { mutableStateOf(false) }
                var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

                val cameraLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.TakePicture()
                ) { success ->
                    val uri = pendingCameraUri
                    if (success && uri != null) {
                        val bmp = ImageProcessor.decodeOrientedBitmap(this, uri)
                        if (bmp != null) {
                            cropTargetBitmap = bmp
                        } else {
                            Toast.makeText(this, "Không đọc được ảnh vừa chụp", Toast.LENGTH_SHORT).show()
                        }
                    }
                }

                val galleryLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.GetContent()
                ) { uri ->
                    if (uri != null) {
                        val bmp = ImageProcessor.decodeOrientedBitmap(this, uri)
                        if (bmp != null) {
                            cropTargetBitmap = bmp
                        } else {
                            Toast.makeText(this, "Không đọc được ảnh đã chọn", Toast.LENGTH_SHORT).show()
                        }
                    }
                }

                fun launchManualCamera() {
                    val tempFile = File(cacheDir, "capture_${System.currentTimeMillis()}.jpg")
                    val uri = FileProvider.getUriForFile(
                        this,
                        "${packageName}.fileprovider",
                        tempFile
                    )
                    pendingCameraUri = uri
                    cameraLauncher.launch(uri)
                }

                val currentCropBitmap = cropTargetBitmap
                when {
                    currentCropBitmap != null -> {
                        ManualCropScreen(
                            sourceBitmap = currentCropBitmap,
                            onRotateSource = {
                                cropTargetBitmap = ImageProcessor.rotateBitmap(currentCropBitmap, 90f)
                            },
                            onCancel = {
                                cropTargetBitmap = null
                            },
                            onConfirmCrop = { cropped ->
                                pendingPages.add(
                                    PendingScannedPage(
                                        id = nextPageId++,
                                        croppedBitmap = cropped
                                    )
                                )
                                cropTargetBitmap = null
                                showBatchReview = true
                            }
                        )
                    }

                    showBatchReview -> {
                        BatchReviewScreen(
                            pages = pendingPages,
                            onChangeFilter = { id, newFilter ->
                                val idx = pendingPages.indexOfFirst { it.id == id }
                                if (idx != -1) {
                                    pendingPages[idx] = pendingPages[idx].copy(filter = newFilter)
                                }
                            },
                            onDeletePage = { id ->
                                pendingPages.removeAll { it.id == id }
                                if (pendingPages.isEmpty()) {
                                    showBatchReview = false
                                }
                            },
                            onAddMoreCamera = { launchManualCamera() },
                            onAddMoreGallery = { galleryLauncher.launch("image/*") },
                            onBack = {
                                pendingPages.clear()
                                showBatchReview = false
                            },
                            onSavePdf = {
                                val bitmaps = pendingPages.map { it.displayBitmap }
                                val outFile = repository.createNewPdfFile()
                                val ok = ImageProcessor.createPdfFromBitmaps(bitmaps, outFile)
                                if (ok) {
                                    pendingPages.clear()
                                    showBatchReview = false
                                    documents = repository.loadDocuments()
                                    Toast.makeText(
                                        this,
                                        "Đã tạo file PDF: ${outFile.name}",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    Toast.makeText(
                                        this,
                                        "Xuất file PDF thất bại",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        )
                    }

                    else -> {
                        ScanHomeScreen(
                            documents = documents,
                            onStartScan = { launchManualCamera() },
                            onPickFromGallery = { galleryLauncher.launch("image/*") },
                            onOpenDocument = { doc -> repository.openPdf(this, doc) },
                            onShareDocument = { doc -> repository.sharePdf(this, doc) },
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
                            loadThumbnail = { doc -> repository.renderFirstPageThumbnail(doc.file) }
                        )
                    }
                }
            }
        }
    }
}
