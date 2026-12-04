package com.upigo.app.ui.screens.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upigo.app.core.notifications.ReminderTimeCalculator
import com.upigo.app.domain.model.ClassSchedule
import com.upigo.app.domain.model.Exam
import com.upigo.app.domain.model.StudyTask
import com.upigo.app.domain.model.TaskPriority
import com.upigo.app.ui.components.AnimatedGpaRingGauge
import com.upigo.app.ui.components.InstitutionalCrest
import com.upigo.app.ui.components.InstitutionalHeroBackground
import com.upigo.app.ui.components.StateScaffold
import com.upigo.app.ui.theme.PolytechnicGoldLight
import com.upigo.app.ui.theme.UpigoSpacing
import com.upigo.app.ui.theme.UpiicsaEmeraldLight
import com.upigo.app.ui.theme.semanticColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onNavigateToCredential: () -> Unit,
    onNavigateToSchedule: () -> Unit,
    onNavigateToAgenda: () -> Unit,
    onNavigateToAcademic: () -> Unit,
    onNavigateToSchoolCalendar: () -> Unit = {}
) {
    val header by viewModel.headerState.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.feedbackMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
                    ) {
                        InstitutionalCrest(
                            modifier = Modifier.size(40.dp),
                            institution = header.institution,
                            isIpn = header.institution.contains("IPN", ignoreCase = true) ||
                                header.institution.contains("UPIICSA", ignoreCase = true)
                        )
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text(
                                text = if (header.studentName.isNotBlank()) {
                                    "Hola, ${header.studentName.substringBefore(' ')}"
                                } else {
                                    "Inicio UPIGo"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = header.institution,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    FilledTonalButton(
                        onClick = onNavigateToCredential,
                        contentPadding = PaddingValues(horizontal = UpigoSpacing.md, vertical = 0.dp),
                        modifier = Modifier
                            .padding(end = UpigoSpacing.sm)
                            .defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Badge,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(UpigoSpacing.xs))
                        Text("Credencial")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(UpigoSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(UpigoSpacing.md)
        ) {
            item(key = "school_calendar_card") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onNavigateToSchoolCalendar),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(UpigoSpacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.md)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(MaterialTheme.shapes.small)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Calendario Escolar IPN 2026–2027",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Modalidad Escolarizada • Consulta fechas oficiales",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = "Abrir calendario",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            item(key = "dashboard_state_body") {
                StateScaffold(
                    state = uiState,
                    emptyIcon = Icons.Outlined.School,
                    onEmptyCtaOverride = onNavigateToSchedule,
                    onErrorRetryOverride = viewModel::retry
                ) { summary ->
                    DashboardSummaryContent(
                        summary = summary,
                        onNavigateToSchedule = onNavigateToSchedule,
                        onNavigateToAgenda = onNavigateToAgenda,
                        onNavigateToAcademic = onNavigateToAcademic
                    )
                }
            }
        }
    }
}

