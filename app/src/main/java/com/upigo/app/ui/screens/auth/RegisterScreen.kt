package com.upigo.app.ui.screens.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.upigo.app.ui.components.InstitutionalCrest
import com.upigo.app.ui.components.InstitutionalHeroBackground
import com.upigo.app.ui.theme.PolytechnicGoldLight
import com.upigo.app.ui.theme.UpigoSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(
    viewModel: AuthViewModel,
    onNavigateBack: () -> Unit,
    onRegisterSuccess: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Registro Estudiantil") },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.defaultMinSize(
                            minWidth = UpigoSpacing.minTouchTarget,
                            minHeight = UpigoSpacing.minTouchTarget
                        )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Volver a iniciar sesión"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = UpigoSpacing.xl, vertical = UpigoSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(UpigoSpacing.md)
        ) {
            if (!state.isCloudConfigured) {
                LocalModeNoticeCard()
            }

            InstitutionalHeroBackground(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large),
                showCampusArt = false
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(UpigoSpacing.md),
                    horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.md),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    InstitutionalCrest(
                        modifier = Modifier.size(56.dp),
                        institution = state.institution.ifBlank { "IPN - UPIICSA" },
                        isIpn = state.isIpnInstitution
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.isIpnInstitution) {
                                "Identidad Politécnica"
                            } else {
                                "Identidad Escolar Personalizada"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = PolytechnicGoldLight,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = state.institution.ifBlank { "IPN - UPIICSA" },
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = state.career.ifBlank { "Tu credencial digital se creará al registrarte" },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.84f)
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = UpigoSpacing.md, vertical = UpigoSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Pertenezco al IPN",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = if (state.isIpnInstitution) {
                                "Validará boleta de 10 dígitos (IPN - UPIICSA)"
                            } else {
                                "Matrícula alfanumérica (6 a 15 caracteres)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = state.isIpnInstitution,
                        onCheckedChange = viewModel::onIsIpnInstitutionChanged
                    )
                }
            }

            OutlinedTextField(
                value = state.fullName,
                onValueChange = viewModel::onFullNameChanged,
                label = { Text("Nombre completo") },
                leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                isError = state.fullNameError != null,
                supportingText = state.fullNameError?.let { err -> { Text(err) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = state.boleta,
                onValueChange = viewModel::onBoletaChanged,
                label = {
                    Text(if (state.isIpnInstitution) "Boleta IPN (10 dígitos)" else "Matrícula escolar")
                },
                leadingIcon = { Icon(Icons.Outlined.Badge, contentDescription = null) },
                isError = state.boletaError != null,
                supportingText = state.boletaError?.let { err -> { Text(err) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (state.isIpnInstitution) KeyboardType.Number else KeyboardType.Text,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = state.career,
                onValueChange = viewModel::onCareerChanged,
                label = { Text("Carrera o programa académico") },
                leadingIcon = { Icon(Icons.Outlined.WorkOutline, contentDescription = null) },
                isError = state.careerError != null,
                supportingText = state.careerError?.let { err -> { Text(err) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = state.institution,
                onValueChange = viewModel::onInstitutionChanged,
                label = { Text("Institución educativa") },
                leadingIcon = { Icon(Icons.Outlined.School, contentDescription = null) },
                enabled = !state.isIpnInstitution,
                isError = state.institutionError != null,
                supportingText = state.institutionError?.let { err -> { Text(err) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = state.registerEmail,
                onValueChange = viewModel::onRegisterEmailChanged,
                label = { Text("Correo electrónico") },
                leadingIcon = { Icon(Icons.Outlined.Email, contentDescription = null) },
                isError = state.registerEmailError != null,
                supportingText = state.registerEmailError?.let { err -> { Text(err) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = state.registerPassword,
                onValueChange = viewModel::onRegisterPasswordChanged,
                label = { Text("Contraseña (mín. 6 caracteres)") },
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
                            contentDescription = "Alternar visibilidad de contraseña"
                        )
                    }
                },
                visualTransformation = if (state.isPasswordVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                isError = state.registerPasswordError != null,
                supportingText = state.registerPasswordError?.let { err -> { Text(err) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = { viewModel.submitRegister(onRegisterSuccess) }
                ),
                modifier = Modifier.fillMaxWidth()
            )

            state.registerSubmitError?.let { error ->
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
                onClick = { viewModel.submitRegister(onRegisterSuccess) },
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
                    Text("Registrarme y entrar")
                }
            }

            OutlinedButton(
                onClick = onNavigateBack,
                enabled = !state.isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = UpigoSpacing.minTouchTarget)
            ) {
                Text("Ya tengo cuenta")
            }
        }
    }
}
