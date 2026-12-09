package com.seniorenlauncher.ui.screens
import com.seniorenlauncher.R
import com.seniorenlauncher.util.i18n

import androidx.compose.ui.tooling.preview.Preview
import com.seniorenlauncher.ui.theme.SeniorenLauncherTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Intent
import android.net.Uri
import com.seniorenlauncher.data.model.*
import com.seniorenlauncher.ui.components.ScreenHeader
import com.seniorenlauncher.util.SecurityUtils
import com.seniorenlauncher.util.UpdateManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(vm: SettingsViewModel, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val settings by vm.settings.collectAsState()
    val sessionUnlocked by vm.sessionUnlocked.collectAsState()
    DisposableEffect(Unit) {
        onDispose { vm.revokeSessionUnlock() }
    }
    SettingsScreenContent(
        settings = settings,
        isSessionUnlocked = sessionUnlocked,
        onNavigate = onNavigate,
        onBack = onBack,
        onVerifyPin = { vm.verifyPin(it) },
        onGrantSessionUnlock = { vm.grantSessionUnlock() },
        onChangePin = { vm.setPinCode(it) },
        onUnlockSettings = { vm.unlockSettings() },
        onUpdateTheme = { vm.updateTheme(it) },
        onUpdateLayout = { vm.updateLayout(it) },
        onUpdateFontSize = { vm.updateFontSize(it) },
        onToggleNightMode = { vm.toggleNightMode() },
        onUpdateLanguage = { vm.updateLanguage(it) },
        onToggleAppVisibility = { vm.toggleAppVisibility(it) },
        onToggleScamProtection = { vm.toggleScamProtection() },
        onToggleFallDetection = { vm.toggleFallDetection() },
        onToggleBatteryAlert = { vm.toggleBatteryAlert() },
        onToggleChargingReminder = { vm.toggleChargingReminder() },
        onToggleShowSosBar = { vm.toggleShowSosBar() },
        onToggleConfirmSpeedDialCall = { vm.toggleConfirmSpeedDialCall() },
        onUpdateSwipeDirection = { vm.updateSwipeDirection(it) },
        onSelectWeatherApp = { vm.setWeatherAppPackage(it) },
        onUpdateUse24HourTime = { vm.updateUse24HourTime(it) },
        onLockSettings = { vm.lockSettings() }
    )
}

