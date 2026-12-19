package com.example.util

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
import kotlin.math.max

data class EncodedImage(
    val base64: String,
    val displayName: String,
    val sizeLabel: String
)

data class EncodedFile(
    val base64: String,
    val displayName: String,
    val mimeType: String,
    val sizeLabel: String
)

fun formatBytes(bytes: Long): String = when {
    bytes >= 1_048_576L -> String.format(Locale.US, "%.1f MB", bytes / 1_048_576.0)
    bytes >= 1_024L -> String.format(Locale.US, "%.1f KB", bytes / 1_024.0)
    else -> "${bytes.coerceAtLeast(0L)} B"
}

fun decodeBase64ToBitmap(base64: String): Bitmap? {
    if (base64.isBlank()) return null
    return try {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (_: Exception) {
        null
    }
}

private fun queryDisplayName(context: Context, uri: Uri, fallback: String): String {
    return try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx)?.takeIf { it.isNotBlank() } else null
            } else null
        } ?: fallback
    } catch (_: Exception) {
        fallback
    }
}

private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
    var sample = 1
    var largest = max(width, height)
    while (largest / 2 >= maxDim) {
        sample *= 2
        largest /= 2
    }
    return sample
}

suspend fun encodeImageToBase64(
    context: Context,
    uri: Uri,
    maxDimension: Int = 640,
    maxBase64Chars: Int = 200_000
): Result<EncodedImage> = withContext(Dispatchers.IO) {
    try {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }

        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return@withContext Result.failure(IllegalArgumentException("Không thể đọc định dạng ảnh đã chọn."))
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
        }
        val rawBitmap = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        } ?: return@withContext Result.failure(IllegalArgumentException("Không thể mở ảnh từ thiết bị."))

        val scale = minOf(1f, maxDimension.toFloat() / max(rawBitmap.width, rawBitmap.height).toFloat())
        val targetBitmap = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                rawBitmap,
                max(1, (rawBitmap.width * scale).toInt()),
                max(1, (rawBitmap.height * scale).toInt()),
                true
            )
        } else {
            rawBitmap
        }

        var quality = 74
        var encoded = ""
        var byteSize = 0L
        val stream = ByteArrayOutputStream()

        while (quality >= 25) {
            stream.reset()
            targetBitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)
            val bytes = stream.toByteArray()
            val candidate = Base64.encodeToString(bytes, Base64.NO_WRAP)
            if (candidate.length <= maxBase64Chars) {
                encoded = candidate
                byteSize = bytes.size.toLong()
                break
            }
            quality -= 12
        }

        if (targetBitmap !== rawBitmap) targetBitmap.recycle()
        rawBitmap.recycle()

        if (encoded.isEmpty()) {
            Result.failure(IllegalArgumentException("Ảnh quá lớn để gửi trực tiếp. Vui lòng chọn ảnh khác hoặc dán liên kết HTTPS."))
        } else {
            val name = queryDisplayName(context, uri, "htzk_image.jpg").take(120)
            Result.success(EncodedImage(encoded, name, formatBytes(byteSize)))
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}

suspend fun encodeFileToBase64(
    context: Context,
    uri: Uri,
    maxRawBytes: Int = 175_000
): Result<EncodedFile> = withContext(Dispatchers.IO) {
    try {
        val resolver = context.contentResolver
        val displayName = queryDisplayName(context, uri, "htzk_file").take(120)
        val mime = resolver.getType(uri)?.take(100) ?: "application/octet-stream"
        val bytes = resolver.openInputStream(uri)?.use { input ->
            val buffer = ByteArrayOutputStream()
            val chunk = ByteArray(8192)
            var total = 0
            while (true) {
                val read = input.read(chunk)
                if (read <= 0) break
                total += read
                if (total > maxRawBytes) {
                    return@withContext Result.failure(
                        IllegalArgumentException(
                            "Tệp lớn hơn ${formatBytes(maxRawBytes.toLong())}. Với tệp lớn, hãy tải lên Google Drive rồi dán liên kết HTTPS vào ô gửi."
                        )
                    )
                }
                buffer.write(chunk, 0, read)
            }
            buffer.toByteArray()
        } ?: return@withContext Result.failure(IllegalArgumentException("Không thể đọc tệp từ thiết bị."))

        val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
        Result.success(EncodedFile(b64, displayName, mime, formatBytes(bytes.size.toLong())))
    } catch (e: Exception) {
        Result.failure(e)
    }
}

suspend fun writeBase64ToUri(context: Context, targetUri: Uri, base64: String): Result<Unit> =
    withContext(Dispatchers.IO) {
        try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                out.write(bytes)
                out.flush()
            } ?: return@withContext Result.failure(IllegalStateException("Không thể ghi tệp xuống thiết bị."))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
