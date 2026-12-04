package com.upigo.app.domain.usecase.schedule

import java.text.Normalizer
import java.util.Locale
import javax.inject.Inject
import kotlin.math.abs

data class PositionedTextLine(
    val text: String,
    val minX: Float,
    val maxX: Float,
    val centerX: Float,
    val topY: Float,
    val bottomY: Float,
    val centerY: Float
)

data class ParsedScheduleSession(
    val groupCode: String,
    val subjectName: String,
    val credits: Double?,
    val professor: String,
    val dayOfWeek: Int,
    val startMinutes: Int,
    val endMinutes: Int,
    val classroom: String,
    val building: String,
    val colorHex: Long
)

data class ParsedComprobante(
    val studentName: String?,
    val boleta: String?,
    val career: String?,
    val modality: String?,
    val period: String?,
    val sessions: List<ParsedScheduleSession>
)

object UpiicsaBuildingMapper {
    fun mapBuildingCode(rawCode: String): String {
        val cleaned = rawCode.trim()
        if (cleaned.isBlank()) return ""
        if (cleaned.startsWith("Edificio", ignoreCase = true)) return cleaned

        return when (cleaned.uppercase(Locale.ROOT)) {
            "LE" -> "Edificio de Pesados (LE)"
            "CI" -> "Edificio de Ingeniería (CI)"
            "CS" -> "Edificio de Ciencias Sociales (CS)"
            "CB", "EB" -> "Edificio de Ciencias Básicas ($cleaned)"
            "EG", "GR" -> "Edificio de Graduados ($cleaned)"
            "EC", "CU" -> "Edificio Cultural ($cleaned)"
            else -> "Edificio $cleaned"
        }
    }
}

class ParseSaesScheduleUseCase @Inject constructor() {

    operator fun invoke(pages: List<List<PositionedTextLine>>): ParsedComprobante {
        if (pages.isEmpty()) {
            return ParsedComprobante(null, null, null, null, null, emptyList())
        }

        val allLines = pages.flatten().sortedWith(compareBy<PositionedTextLine> { it.centerY }.thenBy { it.minX })
        val metadata = extractMetadata(allLines)

        val allSessions = mutableListOf<ParsedScheduleSession>()
        val subjectColorIndex = mutableMapOf<String, Long>()

        for (pageLines in pages) {
            val sortedPage = pageLines
                .filter { it.text.isNotBlank() }
                .sortedWith(compareBy<PositionedTextLine> { it.centerY }.thenBy { it.minX })
            if (sortedPage.isEmpty()) continue

            val pageSessions = parseTablePage(sortedPage, subjectColorIndex)
            allSessions += pageSessions
        }

        val distinctSessions = allSessions.distinctBy {
            "${it.subjectName.lowercase()}|${it.dayOfWeek}|${it.startMinutes}|${it.endMinutes}"
        }

        return metadata.copy(sessions = distinctSessions)
    }

    private fun extractMetadata(lines: List<PositionedTextLine>): ParsedComprobante {
        // Reconstruct visual rows so multi-segment header lines can be matched cleanly
        val mergedRows = mergeLinesByRow(lines)
        var studentName: String? = null
        var boleta: String? = null
        var career: String? = null
        var modality: String? = null
        var period: String? = null

        for (row in mergedRows) {
            BOLETA_REGEX.find(row)?.let {
                if (boleta == null) boleta = it.groupValues[1].trim()
            }
            NOMBRE_REGEX.find(row)?.let {
                val raw = it.groupValues[1].trim()
                if (studentName == null && raw.isNotBlank()) studentName = raw.uppercase(Locale.ROOT)
            }
            CARRERA_REGEX.find(row)?.let {
                val raw = it.groupValues[1].trim()
                if (career == null && raw.isNotBlank()) career = normalizeCareer(raw)
            }
            MODALIDAD_REGEX.find(row)?.let {
                val raw = it.groupValues[1].trim()
                if (modality == null && raw.isNotBlank()) modality = normalizeModality(raw)
            }
            PERIODO_REGEX.find(row)?.let {
                val raw = it.groupValues[1].trim()
                if (period == null && raw.isNotBlank()) period = raw
            }
        }

        return ParsedComprobante(
            studentName = studentName,
            boleta = boleta,
            career = career,
            modality = modality,
            period = period,
            sessions = emptyList()
        )
    }

