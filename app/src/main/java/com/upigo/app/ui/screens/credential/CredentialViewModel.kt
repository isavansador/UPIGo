package com.upigo.app.ui.screens.credential

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upigo.app.core.hardware.BarcodeQrGenerator
import com.upigo.app.core.hardware.ImageCompressor
import com.upigo.app.domain.model.StudentCredential
import com.upigo.app.domain.repository.CredentialRepository
import com.upigo.app.domain.repository.SettingsRepository
import com.upigo.app.domain.usecase.validation.ValidateBoletaUseCase
import com.upigo.app.domain.usecase.validation.ValidateEmailUseCase
import com.upigo.app.domain.usecase.validation.ValidateRequiredFieldUseCase
import com.upigo.app.ui.components.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

enum class CredentialPhotoTarget(val filePrefix: String, val label: String) {
    AVATAR("avatar", "Foto de estudiante"),
    FRONT("cred_front", "Credencial frente"),
    BACK("cred_back", "Credencial reverso")
}

data class CredentialFormState(
    val isOpen: Boolean = false,
    val fullName: String = "",
    val boleta: String = "",
    val curp: String = "",
    val modality: String = DEFAULT_MODALITY,
    val email: String = "",
    val career: String = "",
    val institution: String = DEFAULT_INSTITUTION,
    val isIpnInstitution: Boolean = true,
    val fullNameError: String? = null,
    val boletaError: String? = null,
    val emailError: String? = null,
    val careerError: String? = null,
    val institutionError: String? = null,
    val isSaving: Boolean = false
) {
    companion object {
        const val DEFAULT_INSTITUTION = "IPN - UPIICSA"
        const val DEFAULT_MODALITY = "MODALIDAD ESCOLARIZADA"
        val MODALITY_OPTIONS = listOf(
            "MODALIDAD ESCOLARIZADA",
            "MODALIDAD MIXTA",
            "MODALIDAD NO ESCOLARIZADA"
        )
    }
}

data class CredentialUiData(
    val credential: StudentCredential,
    val qrBitmap: Bitmap? = null,
    val barcodeBitmap: Bitmap? = null,
    val isFlipped: Boolean = false,
    val isProcessingPhoto: Boolean = false
)

