package com.upigo.app.ui.screens.auth

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upigo.app.domain.repository.AuthRepository
import com.upigo.app.domain.usecase.validation.ValidateBoletaUseCase
import com.upigo.app.domain.usecase.validation.ValidateEmailUseCase
import com.upigo.app.domain.usecase.validation.ValidateRequiredFieldUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AuthUiState(
    val isCloudConfigured: Boolean = false,
    val isSubmitting: Boolean = false,
    val isPasswordVisible: Boolean = false,
    // Login
    val loginEmail: String = "",
    val loginPassword: String = "",
    val loginEmailError: String? = null,
    val loginPasswordError: String? = null,
    val loginSubmitError: String? = null,
    // Register
    val fullName: String = "",
    val boleta: String = "",
    val registerEmail: String = "",
    val career: String = "",
    val institution: String = DEFAULT_IPN_INSTITUTION,
    val isIpnInstitution: Boolean = true,
    val registerPassword: String = "",
    val fullNameError: String? = null,
    val boletaError: String? = null,
    val registerEmailError: String? = null,
    val careerError: String? = null,
    val institutionError: String? = null,
    val registerPasswordError: String? = null,
    val registerSubmitError: String? = null
) {
    companion object {
        const val DEFAULT_IPN_INSTITUTION = "IPN - UPIICSA"
    }
}

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val validateEmailUseCase: ValidateEmailUseCase,
    private val validateBoletaUseCase: ValidateBoletaUseCase,
    private val validateRequiredFieldUseCase: ValidateRequiredFieldUseCase,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AuthUiState(
            isCloudConfigured = authRepository.isCloudConfigured,
            loginEmail = savedStateHandle.get<String>(KEY_LOGIN_EMAIL).orEmpty(),
            loginPassword = savedStateHandle.get<String>(KEY_LOGIN_PASSWORD).orEmpty(),
            fullName = savedStateHandle.get<String>(KEY_REG_FULL_NAME).orEmpty(),
            boleta = savedStateHandle.get<String>(KEY_REG_BOLETA).orEmpty(),
            registerEmail = savedStateHandle.get<String>(KEY_REG_EMAIL).orEmpty(),
            career = savedStateHandle.get<String>(KEY_REG_CAREER).orEmpty(),
            institution = savedStateHandle.get<String>(KEY_REG_INSTITUTION)
                ?: AuthUiState.DEFAULT_IPN_INSTITUTION,
            isIpnInstitution = savedStateHandle.get<Boolean>(KEY_REG_IS_IPN) ?: true,
            registerPassword = savedStateHandle.get<String>(KEY_REG_PASSWORD).orEmpty()
        )
    )
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun togglePasswordVisibility() {
        _uiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    fun onLoginEmailChanged(value: String) {
        savedStateHandle[KEY_LOGIN_EMAIL] = value
        _uiState.update {
            it.copy(
                loginEmail = value,
                loginEmailError = null,
                loginSubmitError = null
            )
        }
    }

    fun onLoginPasswordChanged(value: String) {
        savedStateHandle[KEY_LOGIN_PASSWORD] = value
        _uiState.update {
            it.copy(
                loginPassword = value,
                loginPasswordError = null,
                loginSubmitError = null
            )
        }
    }

    fun onFullNameChanged(value: String) {
        savedStateHandle[KEY_REG_FULL_NAME] = value
        _uiState.update {
            it.copy(
                fullName = value,
                fullNameError = null,
                registerSubmitError = null
            )
        }
    }

    fun onBoletaChanged(value: String) {
        savedStateHandle[KEY_REG_BOLETA] = value
        _uiState.update {
            it.copy(
                boleta = value,
                boletaError = null,
                registerSubmitError = null
            )
        }
    }

    fun onRegisterEmailChanged(value: String) {
        savedStateHandle[KEY_REG_EMAIL] = value
        _uiState.update {
            it.copy(
                registerEmail = value,
                registerEmailError = null,
                registerSubmitError = null
            )
        }
    }

    fun onCareerChanged(value: String) {
        savedStateHandle[KEY_REG_CAREER] = value
        _uiState.update {
            it.copy(
                career = value,
                careerError = null,
                registerSubmitError = null
            )
        }
    }

    fun onInstitutionChanged(value: String) {
        savedStateHandle[KEY_REG_INSTITUTION] = value
        _uiState.update {
            it.copy(
                institution = value,
                institutionError = null,
                registerSubmitError = null
            )
        }
    }

    fun onIsIpnInstitutionChanged(isIpn: Boolean) {
        savedStateHandle[KEY_REG_IS_IPN] = isIpn
        val updatedInstitution = if (isIpn) {
            AuthUiState.DEFAULT_IPN_INSTITUTION
        } else {
            if (_uiState.value.institution == AuthUiState.DEFAULT_IPN_INSTITUTION) "" else _uiState.value.institution
        }
        savedStateHandle[KEY_REG_INSTITUTION] = updatedInstitution
        _uiState.update {
            it.copy(
                isIpnInstitution = isIpn,
                institution = updatedInstitution,
                institutionError = null,
                boletaError = null,
                registerSubmitError = null
            )
        }
    }

    fun onRegisterPasswordChanged(value: String) {
        savedStateHandle[KEY_REG_PASSWORD] = value
        _uiState.update {
            it.copy(
                registerPassword = value,
                registerPasswordError = null,
                registerSubmitError = null
            )
        }
    }

    fun submitLogin(onSuccess: () -> Unit = {}) {
        val current = _uiState.value
        if (current.isSubmitting) return

        val emailError = validateEmailUseCase(current.loginEmail).errorOrNull
        val passwordError = validateRequiredFieldUseCase(current.loginPassword, "La contraseña").errorOrNull

        if (emailError != null || passwordError != null) {
            _uiState.update {
                it.copy(
                    loginEmailError = emailError,
                    loginPasswordError = passwordError,
                    loginSubmitError = null
                )
            }
            return
        }

        _uiState.update { it.copy(isSubmitting = true, loginSubmitError = null) }
        viewModelScope.launch {
            val result = authRepository.login(
                email = current.loginEmail.trim(),
                password = current.loginPassword
            )
            result.onSuccess {
                savedStateHandle[KEY_LOGIN_PASSWORD] = ""
                _uiState.update { it.copy(isSubmitting = false, loginPassword = "", loginSubmitError = null) }
                onSuccess()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        loginSubmitError = err.message ?: "No se pudo iniciar sesión"
                    )
                }
            }
        }
    }

    fun submitRegister(onSuccess: () -> Unit = {}) {
        val current = _uiState.value
        if (current.isSubmitting) return

        val fullNameError = validateRequiredFieldUseCase(current.fullName, "El nombre completo").errorOrNull
        val boletaError = validateBoletaUseCase(current.boleta, current.isIpnInstitution).errorOrNull
        val emailError = validateEmailUseCase(current.registerEmail).errorOrNull
        val careerError = validateRequiredFieldUseCase(current.career, "La carrera").errorOrNull
        val institutionError = if (current.isIpnInstitution) {
            null
        } else {
            validateRequiredFieldUseCase(current.institution, "La institución").errorOrNull
        }
        val passwordError = if (current.registerPassword.isBlank() || current.registerPassword.length < 6) {
            "La contraseña debe tener al menos 6 caracteres"
        } else {
            null
        }

        if (
            fullNameError != null ||
            boletaError != null ||
            emailError != null ||
            careerError != null ||
            institutionError != null ||
            passwordError != null
        ) {
            _uiState.update {
                it.copy(
                    fullNameError = fullNameError,
                    boletaError = boletaError,
                    registerEmailError = emailError,
                    careerError = careerError,
                    institutionError = institutionError,
                    registerPasswordError = passwordError,
                    registerSubmitError = null
                )
            }
            return
        }

        val resolvedInstitution = if (current.isIpnInstitution) {
            current.institution.trim().ifEmpty { AuthUiState.DEFAULT_IPN_INSTITUTION }
        } else {
            current.institution.trim()
        }

        _uiState.update { it.copy(isSubmitting = true, registerSubmitError = null) }
        viewModelScope.launch {
            val result = authRepository.register(
                fullName = current.fullName.trim(),
                boleta = current.boleta.trim(),
                email = current.registerEmail.trim(),
                password = current.registerPassword,
                career = normalizeRegistrationCareer(current.career, current.isIpnInstitution),
                institution = resolvedInstitution
            )
            result.onSuccess {
                savedStateHandle[KEY_REG_PASSWORD] = ""
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        registerPassword = "",
                        registerSubmitError = null
                    )
                }
                onSuccess()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        registerSubmitError = err.message ?: "No se pudo completar el registro"
                    )
                }
            }
        }
    }

    fun loginAsDemoStudent(demoId: String, onSuccess: () -> Unit = {}) {
        val current = _uiState.value
        if (current.isSubmitting) return

        _uiState.update { it.copy(isSubmitting = true, loginSubmitError = null) }
        viewModelScope.launch {
            val result = authRepository.loginAsDemoUser(demoId)
            result.onSuccess {
                _uiState.update { it.copy(isSubmitting = false, loginSubmitError = null) }
                onSuccess()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        loginSubmitError = err.message ?: "No se pudo iniciar la sesión de prueba"
                    )
                }
            }
        }
    }

    private fun normalizeRegistrationCareer(rawCareer: String, isIpn: Boolean): String {
        val trimmed = rawCareer.trim()
        if (!isIpn) return trimmed
        return when (trimmed.uppercase()) {
            "INGENIERIA EN INFORMATICA", "ING. EN INFORMATICA", "INGENIERÍA EN INFORMATICA" ->
                "INGENIERÍA EN INFORMÁTICA"
            "LICENCIATURA EN CIENCIAS DE LA INFORMATICA" ->
                "LICENCIATURA EN CIENCIAS DE LA INFORMÁTICA"
            "INGENIERIA INDUSTRIAL" ->
                "INGENIERÍA INDUSTRIAL"
            else -> trimmed
        }
    }

    companion object {
        const val KEY_LOGIN_EMAIL = "auth_login_email"
        const val KEY_LOGIN_PASSWORD = "auth_login_password"
        const val KEY_REG_FULL_NAME = "auth_reg_full_name"
        const val KEY_REG_BOLETA = "auth_reg_boleta"
        const val KEY_REG_EMAIL = "auth_reg_email"
        const val KEY_REG_CAREER = "auth_reg_career"
        const val KEY_REG_INSTITUTION = "auth_reg_institution"
        const val KEY_REG_IS_IPN = "auth_reg_is_ipn"
        const val KEY_REG_PASSWORD = "auth_reg_password"
    }
}
