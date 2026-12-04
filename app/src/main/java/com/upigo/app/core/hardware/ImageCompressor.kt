package com.upigo.app.core.hardware

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

@Singleton
class ImageCompressor @Inject constructor(
    @ApplicationContext private val context: Context
) {

    suspend fun compressToLocalFile(
        sourceUri: Uri,
        filePrefix: String,
        maxDimensionPx: Int = DEFAULT_MAX_DIMENSION_PX,
        quality: Int = DEFAULT_QUALITY
    ): Result<String> = withContext(Dispatchers.IO) {
        var tempFile: File? = null
        try {
            require(maxDimensionPx > 0) { "maxDimensionPx must be positive" }

            val stagingDir = File(context.cacheDir, "upigo_image_staging").apply { mkdirs() }
            val copiedFile = File(stagingDir, "src_${UUID.randomUUID()}.tmp")
            tempFile = copiedFile

            if (!copyUriToTempFile(sourceUri, copiedFile) || !copiedFile.exists() || copiedFile.length() == 0L) {
                return@withContext Result.failure(
                    IllegalArgumentException("No se pudo abrir la imagen seleccionada: $sourceUri")
                )
            }

            val compressedResult = compressFileToLocalFile(
                sourceFile = copiedFile,
                filePrefix = filePrefix,
                maxDimensionPx = maxDimensionPx,
                quality = quality
            )
            if (compressedResult.isSuccess) {
                return@withContext compressedResult
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val decoded = decodeWithImageDecoder(copiedFile, maxDimensionPx)
                if (decoded != null) {
                    // ImageDecoder already applies EXIF orientation automatically
                    return@withContext persistNormalizedBitmap(
                        decodedBitmap = decoded,
                        exifOrientation = ExifInterface.ORIENTATION_NORMAL,
                        filePrefix = filePrefix,
                        maxDimensionPx = maxDimensionPx,
                        quality = quality
                    )
                }
            }

            compressedResult
        } catch (ce: CancellationException) {
            throw ce
        } catch (oom: OutOfMemoryError) {
            Result.failure(IllegalStateException("Out of memory while compressing image", oom))
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            tempFile?.let { file ->
                if (file.exists()) {
                    file.delete()
                }
            }
        }
    }

    private fun copyUriToTempFile(sourceUri: Uri, destination: File): Boolean {
        val streamCopied = runCatching {
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(destination).use { output ->
                    input.copyTo(output)
                }
                true
            } ?: false
        }.getOrDefault(false)
        if (streamCopied && destination.length() > 0L) {
            return true
        }

        return runCatching {
            context.contentResolver.openFileDescriptor(sourceUri, "r")?.use { pfd ->
                FileInputStream(pfd.fileDescriptor).use { input ->
                    FileOutputStream(destination).use { output ->
                        input.copyTo(output)
                    }
                }
                destination.length() > 0L
            } ?: false
        }.getOrDefault(false)
    }

    private fun decodeWithImageDecoder(sourceFile: File, maxDimensionPx: Int): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        return runCatching {
            val source = ImageDecoder.createSource(sourceFile)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val width = info.size.width
                val height = info.size.height
                val maxSide = maxOf(width, height)
                if (maxSide > maxDimensionPx && width > 0 && height > 0) {
                    val scale = maxDimensionPx.toFloat() / maxSide.toFloat()
                    decoder.setTargetSize(
                        (width * scale).roundToInt().coerceAtLeast(1),
                        (height * scale).roundToInt().coerceAtLeast(1)
                    )
                }
            }
        }.getOrNull()
    }

    suspend fun compressFileToLocalFile(
        sourceFile: File,
        filePrefix: String,
        maxDimensionPx: Int = DEFAULT_MAX_DIMENSION_PX,
        quality: Int = DEFAULT_QUALITY
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            require(maxDimensionPx > 0) { "maxDimensionPx must be positive" }
            if (!sourceFile.exists() || !sourceFile.isFile) {
                return@withContext Result.failure(
                    IllegalArgumentException("Source image file does not exist: ${sourceFile.absolutePath}")
                )
            }

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            FileInputStream(sourceFile).use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }

            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return@withContext Result.failure(
                    IllegalArgumentException("Invalid image bounds for file: ${sourceFile.absolutePath}")
                )
            }

            val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimensionPx)
            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }

            val decodedBitmap = FileInputStream(sourceFile).use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return@withContext Result.failure(
                IllegalStateException("Failed to decode bitmap for file: ${sourceFile.absolutePath}")
            )

            val orientation = runCatching {
                ExifInterface(sourceFile.absolutePath).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_UNDEFINED
                )
            }.getOrDefault(ExifInterface.ORIENTATION_UNDEFINED)

            persistNormalizedBitmap(
                decodedBitmap = decodedBitmap,
                exifOrientation = orientation,
                filePrefix = filePrefix,
                maxDimensionPx = maxDimensionPx,
                quality = quality
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (oom: OutOfMemoryError) {
            Result.failure(IllegalStateException("Out of memory while compressing image file", oom))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun deleteOwnedMediaFile(localPath: String?): Boolean {
        if (localPath.isNullOrBlank()) return false
        return runCatching {
            val mediaDir = File(context.filesDir, MEDIA_DIR_NAME).canonicalFile
            val target = File(localPath).canonicalFile
            val mediaPrefix = mediaDir.path + File.separator
            if (target.path.startsWith(mediaPrefix) && target.exists() && target.isFile) {
                target.delete()
            } else {
                false
            }
        }.getOrDefault(false)
    }

    private fun persistNormalizedBitmap(
        decodedBitmap: Bitmap,
        exifOrientation: Int,
        filePrefix: String,
        maxDimensionPx: Int,
        quality: Int
    ): Result<String> {
        var workingBitmap: Bitmap? = decodedBitmap
        var outputFile: File? = null
        try {
            val rotated = applyExifOrientation(decodedBitmap, exifOrientation)
            if (rotated !== decodedBitmap) {
                decodedBitmap.recycle()
                workingBitmap = rotated
            }

            val current = workingBitmap
                ?: return Result.failure(IllegalStateException("Bitmap became null after orientation transform"))

            val maxSide = maxOf(current.width, current.height)
            val finalBitmap = if (maxSide > maxDimensionPx) {
                val scale = maxDimensionPx.toFloat() / maxSide.toFloat()
                val targetWidth = (current.width * scale).roundToInt().coerceAtLeast(1)
                val targetHeight = (current.height * scale).roundToInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(current, targetWidth, targetHeight, true)
                if (scaled !== current) {
                    current.recycle()
                    workingBitmap = scaled
                }
                scaled
            } else {
                current
            }

            val mediaDir = File(context.filesDir, MEDIA_DIR_NAME)
            if (!mediaDir.exists() && !mediaDir.mkdirs()) {
                return Result.failure(IllegalStateException("Unable to create media directory: ${mediaDir.absolutePath}"))
            }

            val safePrefix = sanitizePrefix(filePrefix)
            val destination = File(mediaDir, "${safePrefix}_${UUID.randomUUID()}.jpg")
            outputFile = destination

            val clampedQuality = quality.coerceIn(10, 100)
            FileOutputStream(destination).use { out ->
                val compressed = finalBitmap.compress(Bitmap.CompressFormat.JPEG, clampedQuality, out)
                if (!compressed) {
                    throw IllegalStateException("Bitmap.compress returned false")
                }
                out.flush()
            }

            return Result.success(destination.absolutePath)
        } catch (e: Exception) {
            outputFile?.let { file ->
                if (file.exists()) {
                    file.delete()
                }
            }
            throw e
        } finally {
            workingBitmap?.let { bmp ->
                if (!bmp.isRecycled) {
                    bmp.recycle()
                }
            }
        }
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDimensionPx: Int): Int {
        var inSampleSize = 1
        while (maxOf(width / (inSampleSize * 2), height / (inSampleSize * 2)) >= maxDimensionPx) {
            inSampleSize *= 2
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(270f)
            else -> return bitmap
        }
        return if (matrix.isIdentity) {
            bitmap
        } else {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }
    }

    private fun sanitizePrefix(rawPrefix: String): String {
        val cleaned = rawPrefix.trim().replace(Regex("[^A-Za-z0-9_-]"), "_")
        return cleaned.ifBlank { "img" }
    }

    companion object {
        const val MEDIA_DIR_NAME = "upigo_media"
        const val DEFAULT_MAX_DIMENSION_PX = 1280
        const val DEFAULT_QUALITY = 80
    }
}
