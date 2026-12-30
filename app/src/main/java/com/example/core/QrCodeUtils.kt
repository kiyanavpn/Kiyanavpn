package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.camera.core.ImageProxy
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object QrCodeUtils {

    private val decodeHints = mapOf(
        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
        DecodeHintType.TRY_HARDER to true,
        DecodeHintType.CHARACTER_SET to "UTF-8"
    )

    fun decodeFromImageProxy(image: ImageProxy): String? {
        val plane = image.planes.firstOrNull() ?: return null
        val buffer = plane.buffer
        val rowStride = plane.rowStride
        val width = image.width
        val height = image.height
        val yData = ByteArray(buffer.remaining())
        buffer.rewind()
        buffer.get(yData)

        // Compact Y plane if rowStride > width
        val luminanceBytes = if (rowStride == width) {
            yData
        } else {
            ByteArray(width * height).also { out ->
                for (row in 0 until height) {
                    val srcPos = row * rowStride
                    val dstPos = row * width
                    val copyLen = minOf(width, yData.size - srcPos)
                    if (copyLen > 0) System.arraycopy(yData, srcPos, out, dstPos, copyLen)
                }
            }
        }

        val source = PlanarYUVLuminanceSource(
            luminanceBytes, width, height, 0, 0, width, height, false
        )
        val reader = MultiFormatReader().apply { setHints(decodeHints) }
        return try {
            reader.decode(BinaryBitmap(HybridBinarizer(source))).text
        } catch (_: Exception) {
            runCatching {
                reader.reset()
                reader.decode(BinaryBitmap(GlobalHistogramBinarizer(source))).text
            }.getOrNull()
        }
    }

    suspend fun decodeFromUri(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var sampleSize = 1
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            while (maxDim / sampleSize > 1200) sampleSize *= 2

            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return@withContext null

            try {
                decodeFromBitmap(bitmap)
            } finally {
                bitmap.recycle()
            }
        }.getOrNull()
    }

    private fun decodeFromBitmap(bitmap: Bitmap): String? {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val source = RGBLuminanceSource(w, h, pixels)
        val reader = MultiFormatReader().apply { setHints(decodeHints) }
        return try {
            reader.decode(BinaryBitmap(HybridBinarizer(source))).text
        } catch (_: Exception) {
            try {
                reader.reset()
                reader.decode(BinaryBitmap(GlobalHistogramBinarizer(source))).text
            } catch (_: Exception) {
                runCatching {
                    reader.reset()
                    reader.decode(BinaryBitmap(HybridBinarizer(source.invert()))).text
                }.getOrNull()
            }
        }
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
        if (content.isBlank()) return null
        return runCatching {
            val hints = mapOf(
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.MARGIN to 2,
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M
            )
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val pixels = IntArray(sizePx * sizePx)
            val darkColor = Color.rgb(7, 10, 15) // Obsidian ink
            val lightColor = Color.WHITE
            for (y in 0 until sizePx) {
                val offset = y * sizePx
                for (x in 0 until sizePx) {
                    pixels[offset + x] = if (matrix.get(x, y)) darkColor else lightColor
                }
            }
            Bitmap.createBitmap(pixels, sizePx, sizePx, Bitmap.Config.ARGB_8888)
        }.getOrNull()
    }
}
