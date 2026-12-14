package com.example

import android.app.Application
import com.example.data.SettingsRepository
import com.example.data.TapSightDatabase
import com.example.data.TargetRepository
import com.example.service.AutomationCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class TapSightApplication : Application() {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val database: TapSightDatabase by lazy { TapSightDatabase.getInstance(this) }
    val targetRepository: TargetRepository by lazy { TargetRepository(this, database.dao()) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }
    val coordinator: AutomationCoordinator by lazy {
        AutomationCoordinator(this, targetRepository, settingsRepository, applicationScope)
    }

    override fun onCreate() {
        super.onCreate()
        applicationScope.launch(Dispatchers.IO) {
            targetRepository.ensurePresetsSeeded()
        }
        coordinator.refreshSystemStates()
    }
}
