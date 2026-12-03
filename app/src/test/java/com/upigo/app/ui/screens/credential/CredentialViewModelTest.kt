package com.upigo.app.ui.screens.credential

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.upigo.app.core.hardware.BarcodeQrGenerator
import com.upigo.app.core.hardware.ImageCompressor
import com.upigo.app.domain.model.StudentCredential
import com.upigo.app.domain.usecase.validation.ValidateBoletaUseCase
import com.upigo.app.domain.usecase.validation.ValidateEmailUseCase
import com.upigo.app.domain.usecase.validation.ValidateRequiredFieldUseCase
import com.upigo.app.testdoubles.FakeCredentialRepository
import com.upigo.app.testdoubles.FakeSettingsRepository
import com.upigo.app.testdoubles.MainDispatcherRule
import com.upigo.app.ui.components.UiState
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CredentialViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun createViewModel(
        credRepo: FakeCredentialRepository = FakeCredentialRepository(),
        settingsRepo: FakeSettingsRepository = FakeSettingsRepository(),
        barcodeQrGenerator: BarcodeQrGenerator = mockk(relaxed = true),
        imageCompressor: ImageCompressor = mockk(relaxed = true),
        savedStateHandle: SavedStateHandle = SavedStateHandle()
    ): CredentialViewModel {
        coEvery { barcodeQrGenerator.generateQrBitmap(any(), any(), any(), any()) } returns Result.failure(
            IllegalStateException("JVM bitmap stub")
        )
        coEvery { barcodeQrGenerator.generateBarcode128Bitmap(any(), any(), any(), any(), any()) } returns Result.failure(
            IllegalStateException("JVM bitmap stub")
        )
        return CredentialViewModel(
            credentialRepository = credRepo,
            settingsRepository = settingsRepo,
            barcodeQrGenerator = barcodeQrGenerator,
            imageCompressor = imageCompressor,
            validateRequiredFieldUseCase = ValidateRequiredFieldUseCase(),
            validateBoletaUseCase = ValidateBoletaUseCase(),
            validateEmailUseCase = ValidateEmailUseCase(),
            savedStateHandle = savedStateHandle
        )
    }

    @Test
    fun `emits Empty when no credential, Error on failure, and Content with flip toggle`() = runTest {
        val repo = FakeCredentialRepository(null)
        val vm = createViewModel(credRepo = repo)

        vm.uiState.test {
            assertTrue(awaitItem() is UiState.Empty)

            repo.failFlow = true
            vm.retry()
            assertTrue(awaitItem() is UiState.Error)

            repo.failFlow = false
            repo.saveCredential(
                StudentCredential(
                    id = "c1",
                    userId = "u1",
                    fullName = "Ana López",
                    boleta = "2023600001",
                    email = "ana@ipn.mx",
                    career = "Ing. Industrial"
                )
            )
            vm.retry()
            val content = awaitItem() as UiState.Content
            assertFalse(content.data.isFlipped)

            vm.toggleFlip()
            val flipped = awaitItem() as UiState.Content
            assertTrue(flipped.data.isFlipped)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `saveEditedCredential validates fields before writing and updates institution`() = runTest {
        val repo = FakeCredentialRepository(
            StudentCredential(
                id = "c1",
                userId = "u1",
                fullName = "Ana López",
                boleta = "2023600001",
                email = "ana@ipn.mx",
                career = "Ing. Industrial"
            )
        )
        val settingsRepo = FakeSettingsRepository()
        val vm = createViewModel(credRepo = repo, settingsRepo = settingsRepo)

        vm.uiState.test {
            awaitItem()
            vm.openEditor()
            vm.onBoletaChanged("123") // invalid IPN boleta
            vm.saveEditedCredential()
            assertNotNull(vm.formState.value.boletaError)
            assertEquals(0, repo.saveCount)

            vm.onBoletaChanged("2023600099")
            vm.onIsIpnChanged(false)
            vm.onInstitutionChanged("IPN - ESCOM")
            vm.saveEditedCredential()

            assertEquals(1, repo.saveCount)
            assertEquals("IPN - ESCOM", settingsRepo.settingsStore.value.institutionName)
            assertFalse(vm.formState.value.isOpen)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `onCameraPhotoCaptured updates photo path and deletes superseded local file`() = runTest {
        val repo = FakeCredentialRepository(
            StudentCredential(
                id = "c1",
                userId = "u1",
                fullName = "Ana López",
                boleta = "2023600001",
                email = "ana@ipn.mx",
                career = "Ing. Industrial",
                avatarLocalPath = "/files/upigo_media/old_avatar.jpg"
            )
        )
        val compressor = mockk<ImageCompressor>(relaxed = true)
        every { compressor.deleteOwnedMediaFile(any()) } returns true
        val vm = createViewModel(credRepo = repo, imageCompressor = compressor)

        vm.uiState.test {
            awaitItem()
            vm.onCameraPhotoCaptured("/files/upigo_media/new_avatar.jpg", CredentialPhotoTarget.AVATAR)
            val updated = awaitItem() as UiState.Content
            assertEquals("/files/upigo_media/new_avatar.jpg", updated.data.credential.avatarLocalPath)
            verify { compressor.deleteOwnedMediaFile("/files/upigo_media/old_avatar.jpg") }
            cancelAndIgnoreRemainingEvents()
        }
    }
}
