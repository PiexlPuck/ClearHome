package com.seniorenlauncher.data.repository

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.seniorenlauncher.data.model.AppTheme
import com.seniorenlauncher.data.model.AppSettings
import com.seniorenlauncher.data.model.LayoutType
import com.seniorenlauncher.data.model.SwipeDirection
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.util.Calendar

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {

    companion object {
        val THEME = stringPreferencesKey("theme")
        val LAYOUT = stringPreferencesKey("layout")
        val FONT_SIZE = intPreferencesKey("font_size")
        val LANGUAGE = stringPreferencesKey("language")
        val NIGHT_MODE_AUTO = booleanPreferencesKey("night_mode_auto")
        val FALL_DETECTION = booleanPreferencesKey("fall_detection")
        val BATTERY_ALERT = booleanPreferencesKey("battery_alert")
        val CHARGING_REMINDER = booleanPreferencesKey("charging_reminder")
        val SCAM_PROTECTION = booleanPreferencesKey("scam_protection")
        val PIN_CODE = stringPreferencesKey("pin_code")
        val SETTINGS_LOCKED = booleanPreferencesKey("settings_locked")
        val VISIBLE_APPS = stringPreferencesKey("visible_apps")
        val APP_MAPPINGS = stringPreferencesKey("app_mappings")
        val HAS_COMPLETED_SETUP = booleanPreferencesKey("has_completed_setup")
        val PRIVACY_ACCEPTED = booleanPreferencesKey("privacy_accepted")
        val USER_PHONE_NUMBER = stringPreferencesKey("user_phone_number")
        val SOS_PHONE_NUMBER = stringPreferencesKey("sos_phone_number")
        val STEPS_TODAY = intPreferencesKey("steps_today")
        val LAST_SENSOR_VALUE = floatPreferencesKey("last_sensor_value")
        val LAST_STEPS_UPDATE_DAY = intPreferencesKey("last_steps_update_day")
        val APP_ORDER = stringPreferencesKey("app_order")
        val TILE_COLORS = stringPreferencesKey("tile_colors")
        val SHOW_SOS_BAR = booleanPreferencesKey("show_sos_bar")
        val CONFIRM_SPEED_DIAL_CALL = booleanPreferencesKey("confirm_speed_dial_call")
        val SWIPE_DIRECTION = stringPreferencesKey("swipe_direction")
        val WEATHER_APP_PACKAGE = stringPreferencesKey("weather_app_package")
        val USE_24_HOUR_TIME = booleanPreferencesKey("use_24_hour_time")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val calendar = Calendar.getInstance()
        val currentDay = calendar.get(Calendar.DAY_OF_YEAR)
        val lastUpdateDay = prefs[LAST_STEPS_UPDATE_DAY] ?: -1
        
        AppSettings(
            theme = try { AppTheme.valueOf(prefs[THEME] ?: AppTheme.LIGHT.name) } catch(e: Exception) { AppTheme.LIGHT },
            layout = try { LayoutType.valueOf(prefs[LAYOUT] ?: LayoutType.GRID_2x3.name) } catch(e: Exception) { LayoutType.GRID_2x3 },
            fontSize = prefs[FONT_SIZE] ?: 18,
            language = prefs[LANGUAGE] ?: "en",
            nightModeAuto = prefs[NIGHT_MODE_AUTO] ?: true,
            fallDetectionEnabled = prefs[FALL_DETECTION] ?: false,
            batteryAlertEnabled = prefs[BATTERY_ALERT] ?: true,
            chargingReminderEnabled = prefs[CHARGING_REMINDER] ?: true,
            scamProtectionEnabled = prefs[SCAM_PROTECTION] ?: false,
            pinCode = prefs[PIN_CODE] ?: "1234",
            settingsLocked = prefs[SETTINGS_LOCKED] ?: false,
            visibleApps = prefs[VISIBLE_APPS]?.split(",")?.filter { it.isNotEmpty() }?.toSet() ?: AppSettings().visibleApps,
            appMappings = prefs[APP_MAPPINGS]?.let { jsonStr ->
                try {
                    val json = JSONObject(jsonStr)
                    val map = mutableMapOf<String, String>()
                    json.keys().forEach { key -> map[key] = json.getString(key) }
                    map
                } catch(e: Exception) { emptyMap<String, String>() }
            } ?: emptyMap(),
            hasCompletedSetup = prefs[HAS_COMPLETED_SETUP] ?: false,
            privacyAccepted = prefs[PRIVACY_ACCEPTED] ?: false,
            userPhoneNumber = prefs[USER_PHONE_NUMBER],
            stepsToday = if (currentDay == lastUpdateDay) (prefs[STEPS_TODAY] ?: 0) else 0,
            appOrder = prefs[APP_ORDER]?.split(",")?.filter { it.isNotEmpty() } ?: emptyList(),
            tileColors = prefs[TILE_COLORS]?.let { jsonStr ->
                try {
                    val json = JSONObject(jsonStr)
                    val map = mutableMapOf<String, Long>()
                    json.keys().forEach { key -> map[key] = json.getLong(key) }
                    map
                } catch (e: Exception) { emptyMap<String, Long>() }
            } ?: emptyMap(),
            showSosBar = prefs[SHOW_SOS_BAR] ?: true,
            confirmSpeedDialCall = prefs[CONFIRM_SPEED_DIAL_CALL] ?: false,
            swipeDirection = try { SwipeDirection.valueOf(prefs[SWIPE_DIRECTION] ?: SwipeDirection.HORIZONTAL.name) } catch (e: Exception) { SwipeDirection.HORIZONTAL },
            weatherAppPackage = prefs[WEATHER_APP_PACKAGE],
            use24HourTime = prefs[USE_24_HOUR_TIME] ?: true
        )
    }

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val current = settingsFlow.first()
        val updated = transform(current)
        context.dataStore.edit { prefs ->
            prefs[THEME] = updated.theme.name
            prefs[LAYOUT] = updated.layout.name
            prefs[FONT_SIZE] = updated.fontSize
            prefs[LANGUAGE] = updated.language
            prefs[NIGHT_MODE_AUTO] = updated.nightModeAuto
            prefs[FALL_DETECTION] = updated.fallDetectionEnabled
            prefs[BATTERY_ALERT] = updated.batteryAlertEnabled
            prefs[CHARGING_REMINDER] = updated.chargingReminderEnabled
            prefs[SCAM_PROTECTION] = updated.scamProtectionEnabled
            prefs[PIN_CODE] = com.seniorenlauncher.util.SecurityUtils.hashPin(updated.pinCode ?: "1234")
            prefs[SETTINGS_LOCKED] = updated.settingsLocked
            prefs[VISIBLE_APPS] = updated.visibleApps.joinToString(",")
            prefs[HAS_COMPLETED_SETUP] = updated.hasCompletedSetup
            prefs[PRIVACY_ACCEPTED] = updated.privacyAccepted
            if (updated.userPhoneNumber != null) prefs[USER_PHONE_NUMBER] = updated.userPhoneNumber
            prefs[APP_ORDER] = updated.appOrder.joinToString(",")
            prefs[TILE_COLORS] = JSONObject(updated.tileColors.mapValues { it.value }).toString()
            prefs[SHOW_SOS_BAR] = updated.showSosBar
            prefs[CONFIRM_SPEED_DIAL_CALL] = updated.confirmSpeedDialCall
            prefs[SWIPE_DIRECTION] = updated.swipeDirection.name
            if (updated.weatherAppPackage != null) prefs[WEATHER_APP_PACKAGE] = updated.weatherAppPackage
            else prefs.remove(WEATHER_APP_PACKAGE)
            prefs[USE_24_HOUR_TIME] = updated.use24HourTime
        }
    }

    val sosPhoneNumberFlow: Flow<String?> = context.dataStore.data.map { it[SOS_PHONE_NUMBER] }

    suspend fun setPrivacyAccepted(accepted: Boolean) {
        context.dataStore.edit { it[PRIVACY_ACCEPTED] = accepted }
    }

    suspend fun setSosPhoneNumber(number: String?) {
        context.dataStore.edit {
            if (number == null) it.remove(SOS_PHONE_NUMBER)
            else it[SOS_PHONE_NUMBER] = number
        }
    }

    suspend fun setTheme(theme: AppTheme) {
        context.dataStore.edit { it[THEME] = theme.name }
    }

    suspend fun setLayout(layout: LayoutType) {
        context.dataStore.edit { it[LAYOUT] = layout.name }
    }

    suspend fun setFontSize(size: Int) {
        context.dataStore.edit { it[FONT_SIZE] = size }
    }

    suspend fun setLanguage(lang: String) {
        context.dataStore.edit { it[LANGUAGE] = lang }
    }

    suspend fun setNightModeAuto(enabled: Boolean) {
        context.dataStore.edit { it[NIGHT_MODE_AUTO] = enabled }
    }

    suspend fun setFallDetection(enabled: Boolean) {
        context.dataStore.edit { it[FALL_DETECTION] = enabled }
    }

    suspend fun setBatteryAlert(enabled: Boolean) {
        context.dataStore.edit { it[BATTERY_ALERT] = enabled }
    }

    suspend fun setChargingReminder(enabled: Boolean) {
        context.dataStore.edit { it[CHARGING_REMINDER] = enabled }
    }

    suspend fun setPinCode(pin: String) {
        context.dataStore.edit { it[PIN_CODE] = com.seniorenlauncher.util.SecurityUtils.hashPin(pin) }
    }

    suspend fun setSettingsLocked(locked: Boolean) {
        context.dataStore.edit { it[SETTINGS_LOCKED] = locked }
    }

    suspend fun setVisibleApps(apps: Set<String>) {
        context.dataStore.edit { it[VISIBLE_APPS] = apps.joinToString(",") }
    }

    suspend fun setAppMappings(mappings: Map<String, String>) {
        val json = JSONObject(mappings)
        context.dataStore.edit { it[APP_MAPPINGS] = json.toString() }
    }

    suspend fun setHasCompletedSetup(completed: Boolean) {
        context.dataStore.edit { it[HAS_COMPLETED_SETUP] = completed }
    }

    suspend fun setUserPhoneNumber(number: String?) {
        context.dataStore.edit {
            if (number == null) it.remove(USER_PHONE_NUMBER)
            else it[USER_PHONE_NUMBER] = number
        }
    }

    suspend fun setAppOrder(order: List<String>) {
        context.dataStore.edit { it[APP_ORDER] = order.joinToString(",") }
    }

    suspend fun setTileColors(colors: Map<String, Long>) {
        val json = JSONObject()
        colors.forEach { (k, v) -> json.put(k, v) }
        context.dataStore.edit { it[TILE_COLORS] = json.toString() }
    }

    suspend fun setShowSosBar(show: Boolean) {
        context.dataStore.edit { it[SHOW_SOS_BAR] = show }
    }

    suspend fun setConfirmSpeedDialCall(confirm: Boolean) {
        context.dataStore.edit { it[CONFIRM_SPEED_DIAL_CALL] = confirm }
    }

    suspend fun setSwipeDirection(direction: SwipeDirection) {
        context.dataStore.edit { it[SWIPE_DIRECTION] = direction.name }
    }

    suspend fun setWeatherAppPackage(packageName: String?) {
        context.dataStore.edit {
            if (packageName.isNullOrBlank()) it.remove(WEATHER_APP_PACKAGE)
            else it[WEATHER_APP_PACKAGE] = packageName
        }
    }

    suspend fun setUse24HourTime(use24Hour: Boolean) {
        context.dataStore.edit { it[USE_24_HOUR_TIME] = use24Hour }
    }

    suspend fun updateSteps(sensorValue: Float) {
        context.dataStore.edit { prefs ->
            val calendar = Calendar.getInstance()
            val today = calendar.get(Calendar.DAY_OF_YEAR)
            val lastUpdateDay = prefs[LAST_STEPS_UPDATE_DAY] ?: -1
            val lastSensorValue = prefs[LAST_SENSOR_VALUE] ?: sensorValue
            
            var currentSteps = prefs[STEPS_TODAY] ?: 0
            
            if (today != lastUpdateDay) {
                // Nieuwe dag: reset
                currentSteps = 0
                prefs[LAST_STEPS_UPDATE_DAY] = today
            } else {
                // Zelfde dag: bereken verschil
                val diff = sensorValue - lastSensorValue
                if (diff > 0) {
                    currentSteps += diff.toInt()
                } else if (diff < 0) {
                    // Waarschijnlijk reboot: voeg de volledige nieuwe sensorwaarde toe
                    currentSteps += sensorValue.toInt()
                }
            }
            
            prefs[STEPS_TODAY] = currentSteps
            prefs[LAST_SENSOR_VALUE] = sensorValue
        }
    }
}