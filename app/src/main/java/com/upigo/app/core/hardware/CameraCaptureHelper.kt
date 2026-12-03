package com.upigo.app.core.hardware

import android.content.Context
import android.net.Uri
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.LifecycleOwner
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.util.UUID
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executor
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@Singleton
class CameraCaptureHelper @Inject constructor(
    @ApplicationContext private val context: Context,
    private val imageCompressor: ImageCompressor
) {

    suspend fun getCameraProvider(): Result<ProcessCameraProvider> {
        return try {
            val mainExecutor = ContextCompat.getMainExecutor(context)
            val provider = ProcessCameraProvider.getInstance(context).awaitOnExecutor(mainExecutor)
            Result.success(provider)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun bindPreviewAndCapture(
        cameraProvider: ProcessCameraProvider,
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        lensFacing: Int = CameraSelector.LENS_FACING_BACK
    ): Result<ImageCapture> {
        return runCatching {
            val selector = resolveCameraSelector(cameraProvider, lensFacing)
            val preview = Preview.Builder().build().apply {
                surfaceProvider = previewView.surfaceProvider
            }
            val imageCapture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .build()

            cameraProvider.unbindAll()
            cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
            imageCapture
        }
    }

    suspend fun captureAndCompress(
        imageCapture: ImageCapture,
        filePrefix: String,
        maxDimensionPx: Int = ImageCompressor.DEFAULT_MAX_DIMENSION_PX,
        quality: Int = ImageCompressor.DEFAULT_QUALITY
    ): Result<String> {
        val captureDir = File(context.cacheDir, CAPTURE_CACHE_DIR)
        if (!captureDir.exists() && !captureDir.mkdirs()) {
            return Result.failure(
                IllegalStateException("Unable to create camera capture cache directory: ${captureDir.absolutePath}")
            )
        }

        val tempRawFile = File(captureDir, "raw_${UUID.randomUUID()}.jpg")
        return try {
            val savedFile = takePictureToFile(imageCapture, tempRawFile)
            imageCompressor.compressFileToLocalFile(
                sourceFile = savedFile,
                filePrefix = filePrefix,
                maxDimensionPx = maxDimensionPx,
                quality = quality
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            if (tempRawFile.exists()) {
                tempRawFile.delete()
            }
        }
    }

    fun unbindAll(cameraProvider: ProcessCameraProvider?) {
        runCatching { cameraProvider?.unbindAll() }
    }

    fun getFileProviderUri(file: File): Result<Uri> {
        return runCatching {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
        }
    }

    fun createTempPhotoUri(prefix: String = "capture"): Result<Uri> {
        return runCatching {
            val captureDir = File(context.cacheDir, CAPTURE_CACHE_DIR)
            if (!captureDir.exists() && !captureDir.mkdirs()) {
                throw IllegalStateException("Unable to create temp photo directory: ${captureDir.absolutePath}")
            }
            val safePrefix = prefix.trim().replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "capture" }
            val tempFile = File(captureDir, "${safePrefix}_${UUID.randomUUID()}.jpg")
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                tempFile
            )
        }
    }

    private fun resolveCameraSelector(
        cameraProvider: ProcessCameraProvider,
        preferredLensFacing: Int
    ): CameraSelector {
        val preferred = CameraSelector.Builder()
            .requireLensFacing(preferredLensFacing)
            .build()
        if (cameraProvider.hasCamera(preferred)) {
            return preferred
        }
        val alternateLens = if (preferredLensFacing == CameraSelector.LENS_FACING_BACK) {
            CameraSelector.LENS_FACING_FRONT
        } else {
            CameraSelector.LENS_FACING_BACK
        }
        val alternate = CameraSelector.Builder()
            .requireLensFacing(alternateLens)
            .build()
        if (cameraProvider.hasCamera(alternate)) {
            return alternate
        }
        throw IllegalStateException("No available camera lens found on this device")
    }

    private suspend fun takePictureToFile(
        imageCapture: ImageCapture,
        outputFile: File
    ): File = suspendCancellableCoroutine { continuation ->
        val outputOptions = ImageCapture.OutputFileOptions.Builder(outputFile).build()
        val mainExecutor = ContextCompat.getMainExecutor(context)

        imageCapture.takePicture(
            outputOptions,
            mainExecutor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    if (continuation.isActive) {
                        continuation.resume(outputFile)
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    if (continuation.isActive) {
                        continuation.resumeWithException(exception)
                    }
                }
            }
        )
    }

    private suspend fun <T> ListenableFuture<T>.awaitOnExecutor(executor: Executor): T =
        suspendCancellableCoroutine { continuation ->
            addListener(
                {
                    try {
                        val value = get()
                        if (continuation.isActive) {
                            continuation.resume(value)
                        }
                    } catch (e: ExecutionException) {
                        if (continuation.isActive) {
                            continuation.resumeWithException(e.cause ?: e)
                        }
                    } catch (t: Throwable) {
                        if (continuation.isActive) {
                            continuation.resumeWithException(t)
                        }
                    }
                },
                executor
            )
            continuation.invokeOnCancellation {
                cancel(false)
            }
        }

    companion object {
        const val CAPTURE_CACHE_DIR = "camera_captures"
    }
}
