package com.upigo.app.domain.usecase.validation

import javax.inject.Inject

class ValidateEmailUseCase @Inject constructor() {
    operator fun invoke(email: String): ValidationResult {
        val trimmed = email.trim()
        if (trimmed.isEmpty()) {
            return ValidationResult.Invalid("El correo electrónico es obligatorio")
        }
        if (!EMAIL_REGEX.matches(trimmed)) {
            return ValidationResult.Invalid("Ingresa un correo electrónico válido")
        }
        return ValidationResult.Valid
    }

    private companion object {
        val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    }
}