@Composable
fun SettingsScreenContent(
    settings: AppSettings,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit,
    onVerifyPin: (String) -> Boolean,
    onUnlockSettings: () -> Unit,
    onUpdateTheme: (AppTheme) -> Unit,
    onUpdateLayout: (LayoutType) -> Unit,
    onUpdateFontSize: (Int) -> Unit,
    onToggleNightMode: () -> Unit,
    onUpdateLanguage: (String) -> Unit,
    onToggleAppVisibility: (String) -> Unit,
    onToggleScamProtection: () -> Unit,
    onToggleFallDetection: () -> Unit,
    onToggleBatteryAlert: () -> Unit,
    onToggleChargingReminder: () -> Unit,
    onLockSettings: () -> Unit,
    onToggleShowSosBar: () -> Unit = {},
    onToggleConfirmSpeedDialCall: () -> Unit = {},
    onUpdateSwipeDirection: (SwipeDirection) -> Unit = {},
    onSelectWeatherApp: (String?) -> Unit = {},
    onUpdateUse24HourTime: (Boolean) -> Unit = {},
    isSessionUnlocked: Boolean = false,
    onGrantSessionUnlock: () -> Unit = {},
    onChangePin: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    
    var showPinScreen by remember { mutableStateOf(false) }
    var enteredPin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }
    var lockoutSeconds by remember { mutableStateOf(SecurityUtils.getPinLockoutRemainingSeconds(context)) }
    var showChangePinDialog by remember { mutableStateOf(false) }
    var lockAfterPinSave by remember { mutableStateOf(false) }
    var showWeatherAppDialog by remember { mutableStateOf(false) }
    
    // Update status
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var updateResult by remember { mutableStateOf<String?>(null) }

    var expandedSection by remember { mutableIntStateOf(0) }

    LaunchedEffect(lockoutSeconds) {
        if (lockoutSeconds > 0) {
            delay(1000L)
            lockoutSeconds = SecurityUtils.getPinLockoutRemainingSeconds(context)
        }
    }

    if (settings.settingsLocked && !isSessionUnlocked && !showPinScreen) {
        LockedSettingsScreen(
            onBack = onBack,
            onUnlockClick = { 
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                showPinScreen = true 
            }
        )
        return
    }

    if (showPinScreen) {
        PinEntryScreen(
            pin = enteredPin,
            hasError = pinError,
            lockoutSeconds = lockoutSeconds,
            onPinChange = { key ->
                if (lockoutSeconds > 0) return@PinEntryScreen
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                when (key) {
                    "⌫" -> if (enteredPin.isNotEmpty()) enteredPin = enteredPin.dropLast(1)
                    "OK" -> {
                        val ok = onVerifyPin(enteredPin)
                        val newLockout = SecurityUtils.recordPinAttempt(context, ok)
                        if (ok) {
                            onGrantSessionUnlock()
                            showPinScreen = false
                            enteredPin = ""
                            pinError = false
                        } else {
                            enteredPin = ""
                            pinError = true
                            lockoutSeconds = newLockout
                        }
                    }
                    else -> if (enteredPin.length < 8) {
                        pinError = false
                        enteredPin += key
                    }
                }
            },
            onCancel = { 
                showPinScreen = false
                enteredPin = ""
                pinError = false
            }
        )
        return
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        ScreenHeader(title = i18n(R.string.beheer_instellingen), onBack = onBack)
        
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()), 
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // --- 1. APPEARANCE & TEXT ---
            ExpandableSettingsSection(
                title = i18n(R.string.inst_sectie_uiterlijk),
                subtitle = i18n(R.string.inst_sectie_uiterlijk_sub),
                icon = Icons.Default.Palette,
                expanded = expandedSection == 0,
                onToggle = { expandedSection = if (expandedSection == 0) -1 else 0 }
            ) {
                SettToggle(
                    label = "🌙 " + i18n(R.string.donkere_modus),
                    checked = settings.theme == AppTheme.CLASSIC
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onUpdateTheme(if (settings.theme == AppTheme.CLASSIC) AppTheme.LIGHT else AppTheme.CLASSIC)
                }

                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)

                Text(i18n(R.string.kleurthema), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(bottom = 8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(AppTheme.LIGHT, AppTheme.CLASSIC, AppTheme.HIGH_CONTRAST).forEach { t ->
                        val selected = settings.theme == t
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    RoundedCornerShape(18.dp)
                                )
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(18.dp)
                                )
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onUpdateTheme(t)
                                }
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                Modifier
                                    .size(24.dp)
                                    .background(
                                        when (t) {
                                            AppTheme.LIGHT -> Color.White
                                            AppTheme.CLASSIC -> Color(0xFF0B1120)
                                            AppTheme.HIGH_CONTRAST -> Color.Black
                                        },
                                        CircleShape
                                    )
                                    .border(
                                        1.5.dp,
                                        if (t == AppTheme.HIGH_CONTRAST) Color(0xFFFACC15) else MaterialTheme.colorScheme.outline,
                                        CircleShape
                                    )
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = when (t) {
                                    AppTheme.LIGHT -> i18n(R.string.licht_thema)
                                    AppTheme.CLASSIC -> i18n(R.string.donker_thema)
                                    AppTheme.HIGH_CONTRAST -> i18n(R.string.contrast)
                                },
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                Text(i18n(R.string.knoppen_indeling), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(bottom = 8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(LayoutType.GRID_2x3 to i18n(R.string.groot), LayoutType.GRID_3x4 to i18n(R.string.compact), LayoutType.GRID_1x1 to i18n(R.string.enorm)).forEach { (type, label) ->
                        val selected = settings.layout == type
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onUpdateLayout(type)
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(18.dp),
                            colors = if (selected) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors()
                        ) {
                            Text(label, fontSize = 14.sp)
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                Text(i18n(R.string.tekstgrootte), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("A", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
                    Slider(
                        value = settings.fontSize.toFloat(),
                        onValueChange = { onUpdateFontSize(it.toInt()) },
                        valueRange = 16f..36f,
                        modifier = Modifier.weight(1f)
                    )
                    Text("A", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                }

                Spacer(Modifier.height(12.dp))

                Text(i18n(R.string.tijdformaat), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(bottom = 8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        false to i18n(R.string.tijd_12_uur),
                        true to i18n(R.string.tijd_24_uur)
                    ).forEach { (is24, label) ->
                        val selected = settings.use24HourTime == is24
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onUpdateUse24HourTime(is24)
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(18.dp),
                            colors = if (selected) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors()
                        ) {
                            Text(label, fontSize = 14.sp, textAlign = TextAlign.Center)
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                SettToggle(i18n(R.string.automatische_nachtmodus), settings.nightModeAuto) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleNightMode()
                }
            }

            // --- 2. HOME & SPEED DIAL ---
            ExpandableSettingsSection(
                title = i18n(R.string.inst_sectie_startscherm),
                subtitle = i18n(R.string.inst_sectie_startscherm_sub),
                icon = Icons.Default.Home,
                expanded = expandedSection == 1,
                onToggle = { expandedSection = if (expandedSection == 1) -1 else 1 }
            ) {
                SettToggle(i18n(R.string.toon_sos_balk), settings.showSosBar) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleShowSosBar()
                }

                SettToggle(i18n(R.string.bevestig_snelkies_bellen), settings.confirmSpeedDialCall) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleConfirmSpeedDialCall()
                }

                Spacer(Modifier.height(10.dp))
                Text(i18n(R.string.veegrichting), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(bottom = 8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        SwipeDirection.HORIZONTAL to i18n(R.string.veeg_links_rechts),
                        SwipeDirection.VERTICAL to i18n(R.string.veeg_omhoog_omlaag)
                    ).forEach { (dir, label) ->
                        val selected = settings.swipeDirection == dir
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onUpdateSwipeDirection(dir)
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(18.dp),
                            colors = if (selected) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors()
                        ) {
                            Text(label, fontSize = 14.sp, textAlign = TextAlign.Center)
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                val weatherAppLabel = remember(settings.weatherAppPackage) {
                    settings.weatherAppPackage?.let { pkg ->
                        com.seniorenlauncher.util.AppLauncher.getAppInfo(context, pkg)?.name
                    } ?: i18n(R.string.ingebouwd_weer)
                }
                SettRow(i18n(R.string.weer_app_kiezen) + " (" + weatherAppLabel + ")") {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    showWeatherAppDialog = true
                }

                HorizontalDivider(Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outlineVariant)

                Text(i18n(R.string.zichtbare_apps), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(bottom = 8.dp))
                ALL_APPS.filter { it.id != "settings" && it.id != "all_apps" }.forEach { app ->
                    SettToggle("${app.emoji} ${app.name}", app.id in settings.visibleApps) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleAppVisibility(app.id)
                    }
                }
            }

            // --- 3. SAFETY & CAREGIVER ---
            ExpandableSettingsSection(
                title = i18n(R.string.inst_sectie_veiligheid),
                subtitle = i18n(R.string.inst_sectie_veiligheid_sub),
                icon = Icons.Default.Security,
                expanded = expandedSection == 2,
                onToggle = { expandedSection = if (expandedSection == 2) -1 else 2 }
            ) {
                SettRow(i18n(R.string.medische_noodinfo_bewerken)) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onNavigate("emergency")
                }
                HorizontalDivider(Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
                SettRow(i18n(R.string.sos_contacten_instellen)) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onNavigate("sos_settings")
                }
                HorizontalDivider(Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
                SettToggle(i18n(R.string.anti_scam_filter), settings.scamProtectionEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleScamProtection()
                }
                SettToggle(i18n(R.string.valdetectie), settings.fallDetectionEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleFallDetection()
                }
                SettToggle(i18n(R.string.batterij_sms_15), settings.batteryAlertEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleBatteryAlert()
                }
                SettToggle(i18n(R.string.oplaadherinnering_22_00), settings.chargingReminderEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggleChargingReminder()
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                SettRow(i18n(R.string.hulp_op_afstand_web)) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onNavigate("remote_support")
                }
                HorizontalDivider(Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
                SettRow("🔑 " + i18n(R.string.beheerders_pin)) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    lockAfterPinSave = false
                    showChangePinDialog = true
                }

                Spacer(Modifier.height(14.dp))

                val hasCustomPin = !settings.pinCode.isNullOrBlank() && settings.pinCode != "1234"
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (settings.settingsLocked) {
                            onUnlockSettings()
                        } else if (!hasCustomPin) {
                            lockAfterPinSave = true
                            showChangePinDialog = true
                        } else {
                            onLockSettings()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (settings.settingsLocked) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                    ),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Icon(if (settings.settingsLocked) Icons.Default.LockOpen else Icons.Default.Lock, null)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        if (settings.settingsLocked) i18n(R.string.menu_ontgrendelen) else i18n(R.string.menu_vergrendelen),
                        fontWeight = FontWeight.Black,
                        fontSize = 18.sp
                    )
                }
            }

            // --- 4. LANGUAGE & APP INFO ---
            ExpandableSettingsSection(
                title = i18n(R.string.inst_sectie_taal_app),
                subtitle = i18n(R.string.inst_sectie_taal_app_sub),
                icon = Icons.Default.Language,
                expanded = expandedSection == 3,
                onToggle = { expandedSection = if (expandedSection == 3) -1 else 3 }
            ) {
                Text(i18n(R.string.taal), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(bottom = 8.dp))
                val languages = listOf("en" to "English", "nl" to "Nederlands", "fr" to "Français", "de" to "Deutsch")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    languages.forEach { (code, name) ->
                        val selected = settings.language == code
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                com.seniorenlauncher.util.LocaleHelper.save(context, code)
                                com.seniorenlauncher.util.Str.refresh(context)
                                onUpdateLanguage(code)
                                (context as? android.app.Activity)?.recreate()
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(18.dp),
                            colors = if (selected) ButtonDefaults.buttonColors() else ButtonDefaults.filledTonalButtonColors(),
                            contentPadding = PaddingValues(4.dp)
                        ) {
                            Text(name, fontSize = 12.sp)
                        }
                    }
                }

                HorizontalDivider(Modifier.padding(vertical = 14.dp), color = MaterialTheme.colorScheme.outlineVariant)

                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text(i18n(R.string.versie, com.seniorenlauncher.BuildConfig.VERSION_NAME), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            scope.launch {
                                isCheckingUpdate = true
                                val updateManager = UpdateManager(context)
                                val release = updateManager.checkForUpdates()
                                if (release != null) {
                                    updateResult = i18n(R.string.nieuwe_versie_gevonden)
                                    updateManager.downloadAndInstall(release, manual = true)
                                } else {
                                    updateResult = i18n(R.string.u_heeft_de_nieuwste_versie)
                                }
                                isCheckingUpdate = false
                            }
                        },
                        enabled = !isCheckingUpdate,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        if (isCheckingUpdate) CircularProgressIndicator(Modifier.size(24.dp), color = MaterialTheme.colorScheme.onPrimary)
                        else Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.SystemUpdate, null)
                            Spacer(Modifier.width(12.dp))
                            Text(i18n(R.string.controleer_op_updates), fontWeight = FontWeight.Black, fontSize = 17.sp)
                        }
                    }
                    updateResult?.let { Text(it, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 12.dp)) }
                }

                HorizontalDivider(Modifier.padding(vertical = 14.dp), color = MaterialTheme.colorScheme.outlineVariant)

                Text(
                    i18n(R.string.senioren_launcher_is_een_open),
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                SettRow(i18n(R.string.privacy_avg_details)) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onNavigate("privacy")
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/PiexlPuck/ClearHome"))
                        context.startActivity(intent)
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.filledTonalButtonColors()
                ) {
                    Icon(Icons.Default.OpenInNew, null)
                    Spacer(Modifier.width(10.dp))
                    Text(i18n(R.string.steun_het_project), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }

            Spacer(Modifier.height(40.dp))
        }
    }

    if (showWeatherAppDialog) {
        WeatherAppPickerDialog(
            selectedPackage = settings.weatherAppPackage,
            onDismiss = { showWeatherAppDialog = false },
            onSelect = { pkg ->
                onSelectWeatherApp(pkg)
                showWeatherAppDialog = false
            }
        )
    }

    if (showChangePinDialog) {
        var newPinInput by remember { mutableStateOf("") }
        var newPinError by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = {
                showChangePinDialog = false
                lockAfterPinSave = false
            },
            title = { Text(i18n(R.string.beheerders_pin), fontWeight = FontWeight.Black) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (lockAfterPinSave) {
                        Text(
                            i18n(R.string.stel_eerst_pin_in),
                            fontSize = 15.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedTextField(
                        value = newPinInput,
                        onValueChange = { value ->
                            if (value.length <= 8 && value.all { it.isDigit() }) {
                                newPinError = false
                                newPinInput = value
                            }
                        },
                        label = { Text("4–8 cijfers / digits") },
                        isError = newPinError,
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword
                        )
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (SecurityUtils.isValidPinFormat(newPinInput)) {
                        onChangePin(newPinInput)
                        if (lockAfterPinSave) {
                            onLockSettings()
                            lockAfterPinSave = false
                        }
                        showChangePinDialog = false
                    } else {
                        newPinError = true
                    }
                }) {
                    Text(i18n(R.string.opslaan_2))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showChangePinDialog = false
                    lockAfterPinSave = false
                }) {
                    Text(i18n(R.string.annuleren))
                }
            }
        )
    }
}