@HiltViewModel
class CredentialViewModel @Inject constructor(
    private val credentialRepository: CredentialRepository,
    private val settingsRepository: SettingsRepository,
    private val barcodeQrGenerator: BarcodeQrGenerator,
    private val imageCompressor: ImageCompressor,
    private val validateRequiredFieldUseCase: ValidateRequiredFieldUseCase,
    private val validateBoletaUseCase: ValidateBoletaUseCase,
    private val validateEmailUseCase: ValidateEmailUseCase,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val retryTrigger = MutableStateFlow(0)
    private val isFlippedFlow = savedStateHandle.getStateFlow(KEY_IS_FLIPPED, false)
    private val isProcessingPhotoFlow = MutableStateFlow(false)
    private val generatedCodesFlow = MutableStateFlow<Pair<Bitmap?, Bitmap?>>(null to null)

    private val _formState = MutableStateFlow(
        CredentialFormState(
            isOpen = savedStateHandle.get<Boolean>(KEY_IS_EDITING) ?: false,
            fullName = savedStateHandle.get<String>(KEY_FULL_NAME).orEmpty(),
            boleta = savedStateHandle.get<String>(KEY_BOLETA).orEmpty(),
            curp = savedStateHandle.get<String>(KEY_CURP).orEmpty(),
            modality = savedStateHandle.get<String>(KEY_MODALITY)
                ?: CredentialFormState.DEFAULT_MODALITY,
            email = savedStateHandle.get<String>(KEY_EMAIL).orEmpty(),
            career = savedStateHandle.get<String>(KEY_CAREER).orEmpty(),
            institution = savedStateHandle.get<String>(KEY_INSTITUTION)
                ?: CredentialFormState.DEFAULT_INSTITUTION,
            isIpnInstitution = savedStateHandle.get<Boolean>(KEY_IS_IPN) ?: true
        )
    )
    val formState: StateFlow<CredentialFormState> = _formState.asStateFlow()

    private val _feedbackMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val feedbackMessages: SharedFlow<String> = _feedbackMessages.asSharedFlow()

    private var lastEncodedBoleta: String = ""
    private var barcodeJob: Job? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<UiState<CredentialUiData>> = retryTrigger
        .flatMapLatest {
            combine(
                credentialRepository.observeCredential(),
                isFlippedFlow,
                generatedCodesFlow,
                isProcessingPhotoFlow
            ) { credential, isFlipped, codes, isProcessingPhoto ->
                if (credential == null) {
                    UiState.Empty(
                        title = "Sin credencial configurada",
                        message = "Completa tus datos estudiantiles para generar tu credencial digital y códigos.",
                        ctaLabel = "Configurar credencial",
                        onCta = ::openEditor
                    )
                } else {
                    if (credential.boleta.isNotBlank() && credential.boleta != lastEncodedBoleta) {
                        lastEncodedBoleta = credential.boleta
                        generateBarcodes(credential.boleta)
                    } else if (credential.boleta.isBlank() && lastEncodedBoleta.isNotBlank()) {
                        barcodeJob?.cancel()
                        lastEncodedBoleta = ""
                        generatedCodesFlow.value = null to null
                    }
                    UiState.Content(
                        CredentialUiData(
                            credential = credential,
                            qrBitmap = codes.first,
                            barcodeBitmap = codes.second,
                            isFlipped = isFlipped,
                            isProcessingPhoto = isProcessingPhoto
                        )
                    )
                }
            }.catch { err ->
                emit(
                    UiState.Error(
                        message = err.message ?: "No se pudo cargar la credencial.",
                        onRetry = ::retry
                    )
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = UiState.Loading
        )

    private fun generateBarcodes(boleta: String) {
        barcodeJob?.cancel()
        barcodeJob = viewModelScope.launch {
            val qr = barcodeQrGenerator.generateQrBitmap(boleta).getOrNull()
            val barcode = barcodeQrGenerator.generateBarcode128Bitmap(boleta).getOrNull()
            generatedCodesFlow.value = qr to barcode
        }
    }

    fun retry() {
        retryTrigger.value += 1
    }

    fun toggleFlip() {
        savedStateHandle[KEY_IS_FLIPPED] = !(savedStateHandle.get<Boolean>(KEY_IS_FLIPPED) ?: false)
    }

    fun setFlipped(flipped: Boolean) {
        savedStateHandle[KEY_IS_FLIPPED] = flipped
    }

    fun openEditor() {
        val currentCredential = (uiState.value as? UiState.Content)?.data?.credential
        val fullName = currentCredential?.fullName ?: savedStateHandle.get<String>(KEY_FULL_NAME).orEmpty()
        val boleta = currentCredential?.boleta ?: savedStateHandle.get<String>(KEY_BOLETA).orEmpty()
        val curp = currentCredential?.curp ?: savedStateHandle.get<String>(KEY_CURP).orEmpty()
        val modality = currentCredential?.modality?.takeIf { it.isNotBlank() }
            ?: savedStateHandle.get<String>(KEY_MODALITY)
            ?: CredentialFormState.DEFAULT_MODALITY
        val email = currentCredential?.email ?: savedStateHandle.get<String>(KEY_EMAIL).orEmpty()
        val institution = currentCredential?.institution
            ?.takeIf { it.isNotBlank() }
            ?: savedStateHandle.get<String>(KEY_INSTITUTION)
            ?: CredentialFormState.DEFAULT_INSTITUTION
        val isIpn = institution.contains("IPN", ignoreCase = true) ||
            institution.contains("UPIICSA", ignoreCase = true)
        val career = (currentCredential?.career ?: savedStateHandle.get<String>(KEY_CAREER).orEmpty())
            .ifBlank { if (isIpn) "INGENIERÍA EN INFORMÁTICA" else "" }

        savedStateHandle[KEY_IS_EDITING] = true
        savedStateHandle[KEY_FULL_NAME] = fullName
        savedStateHandle[KEY_BOLETA] = boleta
        savedStateHandle[KEY_CURP] = curp
        savedStateHandle[KEY_MODALITY] = modality
        savedStateHandle[KEY_EMAIL] = email
        savedStateHandle[KEY_CAREER] = career
        savedStateHandle[KEY_INSTITUTION] = institution
        savedStateHandle[KEY_IS_IPN] = isIpn

        _formState.value = CredentialFormState(
            isOpen = true,
            fullName = fullName,
            boleta = boleta,
            curp = curp,
            modality = modality,
            email = email,
            career = career,
            institution = institution,
            isIpnInstitution = isIpn
        )
    }

    fun closeEditor() {
        savedStateHandle[KEY_IS_EDITING] = false
        _formState.update { it.copy(isOpen = false, isSaving = false) }
    }

    fun onFullNameChanged(value: String) {
        savedStateHandle[KEY_FULL_NAME] = value
        _formState.update { it.copy(fullName = value, fullNameError = null) }
    }

    fun onBoletaChanged(value: String) {
        savedStateHandle[KEY_BOLETA] = value
        _formState.update { it.copy(boleta = value, boletaError = null) }
    }

    fun onCurpChanged(value: String) {
        val normalized = value.uppercase().take(18)
        savedStateHandle[KEY_CURP] = normalized
        _formState.update { it.copy(curp = normalized) }
    }

    fun onModalityChanged(value: String) {
        savedStateHandle[KEY_MODALITY] = value
        _formState.update { it.copy(modality = value) }
    }

    fun onEmailChanged(value: String) {
        savedStateHandle[KEY_EMAIL] = value
        _formState.update { it.copy(email = value, emailError = null) }
    }

    fun onCareerChanged(value: String) {
        savedStateHandle[KEY_CAREER] = value
        _formState.update { it.copy(career = value, careerError = null) }
    }

    fun onInstitutionChanged(value: String) {
        savedStateHandle[KEY_INSTITUTION] = value
        _formState.update { it.copy(institution = value, institutionError = null) }
    }

    fun onIsIpnChanged(isIpn: Boolean) {
        savedStateHandle[KEY_IS_IPN] = isIpn
        val nextInstitution = if (isIpn) {
            CredentialFormState.DEFAULT_INSTITUTION
        } else {
            if (_formState.value.institution == CredentialFormState.DEFAULT_INSTITUTION) "" else _formState.value.institution
        }
        savedStateHandle[KEY_INSTITUTION] = nextInstitution
        _formState.update {
            it.copy(
                isIpnInstitution = isIpn,
                institution = nextInstitution,
                institutionError = null,
                boletaError = null
            )
        }
    }

    fun saveEditedCredential() {
        val form = _formState.value
        if (form.isSaving) return

        val fullNameError = validateRequiredFieldUseCase(form.fullName, "El nombre completo").errorOrNull
        val boletaError = validateBoletaUseCase(form.boleta, form.isIpnInstitution).errorOrNull
        val emailError = validateEmailUseCase(form.email).errorOrNull
        val careerError = validateRequiredFieldUseCase(form.career, "La carrera").errorOrNull
        val institutionError = if (form.isIpnInstitution) {
            null
        } else {
            validateRequiredFieldUseCase(form.institution, "La institución").errorOrNull
        }

        if (
            fullNameError != null ||
            boletaError != null ||
            emailError != null ||
            careerError != null ||
            institutionError != null
        ) {
            _formState.update {
                it.copy(
                    fullNameError = fullNameError,
                    boletaError = boletaError,
                    emailError = emailError,
                    careerError = careerError,
                    institutionError = institutionError
                )
            }
            return
        }

        val resolvedInstitution = if (form.isIpnInstitution) {
            form.institution.trim().ifEmpty { CredentialFormState.DEFAULT_INSTITUTION }
        } else {
            form.institution.trim()
        }

        _formState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val existing = credentialRepository.observeCredential().firstOrNull()
            val updated = (existing ?: StudentCredential(
                id = "",
                userId = "",
                fullName = "",
                boleta = "",
                email = "",
                career = ""
            )).copy(
                fullName = form.fullName.trim(),
                boleta = form.boleta.trim(),
                curp = form.curp.trim().uppercase(),
                modality = form.modality.trim().ifEmpty { CredentialFormState.DEFAULT_MODALITY },
                email = form.email.trim().lowercase(),
                career = formatOfficialCareer(form.career, form.isIpnInstitution),
                institution = resolvedInstitution
            )

            credentialRepository.saveCredential(updated).onSuccess {
                settingsRepository.updateInstitutionName(resolvedInstitution)
                savedStateHandle[KEY_IS_EDITING] = false
                _formState.update { it.copy(isOpen = false, isSaving = false) }
                _feedbackMessages.tryEmit("Credencial actualizada correctamente")
            }.onFailure { err ->
                _formState.update { it.copy(isSaving = false) }
                _feedbackMessages.tryEmit(err.message ?: "No se pudo guardar la credencial")
            }
        }
    }

    fun onGalleryImageSelected(uri: Uri, target: CredentialPhotoTarget) {
        if (isProcessingPhotoFlow.value) return
        isProcessingPhotoFlow.value = true
        viewModelScope.launch {
            try {
                val compressedResult = imageCompressor.compressToLocalFile(
                    sourceUri = uri,
                    filePrefix = target.filePrefix
                )
                compressedResult.onSuccess { localPath ->
                    persistCapturedPhoto(localPath, target)
                }.onFailure { err ->
                    _feedbackMessages.tryEmit(
                        err.message ?: "No se pudo comprimir la imagen seleccionada."
                    )
                }
            } finally {
                isProcessingPhotoFlow.value = false
            }
        }
    }

    fun onCameraPhotoCaptured(localPath: String, target: CredentialPhotoTarget) {
        viewModelScope.launch {
            persistCapturedPhoto(localPath, target)
        }
    }

    private suspend fun persistCapturedPhoto(
        localPath: String,
        target: CredentialPhotoTarget
    ) {
        val current = credentialRepository.observeCredential().firstOrNull()
        if (current == null) {
            withContext(Dispatchers.IO) { imageCompressor.deleteOwnedMediaFile(localPath) }
            _feedbackMessages.tryEmit("Configura primero los datos de tu credencial.")
            return
        }

        val oldPath = when (target) {
            CredentialPhotoTarget.AVATAR -> current.avatarLocalPath
            CredentialPhotoTarget.FRONT -> current.credentialFrontLocalPath
            CredentialPhotoTarget.BACK -> current.credentialBackLocalPath
        }

        val result = when (target) {
            CredentialPhotoTarget.AVATAR -> credentialRepository.updatePhotos(
                id = current.id,
                avatarLocalPath = localPath
            )
            CredentialPhotoTarget.FRONT -> credentialRepository.updatePhotos(
                id = current.id,
                frontLocalPath = localPath
            )
            CredentialPhotoTarget.BACK -> credentialRepository.updatePhotos(
                id = current.id,
                backLocalPath = localPath
            )
        }

        result.onSuccess {
            if (!oldPath.isNullOrBlank() && oldPath != localPath) {
                withContext(Dispatchers.IO) {
                    imageCompressor.deleteOwnedMediaFile(oldPath)
                }
            }
            _feedbackMessages.tryEmit("${target.label} guardada localmente")
        }.onFailure { err ->
            withContext(Dispatchers.IO) {
                imageCompressor.deleteOwnedMediaFile(localPath)
            }
            _feedbackMessages.tryEmit(err.message ?: "No se pudo actualizar la foto")
        }
    }

    companion object {
        const val KEY_IS_FLIPPED = "cred_is_flipped"
        const val KEY_IS_EDITING = "cred_is_editing"
        const val KEY_FULL_NAME = "cred_full_name"
        const val KEY_BOLETA = "cred_boleta"
        const val KEY_CURP = "cred_curp"
        const val KEY_MODALITY = "cred_modality"
        const val KEY_EMAIL = "cred_email"
        const val KEY_CAREER = "cred_career"
        const val KEY_INSTITUTION = "cred_institution"
        const val KEY_IS_IPN = "cred_is_ipn"
    }
}
