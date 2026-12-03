package com.upigo.app.ui.screens.settings

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upigo.app.domain.model.AuthSession
import com.upigo.app.domain.model.SyncOutcome
import com.upigo.app.domain.model.SyncSummary
import com.upigo.app.domain.model.ThemeMode
import com.upigo.app.domain.model.UserSettings
import com.upigo.app.domain.repository.AuthRepository
import com.upigo.app.domain.repository.CredentialRepository
import com.upigo.app.domain.repository.SettingsRepository
import com.upigo.app.domain.usecase.validation.ValidateRequiredFieldUseCase
import com.upigo.app.ui.components.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsContent(
    val settings: UserSettings,
    val syncSummary: SyncSummary,
    val authSession: AuthSession,
    val institutionDraft: String,
    val institutionError: String?,
    val isSyncing: Boolean
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val authRepository: AuthRepository,
    private val credentialRepository: CredentialRepository,
    private val validateRequiredField: ValidateRequiredFieldUseCase,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val retryTrigger = MutableStateFlow(0)
    private val institutionDraftState = MutableStateFlow<Pair<String?, String?>>(
        savedStateHandle.get<String?>(KEY_INSTITUTION_DRAFT) to null
    )
    private val isSyncingFlow = MutableStateFlow(false)

    private val _feedbackMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val feedbackMessages: SharedFlow<String> = _feedbackMessages.asSharedFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<UiState<SettingsContent>> = retryTrigger
        .flatMapLatest {
            val baseFlow = combine(
                settingsRepository.observeSettings(),
                settingsRepository.observeSyncSummary(),
                authRepository.observeSession()
            ) { settings, summary, session ->
                Triple(settings, summary, session)
            }
            val draftStateFlow = combine(
                institutionDraftState,
                isSyncingFlow
            ) { (draft, error), syncing ->
                Triple(draft, error, syncing)
            }

            combine(baseFlow, draftStateFlow) { (settings, summary, session), (draft, error, syncing) ->
                UiState.Content(
                    SettingsContent(
                        settings = settings,
                        syncSummary = summary,
                        authSession = session,
                        institutionDraft = draft ?: settings.institutionName,
                        institutionError = error,
                        isSyncing = syncing
                    )
                ) as UiState<SettingsContent>
            }.catch { err ->
                emit(
                    UiState.Error(
                        message = err.message ?: "No se pudieron cargar los ajustes.",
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

    fun retry() {
        retryTrigger.value += 1
    }

    fun onInstitutionDraftChanged(value: String) {
        savedStateHandle[KEY_INSTITUTION_DRAFT] = value
        institutionDraftState.value = value to null
    }

    fun selectIpnInstitution() {
        savedStateHandle[KEY_INSTITUTION_DRAFT] = DEFAULT_IPN_INSTITUTION
        institutionDraftState.value = DEFAULT_IPN_INSTITUTION to null
        saveInstitution()
    }

    fun saveInstitution() {
        val currentDraft = savedStateHandle.get<String?>(KEY_INSTITUTION_DRAFT)
            ?: (uiState.value as? UiState.Content)?.data?.settings?.institutionName
            ?: ""

        val error = validateRequiredField(currentDraft, "La institución").errorOrNull
        if (error != null) {
            institutionDraftState.value = currentDraft to error
            return
        }

        val trimmed = currentDraft.trim()
        viewModelScope.launch {
            settingsRepository.updateInstitutionName(trimmed)
            credentialRepository.observeCredential().firstOrNull()?.let { cred ->
                if (cred.institution != trimmed) {
                    credentialRepository.saveCredential(cred.copy(institution = trimmed))
                }
            }
            savedStateHandle[KEY_INSTITUTION_DRAFT] = trimmed
            institutionDraftState.value = trimmed to null
            _feedbackMessages.tryEmit("Institución actualizada")
        }
    }

    fun selectThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            settingsRepository.updateThemeMode(mode)
        }
    }

    fun selectReminderLeadMinutes(minutes: Int) {
        viewModelScope.launch {
            settingsRepository.updateReminderLeadMinutes(minutes)
            _feedbackMessages.tryEmit("Anticipación de recordatorios: $minutes min")
        }
    }

    fun triggerManualSync() {
        if (isSyncingFlow.value) return
        isSyncingFlow.value = true
        viewModelScope.launch {
            try {
                val message = when (val outcome = settingsRepository.triggerManualSync()) {
                    is SyncOutcome.Success ->
                        "Sincronizado (${outcome.pushedCount} enviados, ${outcome.pulledCount} recibidos)."
                    is SyncOutcome.LocalOnly ->
                        "Modo Local activo (${outcome.pendingCount} cambios locales)."
                    SyncOutcome.Offline ->
                        "Sin conexión. Se sincronizará automáticamente al recuperar red."
                    SyncOutcome.AuthRequired ->
                        "Se requiere sesión en la nube para sincronizar."
                    is SyncOutcome.Failure ->
                        outcome.message
                }
                _feedbackMessages.tryEmit(message)
            } finally {
                isSyncingFlow.value = false
            }
        }
    }

    fun switchDemoStudent(demoId: String) {
        viewModelScope.launch {
            authRepository.loginAsDemoUser(demoId).onSuccess {
                _feedbackMessages.tryEmit("Perfil de prueba activado correctamente")
            }.onFailure { err ->
                _feedbackMessages.tryEmit(err.message ?: "No se pudo cambiar al perfil de prueba")
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            authRepository.signOut()
        }
    }

    companion object {
        const val KEY_INSTITUTION_DRAFT = "settings_institution_draft"
        const val DEFAULT_IPN_INSTITUTION = "IPN - UPIICSA"
        val REMINDER_LEAD_OPTIONS = listOf(15, 30, 60, 120)
    }
}
