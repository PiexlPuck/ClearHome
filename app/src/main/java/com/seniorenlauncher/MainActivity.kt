package com.seniorenlauncher
import com.seniorenlauncher.R
import com.seniorenlauncher.util.i18n

import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.seniorenlauncher.ui.AppNavigation
import com.seniorenlauncher.ui.screens.*
import com.seniorenlauncher.ui.theme.SeniorenLauncherTheme
import com.seniorenlauncher.ui.screens.home.*
import com.seniorenlauncher.service.SeniorInCallService
import com.seniorenlauncher.util.LocalUse24HourTime
import com.seniorenlauncher.util.SecurityUtils
import com.seniorenlauncher.util.UpdateManager
import android.telecom.Call
import android.util.Log
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.seniorenlauncher.service.StepCounterService

class MainActivity : ComponentActivity() {
    
    private var currentAlarmId = mutableStateOf<Long>(-1L)
    private var alarmTriggered = mutableStateOf<String?>(null)
    private var alarmSoundUri = mutableStateOf<String?>(null)
    private var alarmIsRemote = mutableStateOf(false)
    private var navigateToSmsAddress = mutableStateOf<String?>(null)
    private var navigateToIncomingCall = mutableStateOf(false)
    private var navigateToWeatherAfterAlarm = mutableStateOf(false)
    private var fallDetectedTriggered = mutableStateOf(false)
    private var returnHomeTrigger = mutableIntStateOf(0)
    private var currentRouteState = mutableStateOf<String?>("home")

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(com.seniorenlauncher.util.LocaleHelper.setLocale(newBase, com.seniorenlauncher.util.LocaleHelper.saved(newBase)))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        if (SecurityUtils.isTrustedInternalIntent(this, intent) &&
            (intent?.getStringExtra("NAVIGATE_TO") == "alarm_trigger" || intent?.getStringExtra("NAVIGATE_TO") == "fall_detected")
        ) {
            setupLockscreenBypass()
        }
        
        super.onCreate(savedInstanceState)
        
