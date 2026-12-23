package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.TelemetryRepository
import com.example.model.AlertSeverity
import com.example.model.AppTab
import com.example.model.CameraPreset
import com.example.model.ConnectionMode
import com.example.model.TelemetryUiState
import com.example.model.TwinOverlayState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class TelemetryViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = TelemetryRepository(application.applicationContext, viewModelScope)

    val telemetryState: StateFlow<TelemetryUiState> = repository.state

    private val _selectedTab = MutableStateFlow(AppTab.OVERVIEW)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _overlayState = MutableStateFlow(TwinOverlayState())
    val overlayState: StateFlow<TwinOverlayState> = _overlayState.asStateFlow()

    private val _cameraPreset = MutableStateFlow(CameraPreset.EXTERIOR)
    val cameraPreset: StateFlow<CameraPreset> = _cameraPreset.asStateFlow()

    private val _isAlertsDrawerOpen = MutableStateFlow(false)
    val isAlertsDrawerOpen: StateFlow<Boolean> = _isAlertsDrawerOpen.asStateFlow()

    private val _isSetupSheetOpen = MutableStateFlow(false)
    val isSetupSheetOpen: StateFlow<Boolean> = _isSetupSheetOpen.asStateFlow()

    private val _lastSeenAlertId = MutableStateFlow(0L)
    val lastSeenAlertId: StateFlow<Long> = _lastSeenAlertId.asStateFlow()

    private val _selectedAlertFilter = MutableStateFlow<AlertSeverity?>(null)
    val selectedAlertFilter: StateFlow<AlertSeverity?> = _selectedAlertFilter.asStateFlow()

    init {
        _lastSeenAlertId.value = telemetryState.value.alertLog.maxOfOrNull { it.id } ?: 0L
    }

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun openAlertsDrawer() {
        _isAlertsDrawerOpen.value = true
        _lastSeenAlertId.value = telemetryState.value.alertLog.maxOfOrNull { it.id } ?: _lastSeenAlertId.value
    }

    fun closeAlertsDrawer() {
        _isAlertsDrawerOpen.value = false
        _lastSeenAlertId.value = telemetryState.value.alertLog.maxOfOrNull { it.id } ?: _lastSeenAlertId.value
    }

    fun setAlertFilter(severity: AlertSeverity?) {
        _selectedAlertFilter.value = severity
    }

    fun openSetupSheet() {
        repository.refreshBluetoothInfo()
        _isSetupSheetOpen.value = true
    }

    fun closeSetupSheet() {
        _isSetupSheetOpen.value = false
    }

    fun switchMode(mode: ConnectionMode) = repository.switchMode(mode)
    fun updateWsUrl(url: String) = repository.updateWsUrl(url)
    fun connectWebSocket(url: String) = repository.connectWebSocket(url)
    fun selectBluetoothDevice(address: String, name: String) = repository.selectBluetoothDevice(address, name)
    fun connectBluetooth(address: String, name: String) = repository.connectBluetooth(address, name)
    fun disconnectCurrent() = repository.disconnectCurrent()
    fun refreshBluetoothInfo() = repository.refreshBluetoothInfo()

    fun dismissToast() = repository.dismissToast()
    fun clearAlertLog() {
        repository.clearAlertLog()
    }
    fun removeAlert(id: Long) = repository.removeAlert(id)
    fun toggleMute() = repository.toggleMute()

    fun triggerOverloadDemo() = repository.triggerOverloadDemo()
    fun triggerOverTempDemo() = repository.triggerOverTempDemo()
    fun triggerLowSocDemo() = repository.triggerLowSocDemo()
    fun triggerPiezoBurstDemo() = repository.triggerPiezoBurstDemo()
    fun resetEnergyTotals() = repository.resetEnergyTotals()

    fun setCameraPreset(preset: CameraPreset) {
        _cameraPreset.value = preset
        if (preset == CameraPreset.INTERIOR) {
            _overlayState.update { it.copy(xRayMode = true) }
        }
    }

    fun toggleOverlay(transform: (TwinOverlayState) -> TwinOverlayState) {
        _overlayState.update(transform)
    }

    override fun onCleared() {
        super.onCleared()
        repository.close()
    }
}
