package com.example.myapplication.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Base64
import android.util.Log
import androidx.core.graphics.scale
import androidx.core.net.toUri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/**
 * Encodes local content/file image URIs into EXIF-corrected, compressed JPEG `data:` URIs
 * sized to stay safely inside Cloud Firestore's 1 MiB document limit.
 */
internal object ImageDataUriEncoder {
    private const val TAG = "ImageDataUriEncoder"
    private const val DATA_URI_PREFIX = "data:image/jpeg;base64,"
    private const val MIN_FALLBACK_DIMENSION = 160
    private const val SCALE_DOWN_FACTOR = 0.7f
    private val QUALITY_STEPS = listOf(76, 62, 48, 36)

    fun isRemoteOrDataUri(uriString: String): Boolean {
        val scheme = uriString.trim().substringBefore(':', "").lowercase()
        return scheme == "http" || scheme == "https" || scheme == "data"
    }

    fun computeSampleSize(
        srcWidth: Int,
        srcHeight: Int,
        maxDimension: Int,
    ): Int {
        if (srcWidth <= 0 || srcHeight <= 0 || maxDimension <= 0) return 1
        var sampleSize = 1
        while ((srcWidth / sampleSize) > maxDimension * 2 || (srcHeight / sampleSize) > maxDimension * 2) {
            sampleSize *= 2
        }
        return sampleSize
    }

    suspend fun encodeIfLocal(
        context: Context,
        uriString: String,
        maxDimension: Int,
        maxBase64Chars: Int,
    ): String {
        if (uriString.isBlank() || isRemoteOrDataUri(uriString)) {
            return uriString
        }
        val parsedUri = uriString.toUri()
        return withContext(Dispatchers.IO) {
            encode(
                context = context,
                uri = parsedUri,
                maxDimension = maxDimension,
                maxBase64Chars = maxBase64Chars,
            ) ?: error("Unable to read or compress image.")
        }
    }

    fun encode(
        context: Context,
        uri: Uri,
        maxDimension: Int,
        maxBase64Chars: Int,
    ): String? =
        try {
            val orientation =
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL,
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL

            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            }

            val srcWidth = boundsOptions.outWidth
            val srcHeight = boundsOptions.outHeight
            if (srcWidth <= 0 || srcHeight <= 0) {
                null
            } else {
                val sampleSize = computeSampleSize(srcWidth, srcHeight, maxDimension)
                val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded =
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, decodeOptions)
                    } ?: return null

                val oriented = applyExifOrientation(decoded, orientation)
                var currentBitmap = scaleBitmapToMaxDimension(oriented, maxDimension)
                val encodedResult =
                    compressWithinBudget(currentBitmap, maxBase64Chars) { resized ->
                        currentBitmap = resized
                    }

                currentBitmap.recycle()
                encodedResult
            }
        } catch (e: Exception) {
            Log.w(TAG, "Image compression failed for $uri: ${e.message}")
            null
        }

    private fun compressWithinBudget(
        initialBitmap: Bitmap,
        maxBase64Chars: Int,
        onBitmapReplaced: (Bitmap) -> Unit,
    ): String? {
        var currentBitmap = initialBitmap
        for (scalePass in 0..2) {
            for (quality in QUALITY_STEPS) {
                val jpegBytes =
                    ByteArrayOutputStream().use { out ->
                        currentBitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                        out.toByteArray()
                    }
                val dataUri = DATA_URI_PREFIX + Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
                if (dataUri.length <= maxBase64Chars) {
                    return dataUri
                }
            }
            if (scalePass == 2) break
            val nextMax =
                (maxOf(currentBitmap.width, currentBitmap.height) * SCALE_DOWN_FACTOR)
                    .toInt()
                    .coerceAtLeast(MIN_FALLBACK_DIMENSION)
            val shrunk = scaleBitmapToMaxDimension(currentBitmap, nextMax)
            if (shrunk != currentBitmap) {
                currentBitmap.recycle()
                currentBitmap = shrunk
                onBitmapReplaced(shrunk)
            }
        }
        return null
    }

    private fun scaleBitmapToMaxDimension(
        bitmap: Bitmap,
        maxDimension: Int,
    ): Bitmap {
        val scale = minOf(1f, maxDimension.toFloat() / maxOf(bitmap.width, bitmap.height))
        if (scale >= 1f) return bitmap
        val targetW = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * scale).toInt().coerceAtLeast(1)
        return bitmap.scale(targetW, targetH).also {
            if (it != bitmap) bitmap.recycle()
        }
    }

    private fun applyExifOrientation(
        bitmap: Bitmap,
        orientation: Int,
    ): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> {
                matrix.postRotate(90f)
            }

            ExifInterface.ORIENTATION_ROTATE_180 -> {
                matrix.postRotate(180f)
            }

            ExifInterface.ORIENTATION_ROTATE_270 -> {
                matrix.postRotate(270f)
            }

            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> {
                matrix.preScale(-1f, 1f)
            }

            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.preScale(1f, -1f)
            }

            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.preScale(-1f, 1f)
            }

            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.preScale(-1f, 1f)
            }

            else -> {
                return bitmap
            }
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true).also {
            if (it != bitmap) bitmap.recycle()
        }
    }
}
