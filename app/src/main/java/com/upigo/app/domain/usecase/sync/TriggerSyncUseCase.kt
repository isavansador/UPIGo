package com.upigo.app.domain.usecase.sync

import com.upigo.app.domain.model.SyncOutcome
import com.upigo.app.domain.repository.SettingsRepository
import javax.inject.Inject

class TriggerSyncUseCase @Inject constructor(
    private val settingsRepository: SettingsRepository
) {
    suspend operator fun invoke(): SyncOutcome = settingsRepository.triggerManualSync()
}