    private fun parseTablePage(
        lines: List<PositionedTextLine>,
        subjectColorMap: MutableMap<String, Long>
    ): List<ParsedScheduleSession> {
        val headerSpec = detectTableHeader(lines) ?: return emptyList()
        val rawBodyLines = lines.filter { line ->
            line.centerY > headerSpec.headerBottomY && !isFooterLine(line.text)
        }
        val bodyLines = normalizeBodyFragments(rawBodyLines, headerSpec)
        if (bodyLines.isEmpty()) return emptyList()

        val rowBands = buildRowBands(bodyLines, headerSpec)
        if (rowBands.isEmpty()) return emptyList()

        val sessions = mutableListOf<ParsedScheduleSession>()
        val rowsByBandIndex = bodyLines.groupBy { line ->
            rowBands.indices.firstOrNull { idx ->
                line.centerY >= rowBands[idx].topY && line.centerY < rowBands[idx].bottomY
            } ?: rowBands.indices.minByOrNull { idx ->
                abs(line.centerY - rowBands[idx].anchorY)
            } ?: 0
        }

        for (bandIdx in rowBands.indices) {
            val rowLines = rowsByBandIndex[bandIdx].orEmpty()
            if (rowLines.isEmpty()) continue

            val groupCode = rowLines
                .filter { it.centerX < headerSpec.subjectMinX }
                .joinToString(" ") { it.text.trim() }
                .trim()

            val rawSubject = rowLines
                .filter { it.centerX >= headerSpec.subjectMinX && it.centerX < headerSpec.creditsMinX }
                .sortedWith(compareBy<PositionedTextLine> { it.centerY }.thenBy { it.minX })
                .joinToString(" ") { it.text.trim() }
            val subjectName = cleanSubjectName(rawSubject)
            if (subjectName.isBlank()) continue

            val creditsText = rowLines
                .filter { it.centerX >= headerSpec.creditsMinX && it.centerX < headerSpec.professorMinX }
                .joinToString(" ") { it.text.trim() }
            val credits = CREDITS_REGEX.find(creditsText)?.value?.toDoubleOrNull()

            val professor = rowLines
                .filter { it.centerX >= headerSpec.professorMinX && it.centerX < headerSpec.scheduleZoneMinX }
                .sortedWith(compareBy<PositionedTextLine> { it.centerY }.thenBy { it.minX })
                .joinToString(" ") { it.text.trim() }
                .replace(Regex("\\s+"), " ")
                .trim()

            val scheduleLines = rowLines.filter { it.centerX >= headerSpec.scheduleZoneMinX }
            if (scheduleLines.isEmpty()) continue

            val colorHex = subjectColorMap.getOrPut(subjectName.uppercase(Locale.ROOT)) {
                SUBJECT_COLOR_PALETTE[subjectColorMap.size % SUBJECT_COLOR_PALETTE.size]
            }

            // Group schedule cell fragments by nearest day column X
            val linesByDay = scheduleLines.groupBy { line ->
                headerSpec.dayColumns.minByOrNull { (_, colX) -> abs(line.centerX - colX) }?.key ?: 1
            }

            for ((dayOfWeek, dayLines) in linesByDay) {
                val sortedDayLines = dayLines.sortedWith(
                    compareBy<PositionedTextLine> { it.centerY }.thenBy { it.minX }
                )
                val parsedCells = parseDayCells(sortedDayLines)
                for (cell in parsedCells) {
                    if (cell.endMinutes > cell.startMinutes) {
                        sessions += ParsedScheduleSession(
                            groupCode = groupCode,
                            subjectName = subjectName,
                            credits = credits,
                            professor = professor,
                            dayOfWeek = dayOfWeek,
                            startMinutes = cell.startMinutes,
                            endMinutes = cell.endMinutes,
                            classroom = cell.classroom.ifBlank { "000" },
                            building = cell.building,
                            colorHex = colorHex
                        )
                    }
                }
            }
        }

        return sessions
    }

