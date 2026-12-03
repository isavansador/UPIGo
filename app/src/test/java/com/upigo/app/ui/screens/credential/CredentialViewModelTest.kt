package com.upigo.app.ui.screens.credential

import android.graphics.Bitmap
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
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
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

    @Test
    fun `savedStateHandle restores form draft and flip state across recreation`() = runTest {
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
        val handle = SavedStateHandle(
            mapOf(
                CredentialViewModel.KEY_IS_FLIPPED to true,
                CredentialViewModel.KEY_IS_EDITING to true,
                CredentialViewModel.KEY_FULL_NAME to "Ana María López",
                CredentialViewModel.KEY_BOLETA to "2024600123",
                CredentialViewModel.KEY_EMAIL to "ana.maria@ipn.mx",
                CredentialViewModel.KEY_CAREER to "Ing. en Informática",
                CredentialViewModel.KEY_INSTITUTION to "UNAM - FI",
                CredentialViewModel.KEY_IS_IPN to false
            )
        )
        val vm = createViewModel(credRepo = repo, savedStateHandle = handle)

        assertTrue(vm.formState.value.isOpen)
        assertEquals("Ana María López", vm.formState.value.fullName)
        assertEquals("2024600123", vm.formState.value.boleta)
        assertEquals("ana.maria@ipn.mx", vm.formState.value.email)
        assertEquals("Ing. en Informática", vm.formState.value.career)
        assertEquals("UNAM - FI", vm.formState.value.institution)
        assertFalse(vm.formState.value.isIpnInstitution)

        vm.uiState.test {
            val content = awaitItem() as UiState.Content
            assertTrue(content.data.isFlipped)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `rapid boleta updates cancel prior barcodeJob so superseded generation does not overwrite newer codes`() =
        runTest {
            val initial = StudentCredential(
                id = "c1",
                userId = "u1",
                fullName = "Ana López",
                boleta = "2023600001",
                email = "ana@ipn.mx",
                career = "Ing. Industrial"
            )
            val repo = FakeCredentialRepository(initial)
            val generator = mockk<BarcodeQrGenerator>()
            val firstQrGate = CompletableDeferred<Result<Bitmap>>()
            val mockQr1 = mockk<Bitmap>(relaxed = true)
            val mockQr2 = mockk<Bitmap>(relaxed = true)
            val mockBar2 = mockk<Bitmap>(relaxed = true)

            coEvery { generator.generateQrBitmap("2023600001", any(), any(), any()) } coAnswers {
                firstQrGate.await()
            }
            coEvery { generator.generateQrBitmap("2023600002", any(), any(), any()) } returns Result.success(mockQr2)
            coEvery {
                generator.generateBarcode128Bitmap("2023600002", any(), any(), any(), any())
            } returns Result.success(mockBar2)

            val vm = CredentialViewModel(
                credentialRepository = repo,
                settingsRepository = FakeSettingsRepository(),
                barcodeQrGenerator = generator,
                imageCompressor = mockk(relaxed = true),
                validateRequiredFieldUseCase = ValidateRequiredFieldUseCase(),
                validateBoletaUseCase = ValidateBoletaUseCase(),
                validateEmailUseCase = ValidateEmailUseCase(),
                savedStateHandle = SavedStateHandle()
            )

            vm.uiState.test {
                val firstEmission = awaitItem() as UiState.Content
                assertEquals("2023600001", firstEmission.data.credential.boleta)

                // Rapidly change boleta while first barcodeJob is still suspended
                repo.saveCredential(initial.copy(boleta = "2023600002"))

                var latest = awaitItem() as UiState.Content
                if (latest.data.qrBitmap == null) {
                    latest = awaitItem() as UiState.Content
                }
                assertEquals("2023600002", latest.data.credential.boleta)
                assertEquals(mockQr2, latest.data.qrBitmap)
                assertEquals(mockBar2, latest.data.barcodeBitmap)

                // Release suspended first job and verify it was cancelled and does not overwrite newer codes
                firstQrGate.complete(Result.success(mockQr1))
                expectNoEvents()

                val currentState = vm.uiState.value as UiState.Content
                assertEquals(mockQr2, currentState.data.qrBitmap)
                assertEquals(mockBar2, currentState.data.barcodeBitmap)
                coVerify(exactly = 0) {
                    generator.generateBarcode128Bitmap("2023600001", any(), any(), any(), any())
                }
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `saveEditedCredential persists uppercase CURP, modality, and setFlipped page toggle`() = runTest {
        val initial = StudentCredential(
            id = "c1",
            userId = "u1",
            fullName = "RAMÍREZ TORRES ALEJANDRO",
            boleta = "2024601482",
            email = "alejandro@demo.ipn.mx",
            career = "INGENIERÍA EN INFORMÁTICA"
        )
        val repo = FakeCredentialRepository(initial)
        val vm = createViewModel(credRepo = repo)

        vm.uiState.test {
            awaitItem()
            vm.setFlipped(true)
            val flipped = awaitItem() as UiState.Content
            assertTrue(flipped.data.isFlipped)

            vm.openEditor()
            vm.onCurpChanged("rata040518hdfrml07")
            vm.onModalityChanged("MODALIDAD MIXTA")
            vm.saveEditedCredential()

            val updated = awaitItem() as UiState.Content
            assertEquals("RATA040518HDFRML07", updated.data.credential.curp)
            assertEquals("MODALIDAD MIXTA", updated.data.credential.modality)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
