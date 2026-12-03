package com.upigo.app.domain.usecase.validation

import javax.inject.Inject

class ValidateScheduleTimeUseCase @Inject constructor() {
    operator fun invoke(startMinutes: Int, endMinutes: Int): ValidationResult {
        if (startMinutes !in 0..1439 || endMinutes !in 1..1440) {
            return ValidationResult.Invalid("El horario está fuera del rango válido del día")
        }
        if (endMinutes <= startMinutes) {
            return ValidationResult.Invalid("La hora de fin debe ser posterior a la hora de inicio")
        }
        return ValidationResult.Valid
    }
}
