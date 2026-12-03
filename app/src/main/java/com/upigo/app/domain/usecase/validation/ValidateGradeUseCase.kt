package com.upigo.app.domain.usecase.validation

import javax.inject.Inject

data class GradeValidationResult(
    val validation: ValidationResult,
    val parsedGrade: Double? = null
) {
    val isValid: Boolean get() = validation.isValid
    val errorOrNull: String? get() = validation.errorOrNull
}

class ValidateGradeUseCase @Inject constructor() {
    operator fun invoke(gradeText: String, isInProgress: Boolean): GradeValidationResult {
        if (isInProgress) {
            return GradeValidationResult(ValidationResult.Valid, parsedGrade = null)
        }
        val normalized = gradeText.trim().replace(',', '.')
        if (normalized.isEmpty()) {
            return GradeValidationResult(
                ValidationResult.Invalid("La calificación es obligatoria si la materia no está en curso")
            )
        }
        val parsed = normalized.toDoubleOrNull()
            ?: return GradeValidationResult(ValidationResult.Invalid("Ingresa una calificación numérica válida"))
        if (!parsed.isFinite() || parsed < 0.0 || parsed > 10.0) {
            return GradeValidationResult(ValidationResult.Invalid("La calificación debe estar entre 0.0 y 10.0"))
        }
        return GradeValidationResult(ValidationResult.Valid, parsedGrade = parsed)
    }

    operator fun invoke(grade: Double?, isInProgress: Boolean): ValidationResult {
        if (isInProgress) return ValidationResult.Valid
        if (grade == null) {
            return ValidationResult.Invalid("La calificación es obligatoria si la materia no está en curso")
        }
        if (!grade.isFinite() || grade < 0.0 || grade > 10.0) {
            return ValidationResult.Invalid("La calificación debe estar entre 0.0 y 10.0")
        }
        return ValidationResult.Valid
    }
}