    private fun detectTableHeader(lines: List<PositionedTextLine>): TableHeaderSpec? {
        val dayMatches = mutableMapOf<Int, PositionedTextLine>()
        var gpoLine: PositionedTextLine? = null
        var subjectLine: PositionedTextLine? = null
        var creditsLine: PositionedTextLine? = null
        var professorLine: PositionedTextLine? = null

        for (line in lines) {
            val normalized = foldAccents(line.text).lowercase(Locale.ROOT).trim()
            if (normalized.isBlank()) continue

            if (gpoLine == null && (normalized == "gpo." || normalized == "gpo" || normalized.startsWith("gpo "))) {
                gpoLine = line
            }
            if (subjectLine == null && normalized.contains("unidad de aprendizaje")) {
                subjectLine = line
            }
            if (creditsLine == null && (normalized == "creditos" || normalized.contains("creditos"))) {
                creditsLine = line
            }
            if (professorLine == null && (normalized == "profesor" || normalized.startsWith("profesor"))) {
                professorLine = line
            }

            DAY_HEADER_TOKENS.forEach { (dayInt, token) ->
                if (normalized == token || normalized.contains(token)) {
                    // Prefer standalone day header label over paragraph text
                    val existing = dayMatches[dayInt]
                    if (existing == null || line.text.trim().length < existing.text.trim().length) {
                        dayMatches[dayInt] = line
                    }
                }
            }
        }

        if (dayMatches.isEmpty()) return null

        val headerLines = buildList {
            gpoLine?.let(::add)
            subjectLine?.let(::add)
            creditsLine?.let(::add)
            professorLine?.let(::add)
            addAll(dayMatches.values)
        }
        val headerBottomY = headerLines.maxOf { it.bottomY } + 2f
        val headerHeight = headerLines
            .map { (it.bottomY - it.topY).coerceAtLeast(4f) }
            .sorted()
            .let { it[it.size / 2] }
        val pad = (headerHeight * 0.45f).coerceIn(3f, 12f)

        val dayColumns = dayMatches.mapValues { it.value.centerX }
        val earliestDayLeft = dayMatches.values.minOf { it.minX }

        val professorX = professorLine?.minX ?: (earliestDayLeft - 80f)
        val creditsX = creditsLine?.minX ?: (professorX - 45f)
        val subjectX = subjectLine?.minX ?: ((gpoLine?.maxX ?: 0f) + pad)
        val subjectMinX = if (gpoLine != null) {
            gpoLine.maxX + pad
        } else {
            minOf(subjectX, creditsX) - pad
        }
        val creditsMinX = creditsLine?.let { it.minX - pad } ?: (creditsX - pad * 2f)
        val professorMinX = if (creditsLine != null) {
            creditsLine.maxX + pad
        } else {
            professorX - pad
        }
        val scheduleZoneMinX = professorLine?.maxX?.let { maxOf(it + pad * 2f, earliestDayLeft - 18f) }
            ?: (earliestDayLeft - 18f)

        return TableHeaderSpec(
            headerBottomY = headerBottomY,
            subjectMinX = subjectMinX,
            creditsMinX = creditsMinX,
            professorMinX = professorMinX,
            scheduleZoneMinX = scheduleZoneMinX,
            dayColumns = dayColumns
        )
    }

