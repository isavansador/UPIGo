package com.upigo.app.core.hardware

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.oned.Code128Writer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class BarcodeMatrix(
    val width: Int,
    val height: Int,
    val modules: BooleanArray
) {
    init {
        require(width > 0) { "width must be positive" }
        require(height > 0) { "height must be positive" }
        require(modules.size == width * height) {
            "modules size (${modules.size}) must equal width * height (${width * height})"
        }
    }

    fun isDark(x: Int, y: Int): Boolean {
        if (x !in 0 until width || y !in 0 until height) return false
        return modules[y * width + x]
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is BarcodeMatrix) return false
        return width == other.width &&
            height == other.height &&
            modules.contentEquals(other.modules)
    }

    override fun hashCode(): Int {
        var result = width
        result = 31 * result + height
        result = 31 * result + modules.contentHashCode()
        return result
    }
}

@Singleton
class BarcodeQrGenerator @Inject constructor() {

    fun encodeQrMatrix(
        content: String,
        sizePx: Int = DEFAULT_QR_SIZE_PX
    ): Result<BarcodeMatrix> = Companion.encodeQrMatrix(content, sizePx)

    fun encodeCode128Matrix(
        content: String,
        widthPx: Int = DEFAULT_BARCODE_WIDTH_PX,
        heightPx: Int = DEFAULT_BARCODE_HEIGHT_PX
    ): Result<BarcodeMatrix> = Companion.encodeCode128Matrix(content, widthPx, heightPx)

    suspend fun generateQrBitmap(
        content: String,
        sizePx: Int = DEFAULT_QR_SIZE_PX,
        darkColor: Int = Color.BLACK,
        lightColor: Int = Color.WHITE
    ): Result<Bitmap> = withContext(Dispatchers.Default) {
        try {
            val matrix = Companion.encodeQrMatrix(content, sizePx).getOrElse { error ->
                return@withContext Result.failure(error)
            }
            Result.success(matrixToBitmap(matrix, darkColor, lightColor))
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun generateBarcode128Bitmap(
        content: String,
        widthPx: Int = DEFAULT_BARCODE_WIDTH_PX,
        heightPx: Int = DEFAULT_BARCODE_HEIGHT_PX,
        darkColor: Int = Color.BLACK,
        lightColor: Int = Color.WHITE
    ): Result<Bitmap> = withContext(Dispatchers.Default) {
        try {
            val matrix = Companion.encodeCode128Matrix(content, widthPx, heightPx).getOrElse { error ->
                return@withContext Result.failure(error)
            }
            Result.success(matrixToBitmap(matrix, darkColor, lightColor))
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun matrixToBitmap(
        matrix: BarcodeMatrix,
        darkColor: Int,
        lightColor: Int
    ): Bitmap {
        val totalPixels = matrix.width * matrix.height
        val pixels = IntArray(totalPixels) { idx ->
            if (matrix.modules[idx]) darkColor else lightColor
        }
        return Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, matrix.width, 0, 0, matrix.width, matrix.height)
        }
    }

    companion object {
        const val DEFAULT_QR_SIZE_PX = 512
        const val DEFAULT_BARCODE_WIDTH_PX = 800
        const val DEFAULT_BARCODE_HEIGHT_PX = 200

        fun encodeQrMatrix(
            content: String,
            sizePx: Int = DEFAULT_QR_SIZE_PX
        ): Result<BarcodeMatrix> {
            val normalized = content.trim()
            if (normalized.isEmpty()) {
                return Result.failure(IllegalArgumentException("QR content must not be blank"))
            }
            if (sizePx <= 0) {
                return Result.failure(IllegalArgumentException("QR sizePx must be positive"))
            }
            return runCatching {
                val hints = mapOf(
                    EncodeHintType.CHARACTER_SET to "UTF-8",
                    EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                    EncodeHintType.MARGIN to 1
                )
                val bitMatrix = QRCodeWriter().encode(
                    normalized,
                    BarcodeFormat.QR_CODE,
                    sizePx,
                    sizePx,
                    hints
                )
                bitMatrix.toBarcodeMatrix()
            }
        }

        fun encodeCode128Matrix(
            content: String,
            widthPx: Int = DEFAULT_BARCODE_WIDTH_PX,
            heightPx: Int = DEFAULT_BARCODE_HEIGHT_PX
        ): Result<BarcodeMatrix> {
            val normalized = content.trim()
            if (normalized.isEmpty()) {
                return Result.failure(IllegalArgumentException("Barcode content must not be blank"))
            }
            if (widthPx <= 0 || heightPx <= 0) {
                return Result.failure(IllegalArgumentException("Barcode dimensions must be positive"))
            }
            if (!normalized.all { it.code in 32..126 }) {
                return Result.failure(
                    IllegalArgumentException("Code128 content must contain only printable ASCII characters")
                )
            }
            return runCatching {
                val hints = mapOf(EncodeHintType.MARGIN to 2)
                val bitMatrix = Code128Writer().encode(
                    normalized,
                    BarcodeFormat.CODE_128,
                    widthPx,
                    heightPx,
                    hints
                )
                bitMatrix.toBarcodeMatrix()
            }
        }

        private fun BitMatrix.toBarcodeMatrix(): BarcodeMatrix {
            val w = width
            val h = height
            val modules = BooleanArray(w * h)
            for (y in 0 until h) {
                val rowOffset = y * w
                for (x in 0 until w) {
                    modules[rowOffset + x] = get(x, y)
                }
            }
            return BarcodeMatrix(width = w, height = h, modules = modules)
        }
    }
}
