package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.text.TextPaint
import android.text.TextUtils
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min

/**
 * Generates crisp, high-contrast QR code bitmaps for Somnia presets and decodes QR codes
 * back from shared images picked via the zero-permission Android Photo Picker.
 */
object PresetQrCodec {
    private const val MAX_DECODE_DIMENSION = 1280
    private const val SHARE_CACHE_DIR = "qr_shares"

    fun encodeQrBitmap(
        payload: String,
        sizePx: Int = 560,
        foregroundColor: Int = Color.rgb(18, 22, 34),
        backgroundColor: Int = Color.WHITE
    ): Bitmap {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 2,
            EncodeHintType.CHARACTER_SET to "UTF-8"
        )
        val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val width = matrix.width
        val height = matrix.height
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                pixels[offset + x] = if (matrix.get(x, y)) foregroundColor else backgroundColor
            }
        }
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, width, 0, 0, width, height)
        }
    }

    /**
     * Renders a share-ready poster card containing the QR matrix, preset title, subtitle, and Somnia badge.
     */
    fun encodeQrCardBitmap(
        payload: String,
        title: String,
        subtitle: String,
        brandLabel: String = "Somnia",
        cardWidthPx: Int = 720
    ): Bitmap {
        val pad = 52
        val qrSize = cardWidthPx - pad * 2
        val headerHeight = 84
        val footerHeight = 144
        val cardHeight = headerHeight + qrSize + footerHeight

        val bitmap = Bitmap.createBitmap(cardWidthPx, cardHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Deep calm backdrop frame with crisp white QR sheet for universal camera scanning.
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(20, 24, 38) }
        val cardRect = RectF(0f, 0f, cardWidthPx.toFloat(), cardHeight.toFloat())
        canvas.drawRoundRect(cardRect, 40f, 40f, bgPaint)

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(191, 203, 255)
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(brandLabel, cardWidthPx / 2f, 54f, brandPaint)

        val qrBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val qrRect = RectF(
            pad.toFloat(),
            headerHeight.toFloat(),
            (cardWidthPx - pad).toFloat(),
            (headerHeight + qrSize).toFloat()
        )
        canvas.drawRoundRect(qrRect, 24f, 24f, qrBoxPaint)

        val qrInset = 20
        val qrBitmap = encodeQrBitmap(payload = payload, sizePx = qrSize - qrInset * 2)
        canvas.drawBitmap(
            qrBitmap,
            (pad + qrInset).toFloat(),
            (headerHeight + qrInset).toFloat(),
            null
        )
        qrBitmap.recycle()

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val maxTextWidth = (cardWidthPx - pad * 2).toFloat()
        val ellipsizedTitle = TextUtils.ellipsize(
            title,
            titlePaint,
            maxTextWidth,
            TextUtils.TruncateAt.END
        ).toString()
        canvas.drawText(ellipsizedTitle, cardWidthPx / 2f, (headerHeight + qrSize + 64).toFloat(), titlePaint)

        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(180, 188, 210)
            textSize = 24f
            textAlign = Paint.Align.CENTER
        }
        val ellipsizedSub = TextUtils.ellipsize(
            subtitle,
            subtitlePaint,
            maxTextWidth,
            TextUtils.TruncateAt.END
        ).toString()
        canvas.drawText(ellipsizedSub, cardWidthPx / 2f, (headerHeight + qrSize + 106).toFloat(), subtitlePaint)

        return bitmap
    }

    fun decodeQrFromBitmap(bitmap: Bitmap): String? {
        val scaled = downscaleIfNeeded(bitmap)
        val width = scaled.width
        val height = scaled.height
        val pixels = IntArray(width * height)
        try {
            scaled.getPixels(pixels, 0, width, 0, 0, width, height)
        } finally {
            if (scaled !== bitmap) scaled.recycle()
        }

        val source = RGBLuminanceSource(width, height, pixels)
        val hints = mapOf(
            DecodeHintType.TRY_HARDER to true,
            DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
            DecodeHintType.CHARACTER_SET to "UTF-8"
        )
        val reader = MultiFormatReader()
        return runCatching {
            reader.decode(BinaryBitmap(HybridBinarizer(source)), hints).text
        }.getOrElse {
            reader.reset()
            runCatching {
                reader.decode(BinaryBitmap(GlobalHistogramBinarizer(source)), hints).text
            }.getOrNull()
        }
    }

    fun decodeQrFromUri(context: Context, uri: Uri): String? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val sampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, MAX_DECODE_DIMENSION)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val bitmap = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return null
            try {
                decodeQrFromBitmap(bitmap)
            } finally {
                bitmap.recycle()
            }
        }.getOrNull()
    }

    fun writeShareableQrPng(context: Context, bitmap: Bitmap, fileNamePrefix: String): File? {
        return runCatching {
            val dir = File(context.cacheDir, SHARE_CACHE_DIR).apply { mkdirs() }
            // Keep cache tidy by pruning old QR images.
            dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(8)?.forEach { it.delete() }
            val safeName = fileNamePrefix
                .lowercase()
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .ifEmpty { "preset" }
                .take(32)
            val file = File(dir, "somnia_qr_${safeName}_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            file
        }.getOrNull()
    }

    private fun downscaleIfNeeded(source: Bitmap): Bitmap {
        val longest = max(source.width, source.height)
        if (longest <= MAX_DECODE_DIMENSION) return source
        val scale = MAX_DECODE_DIMENSION.toFloat() / longest.toFloat()
        val targetW = max(1, (source.width * scale).toInt())
        val targetH = max(1, (source.height * scale).toInt())
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    private fun computeSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var sample = 1
        while (max(width, height) / sample > maxDim * 2) {
            sample *= 2
        }
        return min(sample, 16)
    }
}