@Composable
fun ExpandableSettingsSection(
    title: String,
    subtitle: String,
    icon: ImageVector,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggle() }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, fontSize = 19.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface)
                    Text(subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(28.dp)
                )
            }
            if (expanded) {
                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(14.dp))
                content()
            }
        }
    }
}

@Composable
fun SettingsGroup(title: String, icon: ImageVector, content: @Composable ColumnScope.() -> Unit) {
    Card(
        Modifier.fillMaxWidth(), 
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(12.dp))
                Text(title, fontSize = 20.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(20.dp))
            content()
        }
    }
}

@Composable
fun SettToggle(label: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onToggle() }.padding(vertical = 12.dp), 
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 18.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = { onToggle() }, scale = 1.2f)
    }
}

@Composable
fun SettRow(label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 18.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface)
        Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(28.dp))
    }
}

@Composable
fun LockedSettingsScreen(onBack: () -> Unit, onUnlockClick: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Default.Lock, null, modifier = Modifier.size(120.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(32.dp))
        Text(i18n(R.string.instellingen_vergrendeld), fontSize = 32.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(16.dp))
        Text(
            i18n(R.string.dit_menu_is_beveiligd_om), 
            fontSize = 20.sp, 
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(48.dp))
        Button(
            onClick = onUnlockClick,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth().height(84.dp)
        ) {
            Text(i18n(R.string.pincode_invoeren), fontSize = 22.sp, fontWeight = FontWeight.Black)
        }
        TextButton(onClick = onBack, modifier = Modifier.padding(top = 24.dp)) {
            Text(i18n(R.string.terug_naar_start), fontSize = 20.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun PinEntryScreen(
    pin: String,
    onPinChange: (String) -> Unit,
    onCancel: () -> Unit,
    hasError: Boolean = false,
    lockoutSeconds: Int = 0
) {
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(i18n(R.string.beheerders_pin), fontSize = 28.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(32.dp))
        if (lockoutSeconds > 0) {
            Text(
                "${lockoutSeconds}s",
                fontSize = 28.sp,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.error
            )
        } else {
            val dotCount = maxOf(4, pin.length)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(dotCount) { i ->
                    Box(
                        Modifier
                            .size(24.dp)
                            .background(
                                when {
                                    hasError -> MaterialTheme.colorScheme.error
                                    pin.length > i -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.outlineVariant
                                },
                                CircleShape
                            )
                    )
                }
            }
        }
        Spacer(Modifier.height(48.dp))
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            val keys = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("⌫", "0", "OK")
            )
            keys.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    row.forEach { key ->
                        Surface(
                            onClick = { onPinChange(key) },
                            enabled = lockoutSeconds == 0,
                            shape = CircleShape,
                            color = if (key == "OK") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            border = if (key != "OK") BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant) else null,
                            modifier = Modifier.size(80.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    key,
                                    fontSize = if (key == "OK") 24.sp else 32.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (key == "OK") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(32.dp))
        TextButton(onClick = onCancel) {
            Text(i18n(R.string.annuleren), fontSize = 22.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
fun Switch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    scale: Float = 1f,
    enabled: Boolean = true
) {
    androidx.compose.material3.Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier.scale(scale),
        enabled = enabled
    )
}

@Preview(showBackground = true)
@Composable
fun SettingsScreenPreview() {
    SeniorenLauncherTheme {
        SettingsScreenContent(
            settings = AppSettings(),
            onNavigate = {},
            onBack = {},
            onVerifyPin = { true },
            onUnlockSettings = {},
            onUpdateTheme = {},
            onUpdateLayout = {},
            onUpdateFontSize = {},
            onToggleNightMode = {},
            onUpdateLanguage = {},
            onToggleAppVisibility = {},
            onToggleScamProtection = {},
            onToggleFallDetection = {},
            onToggleBatteryAlert = {},
            onToggleChargingReminder = {},
            onLockSettings = {},
            onToggleShowSosBar = {},
            onToggleConfirmSpeedDialCall = {}
        )
    }
}