    private fun normalizeBodyFragments(
        lines: List<PositionedTextLine>,
        headerSpec: TableHeaderSpec
    ): List<PositionedTextLine> {
        val result = ArrayList<PositionedTextLine>(lines.size + 8)
        for (line in lines) {
            val text = line.text.trim()
            if (line.minX < headerSpec.creditsMinX) {
                val fusedGroupMatch = FUSED_GROUP_PREFIX_REGEX.find(text)
                if (fusedGroupMatch != null) {
                    val groupPart = fusedGroupMatch.groupValues[1].trim()
                    val restPart = fusedGroupMatch.groupValues[2].trim()
                    if (restPart.isNotEmpty() && !restPart.equals("RECURSANDO", ignoreCase = true)) {
                        val width = (line.maxX - line.minX).coerceAtLeast(20f)
                        val ratio = (groupPart.length.toFloat() / text.length.toFloat()).coerceIn(0.12f, 0.45f)
                        val splitX = line.minX + width * ratio
                        val leftMaxX = (splitX - 2f).coerceAtLeast(line.minX + 4f)
                        val rightMinX = maxOf(splitX + 2f, headerSpec.subjectMinX + 2f).coerceAtMost(line.maxX - 4f)
                        result += line.copy(
                            text = groupPart,
                            maxX = leftMaxX,
                            centerX = (line.minX + leftMaxX) / 2f
                        )
                        result += line.copy(
                            text = restPart,
                            minX = rightMinX,
                            centerX = (rightMinX + line.maxX) / 2f
                        )
                        continue
                    }
                }
            }
            result += line
        }
        return result
    }

    private fun buildRowBands(
        bodyLines: List<PositionedTextLine>,
        headerSpec: TableHeaderSpec
    ): List<RowBand> {
        val minY = bodyLines.minOf { it.topY } - 6f
        val maxY = bodyLines.maxOf { it.bottomY } + 6f
        val medianHeight = bodyLines
            .map { (it.bottomY - it.topY).coerceAtLeast(4f) }
            .sorted()
            .let { it[it.size / 2] }
        val anchorMinGap = (medianHeight * 1.4f).coerceIn(10f, 36f)

        // Tier 1: group anchors in the Gpo. column (e.g., 4NV42, 6NM61, 6TV60)
        val groupAnchors = clusterVerticalAnchors(
            bodyLines.filter { line ->
                line.centerX < headerSpec.subjectMinX &&
                    GROUP_CODE_REGEX.matches(line.text.trim())
            },
            minGap = anchorMinGap
        )

        if (groupAnchors.isNotEmpty()) {
            return createBandsFromCenters(groupAnchors, minY, maxY)
        }

        // Tier 2: credit decimal anchors (e.g., 5.00, 7.00) - one per subject row in SAES
        val creditAnchors = clusterVerticalAnchors(
            bodyLines.filter { line ->
                line.centerX >= headerSpec.creditsMinX &&
                    line.centerX < headerSpec.professorMinX &&
                    EXACT_CREDITS_ANCHOR_REGEX.matches(line.text.trim())
            },
            minGap = anchorMinGap
        )

        if (creditAnchors.isNotEmpty()) {
            return createBandsFromCenters(creditAnchors, minY, maxY)
        }

        // Tier 3: cluster vertical Y positions of time ranges (HH:MM - HH:MM)
        val timeLines = bodyLines.filter { TIME_RANGE_REGEX.containsMatchIn(it.text) }
        val rowCenters = clusterVerticalAnchors(timeLines, minGap = anchorMinGap)
        if (rowCenters.isEmpty()) return emptyList()

        return createBandsFromCenters(rowCenters, minY, maxY)
    }

    private fun clusterVerticalAnchors(
        lines: List<PositionedTextLine>,
        minGap: Float
    ): List<Float> {
        if (lines.isEmpty()) return emptyList()
        val sorted = lines.sortedBy { it.centerY }
        val centers = mutableListOf<Float>()
        for (line in sorted) {
            val last = centers.lastOrNull()
            if (last == null || abs(line.centerY - last) > minGap) {
                centers += line.centerY
            }
        }
        return centers
    }

