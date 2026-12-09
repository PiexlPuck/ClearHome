package com.seniorenlauncher.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.seniorenlauncher.LauncherApp
import com.seniorenlauncher.data.model.*
import com.seniorenlauncher.service.FallDetectionService
import com.seniorenlauncher.util.SecurityUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel : ViewModel() {
    private val repository = LauncherApp.instance.settingsRepository

    val settingsState: StateFlow<AppSettings?> = repository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val settings: StateFlow<AppSettings> = repository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private val _sessionUnlocked = MutableStateFlow(false)
    val sessionUnlocked: StateFlow<Boolean> = _sessionUnlocked.asStateFlow()

    fun grantSessionUnlock() {
        _sessionUnlocked.value = true
    }

    fun revokeSessionUnlock() {
        _sessionUnlocked.value = false
    }

    fun updateTheme(t: AppTheme) {
        viewModelScope.launch { repository.setTheme(t) }
    }

    fun updateLayout(l: LayoutType) {
        viewModelScope.launch { repository.setLayout(l) }
    }

    fun updateFontSize(s: Int) {
        viewModelScope.launch { repository.setFontSize(s) }
    }

    fun updateLanguage(l: String) {
        viewModelScope.launch { repository.setLanguage(l) }
    }

    fun toggleNightMode() {
        viewModelScope.launch { repository.setNightModeAuto(!settings.value.nightModeAuto) }
    }

    fun toggleFallDetection() {
        viewModelScope.launch {
            val newValue = !settings.value.fallDetectionEnabled
            repository.setFallDetection(newValue)
            
            val context = LauncherApp.instance.applicationContext
            val intent = Intent(context, FallDetectionService::class.java)
            if (newValue) {
                if (hasFallDetectionPermissions(context)) {
                    try {
                        context.startForegroundService(intent)
                    } catch (e: Exception) {
                        e.printStackTrace()
                        // Revert setting if service failed to start (e.g. background restriction)
                        repository.setFallDetection(false)
                    }
                }
            } else {
                context.stopService(intent)
            }
        }
    }

    private fun hasFallDetectionPermissions(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED) {
                return false
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.FOREGROUND_SERVICE_HEALTH) != PackageManager.PERMISSION_GRANTED) {
                return false
            }
        }
        return true
    }

    fun toggleScamProtection() {
        viewModelScope.launch {
            repository.updateSettings { it.copy(scamProtectionEnabled = !it.scamProtectionEnabled) }
        }
    }

    fun toggleBatteryAlert() {
        viewModelScope.launch { repository.setBatteryAlert(!settings.value.batteryAlertEnabled) }
    }

    fun toggleDefaultLauncher() {
        // Handled in UI via intent
    }

    fun toggleChargingReminder() {
        viewModelScope.launch { repository.setChargingReminder(!settings.value.chargingReminderEnabled) }
    }
    
    fun setAppMapping(appId: String, packageName: String) {
        viewModelScope.launch {
            val m = settings.value.appMappings.toMutableMap()
            m[appId] = packageName
            repository.setAppMappings(m)
        }
    }

    fun addAppMappingsBulk(newMappings: Map<String, String>) {
        viewModelScope.launch {
            val m = settings.value.appMappings.toMutableMap()
            m.putAll(newMappings)
            repository.setAppMappings(m)
            
            val s = settings.value.visibleApps.toMutableSet()
            s.addAll(newMappings.keys)
            repository.setVisibleApps(s)
        }
    }

    fun updateVisibleApps(apps: Set<String>) {
        viewModelScope.launch {
            repository.setVisibleApps(apps)
        }
    }

    fun toggleAppVisibility(id: String) {
        viewModelScope.launch {
            val s = settings.value.visibleApps.toMutableSet()
            if (s.contains(id)) s.remove(id) else s.add(id)
            repository.setVisibleApps(s)
        }
    }

    fun moveAppTile(appId: String, currentOrderedIds: List<String>, delta: Int) {
        viewModelScope.launch {
            val list = currentOrderedIds.toMutableList()
            val idx = list.indexOf(appId)
            if (idx == -1) return@launch
            val newIdx = (idx + delta).coerceIn(0, list.lastIndex)
            if (newIdx == idx) return@launch
            val item = list.removeAt(idx)
            list.add(newIdx, item)
            repository.setAppOrder(list)
        }
    }

    fun moveAppToPosition(appId: String, currentOrderedIds: List<String>, targetIndex: Int) {
        viewModelScope.launch {
            val list = currentOrderedIds.toMutableList()
            val currentIndex = list.indexOf(appId)
            if (currentIndex == -1) return@launch
            val clampedTarget = targetIndex.coerceIn(0, list.lastIndex)
            if (clampedTarget == currentIndex) return@launch
            val item = list.removeAt(currentIndex)
            list.add(clampedTarget, item)
            repository.setAppOrder(list)
        }
    }

    fun setTileColor(appId: String, color: Long?) {
        viewModelScope.launch {
            val updated = settings.value.tileColors.toMutableMap()
            if (color == null) updated.remove(appId) else updated[appId] = color
            repository.setTileColors(updated)
        }
    }

    fun removeOrHideAppTile(appId: String) {
        if (appId == "settings") return
        viewModelScope.launch {
            val visible = settings.value.visibleApps.toMutableSet()
            visible.remove(appId)
            repository.setVisibleApps(visible)

            if (appId.startsWith("mapped_")) {
                val mappings = settings.value.appMappings.toMutableMap()
                mappings.remove(appId)
                repository.setAppMappings(mappings)
            }

            val order = settings.value.appOrder.toMutableList()
            if (order.remove(appId)) {
                repository.setAppOrder(order)
            }

            val colors = settings.value.tileColors.toMutableMap()
            if (colors.remove(appId) != null) {
                repository.setTileColors(colors)
            }
        }
    }

    fun toggleShowSosBar() {
        viewModelScope.launch { repository.setShowSosBar(!settings.value.showSosBar) }
    }

    fun toggleConfirmSpeedDialCall() {
        viewModelScope.launch { repository.setConfirmSpeedDialCall(!settings.value.confirmSpeedDialCall) }
    }

    fun updateSwipeDirection(direction: SwipeDirection) {
        viewModelScope.launch { repository.setSwipeDirection(direction) }
    }

    fun setWeatherAppPackage(packageName: String?) {
        viewModelScope.launch { repository.setWeatherAppPackage(packageName) }
    }

    fun updateUse24HourTime(use24Hour: Boolean) {
        viewModelScope.launch { repository.setUse24HourTime(use24Hour) }
    }

    fun lockSettings() {
        _sessionUnlocked.value = false
        viewModelScope.launch { repository.setSettingsLocked(true) }
    }

    fun unlockSettings() {
        _sessionUnlocked.value = true
        viewModelScope.launch { repository.setSettingsLocked(false) }
    }

    fun setPinCode(pin: String) {
        if (SecurityUtils.isValidPinFormat(pin)) {
            viewModelScope.launch { repository.setPinCode(pin) }
        }
    }

    fun completeSetup() {
        viewModelScope.launch { repository.setHasCompletedSetup(true) }
    }

    fun acceptPrivacy() {
        viewModelScope.launch { repository.setPrivacyAccepted(true) }
    }

    fun verifyPin(pin: String): Boolean {
        val stored = settings.value.pinCode
        val matched = SecurityUtils.verifyPin(pin, stored)
        if (matched && !SecurityUtils.isHashedPin(stored)) {
            viewModelScope.launch { repository.setPinCode(pin) }
        }
        return matched
    }

    fun setUserPhoneNumber(number: String?) {
        viewModelScope.launch { repository.setUserPhoneNumber(number) }
    }
}
