package com.seniorenlauncher.ui.screens
import com.seniorenlauncher.R
import com.seniorenlauncher.util.i18n

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.seniorenlauncher.LauncherApp
import com.seniorenlauncher.data.model.*
import com.seniorenlauncher.service.NotificationListener
import com.seniorenlauncher.service.SOSService
import com.seniorenlauncher.ui.components.*
import com.seniorenlauncher.ui.screens.home.*
import com.seniorenlauncher.ui.theme.SeniorenLauncherTheme
import com.seniorenlauncher.util.AppLauncher
import com.seniorenlauncher.util.CallHelper
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.max

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(onNavigate: (String) -> Unit, settingsVm: SettingsViewModel) {
    val context = LocalContext.current
    val homeVm: HomeViewModel = viewModel()
    val uiState by homeVm.state.collectAsState()
    
    val activeNotifications by NotificationListener.activeNotificationsFlow.collectAsState()
    val badgeCounts by NotificationListener.notifications.collectAsState()
    
    val weatherVm: WeatherViewModel = viewModel()
    val weatherData by weatherVm.currentWeather.collectAsState()
    
    // Sync weather data to homeViewModel
    LaunchedEffect(weatherData) {
        homeVm.setWeatherData(weatherData)
    }

    var showAppPickerFor by remember { mutableStateOf<String?>(null) }
    var editingAppId by remember { mutableStateOf<String?>(null) }
    var movingAppId by remember { mutableStateOf<String?>(null) }
    var editingContactId by remember { mutableStateOf<Long?>(null) }
    var showAddContactDialog by remember { mutableStateOf(false) }
    var confirmCallContact by remember { mutableStateOf<QuickContact?>(null) }
    var pendingPinAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showWifiDialog by remember { mutableStateOf(false) }
    var showBluetoothDialog by remember { mutableStateOf(false) }
    var showSOSCountdown by remember { mutableStateOf(false) }

    HomeScreenContent(
        settings = uiState.settings,
        allVisibleApps = uiState.allVisibleApps,
        speedDialContacts = uiState.speedDialContacts,
        weatherData = uiState.weatherData,
        activeNotificationsCount = activeNotifications.size,
        badgeCounts = badgeCounts,
        pendingMedsCount = uiState.pendingMedsCount,
        movingAppId = movingAppId,
        onCancelMove = { movingAppId = null },
        onMoveTargetClick = { targetAppId ->
            val currentMoving = movingAppId
            if (currentMoving != null) {
                if (currentMoving == targetAppId) {
                    movingAppId = null
                } else {
                    val orderedIds = uiState.allVisibleApps.map { it.id }
                    val targetIdx = orderedIds.indexOf(targetAppId)
                    if (targetIdx != -1) {
                        settingsVm.moveAppToPosition(currentMoving, orderedIds, targetIdx)
                    }
                }
            }
        },
        onNavigate = onNavigate,
        onAddApp = {
            if (uiState.settings.settingsLocked) {
                pendingPinAction = { showAppPickerFor = "new" }
            } else {
                showAppPickerFor = "new"
            }
        },
        onAppLongClick = { id ->
            if (uiState.settings.settingsLocked) {
                pendingPinAction = { editingAppId = id }
            } else {
                editingAppId = id
            }
        },
        onContactClick = { contact ->
            if (uiState.settings.confirmSpeedDialCall) {
                confirmCallContact = contact
            } else {
                CallHelper.placeDirectCall(context, contact.phoneNumber)
            }
        },
        onContactLongClick = { contact ->
            if (uiState.settings.settingsLocked) {
                pendingPinAction = { editingContactId = contact.id }
            } else {
                editingContactId = contact.id
            }
        },
        onAddContact = {
            if (uiState.settings.settingsLocked) {
                pendingPinAction = { showAddContactDialog = true }
            } else {
                showAddContactDialog = true
            }
        },
        onSettingsClick = {
            if (uiState.settings.settingsLocked) {
                pendingPinAction = {
                    settingsVm.grantSessionUnlock()
                    onNavigate("settings")
                }
            } else {
                onNavigate("settings")
            }
        },
        onWifiClick = { showWifiDialog = true },
        onBluetoothClick = { showBluetoothDialog = true },
        onSOSClick = { showSOSCountdown = true }
    )

    if (showAppPickerFor != null) {
        val pickerAppId = showAppPickerFor!!
        AppPickerDialog(
            appId = pickerAppId,
            onDismiss = { showAppPickerFor = null },
            onAppsSelected = { pkgs: List<String> ->
                val newMappings = mutableMapOf<String, String>()
                pkgs.forEach { pkg ->
                    val newId = "mapped_${System.currentTimeMillis()}_${pkg.hashCode()}"
                    newMappings[newId] = pkg
                }
                settingsVm.addAppMappingsBulk(newMappings)
                showAppPickerFor = null
            },
            onRemove = {
                settingsVm.removeOrHideAppTile(pickerAppId)
                showAppPickerFor = null
            }
        )
    }

    editingAppId?.let { appId ->
        val orderedIds = uiState.allVisibleApps.map { it.id }
        val currentIndex = orderedIds.indexOf(appId)
        val app = uiState.allVisibleApps.getOrNull(currentIndex)
        if (app != null) {
            TileOptionsDialog(
                appName = app.name,
                appId = app.id,
                currentColor = uiState.settings.tileColors[app.id],
                onStartMove = {
                    movingAppId = app.id
                    editingAppId = null
                },
                onColorSelected = { color -> settingsVm.setTileColor(app.id, color) },
                onHideOrRemove = {
                    settingsVm.removeOrHideAppTile(app.id)
                    editingAppId = null
                },
                onDismiss = { editingAppId = null }
            )
        } else {
            editingAppId = null
        }
    }

    if (showAddContactDialog) {
        SpeedDialEditorDialog(
            existing = null,
            canMoveEarlier = false,
            canMoveLater = false,
            onMoveEarlier = {},
            onMoveLater = {},
            onSave = { contact ->
                homeVm.saveSpeedDialContact(contact)
                showAddContactDialog = false
            },
            onDelete = null,
            onDismiss = { showAddContactDialog = false }
        )
    }

    editingContactId?.let { contactId ->
        val contacts = uiState.speedDialContacts
        val currentIdx = contacts.indexOfFirst { it.id == contactId }
        val contact = contacts.getOrNull(currentIdx)
        if (contact != null) {
            SpeedDialEditorDialog(
                existing = contact,
                canMoveEarlier = currentIdx > 0,
                canMoveLater = currentIdx in 0 until contacts.lastIndex,
                onMoveEarlier = { homeVm.moveSpeedDialContact(contact.id, -1) },
                onMoveLater = { homeVm.moveSpeedDialContact(contact.id, +1) },
                onSave = { updated ->
                    homeVm.saveSpeedDialContact(updated)
                    editingContactId = null
                },
                onDelete = {
                    homeVm.deleteSpeedDialContact(contact)
                    editingContactId = null
                },
                onDismiss = { editingContactId = null }
            )
        } else {
            editingContactId = null
        }
    }

    confirmCallContact?.let { contact ->
        CallConfirmDialog(
            contact = contact,
            onConfirm = {
                confirmCallContact = null
                CallHelper.placeDirectCall(context, contact.phoneNumber)
            },
            onDismiss = { confirmCallContact = null }
        )
    }
    
    if (pendingPinAction != null) {
        PinDialog(
            correctPin = uiState.settings.pinCode ?: "1234",
            onDismiss = { pendingPinAction = null },
            onSuccess = { 
                val action = pendingPinAction
                pendingPinAction = null
                action?.invoke()
            }
        )
    }

    if (showWifiDialog) {
        WifiDialog(onDismiss = { showWifiDialog = false })
    }

    if (showBluetoothDialog) {
        BluetoothDialog(onDismiss = { showBluetoothDialog = false })
    }

    if (showSOSCountdown) {
        SOSCountdownDialog(
            onDismiss = { showSOSCountdown = false },
            onConfirm = {
                showSOSCountdown = false
                val intent = Intent(context, SOSService::class.java)
                context.startForegroundService(intent)
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreenContent(
    settings: AppSettings,
    allVisibleApps: List<HomeApp>,
    speedDialContacts: List<QuickContact>,
    weatherData: WeatherData? = null,
    activeNotificationsCount: Int,
    badgeCounts: Map<String, Int>,
    pendingMedsCount: Int,
    movingAppId: String? = null,
    onCancelMove: () -> Unit = {},
    onMoveTargetClick: (String) -> Unit = {},
    onNavigate: (String) -> Unit,
    onAddApp: () -> Unit,
    onAppLongClick: (String) -> Unit,
    onContactClick: (QuickContact) -> Unit,
    onContactLongClick: (QuickContact) -> Unit,
    onAddContact: () -> Unit,
    onSettingsClick: () -> Unit,
    onWifiClick: () -> Unit,
    onBluetoothClick: () -> Unit,
    onSOSClick: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    
    // --- Dynamic Layout Logic ---
    val cols = when (settings.layout) {
        LayoutType.GRID_1x1 -> 1
        LayoutType.GRID_2x3 -> 2
        LayoutType.GRID_3x4 -> 3
    }
    
    val appsPerPage = when (settings.layout) {
        LayoutType.GRID_1x1 -> 1
        LayoutType.GRID_2x3 -> 6
        LayoutType.GRID_3x4 -> 12
    }

    val appPageCount = max(1, ceil((allVisibleApps.size + 1).toDouble() / appsPerPage.toDouble()).toInt())
    val speedDialPageCount = max(1, ceil((speedDialContacts.size + 1).toDouble() / appsPerPage.toDouble()).toInt())
    val totalPageCount = appPageCount + speedDialPageCount
    val pagerState = rememberPagerState(pageCount = { totalPageCount })
    val isSpeedDialSection = pagerState.currentPage >= appPageCount

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (settings.showSosBar) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    HomeSOSButton(
                        onClick = onSOSClick
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Top Bar: Compact Glanceable Hero Card
            val openWeather: () -> Unit = {
                val extPkg = settings.weatherAppPackage
                if (!extPkg.isNullOrBlank() && AppLauncher.getAppInfo(context, extPkg) != null) {
                    AppLauncher.launchApp(context, extPkg)
                } else {
                    onNavigate("weather")
                }
            }
            HomeTopBar(
                notificationCount = activeNotificationsCount,
                weatherData = weatherData,
                onNotificationsClick = { onNavigate("notifications") },
                onWeatherClick = openWeather,
                onWifiClick = onWifiClick
            )

            // Big Apps / Speed Dial Switcher Tabs
            HomeModeSwitcher(
                isSpeedDial = isSpeedDialSection,
                speedDialCount = speedDialContacts.size,
                onSelectApps = {
                    scope.launch { pagerState.animateScrollToPage(0) }
                },
                onSelectSpeedDial = {
                    scope.launch { pagerState.animateScrollToPage(appPageCount) }
                }
            )

            if (movingAppId != null) {
                val movingName = allVisibleApps.find { it.id == movingAppId }?.name ?: ""
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.OpenWith, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Text(
                            text = i18n(R.string.bezig_met_verplaatsen, movingName),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = onCancelMove,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(i18n(R.string.klaar), fontWeight = FontWeight.Black, fontSize = 14.sp)
                        }
                    }
                }
            }

            // Status Card: Alleen nog voor Medicijnen
            if (pendingMedsCount > 0) {
                HomeStatusCard(
                    pendingMedsCount = pendingMedsCount,
                    onMedsClick = { onNavigate("meds") }
                )
            }

            // Unified Apps + Speed Dial Pager with adaptive tile sizing
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val gap = 14.dp
                val rows = max(1, ceil(appsPerPage.toDouble() / cols).toInt())
                val defaultTileH = if (settings.layout == LayoutType.GRID_3x4) 120.dp else 168.dp
                val availableH = (maxHeight - 16.dp).coerceAtLeast(120.dp)
                val fitAll = (availableH - gap * (rows - 1)) / rows
                val minTileH = if (settings.swipeDirection == SwipeDirection.VERTICAL) 84.dp else 96.dp
                val tileH = fitAll.coerceIn(minTileH, defaultTileH)

                val pageContent: @Composable (Int) -> Unit = { pageIndex ->
                    if (pageIndex < appPageCount) {
                        val startIdx = pageIndex * appsPerPage

                        LazyVerticalGrid(
                            columns = GridCells.Fixed(cols),
                            modifier = Modifier.fillMaxSize(),
                            userScrollEnabled = settings.swipeDirection != SwipeDirection.VERTICAL,
                            verticalArrangement = Arrangement.spacedBy(gap),
                            horizontalArrangement = Arrangement.spacedBy(gap)
                        ) {
                            val endIdx = Math.min(startIdx + appsPerPage, allVisibleApps.size)
                            if (startIdx < allVisibleApps.size) {
                                val pageApps = allVisibleApps.subList(startIdx, endIdx)
                                items(pageApps, key = { it.id }) { app ->
                                    BigButton(
                                        emoji = app.emoji,
                                        icon = app.icon,
                                        vectorIcon = app.vectorIcon,
                                        label = app.name,
                                        color = app.color,
                                        small = settings.layout == LayoutType.GRID_3x4,
                                        heightOverride = tileH,
                                        isMoving = movingAppId == app.id,
                                        badge = if (app.id == "sms" || app.id == "phone") {
                                            NotificationListener.getBadgeCountByAppId(app.id, settings.appMappings, badgeCounts)
                                        } else 0,
                                        weatherText = app.weatherOverlay,
                                        onClick = {
                                            if (movingAppId != null) {
                                                onMoveTargetClick(app.id)
                                            } else {
                                                when {
                                                    app.id == "camera" -> AppLauncher.openSystemCamera(context)
                                                    app.id == "wifi" -> onWifiClick()
                                                    app.id == "bluetooth" -> onBluetoothClick()
                                                    app.id == "weather" -> openWeather()
                                                    app.id == "remote_support" -> onNavigate("remote_support")
                                                    app.id == "settings" -> onSettingsClick()
                                                    app.id.startsWith("mapped_") -> {
                                                        val pkg = settings.appMappings[app.id]
                                                        if (pkg != null) AppLauncher.launchApp(context, pkg)
                                                    }
                                                    else -> onNavigate(app.id)
                                                }
                                            }
                                        },
                                        onLongClick = { onAppLongClick(app.id) }
                                    )
                                }
                            }

                            val addBtnIdx = allVisibleApps.size
                            val start = startIdx
                            val limit = startIdx + appsPerPage

                            if (addBtnIdx in start until limit) {
                                item {
                                    BigButton(
                                        vectorIcon = Icons.Default.AddCircleOutline,
                                        label = i18n(R.string.toevoegen),
                                        color = Color(0xFF475569),
                                        small = settings.layout == LayoutType.GRID_3x4,
                                        heightOverride = tileH,
                                        onClick = onAddApp
                                    )
                                }
                            }
                        }
                    } else {
                        val dialPage = pageIndex - appPageCount
                        val startIdx = dialPage * appsPerPage

                        Column(Modifier.fillMaxSize()) {
                            if (speedDialContacts.isEmpty() && dialPage == 0) {
                                Text(
                                    text = i18n(R.string.snelkies_leeg_hint),
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 10.dp)
                                )
                            }

                            LazyVerticalGrid(
                                columns = GridCells.Fixed(cols),
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                userScrollEnabled = settings.swipeDirection != SwipeDirection.VERTICAL,
                                verticalArrangement = Arrangement.spacedBy(gap),
                                horizontalArrangement = Arrangement.spacedBy(gap)
                            ) {
                                val endIdx = Math.min(startIdx + appsPerPage, speedDialContacts.size)
                                if (startIdx < speedDialContacts.size) {
                                    val pageContacts = speedDialContacts.subList(startIdx, endIdx)
                                    items(pageContacts, key = { "contact_${it.id}" }) { contact ->
                                        SpeedDialTile(
                                            contact = contact,
                                            heightOverride = tileH,
                                            small = settings.layout == LayoutType.GRID_3x4,
                                            onClick = { onContactClick(contact) },
                                            onLongClick = { onContactLongClick(contact) }
                                        )
                                    }
                                }

                                val addContactIdx = speedDialContacts.size
                                val start = startIdx
                                val limit = startIdx + appsPerPage
                                if (addContactIdx in start until limit) {
                                    item {
                                        BigButton(
                                            vectorIcon = Icons.Default.PersonAdd,
                                            label = i18n(R.string.snelkies_contact_toevoegen),
                                            color = Color(0xFF059669),
                                            small = settings.layout == LayoutType.GRID_3x4,
                                            heightOverride = tileH,
                                            onClick = onAddContact
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (settings.swipeDirection == SwipeDirection.VERTICAL) {
                    VerticalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        pageSpacing = 24.dp,
                        beyondViewportPageCount = 1,
                        flingBehavior = PagerDefaults.flingBehavior(
                            state = pagerState,
                            snapPositionalThreshold = 0.35f
                        )
                    ) { pageIndex ->
                        pageContent(pageIndex)
                    }
                } else {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        pageSpacing = 24.dp,
                        beyondViewportPageCount = 1
                    ) { pageIndex ->
                        pageContent(pageIndex)
                    }
                }
            }

            if (totalPageCount > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(totalPageCount) { idx ->
                        val active = pagerState.currentPage == idx
                        val dotColor = when {
                            active && idx >= appPageCount -> MaterialTheme.colorScheme.secondary
                            active -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                        }
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .size(if (active) 10.dp else 7.dp)
                                .background(
                                    color = dotColor,
                                    shape = CircleShape
                                )
                        )
                    }
                }
            }
        }
    }
}

@Preview(showSystemUi = true)
@Composable
fun PreviewHomeScreen() {
    SeniorenLauncherTheme {
        HomeScreenContent(
            settings = AppSettings(
                layout = LayoutType.GRID_2x3,
                visibleApps = setOf("phone", "sms", "camera", "photos", "meds", "weather", "wifi")
            ),
            allVisibleApps = emptyList(),
            speedDialContacts = emptyList(),
            activeNotificationsCount = 2,
            badgeCounts = mapOf("sms" to 1),
            pendingMedsCount = 1,
            onNavigate = {},
            onAddApp = {},
            onAppLongClick = {},
            onContactClick = {},
            onContactLongClick = {},
            onAddContact = {},
            onSettingsClick = {},
            onWifiClick = {},
            onBluetoothClick = {},
            onSOSClick = {}
        )
    }
}
