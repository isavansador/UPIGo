package com.upigo.app.core.hardware

import com.google.zxing.BinaryBitmap
import com.google.zxing.LuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.oned.Code128Reader
import com.google.zxing.qrcode.QRCodeReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BarcodeQrGeneratorTest {

    private val generator = BarcodeQrGenerator()

    @Test
    fun `encodeQrMatrix produces non-empty deterministic matrix and round-trips via QRCodeReader`() {
        val boleta = "2023601234"
        val firstResult = generator.encodeQrMatrix(boleta, sizePx = 256)
        val secondResult = BarcodeQrGenerator.encodeQrMatrix("  $boleta  ", sizePx = 256)

        assertTrue("QR encoding should succeed", firstResult.isSuccess)
        assertTrue("Trimmed QR encoding should succeed", secondResult.isSuccess)

        val matrix = firstResult.getOrThrow()
        assertEquals(256, matrix.width)
        assertEquals(256, matrix.height)
        assertEquals(matrix, secondResult.getOrThrow())

        val darkCount = matrix.modules.count { it }
        val lightCount = matrix.modules.count { !it }
        assertTrue("QR matrix must contain dark modules", darkCount > 0)
        assertTrue("QR matrix must contain light modules", lightCount > 0)

        val decoded = QRCodeReader().decode(
            BinaryBitmap(HybridBinarizer(BarcodeMatrixLuminanceSource(matrix)))
        )
        assertEquals(boleta, decoded.text)
    }

    @Test
    fun `encodeCode128Matrix produces consistent vertical bars and round-trips via Code128Reader`() {
        val boleta = "2023601234"
        val result = generator.encodeCode128Matrix(boleta, widthPx = 400, heightPx = 120)

        assertTrue("Code128 encoding should succeed", result.isSuccess)
        val matrix = result.getOrThrow()
        assertEquals(400, matrix.width)
        assertEquals(120, matrix.height)

        // All rows in a 1D barcode must match row 0 vertically
        for (x in 0 until matrix.width) {
            val topValue = matrix.isDark(x, 0)
            for (y in 1 until matrix.height) {
                assertEquals("Column $x should be uniform vertically", topValue, matrix.isDark(x, y))
            }
        }

        val decoded = Code128Reader().decode(
            BinaryBitmap(HybridBinarizer(BarcodeMatrixLuminanceSource(matrix)))
        )
        assertEquals(boleta, decoded.text)
    }

    @Test
    fun `encodeQrMatrix and encodeCode128Matrix reject blank invalid dimensions and non-ASCII`() {
        assertTrue(generator.encodeQrMatrix("").isFailure)
        assertTrue(generator.encodeQrMatrix("   ").isFailure)
        assertTrue(generator.encodeQrMatrix("2023601234", sizePx = 0).isFailure)
        assertTrue(generator.encodeQrMatrix("2023601234", sizePx = -10).isFailure)

        assertTrue(generator.encodeCode128Matrix("").isFailure)
        assertTrue(generator.encodeCode128Matrix("   ").isFailure)
        assertTrue(generator.encodeCode128Matrix("2023601234", widthPx = 0, heightPx = 100).isFailure)
        assertTrue(generator.encodeCode128Matrix("2023601234", widthPx = 400, heightPx = -1).isFailure)
        assertTrue(generator.encodeCode128Matrix("2023601234ñ").isFailure)
    }

    private class BarcodeMatrixLuminanceSource(
        private val matrix: BarcodeMatrix
    ) : LuminanceSource(matrix.width, matrix.height) {

        private val luminance: ByteArray = ByteArray(matrix.width * matrix.height) { index ->
            if (matrix.modules[index]) 0 else 0xFF.toByte()
        }

        override fun getRow(y: Int, row: ByteArray?): ByteArray {
            val target = if (row == null || row.size < width) ByteArray(width) else row
            System.arraycopy(luminance, y * width, target, 0, width)
            return target
        }

        override fun getMatrix(): ByteArray = luminance
    }
}
