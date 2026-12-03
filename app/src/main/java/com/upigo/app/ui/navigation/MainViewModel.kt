package com.upigo.app.ui.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upigo.app.domain.model.AuthSession
import com.upigo.app.domain.model.ThemeMode
import com.upigo.app.domain.repository.AuthRepository
import com.upigo.app.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

sealed interface MainAppState {
    data object Loading : MainAppState
    data class Ready(
        val authSession: AuthSession,
        val themeMode: ThemeMode
    ) : MainAppState
}

@HiltViewModel
class MainViewModel @Inject constructor(
    authRepository: AuthRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    val uiState: StateFlow<MainAppState> = combine(
        authRepository.observeSession(),
        settingsRepository.observeSettings()
    ) { session, settings ->
        MainAppState.Ready(
            authSession = session,
            themeMode = settings.themeMode
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MainAppState.Loading
    )
}
