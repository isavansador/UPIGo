package com.upigo.app.core.hardware

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import com.upigo.app.domain.usecase.schedule.PositionedTextLine
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

@Singleton
class SaesDocumentExtractor @Inject constructor(
    @ApplicationContext private val context: Context
) {
    @Volatile
    private var isPdfBoxInitialized = false

    suspend fun extractPages(uri: Uri): Result<List<List<PositionedTextLine>>> =
        withContext(Dispatchers.IO) {
            try {
                val isPdf = isPdfDocument(uri)
                if (isPdf) {
                    val bytes = readUriBytes(uri)
                        ?: return@withContext Result.failure(
                            IllegalStateException("No se pudo leer el archivo PDF seleccionado.")
                        )
                    val pdfTextPages = extractPdfTextPositions(bytes)
                    val totalChars = pdfTextPages.sumOf { page -> page.sumOf { it.text.length } }
                    if (totalChars >= 60) {
                        return@withContext Result.success(pdfTextPages)
                    }
                    // Fallback to on-device OCR for scanned PDFs
                    val ocrPages = extractPdfViaOcr(bytes)
                    return@withContext Result.success(ocrPages)
                } else {
                    val bitmap = decodeScaledBitmap(uri)
                        ?: return@withContext Result.failure(
                            IllegalStateException("No se pudo abrir la imagen seleccionada.")
                        )
                    try {
                        val lines = recognizeBitmapLines(bitmap)
                        return@withContext Result.success(listOf(lines))
                    } finally {
                        bitmap.recycle()
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun isPdfDocument(uri: Uri): Boolean {
        val mime = context.contentResolver.getType(uri).orEmpty()
        if (mime.contains("pdf", ignoreCase = true)) return true
        if (uri.toString().endsWith(".pdf", ignoreCase = true)) return true

        val displayName = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()
        return displayName?.endsWith(".pdf", ignoreCase = true) == true
    }

    private fun readUriBytes(uri: Uri): ByteArray? {
        return context.contentResolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            input.copyTo(out)
            out.toByteArray()
        }
    }

    private fun extractPdfTextPositions(pdfBytes: ByteArray): List<List<PositionedTextLine>> {
        if (!isPdfBoxInitialized) {
            synchronized(this) {
                if (!isPdfBoxInitialized) {
                    PDFBoxResourceLoader.init(context)
                    isPdfBoxInitialized = true
                }
            }
        }

        val pagesResult = mutableListOf<List<PositionedTextLine>>()
        PDDocument.load(ByteArrayInputStream(pdfBytes)).use { document ->
            val pageCount = document.numberOfPages
            for (pageIndex in 1..pageCount) {
                val collector = PositionedLineStripper().apply {
                    sortByPosition = true
                    startPage = pageIndex
                    endPage = pageIndex
                }
                collector.getText(document)
                pagesResult += collector.buildPositionedLines()
            }
        }
        return pagesResult
    }

    private suspend fun extractPdfViaOcr(pdfBytes: ByteArray): List<List<PositionedTextLine>> {
        val tempFile = File.createTempFile("upigo_comprobante_", ".pdf", context.cacheDir)
        return try {
            FileOutputStream(tempFile).use { it.write(pdfBytes) }
            val pfd = android.os.ParcelFileDescriptor.open(
                tempFile,
                android.os.ParcelFileDescriptor.MODE_READ_ONLY
            )
            pfd.use { fd ->
                PdfRenderer(fd).use { renderer ->
                    val pages = mutableListOf<List<PositionedTextLine>>()
                    val maxPages = minOf(renderer.pageCount, 4)
                    for (i in 0 until maxPages) {
                        renderer.openPage(i).use { page ->
                            val scale = 2.5f
                            val width = (page.width * scale).toInt().coerceIn(800, 2600)
                            val height = (page.height * scale).toInt().coerceIn(800, 2600)
                            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            try {
                                Canvas(bitmap).drawColor(Color.WHITE)
                                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                pages += recognizeBitmapLines(bitmap)
                            } finally {
                                bitmap.recycle()
                            }
                        }
                    }
                    pages
                }
            }
        } finally {
            tempFile.delete()
        }
    }

    private fun decodeScaledBitmap(uri: Uri): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

        var sampleSize = 1
        while (boundsOpts.outWidth / sampleSize > 2400 || boundsOpts.outHeight / sampleSize > 2400) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        }
    }

    private suspend fun recognizeBitmapLines(bitmap: Bitmap): List<PositionedTextLine> {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        return try {
            val visionText = recognizer.process(InputImage.fromBitmap(bitmap, 0)).await()
            visionText.textBlocks.flatMap { block ->
                block.lines.mapNotNull { line ->
                    val box = line.boundingBox ?: return@mapNotNull null
                    val text = line.text.trim()
                    if (text.isEmpty()) return@mapNotNull null
                    PositionedTextLine(
                        text = text,
                        minX = box.left.toFloat(),
                        maxX = box.right.toFloat(),
                        centerX = box.exactCenterX(),
                        topY = box.top.toFloat(),
                        bottomY = box.bottom.toFloat(),
                        centerY = box.exactCenterY()
                    )
                }
            }
        } finally {
            recognizer.close()
        }
    }

    private class PositionedLineStripper : PDFTextStripper() {
        private val glyphPositions = mutableListOf<TextPosition>()

        override fun writeString(text: String?, textPositions: MutableList<TextPosition>?) {
            if (!textPositions.isNullOrEmpty()) {
                glyphPositions.addAll(textPositions)
            }
        }

        fun buildPositionedLines(): List<PositionedTextLine> {
            if (glyphPositions.isEmpty()) return emptyList()

            // Group glyphs by baseline Y coordinate
            val ySorted = glyphPositions.sortedWith(
                compareBy<TextPosition> { it.yDirAdj }.thenBy { it.xDirAdj }
            )
            val rows = mutableListOf<MutableList<TextPosition>>()
            for (pos in ySorted) {
                val unicode = pos.unicode
                if (unicode.isNullOrBlank()) continue
                val currentRow = rows.lastOrNull()
                if (currentRow == null || abs(currentRow.first().yDirAdj - pos.yDirAdj) > 2.8f) {
                    rows += mutableListOf(pos)
                } else {
                    currentRow += pos
                }
            }

            val segments = mutableListOf<PositionedTextLine>()
            for (row in rows) {
                val ordered = row.sortedBy { it.xDirAdj }
                if (ordered.isEmpty()) continue

                var currentChunk = mutableListOf(ordered.first())
                for (i in 1 until ordered.size) {
                    val prev = ordered[i - 1]
                    val curr = ordered[i]
                    val prevEnd = prev.xDirAdj + prev.widthDirAdj
                    val gap = curr.xDirAdj - prevEnd
                    val spaceThreshold = maxOf(prev.widthOfSpace * 2.2f, 7.5f)
                    if (gap > spaceThreshold) {
                        toPositionedLine(currentChunk)?.let(segments::add)
                        currentChunk = mutableListOf(curr)
                    } else {
                        currentChunk += curr
                    }
                }
                toPositionedLine(currentChunk)?.let(segments::add)
            }
            return segments
        }

        private fun toPositionedLine(chunk: List<TextPosition>): PositionedTextLine? {
            if (chunk.isEmpty()) return null
            val sb = StringBuilder()
            for (i in chunk.indices) {
                val curr = chunk[i]
                if (i > 0) {
                    val prev = chunk[i - 1]
                    val gap = curr.xDirAdj - (prev.xDirAdj + prev.widthDirAdj)
                    val spaceWidth = maxOf(prev.widthOfSpace, 2.0f)
                    if (gap > spaceWidth * 0.45f && sb.isNotEmpty() && sb.last() != ' ') {
                        sb.append(' ')
                    }
                }
                sb.append(curr.unicode)
            }
            val text = sb.toString().replace(Regex("\\s+"), " ").trim()
            if (text.isEmpty()) return null

            val minX = chunk.minOf { it.xDirAdj }
            val maxX = chunk.maxOf { it.xDirAdj + it.widthDirAdj }
            val topY = chunk.minOf { it.yDirAdj - it.heightDir }
            val bottomY = chunk.maxOf { it.yDirAdj }
            return PositionedTextLine(
                text = text,
                minX = minX,
                maxX = maxX,
                centerX = (minX + maxX) / 2f,
                topY = topY,
                bottomY = bottomY,
                centerY = (topY + bottomY) / 2f
            )
        }
    }
}
