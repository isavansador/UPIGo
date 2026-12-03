package com.upigo.app.domain.usecase.validation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidatorsTest {

    private val validateRequired = ValidateRequiredFieldUseCase()
    private val validateEmail = ValidateEmailUseCase()
    private val validateBoleta = ValidateBoletaUseCase()
    private val validateScheduleTime = ValidateScheduleTimeUseCase()
    private val validateGrade = ValidateGradeUseCase()

    @Test
    fun `required field rejects blank and accepts non-blank text`() {
        val blankResult = validateRequired("   ", "Nombre de materia")
        assertFalse(blankResult.isValid)
        assertTrue(blankResult.errorOrNull!!.contains("Nombre de materia"))

        val validResult = validateRequired("Cálculo Vectorial", "Nombre de materia")
        assertTrue(validResult.isValid)
        assertNull(validResult.errorOrNull)
    }

    @Test
    fun `email validator validates trimmed addresses and rejects malformed ones`() {
        assertFalse(validateEmail("").isValid)
        assertFalse(validateEmail("usuario-sin-arroba.com").isValid)
        assertFalse(validateEmail("usuario@dominio").isValid)
        assertFalse(validateEmail("usuario@.com").isValid)

        assertTrue(validateEmail("  estudiante@alumno.ipn.mx ").isValid)
        assertTrue(validateEmail("isaac.dev+upigo@gmail.com").isValid)
    }

    @Test
    fun `boleta validator enforces 10 digits for IPN and 6-15 alnum for custom institutions`() {
        // IPN mode
        assertFalse(validateBoleta("", isIpnInstitution = true).isValid)
        assertFalse(validateBoleta("202360123", isIpnInstitution = true).isValid)
        assertFalse(validateBoleta("20236012345", isIpnInstitution = true).isValid)
        assertFalse(validateBoleta("202360123A", isIpnInstitution = true).isValid)
        assertTrue(validateBoleta(" 2023601234 ", isIpnInstitution = true).isValid)

        // Custom institution mode
        assertFalse(validateBoleta("AB123", isIpnInstitution = false).isValid)
        assertFalse(validateBoleta("1234567890123456", isIpnInstitution = false).isValid)
        assertFalse(validateBoleta("MAT@2025", isIpnInstitution = false).isValid)
        assertTrue(validateBoleta("UNI-2025A", isIpnInstitution = false).isValid)
    }

    @Test
    fun `schedule time validator rejects end less than or equal to start and out-of-range values`() {
        assertFalse(validateScheduleTime(startMinutes = 600, endMinutes = 600).isValid)
        assertFalse(validateScheduleTime(startMinutes = 660, endMinutes = 600).isValid)
        assertFalse(validateScheduleTime(startMinutes = -1, endMinutes = 60).isValid)
        assertFalse(validateScheduleTime(startMinutes = 600, endMinutes = 1441).isValid)

        assertTrue(validateScheduleTime(startMinutes = 420, endMinutes = 510).isValid)
        assertTrue(validateScheduleTime(startMinutes = 0, endMinutes = 1440).isValid)
    }

    @Test
    fun `grade validator enforces 0_0 to 10_0 range unless in progress`() {
        val inProgressBlank = validateGrade(gradeText = "", isInProgress = true)
        assertTrue(inProgressBlank.isValid)
        assertNull(inProgressBlank.parsedGrade)

        assertFalse(validateGrade(gradeText = "", isInProgress = false).isValid)
        assertFalse(validateGrade(gradeText = "abc", isInProgress = false).isValid)
        assertFalse(validateGrade(gradeText = "-0.1", isInProgress = false).isValid)
        assertFalse(validateGrade(gradeText = "10.01", isInProgress = false).isValid)

        val zeroGrade = validateGrade(gradeText = "0.0", isInProgress = false)
        assertTrue(zeroGrade.isValid)
        assertEquals(0.0, zeroGrade.parsedGrade!!, 0.0001)

        val commaGrade = validateGrade(gradeText = " 8,75 ", isInProgress = false)
        assertTrue(commaGrade.isValid)
        assertEquals(8.75, commaGrade.parsedGrade!!, 0.0001)

        val maxGrade = validateGrade(gradeText = "10.0", isInProgress = false)
        assertTrue(maxGrade.isValid)
        assertEquals(10.0, maxGrade.parsedGrade!!, 0.0001)

        assertFalse(validateGrade(grade = null, isInProgress = false).isValid)
        assertFalse(validateGrade(grade = 10.5, isInProgress = false).isValid)
        assertTrue(validateGrade(grade = 6.0, isInProgress = false).isValid)
        assertTrue(validateGrade(grade = null, isInProgress = true).isValid)
    }
}
