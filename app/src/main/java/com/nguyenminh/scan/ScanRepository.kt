package com.nguyenminh.scan

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ScannedDocument(
    val file: File,
    val name: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val pageCount: Int
)

class ScanRepository(private val context: Context) {

    private val scansDir: File
        get() = File(context.filesDir, "scans").apply {
            if (!exists()) mkdirs()
        }

    fun loadDocuments(): List<ScannedDocument> {
        val files = scansDir.listFiles { file ->
            file.isFile && file.extension.equals("pdf", ignoreCase = true)
        } ?: return emptyList()

        return files
            .sortedByDescending { it.lastModified() }
            .map { file ->
                ScannedDocument(
                    file = file,
                    name = file.name,
                    sizeBytes = file.length(),
                    lastModified = file.lastModified(),
                    pageCount = getPdfPageCount(file)
                )
            }
    }

    fun createNewPdfFile(): File {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        return File(scansDir, "TaiLieu_$timestamp.pdf")
    }

    fun saveScannedPdf(sourceUri: Uri): File? {
        return try {
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val destFile = File(scansDir, "TaiLieu_$timestamp.pdf")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            destFile
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun renameDocument(doc: ScannedDocument, rawNewName: String): Boolean {
        val cleanName = rawNewName.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")
        if (cleanName.isEmpty()) return false
        val finalName = if (cleanName.endsWith(".pdf", ignoreCase = true)) {
            cleanName
        } else {
            "$cleanName.pdf"
        }
        val target = File(scansDir, finalName)
        if (target.exists()) return false
        return doc.file.renameTo(target)
    }

    fun deleteDocument(doc: ScannedDocument): Boolean {
        return doc.file.delete()
    }

    fun sharePdf(activityContext: Context, doc: ScannedDocument) {
        val uri = FileProvider.getUriForFile(
            activityContext,
            "${activityContext.packageName}.fileprovider",
            doc.file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, doc.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        activityContext.startActivity(
            Intent.createChooser(shareIntent, "Chia sẻ file PDF qua")
        )
    }

    fun openPdf(activityContext: Context, doc: ScannedDocument) {
        val uri = FileProvider.getUriForFile(
            activityContext,
            "${activityContext.packageName}.fileprovider",
            doc.file
        )
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            activityContext.startActivity(
                Intent.createChooser(viewIntent, "Mở tài liệu PDF bằng")
            )
        } catch (e: Exception) {
            Toast.makeText(
                activityContext,
                "Không tìm thấy ứng dụng đọc PDF trên máy.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun saveToDownloads(doc: ScannedDocument): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, doc.name)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(
                        MediaStore.Downloads.RELATIVE_PATH,
                        Environment.DIRECTORY_DOWNLOADS + "/NguyenMinhScan"
                    )
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return false
                resolver.openOutputStream(uri)?.use { output ->
                    FileInputStream(doc.file).use { input ->
                        input.copyTo(output)
                    }
                }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                true
            } else {
                val downloadsDir =
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                val targetDir = File(downloadsDir, "NguyenMinhScan").apply { mkdirs() }
                val dest = File(targetDir, doc.name)
                doc.file.copyTo(dest, overwrite = true)
                true
            }
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    private fun getPdfPageCount(file: File): Int {
        return try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    renderer.pageCount
                }
            }
        } catch (e: Exception) {
            1
        }
    }

    fun renderFirstPageThumbnail(file: File): Bitmap? {
        return try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount <= 0) return null
                    renderer.openPage(0).use { page ->
                        val targetWidth = 180
                        val targetHeight =
                            (targetWidth.toFloat() / page.width * page.height).toInt().coerceAtLeast(180)
                        val bitmap = Bitmap.createBitmap(
                            targetWidth,
                            targetHeight,
                            Bitmap.Config.ARGB_8888
                        )
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }
            }
        } catch (e: Exception) {
            null
        }
    }
}