        // Android 15/16 Edge-to-Edge ondersteuning
        enableEdgeToEdge()
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        
        handleIntent(intent)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // Consume back on active alarms or while on the Home screen so the launcher never closes to blank
                if (alarmTriggered.value == null && currentRouteState.value != "home") {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                    isEnabled = true
                }
            }
        })

        setContent {
            val settingsVm: SettingsViewModel = viewModel()
            val loadedSettings by settingsVm.settingsState.collectAsState()
            val settings = loadedSettings ?: com.seniorenlauncher.data.model.AppSettings()
            
            val triggerLabel by alarmTriggered
            val alarmId by currentAlarmId
            val soundUri by alarmSoundUri
            val isRemote by alarmIsRemote
            val smsAddress by navigateToSmsAddress
            val showIncomingCall by navigateToIncomingCall
            val shouldNavToWeather by navigateToWeatherAfterAlarm
            val isFallDetected by fallDetectedTriggered
            
            val currentCall by SeniorInCallService.currentCall.collectAsState()

            // Dagelijkse 12:00 updatecheck en stille melding bij opstarten (geen automatische installatie)
            LaunchedEffect(Unit) {
                UpdateManager.scheduleNoonUpdateCheck(this@MainActivity)
                val updateManager = UpdateManager(this@MainActivity)
                val release = updateManager.checkForUpdates()
                if (release != null) {
                    updateManager.notifyUpdateAvailable(release.tagName)
                }

                // Start stappenteller als we de permissie hebben
                if (hasStepPermission()) {
                    startForegroundService(Intent(this@MainActivity, StepCounterService::class.java))
                }
            }

            if (triggerLabel != null) {
                LaunchedEffect(Unit) {
                    setupLockscreenBypass()
                }
            }

            SeniorenLauncherTheme(appTheme = settings.theme, fontSize = settings.fontSize) {
                CompositionLocalProvider(LocalUse24HourTime provides settings.use24HourTime) {
                    Surface(Modifier.fillMaxSize()) {
                        if (isFallDetected) {
                            FallDetectionDialog(
                                onConfirm = {
                                    fallDetectedTriggered.value = false
                                    clearLockscreenBypass()
                                    val intent = Intent(this@MainActivity, com.seniorenlauncher.service.SOSService::class.java)
                                    startForegroundService(intent)
                                },
                                onCancel = {
                                    fallDetectedTriggered.value = false
                                    clearLockscreenBypass()
                                }
                            )
                        } else if (triggerLabel != null) {
                            AlarmTriggerScreen(
                                label = triggerLabel!!,
                                alarmId = alarmId,
                                soundName = soundUri,
                                isForcedRemote = isRemote,
                                onDismiss = {
                                    val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                                    nm.cancel(alarmId.toInt())
                                    if (triggerLabel!!.startsWith("Medicijn:")) {
                                        nm.cancel(alarmId.toInt() + 5000)
                                    }
                                    alarmTriggered.value = null
                                    alarmSoundUri.value = null
                                    alarmIsRemote.value = false
                                    currentAlarmId.value = -1L
                                    clearLockscreenBypass()
                                },
                                onNavigateToWeather = {
                                    navigateToWeatherAfterAlarm.value = true
                                }
                            )
                        } else if (loadedSettings == null) {
                            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
                        } else if (!loadedSettings!!.hasCompletedSetup) {
                            SetupWizardScreen(
                                onFinished = { settingsVm.completeSetup() },
                                settingsVm = settingsVm
                            )
                        } else {
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .navigationBarsPadding()
                            ) {
                                Box(Modifier.weight(1f)) {
                                    AppNavigation(
                                        settingsVm = settingsVm,
                                        initialSmsAddress = smsAddress,
                                        initialIncomingCall = showIncomingCall || (currentCall != null && currentCall?.state == Call.STATE_RINGING),
                                        initialWeatherNav = shouldNavToWeather,
                                        returnHomeTrigger = returnHomeTrigger.intValue,
                                        onNavigatedToSms = { navigateToSmsAddress.value = null },
                                        onNavigatedToCall = { navigateToIncomingCall.value = false },
                                        onNavigatedToWeather = { navigateToWeatherAfterAlarm.value = false },
                                        onRouteChanged = { currentRouteState.value = it }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun setupLockscreenBypass() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            keyguardManager.requestDismissKeyguard(this, null)
        }
        
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
            WindowManager.LayoutParams.FLAG_ALLOW_LOCK_WHILE_SCREEN_ON or
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
            WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
            WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
        )
    }

    private fun clearLockscreenBypass() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(false)
            setTurnScreenOn(false)
        }
        window.clearFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
            WindowManager.LayoutParams.FLAG_ALLOW_LOCK_WHILE_SCREEN_ON or
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
            WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
            WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
        )
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (SecurityUtils.isTrustedInternalIntent(this, intent) &&
            (intent.getStringExtra("NAVIGATE_TO") == "alarm_trigger" || intent.getStringExtra("NAVIGATE_TO") == "fall_detected")
        ) {
            setupLockscreenBypass()
        }
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        intent?.let {
            val action = it.action
            if (action == Intent.ACTION_MAIN && it.hasCategory(Intent.CATEGORY_HOME)) {
                returnHomeTrigger.intValue++
                return
            }
            if (action == Intent.ACTION_SENDTO || action == Intent.ACTION_SEND) {
                val scheme = it.data?.scheme?.lowercase()
                if (scheme in setOf("sms", "smsto", "mms", "mmsto")) {
                    val recipient = it.data?.schemeSpecificPart?.substringBefore("?")?.trim()
                    if (!recipient.isNullOrEmpty()) {
                        navigateToSmsAddress.value = recipient
                    }
                }
                return
            }

            val navigateTo = it.getStringExtra("NAVIGATE_TO") ?: return
            if (!SecurityUtils.isTrustedInternalIntent(this, it)) {
                Log.w("MainActivity", "Ignored untrusted external NAVIGATE_TO intent")
                return
            }

            if (navigateTo == "alarm_trigger") {
                val label = it.getStringExtra("ALARM_LABEL") ?: i18n(R.string.wekker)
                val id = it.getLongExtra("ALARM_ID", -1L)
                val isRemote = it.getStringExtra("agendaTitle") == "BERICHT VAN BEHEERDER"
                
                Log.d("MainActivity", "Alarm triggered id=$id remote=$isRemote")
                alarmTriggered.value = label
                currentAlarmId.value = id
                alarmIsRemote.value = isRemote
                alarmSoundUri.value = it.getStringExtra("ALARM_SOUND")
            } else if (navigateTo == "fall_detected") {
                fallDetectedTriggered.value = true
            } else if (navigateTo == "sms") {
                navigateToSmsAddress.value = it.getStringExtra("SMS_ADDRESS")
            } else if (navigateTo == "incoming_call") {
                navigateToIncomingCall.value = true
            }
        }
    }

    private fun hasStepPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(this, android.Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED
        } else true
    }
}
