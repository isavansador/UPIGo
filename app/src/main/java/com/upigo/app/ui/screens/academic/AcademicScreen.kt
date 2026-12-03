package com.upigo.app.ui.screens.academic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upigo.app.domain.model.AcademicRecord
import com.upigo.app.domain.model.AcademicStats
import com.upigo.app.domain.model.SemesterStats
import com.upigo.app.ui.components.StateScaffold
import com.upigo.app.ui.components.SyncStatusBadge
import com.upigo.app.ui.theme.UpigoSpacing
import com.upigo.app.ui.theme.semanticColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AcademicScreen(
    viewModel: AcademicViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val formState by viewModel.formState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var deleteCandidate by remember { mutableStateOf<AcademicRecord?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.feedbackMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Historial Académico") },
                actions = {
                    IconButton(
                        onClick = viewModel::openCreateForm,
                        modifier = Modifier.defaultMinSize(
                            minWidth = UpigoSpacing.minTouchTarget,
                            minHeight = UpigoSpacing.minTouchTarget
                        )
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = "Agregar materia")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = viewModel::openCreateForm) {
                Icon(Icons.Outlined.Add, contentDescription = "Agregar materia")
            }
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            StateScaffold(
                state = uiState,
                emptyIcon = Icons.Outlined.School,
                onEmptyCtaOverride = viewModel::openCreateForm,
                onErrorRetryOverride = viewModel::retry
            ) { content ->
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = UpigoSpacing.lg,
                        end = UpigoSpacing.lg,
                        top = UpigoSpacing.md,
                        bottom = 88.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(UpigoSpacing.md)
                ) {
                    item(key = "academic_kpis") {
                        AcademicKpiGrid(stats = content.stats)
                    }

                    item(key = "semester_gpa_chart") {
                        SemesterGpaCanvasChart(semesterStats = content.stats.semesterStats)
                    }

                    item(key = "academic_distribution_chart") {
                        AcademicDistributionCanvasChart(stats = content.stats)
                    }

                    content.semesterGroups.forEach { group ->
                        item(key = "sem_header_${group.stats.semester}") {
                            SemesterGroupHeader(stats = group.stats)
                        }
                        items(
                            items = group.records,
                            key = { it.id }
                        ) { record ->
                            AcademicRecordCard(
                                record = record,
                                onEdit = { viewModel.openEditForm(record) },
                                onDelete = { deleteCandidate = record }
                            )
                        }
                    }
                }
            }
        }
    }

    if (formState.isOpen) {
        AcademicFormBottomSheet(
            formState = formState,
            onDismiss = viewModel::closeForm,
            onSubjectChanged = viewModel::onSubjectNameChanged,
            onSemesterChanged = viewModel::onSemesterChanged,
            onPeriodChanged = viewModel::onPeriodLabelChanged,
            onGradeChanged = viewModel::onGradeChanged,
            onCreditsChanged = viewModel::onCreditsChanged,
            onInProgressChanged = viewModel::onInProgressChanged,
            onSave = viewModel::saveRecord
        )
    }

    deleteCandidate?.let { candidate ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Eliminar materia") },
            text = { Text("¿Seguro que deseas eliminar \"${candidate.subjectName}\" de tu historial?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteRecord(candidate.id)
                        deleteCandidate = null
                    },
                    modifier = Modifier.defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { deleteCandidate = null },
                    modifier = Modifier.defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                ) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun AcademicKpiGrid(stats: AcademicStats) {
    val semantic = MaterialTheme.semanticColors
    Column(verticalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
        ) {
            KpiStatCard(
                label = "Promedio general",
                value = if (stats.completedCount > 0) {
                    String.format(Locale.US, "%.2f", stats.overallGpa)
                } else {
                    "--"
                },
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f)
            )
            KpiStatCard(
                label = "Aprobadas",
                value = stats.approvedCount.toString(),
                containerColor = semantic.syncedGreenContainer,
                contentColor = semantic.onSyncedGreenContainer,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
        ) {
            KpiStatCard(
                label = "Reprobadas",
                value = stats.failedCount.toString(),
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f)
            )
            KpiStatCard(
                label = "En curso / Créd.",
                value = "${stats.inProgressCount} / ${String.format(Locale.US, "%.0f", stats.totalCreditsCompleted)}",
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun KpiStatCard(
    label: String,
    value: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(
            modifier = Modifier.padding(UpigoSpacing.md),
            verticalArrangement = Arrangement.spacedBy(UpigoSpacing.xs)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor.copy(alpha = 0.85f)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = contentColor
            )
        }
    }
}

@Composable
private fun SemesterGpaCanvasChart(semesterStats: List<SemesterStats>) {
    val gradedSemesters = remember(semesterStats) {
        semesterStats.filter { it.approvedCount + it.failedCount > 0 }
    }
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val errorColor = MaterialTheme.colorScheme.error
    val guideColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val textMeasurer = rememberTextMeasurer()

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(UpigoSpacing.md),
            verticalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
        ) {
            Text(
                text = "Promedio por semestre",
                style = MaterialTheme.typography.titleSmall
            )
            if (gradedSemesters.isEmpty()) {
                Text(
                    text = "Califica al menos una materia para visualizar la gráfica por semestre.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                ) {
                    val leftPad = 24.dp.toPx()
                    val bottomPad = 24.dp.toPx()
                    val topPad = 16.dp.toPx()
                    val rightPad = 8.dp.toPx()
                    val chartWidth = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                    val chartHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)

                    // Passing grade (6.0) dashed reference line
                    val passingY = topPad + chartHeight * (1f - 6f / 10f)
                    drawLine(
                        color = guideColor,
                        start = Offset(leftPad, passingY),
                        end = Offset(leftPad + chartWidth, passingY),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(5.dp.toPx(), 4.dp.toPx()),
                            0f
                        )
                    )
                    drawText(
                        textMeasurer = textMeasurer,
                        text = "6.0",
                        topLeft = Offset(0f, passingY - 7.dp.toPx()),
                        style = TextStyle(fontSize = 10.sp, color = labelColor)
                    )

                    val slotWidth = chartWidth / gradedSemesters.size.coerceAtLeast(1)
                    val barWidth = (slotWidth * 0.48f).coerceIn(12.dp.toPx(), 32.dp.toPx())
                    val barCorner = 4.dp.toPx()
                    val linePath = Path()

                    gradedSemesters.forEachIndexed { index, sem ->
                        val gpa = sem.averageGpa.toFloat().coerceIn(0f, 10f)
                        val barHeight = chartHeight * (gpa / 10f)
                        val centerX = leftPad + slotWidth * index + slotWidth / 2f
                        val barLeft = centerX - barWidth / 2f
                        val barTop = topPad + chartHeight - barHeight
                        val barColor = if (gpa >= 6f) primaryColor else errorColor

                        drawRoundRect(
                            color = barColor.copy(alpha = 0.85f),
                            topLeft = Offset(barLeft, barTop),
                            size = Size(barWidth, barHeight),
                            cornerRadius = CornerRadius(barCorner, barCorner)
                        )

                        if (index == 0) {
                            linePath.moveTo(centerX, barTop)
                        } else {
                            linePath.lineTo(centerX, barTop)
                        }

                        val gpaLabel = String.format(Locale.US, "%.1f", sem.averageGpa)
                        drawText(
                            textMeasurer = textMeasurer,
                            text = gpaLabel,
                            topLeft = Offset(
                                centerX - 10.dp.toPx(),
                                (barTop - 14.dp.toPx()).coerceAtLeast(0f)
                            ),
                            style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = labelColor)
                        )
                        drawText(
                            textMeasurer = textMeasurer,
                            text = "S${sem.semester}",
                            topLeft = Offset(centerX - 8.dp.toPx(), topPad + chartHeight + 4.dp.toPx()),
                            style = TextStyle(fontSize = 11.sp, color = labelColor)
                        )
                    }

                    if (gradedSemesters.size >= 2) {
                        drawPath(
                            path = linePath,
                            color = secondaryColor,
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AcademicDistributionCanvasChart(stats: AcademicStats) {
    val semantic = MaterialTheme.semanticColors
    val approvedColor = semantic.syncedGreen
    val failedColor = MaterialTheme.colorScheme.error
    val inProgressColor = semantic.warningAmber
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val total = stats.approvedCount + stats.failedCount + stats.inProgressCount

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(UpigoSpacing.md),
            verticalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
        ) {
            Text(
                text = "Distribución de materias",
                style = MaterialTheme.typography.titleSmall
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.lg)
            ) {
                Canvas(modifier = Modifier.size(112.dp)) {
                    val strokeWidth = 8.dp.toPx()
                    val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                    val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)

                    if (total <= 0) {
                        drawArc(
                            color = trackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth)
                        )
                    } else {
                        var startAngle = -90f
                        val segments = listOf(
                            stats.approvedCount to approvedColor,
                            stats.failedCount to failedColor,
                            stats.inProgressCount to inProgressColor
                        )
                        segments.forEach { (count, color) ->
                            if (count > 0) {
                                val sweep = 360f * (count.toFloat() / total.toFloat())
                                drawArc(
                                    color = color,
                                    startAngle = startAngle,
                                    sweepAngle = sweep,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                                )
                                startAngle += sweep
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(UpigoSpacing.xs)
                ) {
                    LegendRow(color = approvedColor, label = "Aprobadas: ${stats.approvedCount}")
                    LegendRow(color = failedColor, label = "Reprobadas: ${stats.failedCount}")
                    LegendRow(color = inProgressColor, label = "En curso: ${stats.inProgressCount}")
                }
            }
        }
    }
}

@Composable
private fun LegendRow(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(text = label, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun SemesterGroupHeader(stats: SemesterStats) {
    val avgLabel = if (stats.approvedCount + stats.failedCount > 0) {
        String.format(Locale.US, "%.2f", stats.averageGpa)
    } else {
        "En curso"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = UpigoSpacing.sm),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Semestre ${stats.semester} • ${stats.periodLabel}",
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            text = "Prom: $avgLabel",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun AcademicRecordCard(
    record: AcademicRecord,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = MaterialTheme.semanticColors
    val gradeValue = record.grade
    val (gradeBadgeBg, gradeBadgeText, gradeText) = when {
        record.isInProgress || gradeValue == null -> Triple(
            semantic.warningAmberContainer,
            semantic.onWarningAmberContainer,
            "En curso"
        )
        gradeValue >= 6.0 -> Triple(
            semantic.syncedGreenContainer,
            semantic.onSyncedGreenContainer,
            String.format(Locale.US, "%.1f", gradeValue)
        )
        else -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            String.format(Locale.US, "%.1f", gradeValue)
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(UpigoSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
        ) {
            Surface(
                color = gradeBadgeBg,
                shape = MaterialTheme.shapes.small
            ) {
                Text(
                    text = gradeText,
                    style = MaterialTheme.typography.titleSmall,
                    color = gradeBadgeText,
                    modifier = Modifier.padding(horizontal = UpigoSpacing.md, vertical = UpigoSpacing.sm)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(UpigoSpacing.xs)
            ) {
                Text(
                    text = record.subjectName,
                    style = MaterialTheme.typography.titleSmall
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
                ) {
                    record.credits?.let { cr ->
                        Text(
                            text = "${String.format(Locale.US, "%.1f", cr)} créd.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    SyncStatusBadge(status = record.syncStatus)
                }
            }

            IconButton(
                onClick = onEdit,
                modifier = Modifier.defaultMinSize(
                    minWidth = UpigoSpacing.minTouchTarget,
                    minHeight = UpigoSpacing.minTouchTarget
                )
            ) {
                Icon(Icons.Outlined.Edit, contentDescription = "Editar materia")
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.defaultMinSize(
                    minWidth = UpigoSpacing.minTouchTarget,
                    minHeight = UpigoSpacing.minTouchTarget
                )
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Eliminar materia",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AcademicFormBottomSheet(
    formState: AcademicFormState,
    onDismiss: () -> Unit,
    onSubjectChanged: (String) -> Unit,
    onSemesterChanged: (String) -> Unit,
    onPeriodChanged: (String) -> Unit,
    onGradeChanged: (String) -> Unit,
    onCreditsChanged: (String) -> Unit,
    onInProgressChanged: (Boolean) -> Unit,
    onSave: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = UpigoSpacing.xl, vertical = UpigoSpacing.md),
            verticalArrangement = Arrangement.spacedBy(UpigoSpacing.md)
        ) {
            Text(
                text = if (formState.editingId == null) "Nueva materia" else "Editar materia",
                style = MaterialTheme.typography.titleLarge
            )

            OutlinedTextField(
                value = formState.subjectName,
                onValueChange = onSubjectChanged,
                label = { Text("Materia *") },
                isError = formState.subjectError != null,
                supportingText = formState.subjectError?.let { err -> { Text(err) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
            ) {
                OutlinedTextField(
                    value = formState.semesterText,
                    onValueChange = onSemesterChanged,
                    label = { Text("Semestre *") },
                    isError = formState.semesterError != null,
                    supportingText = formState.semesterError?.let { err -> { Text(err) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = formState.periodLabel,
                    onValueChange = onPeriodChanged,
                    label = { Text("Periodo (ej. 2026-1)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Materia en curso", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Desactiva para capturar calificación final (0.0 a 10.0)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = formState.isInProgress,
                    onCheckedChange = onInProgressChanged
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
            ) {
                OutlinedTextField(
                    value = formState.gradeText,
                    onValueChange = onGradeChanged,
                    label = { Text("Calificación (0.0 - 10.0)") },
                    enabled = !formState.isInProgress,
                    isError = formState.gradeError != null,
                    supportingText = formState.gradeError?.let { err -> { Text(err) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = formState.creditsText,
                    onValueChange = onCreditsChanged,
                    label = { Text("Créditos (opcional)") },
                    isError = formState.creditsError != null,
                    supportingText = formState.creditsError?.let { err -> { Text(err) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                ) {
                    Text("Cancelar")
                }
                Button(
                    onClick = onSave,
                    enabled = !formState.isSaving,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                ) {
                    Text("Guardar")
                }
            }
            Spacer(modifier = Modifier.height(UpigoSpacing.md))
        }
    }
}
