package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.Locale

data class ProcessedImage(
    val mimeType: String,
    val sizeBytes: Int,
    val dataUri: String,
    val thumbnailDataUri: String,
)

/**
 * Zero-permission recipe image processor paired with Android Photo Picker (`PickVisualMedia`).
 * Validates MIME type and max input size, downscales safely, and re-encodes to strip EXIF GPS metadata.
 */
object ImageProcessor {
    private const val MAX_INPUT_BYTES = 10L * 1024L * 1024L // 10 MB
    private val ALLOWED_MIME_TYPES = setOf("image/jpeg", "image/jpg", "image/png", "image/webp")

    suspend fun processPickedImage(
        context: Context,
        uri: Uri,
        maxDimension: Int = 960,
        maxOutputBytes: Int = 250_000,
        maxThumbnailBytes: Int = 120_000,
    ): Result<ProcessedImage> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val rawMime = resolver.getType(uri)?.lowercase(Locale.US) ?: "image/jpeg"
            val normalizedMime = if (rawMime == "image/jpg") "image/jpeg" else rawMime
            if (rawMime !in ALLOWED_MIME_TYPES) {
                return@withContext Result.failure(
                    IllegalArgumentException("Unsupported image format ($rawMime). Please select a JPEG, PNG, or WebP photo.")
                )
            }

            // Check input file size before decoding
            resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0 && !cursor.isNull(idx)) {
                        val size = cursor.getLong(idx)
                        if (size > MAX_INPUT_BYTES) {
                            return@withContext Result.failure(
                                IllegalArgumentException("Image exceeds 10 MB limit. Please choose a smaller photograph.")
                            )
                        }
                    }
                }
            }

            val rawBytes = resolver.openInputStream(uri)?.use { stream ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val read = stream.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_INPUT_BYTES) {
                        return@withContext Result.failure(
                            IllegalArgumentException("Image exceeds 10 MB limit. Please choose a smaller photograph.")
                        )
                    }
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            } ?: return@withContext Result.failure(
                IllegalArgumentException("Unable to read selected image.")
            )

            // First pass: decode bounds only
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
                return@withContext Result.failure(
                    IllegalArgumentException("Selected file is not a valid image.")
                )
            }

            var sampleSize = 1
            while (
                (boundsOpts.outWidth / sampleSize) > maxDimension * 2 ||
                (boundsOpts.outHeight / sampleSize) > maxDimension * 2
            ) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
                ?: return@withContext Result.failure(
                    IllegalArgumentException("Could not decode the selected image.")
                )

            val scaledFull = scaleDownIfNeeded(decoded, maxDimension)
            if (scaledFull !== decoded) decoded.recycle()

            // Re-encoding bitmap into fresh JPEG bytes strips all EXIF/GPS metadata automatically
            val fullBytes = compressUnderLimit(scaledFull, maxOutputBytes)
            val thumbBitmap = scaleDownIfNeeded(scaledFull, 560)
            val thumbBytes = compressUnderLimit(thumbBitmap, maxThumbnailBytes)

            if (thumbBitmap !== scaledFull) thumbBitmap.recycle()
            scaledFull.recycle()

            val fullBase64 = Base64.encodeToString(fullBytes, Base64.NO_WRAP)
            val thumbBase64 = Base64.encodeToString(thumbBytes, Base64.NO_WRAP)
            val outputMime = if (normalizedMime == "image/jpeg" || normalizedMime == "image/png" || normalizedMime == "image/webp") {
                "image/jpeg"
            } else {
                "image/jpeg"
            }

            Result.success(
                ProcessedImage(
                    mimeType = outputMime,
                    sizeBytes = fullBytes.size,
                    dataUri = "data:$outputMime;base64,$fullBase64",
                    thumbnailDataUri = "data:$outputMime;base64,$thumbBase64",
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun scaleDownIfNeeded(source: Bitmap, maxDimension: Int): Bitmap {
        val width = source.width
        val height = source.height
        val longest = maxOf(width, height)
        if (longest <= maxDimension) return source
        val ratio = maxDimension.toFloat() / longest.toFloat()
        val targetW = (width * ratio).toInt().coerceAtLeast(1)
        val targetH = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    private fun compressUnderLimit(bitmap: Bitmap, maxBytes: Int): ByteArray {
        var quality = 84
        var bytes: ByteArray
        do {
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            bytes = out.toByteArray()
            quality -= 10
        } while (bytes.size > maxBytes && quality >= 30)
        return bytes
    }

    fun decodeDataUriToBitmap(dataUri: String): Bitmap? {
        if (dataUri.isBlank()) return null
        return try {
            val base64Part = dataUri.substringAfter("base64,", "")
            if (base64Part.isBlank()) return null
            val bytes = Base64.decode(base64Part, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }
}
