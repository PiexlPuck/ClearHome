package com.seniorenlauncher.ui.screens.home

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.seniorenlauncher.LauncherApp
import com.seniorenlauncher.data.model.ALL_APPS
import com.seniorenlauncher.data.model.AppSettings
import com.seniorenlauncher.data.model.QuickContact
import com.seniorenlauncher.data.model.WeatherData
import com.seniorenlauncher.util.AppLauncher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class HomeState(
    val settings: AppSettings = AppSettings(),
    val allVisibleApps: List<HomeApp> = emptyList(),
    val speedDialContacts: List<QuickContact> = emptyList(),
    val weatherData: WeatherData? = null,
    val pendingMedsCount: Int = 0
)

class HomeViewModel : ViewModel() {
    private val repository = LauncherApp.instance.settingsRepository
    private val medicationDao = LauncherApp.instance.database.medicationDao()
    private val contactDao = LauncherApp.instance.database.contactDao()

    private val _weatherData = MutableStateFlow<WeatherData?>(null)

    val state: StateFlow<HomeState> = combine(
        repository.settingsFlow,
        _weatherData,
        medicationDao.getPending(),
        contactDao.getAll()
    ) { settings, weather, pendingMeds, contacts ->
        HomeState(
            settings = settings,
            weatherData = weather,
            pendingMedsCount = pendingMeds.size,
            speedDialContacts = contacts,
            allVisibleApps = calculateVisibleApps(settings, weather)
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, HomeState())

    private fun calculateVisibleApps(settings: AppSettings, weatherData: WeatherData?): List<HomeApp> {
        val context = LauncherApp.instance.applicationContext

        val mappedApps = settings.appMappings.keys
            .filter { it.startsWith("mapped_") && it in settings.visibleApps }
            .map { id ->
                val pkg = settings.appMappings[id] ?: ""
                val info = AppLauncher.getAppInfo(context, pkg)
                val customColor = settings.tileColors[id]
                HomeApp(
                    id = id,
                    name = info?.name ?: "App",
                    emoji = null,
                    icon = info?.icon,
                    vectorIcon = null,
                    color = if (customColor != null) Color(customColor) else Color(0xFF475569)
                )
            }

        val visibleStandardApps = ALL_APPS
            .filter { it.id in settings.visibleApps || it.id == "settings" }
            .map {
                val customColor = settings.tileColors[it.id]
                HomeApp(
                    id = it.id,
                    name = it.name,
                    emoji = if (it.id == "weather" && weatherData != null) getHomeWeatherEmoji(weatherData.iconUrl) else it.emoji,
                    icon = null,
                    vectorIcon = iconForApp(it.id),
                    color = if (customColor != null) Color(customColor) else Color(it.color),
                    weatherOverlay = if (it.id == "weather" && weatherData != null) "${weatherData.temp.toInt()}°" else null
                )
            }

        val combined = (visibleStandardApps + mappedApps).distinctBy { it.id }
        if (settings.appOrder.isEmpty()) return combined

        val orderIndex = settings.appOrder.withIndex().associate { (i, id) -> id to i }
        return combined.sortedWith(
            compareBy<HomeApp> { orderIndex[it.id] ?: Int.MAX_VALUE }
        )
    }

    private fun iconForApp(id: String): ImageVector = when (id) {
        "phone" -> Icons.Default.Call
        "sms" -> Icons.Default.Sms
        "camera" -> Icons.Default.PhotoCamera
        "photos" -> Icons.Default.PhotoLibrary
        "alarm" -> Icons.Default.Alarm
        "calendar" -> Icons.Default.CalendarMonth
        "meds" -> Icons.Default.Medication
        "weather" -> Icons.Default.WbSunny
        "flashlight" -> Icons.Default.FlashlightOn
        "magnifier" -> Icons.Default.Search
        "notes" -> Icons.Default.EditNote
        "wifi" -> Icons.Default.Wifi
        "bluetooth" -> Icons.Default.Bluetooth
        "steps" -> Icons.AutoMirrored.Filled.DirectionsWalk
        "emergency" -> Icons.Default.MedicalServices
        "sos" -> Icons.Default.HealthAndSafety
        "remote_support" -> Icons.Default.SupportAgent
        "all_apps" -> Icons.Default.Apps
        "settings" -> Icons.Default.Settings
        else -> Icons.Default.Apps
    }

    fun saveSpeedDialContact(contact: QuickContact) {
        viewModelScope.launch {
            val toSave = if (contact.id == 0L) {
                val nextOrder = (state.value.speedDialContacts.maxOfOrNull { it.sortOrder } ?: -1) + 1
                contact.copy(sortOrder = nextOrder)
            } else {
                contact
            }
            contactDao.insert(toSave)
        }
    }

    fun deleteSpeedDialContact(contact: QuickContact) {
        viewModelScope.launch {
            contactDao.delete(contact)
        }
    }

    fun moveSpeedDialContact(contactId: Long, delta: Int) {
        viewModelScope.launch {
            val current = state.value.speedDialContacts.toMutableList()
            val idx = current.indexOfFirst { it.id == contactId }
            if (idx == -1) return@launch
            val newIdx = (idx + delta).coerceIn(0, current.lastIndex)
            if (newIdx == idx) return@launch
            val moved = current.removeAt(idx)
            current.add(newIdx, moved)
            val reindexed = current.mapIndexed { index, c -> c.copy(sortOrder = index) }
            contactDao.updateAll(reindexed)
        }
    }

    fun setWeatherData(data: WeatherData?) {
        _weatherData.value = data
    }

    private fun getHomeWeatherEmoji(iconUrl: String): String {
        return when {
            iconUrl.contains("01d") -> "☀️"
            iconUrl.contains("01n") -> "🌙"
            iconUrl.contains("02d") || iconUrl.contains("02n") -> "⛅"
            iconUrl.contains("03") || iconUrl.contains("04") -> "☁️"
            iconUrl.contains("09") || iconUrl.contains("10") -> "🌧️"
            iconUrl.contains("11") -> "⛈️"
            iconUrl.contains("13") -> "❄️"
            iconUrl.contains("50") -> "🌫️"
            else -> "☁️"
        }
    }
}
