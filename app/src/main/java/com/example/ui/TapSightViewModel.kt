package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.TapSightApplication
import com.example.data.AutomationSettings
import com.example.data.TapLogEntity
import com.example.data.TargetEntity
import com.example.service.AutomationRuntimeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TapSightViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as TapSightApplication
    private val targetRepo = app.targetRepository
    private val settingsRepo = app.settingsRepository
    private val coordinator = app.coordinator

    val runtimeState: StateFlow<AutomationRuntimeState> = coordinator.runtimeState

    val targets: StateFlow<List<TargetEntity>> = targetRepo.allTargets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentLogs: StateFlow<List<TapLogEntity>> = targetRepo.recentLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalTaps: StateFlow<Int> = targetRepo.totalTaps
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val settings: StateFlow<AutomationSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AutomationSettings())

    private val _darkTheme = MutableStateFlow(true)
    val darkTheme: StateFlow<Boolean> = _darkTheme.asStateFlow()

    fun toggleTheme() {
        _darkTheme.value = !_darkTheme.value
    }

    fun refreshPermissions() {
        coordinator.refreshSystemStates()
    }

    fun showOverlay(): Boolean = coordinator.showFloatingOverlay()

    fun hideOverlay() {
        coordinator.hideFloatingOverlay()
    }

    fun startAccessibilityVisionOrOverlay() {
        coordinator.startScanningWithBestAvailableVision()
    }

    fun stopScanning() {
        coordinator.stopScanning()
    }

    fun toggleTargetEnabled(target: TargetEntity, enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            targetRepo.setTargetEnabled(target.id, enabled)
        }
    }

    fun updateTarget(target: TargetEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            targetRepo.updateTargetConfig(target)
        }
    }

    fun resetPresets() {
        viewModelScope.launch(Dispatchers.IO) {
            targetRepo.resetPresetsToDefault()
        }
    }

    fun addCustomTarget(uri: Uri, name: String, foregroundWeighted: Boolean) {
        viewModelScope.launch {
            targetRepo.addCustomTargetFromUri(
                uri = uri,
                name = name,
                foregroundWeighted = foregroundWeighted
            )
        }
    }

    fun deleteCustomTarget(target: TargetEntity) {
        viewModelScope.launch {
            targetRepo.deleteCustomTarget(target)
        }
    }

    fun clearLogs() {
        viewModelScope.launch(Dispatchers.IO) {
            targetRepo.clearLogs()
        }
    }

    fun loadPreviewBitmap(target: TargetEntity): Bitmap? = targetRepo.loadTargetBitmap(target)

    fun updateScanInterval(ms: Long) {
        viewModelScope.launch { settingsRepo.updateScanInterval(ms) }
    }

    fun updateGlobalCooldown(ms: Long) {
        viewModelScope.launch { settingsRepo.updateGlobalCooldown(ms) }
    }

    fun setShowTapPulse(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setShowTapPulse(enabled) }
    }

    fun setMultiScale(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setMultiScaleMatching(enabled) }
    }

    fun setHybridAssist(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setHybridAccessibilityAssist(enabled) }
    }

    fun setAutoPauseOnTap(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setAutoPauseOnTap(enabled) }
    }
}