    private fun createBandsFromCenters(
        centers: List<Float>,
        minY: Float,
        maxY: Float
    ): List<RowBand> = centers.mapIndexed { idx, anchorY ->
        val top = if (idx == 0) {
            minOf(minY, anchorY - 24f)
        } else {
            (centers[idx - 1] + anchorY) / 2f
        }
        val bottom = if (idx == centers.lastIndex) {
            maxY
        } else {
            (anchorY + centers[idx + 1]) / 2f
        }
        RowBand(topY = top, bottomY = bottom, anchorY = anchorY)
    }

    private fun parseDayCells(dayLines: List<PositionedTextLine>): List<ParsedDayCell> {
        val cells = mutableListOf<ParsedDayCell>()
        var currentStart: Int? = null
        var currentEnd: Int? = null
        var currentBuilding = ""
        var currentClassroom = ""

        fun flushCell() {
            val start = currentStart
            val end = currentEnd
            if (start != null && end != null) {
                cells += ParsedDayCell(
                    startMinutes = start,
                    endMinutes = end,
                    building = currentBuilding,
                    classroom = currentClassroom
                )
            }
            currentStart = null
            currentEnd = null
            currentBuilding = ""
            currentClassroom = ""
        }

        for (line in dayLines) {
            val text = line.text.trim()
            val timeMatch = TIME_RANGE_REGEX.find(text)
            if (timeMatch != null) {
                flushCell()
                val sh = timeMatch.groupValues[1].toIntOrNull()
                val sm = timeMatch.groupValues[2].toIntOrNull()
                val eh = timeMatch.groupValues[3].toIntOrNull()
                val em = timeMatch.groupValues[4].toIntOrNull()
                if (sh != null && sm != null && eh != null && em != null &&
                    sh in 0..23 && sm in 0..59 && eh in 0..23 && em in 0..59
                ) {
                    currentStart = sh * 60 + sm
                    currentEnd = eh * 60 + em
                }
            }

            if (currentStart != null) {
                BUILDING_REGEX.find(text)?.let { match ->
                    currentBuilding = UpiicsaBuildingMapper.mapBuildingCode(match.groupValues[1])
                }
                CLASSROOM_REGEX.find(text)?.let { match ->
                    currentClassroom = match.groupValues[1].trim()
                }
            }
        }
        flushCell()
        return cells
    }

