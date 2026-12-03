package com.upigo.app.domain.usecase.validation

import javax.inject.Inject

class ValidateBoletaUseCase @Inject constructor() {
    operator fun invoke(boleta: String, isIpnInstitution: Boolean = true): ValidationResult {
        val trimmed = boleta.trim()
        if (trimmed.isEmpty()) {
            return ValidationResult.Invalid("La boleta o matrícula es obligatoria")
        }
        return if (isIpnInstitution) {
            if (IPN_BOLETA_REGEX.matches(trimmed)) {
                ValidationResult.Valid
            } else {
                ValidationResult.Invalid("La boleta IPN debe tener exactamente 10 dígitos")
            }
        } else {
            if (CUSTOM_MATRICULA_REGEX.matches(trimmed)) {
                ValidationResult.Valid
            } else {
                ValidationResult.Invalid("La matrícula debe tener entre 6 y 15 caracteres alfanuméricos")
            }
        }
    }

    private companion object {
        val IPN_BOLETA_REGEX = Regex("^\\d{10}$")
        val CUSTOM_MATRICULA_REGEX = Regex("^[A-Za-z0-9-]{6,15}$")
    }
}
