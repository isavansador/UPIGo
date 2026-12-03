package com.upigo.app.ui.screens.auth

import androidx.lifecycle.SavedStateHandle
import com.upigo.app.domain.usecase.validation.ValidateBoletaUseCase
import com.upigo.app.domain.usecase.validation.ValidateEmailUseCase
import com.upigo.app.domain.usecase.validation.ValidateRequiredFieldUseCase
import com.upigo.app.testdoubles.FakeAuthRepository
import com.upigo.app.testdoubles.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AuthViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun createViewModel(
        authRepository: FakeAuthRepository = FakeAuthRepository(),
        savedStateHandle: SavedStateHandle = SavedStateHandle()
    ): AuthViewModel = AuthViewModel(
        authRepository = authRepository,
        validateEmailUseCase = ValidateEmailUseCase(),
        validateBoletaUseCase = ValidateBoletaUseCase(),
        validateRequiredFieldUseCase = ValidateRequiredFieldUseCase(),
        savedStateHandle = savedStateHandle
    )

    @Test
    fun `savedStateHandle restores login and register drafts across recreation`() {
        val handle = SavedStateHandle(
            mapOf(
                AuthViewModel.KEY_LOGIN_EMAIL to "ana@ipn.mx",
                AuthViewModel.KEY_REG_FULL_NAME to "Ana López",
                AuthViewModel.KEY_REG_BOLETA to "2023600001",
                AuthViewModel.KEY_REG_IS_IPN to true
            )
        )
        val vm = createViewModel(savedStateHandle = handle)
        assertEquals("ana@ipn.mx", vm.uiState.value.loginEmail)
        assertEquals("Ana López", vm.uiState.value.fullName)
        assertEquals("2023600001", vm.uiState.value.boleta)
        assertTrue(vm.uiState.value.isIpnInstitution)
    }

    @Test
    fun `submitLogin blocks invalid email and blank password`() = runTest {
        val repo = FakeAuthRepository()
        val vm = createViewModel(authRepository = repo)

        vm.onLoginEmailChanged("correo-invalido")
        vm.onLoginPasswordChanged("")
        vm.submitLogin()

        assertNotNull(vm.uiState.value.loginEmailError)
        assertNotNull(vm.uiState.value.loginPasswordError)
        assertEquals(0, repo.loginCount)

        vm.onLoginEmailChanged("ana@ipn.mx")
        vm.onLoginPasswordChanged("secret1")
        var succeeded = false
        vm.submitLogin { succeeded = true }

        assertTrue(succeeded)
        assertEquals(1, repo.loginCount)
        assertNull(vm.uiState.value.loginEmailError)
    }

    @Test
    fun `submitRegister enforces 10-digit IPN boleta vs custom matricula and min 6 char password`() =
        runTest {
            val repo = FakeAuthRepository()
            val vm = createViewModel(authRepository = repo)

            vm.onFullNameChanged("Carlos Ruiz")
            vm.onBoletaChanged("12345") // invalid IPN boleta
            vm.onRegisterEmailChanged("carlos@ipn.mx")
            vm.onCareerChanged("Ing. en Informática")
            vm.onRegisterPasswordChanged("12345") // too short
            vm.submitRegister()

            assertNotNull(vm.uiState.value.boletaError)
            assertNotNull(vm.uiState.value.registerPasswordError)
            assertEquals(0, repo.registerCount)

            // Switch to non-IPN institution with custom matricula
            vm.onIsIpnInstitutionChanged(false)
            vm.onInstitutionChanged("UNAM - FI")
            vm.onBoletaChanged("MAT-2026")
            vm.onRegisterPasswordChanged("secret123")
            var registered = false
            vm.submitRegister { registered = true }

            assertTrue(registered)
            assertEquals(1, repo.registerCount)
        }

    @Test
    fun `loginAsDemoStudent activates demo session via repository`() = runTest {
        val repo = FakeAuthRepository()
        val vm = createViewModel(authRepository = repo)

        var entered = false
        vm.loginAsDemoStudent("demo_informatica") { entered = true }

        assertTrue(entered)
        assertEquals(1, repo.demoLoginCount)
        assertEquals("demo_informatica", repo.lastDemoUserId)
    }
}
