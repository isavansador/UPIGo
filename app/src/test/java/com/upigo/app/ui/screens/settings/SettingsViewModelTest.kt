package com.upigo.app.ui.screens.settings

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.upigo.app.domain.model.StudentCredential
import com.upigo.app.domain.model.SyncOutcome
import com.upigo.app.domain.model.ThemeMode
import com.upigo.app.domain.usecase.validation.ValidateRequiredFieldUseCase
import com.upigo.app.testdoubles.FakeAuthRepository
import com.upigo.app.testdoubles.FakeCredentialRepository
import com.upigo.app.testdoubles.FakeSettingsRepository
import com.upigo.app.testdoubles.MainDispatcherRule
import com.upigo.app.ui.components.UiState
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SettingsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `updates theme, lead minutes, institution synced to credential, manual sync, and signOut`() =
        runTest {
            val settingsRepo = FakeSettingsRepository()
            val authRepo = FakeAuthRepository()
            val credRepo = FakeCredentialRepository(
                StudentCredential(
                    id = "c1",
                    userId = "u1",
                    fullName = "Ana",
                    boleta = "2023600001",
                    email = "ana@ipn.mx",
                    career = "Ing. Industrial"
                )
            )
            val handle = SavedStateHandle(
                mapOf(SettingsViewModel.KEY_INSTITUTION_DRAFT to "IPN - ESIME")
            )
            val vm = SettingsViewModel(
                settingsRepository = settingsRepo,
                authRepository = authRepo,
                credentialRepository = credRepo,
                validateRequiredField = ValidateRequiredFieldUseCase(),
                savedStateHandle = handle
            )

            vm.uiState.test {
                val initial = awaitItem() as UiState.Content
                assertEquals("IPN - ESIME", initial.data.institutionDraft)

                // Blank institution rejected
                vm.onInstitutionDraftChanged("   ")
                val invalidState = awaitItem() as UiState.Content
                assertEquals("   ", invalidState.data.institutionDraft)
                vm.saveInstitution()
                val errState = awaitItem() as UiState.Content
                assertNotNull(errState.data.institutionError)

                // Valid institution updates both settings and credential
                vm.onInstitutionDraftChanged("IPN - UPIITA")
                awaitItem()
                vm.saveInstitution()
                val updatedInst = awaitItem() as UiState.Content
                assertEquals("IPN - UPIITA", updatedInst.data.settings.institutionName)
                assertEquals(1, credRepo.saveCount)

                // Theme & reminder lead time
                vm.selectThemeMode(ThemeMode.DARK)
                val darkState = awaitItem() as UiState.Content
                assertEquals(ThemeMode.DARK, darkState.data.settings.themeMode)

                vm.selectReminderLeadMinutes(30)
                val leadState = awaitItem() as UiState.Content
                assertEquals(30, leadState.data.settings.reminderLeadMinutes)

                cancelAndIgnoreRemainingEvents()
            }

            settingsRepo.nextSyncOutcome = SyncOutcome.Offline
            vm.feedbackMessages.test {
                vm.triggerManualSync()
                assertTrue(awaitItem().contains("Sin conexión"))
                cancelAndIgnoreRemainingEvents()
            }

            vm.signOut()
            assertEquals(1, authRepo.signOutCount)
        }
}