    private fun cleanSubjectName(raw: String): String {
        return raw
            .replace(Regex("--\\s*RECURSANDO\\s*--", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\bRECURSANDO\\b", RegexOption.IGNORE_CASE), "")
            .replace(Regex("^[0-9][A-Z0-9]{3,5}\\s+(?=[A-Z0-9]{3,5}\\s*[-–]\\s*)"), "")
            .replace(Regex("^[A-Z0-9]{3,5}\\s*[-–]\\s*"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun normalizeCareer(raw: String): String {
        val trimmed = raw.trim()
        val upper = trimmed.uppercase(Locale.ROOT)
        return when (foldAccents(upper)) {
            "INGENIERIA EN INFORMATICA", "ING. EN INFORMATICA" ->
                "INGENIERÍA EN INFORMÁTICA"
            "LICENCIATURA EN CIENCIAS DE LA INFORMATICA" ->
                "LICENCIATURA EN CIENCIAS DE LA INFORMÁTICA"
            "INGENIERIA INDUSTRIAL" ->
                "INGENIERÍA INDUSTRIAL"
            "INGENIERIA EN TRANSPORTE" ->
                "INGENIERÍA EN TRANSPORTE"
            "ADMINISTRACION INDUSTRIAL" ->
                "ADMINISTRACIÓN INDUSTRIAL"
            else -> upper
        }
    }

    private fun normalizeModality(raw: String): String {
        val upper = foldAccents(raw).uppercase(Locale.ROOT)
        return when {
            upper.contains("NO ESCOLARIZADA") -> "MODALIDAD NO ESCOLARIZADA"
            upper.contains("MIXTA") -> "MODALIDAD MIXTA"
            else -> "MODALIDAD ESCOLARIZADA"
        }
    }

    private fun isFooterLine(text: String): Boolean {
        val upper = text.uppercase(Locale.ROOT)
        return upper.contains("NOTA: ESTE DOCUMENTO") || upper.contains("DAE_WEB")
    }

    private fun mergeLinesByRow(lines: List<PositionedTextLine>): List<String> {
        if (lines.isEmpty()) return emptyList()
        val sorted = lines.sortedWith(compareBy<PositionedTextLine> { it.centerY }.thenBy { it.minX })
        val rows = mutableListOf<MutableList<PositionedTextLine>>()
        for (line in sorted) {
            val currentRow = rows.lastOrNull()
            if (currentRow == null || abs(currentRow.first().centerY - line.centerY) > 6f) {
                rows += mutableListOf(line)
            } else {
                currentRow += line
            }
        }
        return rows.map { row ->
            row.sortedBy { it.minX }.joinToString(" ") { it.text.trim() }
        }
    }

    private fun foldAccents(input: String): String {
        val normalized = Normalizer.normalize(input, Normalizer.Form.NFD)
        return normalized.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    }

    private data class TableHeaderSpec(
        val headerBottomY: Float,
        val subjectMinX: Float,
        val creditsMinX: Float,
        val professorMinX: Float,
        val scheduleZoneMinX: Float,
        val dayColumns: Map<Int, Float>
    )

    private data class RowBand(
        val topY: Float,
        val bottomY: Float,
        val anchorY: Float
    )

    private data class ParsedDayCell(
        val startMinutes: Int,
        val endMinutes: Int,
        val building: String,
        val classroom: String
    )

    companion object {
        private val DAY_HEADER_TOKENS = listOf(
            1 to "lunes",
            2 to "martes",
            3 to "miercoles",
            4 to "jueves",
            5 to "viernes",
            6 to "sabado"
        )

        private val GROUP_CODE_REGEX = Regex("^[0-9][A-Z0-9]{3,5}$")
        private val FUSED_GROUP_PREFIX_REGEX = Regex("^([0-9][A-Z0-9]{3,5})\\s+(.+)$")
        private val EXACT_CREDITS_ANCHOR_REGEX = Regex("^\\d{1,2}\\.\\d{2}$")
        private val TIME_RANGE_REGEX = Regex("(\\d{1,2})\\s*:\\s*(\\d{2})\\s*[-–—a]\\s*(\\d{1,2})\\s*:\\s*(\\d{2})")
        private val BUILDING_REGEX = Regex("(?i)(?:edificio|edif\\.?)\\s*:?\\s*([A-Za-z0-9]+)")
        private val CLASSROOM_REGEX = Regex("(?i)sal[oó]n\\s*:?\\s*([A-Za-z0-9-]+)")
        private val CREDITS_REGEX = Regex("\\d+(?:\\.\\d+)?")

        private val BOLETA_REGEX = Regex("(?i)Boleta\\s*:\\s*(\\d{8,12})")
        private val NOMBRE_REGEX = Regex("(?i)Nombre\\s*:\\s*(.+)")
        private val CARRERA_REGEX = Regex("(?i)Programa\\s+Acad[eé]mico\\s*:\\s*(.+)")
        private val MODALIDAD_REGEX = Regex("(?i)Modalidad\\s*:\\s*(.+)")
        private val PERIODO_REGEX = Regex("(?i)Periodo\\s+escolar\\s*:\\s*([A-Za-z0-9-]+)")

        private val SUBJECT_COLOR_PALETTE = listOf(
            0xFF6C1D45L,
            0xFF1E7A5CL,
            0xFF1565C0L,
            0xFFB26A00L,
            0xFF6A1B9AL,
            0xFF00838FL,
            0xFFC62828L,
            0xFF455A64L
        )
    }
}