@Composable
private fun DashboardSummaryContent(
    summary: DashboardSummary,
    onNavigateToSchedule: () -> Unit,
    onNavigateToAgenda: () -> Unit,
    onNavigateToAcademic: () -> Unit
) {
    val dateFormatter = remember {
        DateTimeFormatter.ofPattern("dd MMM", Locale("es", "MX"))
    }

    Column(verticalArrangement = Arrangement.spacedBy(UpigoSpacing.lg)) {
        // Promedio General Hero KPI Card
        ElevatedCard(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onNavigateToAcademic),
            shape = MaterialTheme.shapes.large,
            elevation = CardDefaults.elevatedCardElevation(defaultElevation = 4.dp)
        ) {
            InstitutionalHeroBackground(
                modifier = Modifier.fillMaxWidth(),
                showCampusArt = true,
                artAlpha = 0.24f
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(UpigoSpacing.lg),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
                    ) {
                        Text(
                            text = "RESUMEN ACADÉMICO",
                            style = MaterialTheme.typography.labelSmall,
                            color = PolytechnicGoldLight,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Promedio General",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = UpiicsaEmeraldLight.copy(alpha = 0.22f),
                                shape = CircleShape,
                                border = BorderStroke(1.dp, UpiicsaEmeraldLight.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = "${summary.academicStats.approvedCount} aprobadas",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                color = Color.White.copy(alpha = 0.14f),
                                shape = CircleShape,
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f))
                            ) {
                                Text(
                                    text = "${summary.academicStats.inProgressCount} en curso",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(UpigoSpacing.md))

                    AnimatedGpaRingGauge(
                        gpa = summary.academicStats.overallGpa,
                        hasCompletedSubjects = summary.academicStats.completedCount > 0
                    )
                }
            }
        }

        // Clases de hoy
        SectionHeader(
            title = "Próximas clases de hoy",
            actionLabel = "Ver horario",
            onAction = onNavigateToSchedule
        )
        if (summary.todayClasses.isEmpty()) {
            EmptySectionHint(
                icon = Icons.Outlined.CalendarToday,
                text = "Sin clases registradas para hoy."
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)) {
                summary.todayClasses.forEach { item ->
                    DashboardClassCard(item = item, onClick = onNavigateToSchedule)
                }
            }
        }

        // Próximos exámenes
        SectionHeader(
            title = "Exámenes cercanos",
            actionLabel = "Ver agenda",
            onAction = onNavigateToAgenda
        )
        if (summary.upcomingExams.isEmpty()) {
            EmptySectionHint(
                icon = Icons.Outlined.Event,
                text = "No tienes exámenes próximos programados."
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)) {
                summary.upcomingExams.forEach { exam ->
                    DashboardExamCard(
                        exam = exam,
                        dateFormatter = dateFormatter,
                        onClick = onNavigateToAgenda
                    )
                }
            }
        }

        // Tareas pendientes urgentes
        SectionHeader(
            title = "Tareas pendientes urgentes",
            actionLabel = "Ir a tareas",
            onAction = onNavigateToAgenda
        )
        if (summary.urgentTasks.isEmpty()) {
            EmptySectionHint(
                icon = Icons.AutoMirrored.Outlined.Assignment,
                text = "Estás al día con tus entregas."
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)) {
                summary.urgentTasks.forEach { task ->
                    DashboardTaskCard(
                        task = task,
                        dateFormatter = dateFormatter,
                        onClick = onNavigateToAgenda
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        TextButton(
            onClick = onAction,
            modifier = Modifier.defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
        ) {
            Text(actionLabel)
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun EmptySectionHint(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier.padding(UpigoSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DashboardClassCard(
    item: ClassSchedule,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(UpigoSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.md)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(Color(item.colorHex).copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(Color(item.colorHex))
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.subjectName,
                    style = MaterialTheme.typography.titleSmall
                )
                val timeText = "${ReminderTimeCalculator.formatMinutesAsTime(item.startMinutes)} - " +
                    ReminderTimeCalculator.formatMinutesAsTime(item.endMinutes)
                val location = listOf(item.classroom, item.building)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                Text(
                    text = if (location.isNotBlank()) "$timeText • $location" else timeText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DashboardExamCard(
    exam: Exam,
    dateFormatter: DateTimeFormatter,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(UpigoSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.md)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Event,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = exam.subjectName,
                    style = MaterialTheme.typography.titleSmall
                )
                val dateLabel = LocalDate.ofEpochDay(exam.examDateEpochDay).format(dateFormatter)
                val timeLabel = ReminderTimeCalculator.formatMinutesAsTime(exam.examTimeMinutes)
                val classroomLabel = if (exam.classroom.isNotBlank()) " • Salón ${exam.classroom}" else ""
                Text(
                    text = "$dateLabel • $timeLabel hrs$classroomLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DashboardTaskCard(
    task: StudyTask,
    dateFormatter: DateTimeFormatter,
    onClick: () -> Unit
) {
    val semantic = MaterialTheme.semanticColors
    val (priorityLabel, priorityBg, priorityText) = when (task.priority) {
        TaskPriority.HIGH -> Triple(
            "Alta",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer
        )
        TaskPriority.MEDIUM -> Triple(
            "Media",
            semantic.warningAmberContainer,
            semantic.onWarningAmberContainer
        )
        TaskPriority.LOW -> Triple(
            "Baja",
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(UpigoSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.md)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(priorityBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Assignment,
                    contentDescription = null,
                    tint = priorityText,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(UpigoSpacing.xs)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
                ) {
                    Surface(
                        color = priorityBg,
                        shape = MaterialTheme.shapes.extraSmall
                    ) {
                        Text(
                            text = priorityLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = priorityText,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                val dateLabel = LocalDate.ofEpochDay(task.dueDateEpochDay).format(dateFormatter)
                Text(
                    text = "${task.subjectName} • Entrega $dateLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
