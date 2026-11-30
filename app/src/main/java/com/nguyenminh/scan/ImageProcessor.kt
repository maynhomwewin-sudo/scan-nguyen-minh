package com.nguyenminh.scan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.media.ExifInterface
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

enum class ScanFilter(val label: String) {
    ENHANCE("Tăng nét chữ"),
    BW("Trắng đen"),
    ORIGINAL("Ảnh gốc")
}

object ImageProcessor {

    fun decodeOrientedBitmap(context: Context, uri: Uri, maxDim: Int = 2200): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sampleSize = 1
            val longest = max(bounds.outWidth, bounds.outHeight)
            while (longest / sampleSize > maxDim) {
                sampleSize *= 2
            }

            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return null

            val orientation = context.contentResolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL

            val degrees = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }

            if (degrees != 0f) {
                rotateBitmap(decoded, degrees)
            } else {
                decoded
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun rotateBitmap(source: Bitmap, degrees: Float): Bitmap {
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    /**
     * cornersNormalized: [TopLeft, TopRight, BottomRight, BottomLeft] in 0f..1f
     */
    fun perspectiveCrop(source: Bitmap, cornersNormalized: List<PointF>): Bitmap {
        if (cornersNormalized.size != 4) return source

        val w = source.width.toFloat()
        val h = source.height.toFloat()

        val tl = PointF(cornersNormalized[0].x * w, cornersNormalized[0].y * h)
        val tr = PointF(cornersNormalized[1].x * w, cornersNormalized[1].y * h)
        val br = PointF(cornersNormalized[2].x * w, cornersNormalized[2].y * h)
        val bl = PointF(cornersNormalized[3].x * w, cornersNormalized[3].y * h)

        val topWidth = hypot((tr.x - tl.x).toDouble(), (tr.y - tl.y).toDouble())
        val bottomWidth = hypot((br.x - bl.x).toDouble(), (br.y - bl.y).toDouble())
        val leftHeight = hypot((bl.x - tl.x).toDouble(), (bl.y - tl.y).toDouble())
        val rightHeight = hypot((br.x - tr.x).toDouble(), (br.y - tr.y).toDouble())

        val targetW = max(topWidth, bottomWidth).roundToInt().coerceIn(200, 2400)
        val targetH = max(leftHeight, rightHeight).roundToInt().coerceIn(200, 3200)

        val src = floatArrayOf(
            tl.x, tl.y,
            tr.x, tr.y,
            br.x, br.y,
            bl.x, bl.y
        )
        val dst = floatArrayOf(
            0f, 0f,
            targetW.toFloat(), 0f,
            targetW.toFloat(), targetH.toFloat(),
            0f, targetH.toFloat()
        )

        val matrix = Matrix()
        matrix.setPolyToPoly(src, 0, dst, 0, 4)

        val out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, matrix, paint)
        return out
    }

    fun applyFilter(source: Bitmap, filter: ScanFilter): Bitmap {
        if (filter == ScanFilter.ORIGINAL) return source

        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        val cm = when (filter) {
            ScanFilter.ENHANCE -> {
                val contrast = 1.32f
                val brightness = -28f
                ColorMatrix(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, brightness,
                        0f, contrast, 0f, 0f, brightness,
                        0f, 0f, contrast, 0f, brightness,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            }
            ScanFilter.BW -> {
                val gray = ColorMatrix().apply { setSaturation(0f) }
                val contrast = 1.65f
                val brightness = -55f
                val boost = ColorMatrix(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, brightness,
                        0f, contrast, 0f, 0f, brightness,
                        0f, 0f, contrast, 0f, brightness,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                gray.postConcat(boost)
                gray
            }
            ScanFilter.ORIGINAL -> ColorMatrix()
        }

        paint.colorFilter = ColorMatrixColorFilter(cm)
        canvas.drawBitmap(source, 0f, 0f, paint)
        return out
    }

    fun createPdfFromBitmaps(bitmaps: List<Bitmap>, outputFile: File): Boolean {
        if (bitmaps.isEmpty()) return false
        val pdfDocument = PdfDocument()
        return try {
            val a4Short = 595
            val a4Long = 842
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

            bitmaps.forEachIndexed { index, bmp ->
                val isLandscape = bmp.width > bmp.height
                val pageW = if (isLandscape) a4Long else a4Short
                val pageH = if (isLandscape) a4Short else a4Long

                val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, index + 1).create()
                val page = pdfDocument.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)

                val scale = minOf(
                    pageW.toFloat() / bmp.width.toFloat(),
                    pageH.toFloat() / bmp.height.toFloat()
                )
                val drawW = bmp.width * scale
                val drawH = bmp.height * scale
                val left = (pageW - drawW) / 2f
                val top = (pageH - drawH) / 2f

                canvas.drawBitmap(bmp, null, RectF(left, top, left + drawW, top + drawH), paint)
                pdfDocument.finishPage(page)
            }

            FileOutputStream(outputFile).use { out ->
                pdfDocument.writeTo(out)
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        } finally {
            pdfDocument.close()
        }
    }
}
