package com.upigo.app.ui.screens.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhonelinkSetup
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upigo.app.R
import com.upigo.app.domain.model.DemoStudentSpec
import com.upigo.app.domain.model.UpigoDemoStudents
import com.upigo.app.ui.components.InstitutionalCrest
import com.upigo.app.ui.components.InstitutionalHeroBackground
import com.upigo.app.ui.theme.PolytechnicGold
import com.upigo.app.ui.theme.PolytechnicGoldLight
import com.upigo.app.ui.theme.UpigoSpacing
import com.upigo.app.ui.theme.semanticColors

@Composable
fun LoginScreen(
    viewModel: AuthViewModel,
    onNavigateToRegister: () -> Unit,
    onLoginSuccess: () -> Unit = {},
    onReplayIntro: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(bottom = innerPadding.calculateBottomPadding() + UpigoSpacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Curved Institutional Hero Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
            ) {
                InstitutionalHeroBackground(
                    modifier = Modifier.fillMaxWidth(),
                    showCampusArt = true,
                    artAlpha = 0.34f
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(
                                horizontal = UpigoSpacing.xl,
                                vertical = UpigoSpacing.xl
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
                    ) {
                        InstitutionalCrest(
                            modifier = Modifier.size(96.dp),
                            institution = "IPN - UPIICSA",
                            isIpn = true
                        )

                        Surface(
                            color = PolytechnicGold.copy(alpha = 0.18f),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, PolytechnicGoldLight.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = "IPN • UPIICSA",
                                style = MaterialTheme.typography.labelSmall,
                                color = PolytechnicGoldLight,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }

                        Text(
                            text = "UPIGo",
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = "Tu asistente académico IPN — UPIICSA y más instituciones",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.88f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = UpigoSpacing.lg, vertical = UpigoSpacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(UpigoSpacing.md)
            ) {
                if (!state.isCloudConfigured) {
                    LocalModeNoticeCard()
                }

                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ),
                    elevation = CardDefaults.elevatedCardElevation(defaultElevation = 3.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(UpigoSpacing.lg),
                        verticalArrangement = Arrangement.spacedBy(UpigoSpacing.md)
                    ) {
                        Text(
                            text = "Acceso Estudiantil",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        OutlinedTextField(
                            value = state.loginEmail,
                            onValueChange = viewModel::onLoginEmailChanged,
                            label = { Text("Correo electrónico") },
                            leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null) },
                            isError = state.loginEmailError != null,
                            supportingText = state.loginEmailError?.let { error -> { Text(error) } },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = state.loginPassword,
                            onValueChange = viewModel::onLoginPasswordChanged,
                            label = { Text("Contraseña") },
                            leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                            trailingIcon = {
                                IconButton(
                                    onClick = viewModel::togglePasswordVisibility,
                                    modifier = Modifier.defaultMinSize(
                                        minWidth = UpigoSpacing.minTouchTarget,
                                        minHeight = UpigoSpacing.minTouchTarget
                                    )
                                ) {
                                    Icon(
                                        imageVector = if (state.isPasswordVisible) {
                                            Icons.Outlined.VisibilityOff
                                        } else {
                                            Icons.Outlined.Visibility
                                        },
                                        contentDescription = if (state.isPasswordVisible) {
                                            "Ocultar contraseña"
                                        } else {
                                            "Mostrar contraseña"
                                        }
                                    )
                                }
                            },
                            visualTransformation = if (state.isPasswordVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            isError = state.loginPasswordError != null,
                            supportingText = state.loginPasswordError?.let { error -> { Text(error) } },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { viewModel.submitLogin(onLoginSuccess) }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        state.loginSubmitError?.let { error ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = error,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(UpigoSpacing.md)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(UpigoSpacing.xs))

                        Button(
                            onClick = { viewModel.submitLogin(onLoginSuccess) },
                            enabled = !state.isSubmitting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                        ) {
                            if (state.isSubmitting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Text("Iniciar sesión")
                            }
                        }

                        OutlinedButton(
                            onClick = onNavigateToRegister,
                            enabled = !state.isSubmitting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                        ) {
                            Text("Crear cuenta estudiantil")
                        }
                    }
                }

                // Demo Students Quick Access for Academic Showcase
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(UpigoSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
                    ) {
                        Text(
                            text = "Usuarios de Prueba — Demostración UPIICSA",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Entra con un toque usando alumnos precargados (credencial oficial, horario, exámenes, tareas y kardex):",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        UpigoDemoStudents.all.forEach { student ->
                            DemoStudentAccessRow(
                                student = student,
                                enabled = !state.isSubmitting,
                                onSelect = { viewModel.loginAsDemoStudent(student.id, onLoginSuccess) }
                            )
                        }
                    }
                }

                TextButton(
                    onClick = onReplayIntro,
                    modifier = Modifier.defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PlayCircleOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(UpigoSpacing.xs))
                    Text("Ver video introductorio")
                }
            }
        }
    }
}

@Composable
internal fun demoAvatarResId(drawableName: String): Int = when (drawableName) {
    "demo_student_1" -> R.drawable.demo_student_1
    "demo_student_2" -> R.drawable.demo_student_2
    else -> R.drawable.demo_student_3
}

@Composable
private fun DemoStudentAccessRow(
    student: DemoStudentSpec,
    enabled: Boolean,
    onSelect: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(UpigoSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
        ) {
            Image(
                painter = painterResource(id = demoAvatarResId(student.avatarDrawableName)),
                contentDescription = student.shortName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(48.dp)
                    .clip(MaterialTheme.shapes.small)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = student.shortName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${student.boleta} • ${student.career}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${student.semesterSummary} • Prom. ${student.gpaPreview}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            FilledTonalButton(
                onClick = onSelect,
                enabled = enabled,
                contentPadding = PaddingValues(horizontal = UpigoSpacing.md, vertical = 0.dp),
                modifier = Modifier.defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
            ) {
                Text("Entrar")
            }
        }
    }
}

@Composable
internal fun LocalModeNoticeCard(modifier: Modifier = Modifier) {
    val semantic = MaterialTheme.semanticColors
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = semantic.warningAmberContainer,
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier.padding(UpigoSpacing.md),
            horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Outlined.PhonelinkSetup,
                contentDescription = null,
                tint = semantic.onWarningAmberContainer
            )
            Text(
                text = "Modo Local activo — No se detectó google-services.json. Tus datos se guardarán localmente de forma segura.",
                style = MaterialTheme.typography.bodySmall,
                color = semantic.onWarningAmberContainer
            )
        }
    }
}
