package com.upigo.app.domain.usecase.validation

import javax.inject.Inject

class ValidateRequiredFieldUseCase @Inject constructor() {
    operator fun invoke(value: String, fieldLabel: String): ValidationResult {
        return if (value.isBlank()) {
            ValidationResult.Invalid("$fieldLabel es obligatorio")
        } else {
            ValidationResult.Valid
        }
    }
}
