package com.seniorenlauncher.ui.screens.home
import com.seniorenlauncher.R
import com.seniorenlauncher.util.i18n

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.text.style.TextAlign
import com.seniorenlauncher.util.PermissionUtils
import kotlinx.coroutines.delay
import android.media.ToneGenerator
import android.media.AudioManager
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.seniorenlauncher.util.AppLauncher
import com.seniorenlauncher.util.InstalledApp
import com.seniorenlauncher.util.SecurityUtils

import androidx.compose.ui.tooling.preview.Preview
import com.seniorenlauncher.ui.theme.SeniorenLauncherTheme

@Preview(showBackground = true)
@Composable
fun PreviewPinDialog() {
    SeniorenLauncherTheme {
        PinDialog(correctPin = "1234", onDismiss = {}, onSuccess = {})
    }
}

@Preview(showBackground = true)
@Composable
fun PreviewAppPickerDialog() {
    SeniorenLauncherTheme {
        AppPickerDialog(
            appId = "new",
            onDismiss = {},
            onAppsSelected = {},
            onRemove = {}
        )
    }
}

@Composable
fun PinDialog(
    correctPin: String,
    onDismiss: () -> Unit,
    onSuccess: () -> Unit
) {
    val context = LocalContext.current
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    var lockoutSeconds by remember { mutableStateOf(SecurityUtils.getPinLockoutRemainingSeconds(context)) }
    val scrollState = rememberScrollState()

    LaunchedEffect(lockoutSeconds) {
        if (lockoutSeconds > 0) {
            delay(1000L)
            lockoutSeconds = SecurityUtils.getPinLockoutRemainingSeconds(context)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            shape = RoundedCornerShape(32.dp),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .padding(8.dp),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                Modifier
                    .padding(24.dp)
                    .verticalScroll(scrollState),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(i18n(R.string.beveiligde_instellingen), fontSize = 22.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface)
                
                Spacer(Modifier.height(24.dp))
                
                Surface(
                    modifier = Modifier.fillMaxWidth().height(80.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            if (lockoutSeconds > 0) "${lockoutSeconds}s" else input.replace(Regex("."), "●").ifEmpty { " " },
                            fontSize = if (lockoutSeconds > 0) 24.sp else 32.sp,
                            letterSpacing = if (lockoutSeconds > 0) 2.sp else 8.sp,
                            fontWeight = FontWeight.Black,
                            color = if (error || lockoutSeconds > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                
                Spacer(Modifier.height(24.dp))
                
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("C", "0", "OK")
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    rows.forEach { rowKeys ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            rowKeys.forEach { key ->
                                val interactionSource = remember { MutableInteractionSource() }
                                val pressed by interactionSource.collectIsPressedAsState()
                                val scale by animateFloatAsState(
                                    targetValue = if (pressed) 0.92f else 1f,
                                    animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
                                    label = "scale"
                                )

                                Button(
                                    onClick = {
                                        if (lockoutSeconds > 0) return@Button
                                        when (key) {
                                            "C" -> if (input.isNotEmpty()) input = input.dropLast(1)
                                            "OK" -> {
                                                val ok = SecurityUtils.verifyPin(input, correctPin)
                                                val newLockout = SecurityUtils.recordPinAttempt(context, ok)
                                                if (ok) {
                                                    onSuccess()
                                                } else {
                                                    error = true
                                                    input = ""
                                                    lockoutSeconds = newLockout
                                                }
                                            }
                                            else -> {
                                                if (input.length < 8) {
                                                    error = false
                                                    input += key
                                                }
                                            }
                                        }
                                    },
                                    enabled = lockoutSeconds == 0,
                                    interactionSource = interactionSource,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(80.dp)
                                        .scale(scale),
                                    shape = RoundedCornerShape(24.dp),
                                    contentPadding = PaddingValues(0.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (key == "OK") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = if (key == "OK") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    ),
                                    border = if (key != "OK") BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null
                                ) {
                                    Text(key, fontSize = 24.sp, fontWeight = FontWeight.Black)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AppPickerDialog(
    appId: String,
    onDismiss: () -> Unit,
    onAppsSelected: (List<String>) -> Unit,
    onRemove: () -> Unit
) {
    val context = LocalContext.current
    val installedApps by produceState<List<InstalledApp>>(initialValue = emptyList(), context) {
        value = AppLauncher.getInstalledApps(context, includeIcons = true)
    }
    var searchQuery by remember { mutableStateOf("") }
    val selectedPackages = remember { mutableStateListOf<String>() }

    val filteredApps = remember(searchQuery, installedApps) {
        if (searchQuery.isEmpty()) installedApps
        else installedApps.filter { it.name.contains(searchQuery, ignoreCase = true) }
    }
    
    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(32.dp),
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.9f).padding(16.dp),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(24.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(i18n(R.string.kies_apps), fontSize = 24.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface)
                    if (appId.startsWith("mapped_")) {
                        val interactionSource = remember { MutableInteractionSource() }
                        val pressed by interactionSource.collectIsPressedAsState()
                        val scale by animateFloatAsState(
                            targetValue = if (pressed) 0.94f else 1f,
                            animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f)
                        )
                        TextButton(
                            onClick = onRemove,
                            interactionSource = interactionSource,
                            modifier = Modifier.scale(scale)
                        ) {
                            Text(i18n(R.string.verwijderen_3), color = Color(0xFFEF4444), fontWeight = FontWeight.Black)
                        }
                    }
                }
                
                Spacer(Modifier.height(16.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(i18n(R.string.zoek_app), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                    leadingIcon = { Icon(Icons.Default.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )

                Spacer(Modifier.height(16.dp))
                
                LazyColumn(Modifier.weight(1f)) {
                    items(filteredApps) { app ->
                        val isSelected = selectedPackages.contains(app.packageName)
                        val interactionSource = remember { MutableInteractionSource() }
                        val pressed by interactionSource.collectIsPressedAsState()
                        val scale by animateFloatAsState(
                            targetValue = if (pressed) 0.98f else 1f,
                            animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f)
                        )

                        Row(
                            Modifier
                                .fillMaxWidth()
                                .scale(scale)
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (isSelected) Color.White.copy(alpha = 0.05f) else Color.Transparent)
                                .clickable(interactionSource = interactionSource, indication = null) { 
                                    if (isSelected) selectedPackages.remove(app.packageName)
                                    else selectedPackages.add(app.packageName)
                                }
                                .padding(vertical = 12.dp, horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = isSelected,
                                onCheckedChange = null,
                                colors = CheckboxDefaults.colors(checkedColor = Color(0xFF3B82F6))
                            )
                            Spacer(Modifier.width(12.dp))
                            if (app.icon != null) {
                                AsyncImage(
                                    model = app.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(16.dp))
                                )
                            }
                            Spacer(Modifier.width(16.dp))
                            Text(app.name, fontSize = 20.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
                
                Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val cancelInteractionSource = remember { MutableInteractionSource() }
                    val cancelPressed by cancelInteractionSource.collectIsPressedAsState()
                    val cancelScale by animateFloatAsState(
                        targetValue = if (cancelPressed) 0.94f else 1f,
                        animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f)
                    )

                    OutlinedButton(
                        onClick = onDismiss, 
                        interactionSource = cancelInteractionSource,
                        modifier = Modifier.weight(1f).height(80.dp).scale(cancelScale),
                        shape = RoundedCornerShape(40.dp),
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
                    ) {
                        Text(i18n(R.string.annuleren), fontWeight = FontWeight.Black)
                    }

                    val addInteractionSource = remember { MutableInteractionSource() }
                    val addPressed by addInteractionSource.collectIsPressedAsState()
                    val addScale by animateFloatAsState(
                        targetValue = if (addPressed) 0.94f else 1f,
                        animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f)
                    )

                    Button(
                        onClick = { onAppsSelected(selectedPackages.toList()) }, 
                        interactionSource = addInteractionSource,
                        modifier = Modifier.weight(1f).height(80.dp).scale(addScale),
                        enabled = selectedPackages.isNotEmpty(),
                        shape = RoundedCornerShape(40.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3B82F6))
                    ) {
                        Text(i18n(R.string.voeg_toe), fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}

@Composable
fun WifiDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val wifiManager = remember { context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager }
    
    var hasPermission by remember { mutableStateOf(PermissionUtils.hasWifiPermissions(context)) }
    
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasPermission = results.values.all { it }
    }

    if (!hasPermission) {
        PermissionRequestDialog(
            title = i18n(R.string.wifi_toegang),
            description = i18n(R.string.om_wifi_informatie_te_kunnen),
            onDismiss = onDismiss,
            onGrant = {
                permissionLauncher.launch(PermissionUtils.getRequiredWifiPermissions().toTypedArray())
            }
        )
        return
    }

    val isWifiEnabled = remember { wifiManager.isWifiEnabled }
    val connectivityManager = remember {
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    }
    val capabilities = remember { connectivityManager.getNetworkCapabilities(connectivityManager.activeNetwork) }
    val wifiInfo = if (isWifiEnabled) wifiManager.connectionInfo else null
    val hasWifiTransport = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
    val isWifiConnected = isWifiEnabled && hasWifiTransport && wifiInfo != null && wifiInfo.networkId != -1
    val signalLevel = if (isWifiConnected && wifiInfo != null) {
        WifiManager.calculateSignalLevel(wifiInfo.rssi, 5)
    } else 0

    val rawSsid = wifiInfo?.ssid?.removeSurrounding("\"")?.trim().orEmpty()
    val ssid = if (rawSsid.isEmpty() || rawSsid.equals("<unknown ssid>", ignoreCase = true)) {
        i18n(R.string.wifi)
    } else {
        rawSsid
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(32.dp),
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                Modifier.padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(i18n(R.string.wifi_verbinding), fontSize = 28.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(24.dp))
                
                val wifiIcon = when {
                    !isWifiEnabled || !isWifiConnected -> Icons.Default.WifiOff
                    signalLevel <= 1 -> Icons.Default.Wifi1Bar
                    signalLevel == 2 -> Icons.Default.Wifi2Bar
                    else -> Icons.Default.Wifi
                }

                Icon(
                    wifiIcon,
                    contentDescription = null,
                    modifier = Modifier.size(100.dp),
                    tint = when {
                        !isWifiEnabled -> Color.Gray
                        !isWifiConnected -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.primary
                    }
                )
                
                Spacer(Modifier.height(24.dp))
                
                when {
                    !isWifiEnabled -> {
                        Text(
                            i18n(R.string.uw_wifi_staat_uit),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    !isWifiConnected -> {
                        Text(
                            i18n(R.string.niet_verbonden),
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Black,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            i18n(R.string.niet_verbonden_wifi_sub),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    else -> {
                        Text(
                            i18n(R.string.verbonden_met),
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            ssid,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Black,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        
                        val strengthText = when(signalLevel) {
                            0 -> i18n(R.string.geen_signaal)
                            1 -> i18n(R.string.zwak_signaal)
                            2 -> i18n(R.string.matig_signaal)
                            3 -> i18n(R.string.goed_signaal)
                            else -> i18n(R.string.uitstekend_signaal)
                        }
                        Text(
                            i18n(R.string.signaalsterkte, strengthText),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
                
                Spacer(Modifier.height(32.dp))
                
                val settingsInteractionSource = remember { MutableInteractionSource() }
                val settingsPressed by settingsInteractionSource.collectIsPressedAsState()
                val settingsScale by animateFloatAsState(
                    targetValue = if (settingsPressed) 0.94f else 1f,
                    animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f)
                )

                Button(
                    onClick = {
                        AppLauncher.openWifiSettings(context)
                        onDismiss()
                    },
                    interactionSource = settingsInteractionSource,
                    modifier = Modifier.fillMaxWidth().height(80.dp).scale(settingsScale),
                    shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text(i18n(R.string.wifi_instellingen), fontSize = 20.sp, fontWeight = FontWeight.Black)
                }
                
                Spacer(Modifier.height(16.dp))
                
                val backInteractionSource = remember { MutableInteractionSource() }
                val backPressed by backInteractionSource.collectIsPressedAsState()
                val backScale by animateFloatAsState(
                    targetValue = if (backPressed) 0.94f else 1f,
                    animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f)
                )

                OutlinedButton(
                    onClick = onDismiss,
                    interactionSource = backInteractionSource,
                    modifier = Modifier.fillMaxWidth().height(80.dp).scale(backScale),
                    shape = RoundedCornerShape(28.dp),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
                ) {
                    Text(i18n(R.string.terug_2), fontSize = 18.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

@Composable
fun PermissionRequestDialog(
    title: String,
    description: String,
    onDismiss: () -> Unit,
    onGrant: () -> Unit
) {
    val context = LocalContext.current
    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(32.dp),
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                Modifier.padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    Icons.Default.Security,
                    contentDescription = null,
                    modifier = Modifier.size(80.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(24.dp))
                Text(title.uppercase(), fontSize = 26.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(16.dp))
                Text(
                    description,
                    fontSize = 18.sp,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(32.dp))

                val grantInteractionSource = remember { MutableInteractionSource() }
                val grantPressed by grantInteractionSource.collectIsPressedAsState()
                val grantScale by animateFloatAsState(
                    targetValue = if (grantPressed) 0.94f else 1f,
                    animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f)
                )

                Button(
                    onClick = onGrant,
                    interactionSource = grantInteractionSource,
                    modifier = Modifier.fillMaxWidth().height(80.dp).scale(grantScale),
                    shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text(i18n(R.string.toestaan_2), fontSize = 20.sp, fontWeight = FontWeight.Black)
                }
                Spacer(Modifier.height(16.dp))

                TextButton(onClick = {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                    context.startActivity(intent)
                }) {
                    Text(i18n(R.string.handmatig_instellen), fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
                }
                TextButton(onClick = onDismiss) {
                    Text(i18n(R.string.annuleren), color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

@Composable
fun SOSCountdownDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val context = LocalContext.current
    var confirmed by remember { mutableStateOf(false) }
    var secondsLeft by remember { mutableIntStateOf(5) }
    var hasPermission by remember { mutableStateOf(PermissionUtils.hasSosPermissions(context)) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasPermission = results.values.all { it }
    }

    if (!hasPermission) {
        PermissionRequestDialog(
            title = "SOS Toegang",
            description = i18n(R.string.om_hulp_te_kunnen_inschakelen_2),
            onDismiss = onDismiss,
            onGrant = {
                permissionLauncher.launch(PermissionUtils.getRequiredSosPermissions().toTypedArray())
            }
        )
        return
    }
    
    LaunchedEffect(confirmed) {
        if (!confirmed) return@LaunchedEffect
        val toneG = ToneGenerator(AudioManager.STREAM_ALARM, 100)
        while (secondsLeft > 0) {
            toneG.startTone(ToneGenerator.TONE_CDMA_PIP, 200)
            delay(1000)
            secondsLeft--
        }
        onConfirm()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnBackPress = !confirmed, dismissOnClickOutside = false)
    ) {
        Card(
            shape = RoundedCornerShape(40.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFEF4444)),
            border = BorderStroke(2.dp, Color.White.copy(alpha = 0.2f)),
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        ) {
            Column(
                Modifier.padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    Icons.Default.Warning,
                    contentDescription = null,
                    modifier = Modifier.size(if (confirmed) 120.dp else 88.dp),
                    tint = Color.White
                )
                
                Spacer(Modifier.height(20.dp))

                if (!confirmed) {
                    Text(
                        i18n(R.string.sos_bevestig_titel),
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        i18n(R.string.sos_bevestig_tekst),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.9f),
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(28.dp))
                    Button(
                        onClick = { confirmed = true },
                        modifier = Modifier.fillMaxWidth().height(84.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFFEF4444)),
                        shape = RoundedCornerShape(32.dp)
                    ) {
                        Text(i18n(R.string.ja_start_sos), fontSize = 22.sp, fontWeight = FontWeight.Black)
                    }
                    Spacer(Modifier.height(14.dp))
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth().height(72.dp),
                        border = BorderStroke(2.dp, Color.White),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        shape = RoundedCornerShape(32.dp)
                    ) {
                        Text(i18n(R.string.annuleren), fontSize = 20.sp, fontWeight = FontWeight.Black)
                    }
                } else {
                    Text(
                        i18n(R.string.sos_alarm_wordt_verstuurd_over),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    
                    Spacer(Modifier.height(16.dp))
                    
                    Text(
                        "$secondsLeft",
                        fontSize = 140.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )
                    
                    Spacer(Modifier.height(32.dp))
                    
                    val stopInteractionSource = remember { MutableInteractionSource() }
                    val stopPressed by stopInteractionSource.collectIsPressedAsState()
                    val stopScale by animateFloatAsState(
                        targetValue = if (stopPressed) 0.94f else 1f,
                        animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f)
                    )

                    Button(
                        onClick = onDismiss,
                        interactionSource = stopInteractionSource,
                        modifier = Modifier.fillMaxWidth().height(90.dp).scale(stopScale),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFFEF4444)),
                        shape = RoundedCornerShape(40.dp)
                    ) {
                        Text(i18n(R.string.stop_annuleer), fontSize = 26.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}

@Composable
fun BluetoothDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val bluetoothManager = remember { context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager }
    val isBluetoothEnabled = remember { bluetoothManager.adapter?.isEnabled == true }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(32.dp),
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                Modifier.padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(i18n(R.string.bluetooth), fontSize = 28.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(24.dp))
                
                Icon(
                    if (isBluetoothEnabled) Icons.Default.Bluetooth else Icons.Default.BluetoothDisabled,
                    contentDescription = null,
                    modifier = Modifier.size(100.dp),
                    tint = if (isBluetoothEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                
                Spacer(Modifier.height(24.dp))
                
                Text(
                    if (isBluetoothEnabled) i18n(R.string.bluetooth_staat_aan) else i18n(R.string.bluetooth_staat_uit),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface
                )
                
                Spacer(Modifier.height(32.dp))
                
                val btInteractionSource = remember { MutableInteractionSource() }
                val btPressed by btInteractionSource.collectIsPressedAsState()
                val btScale by animateFloatAsState(
                    targetValue = if (btPressed) 0.94f else 1f,
                    animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f)
                )

                Button(
                    onClick = {
                        AppLauncher.openBluetoothSettings(context)
                        onDismiss()
                    },
                    interactionSource = btInteractionSource,
                    modifier = Modifier.fillMaxWidth().height(80.dp).scale(btScale),
                    shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text(i18n(R.string.instellingen), fontSize = 20.sp, fontWeight = FontWeight.Black)
                }
                
                Spacer(Modifier.height(16.dp))
                
                val backInteractionSource = remember { MutableInteractionSource() }
                val backPressed by backInteractionSource.collectIsPressedAsState()
                val backScale by animateFloatAsState(
                    targetValue = if (backPressed) 0.94f else 1f,
                    animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f)
                )

                OutlinedButton(
                    onClick = onDismiss,
                    interactionSource = backInteractionSource,
                    modifier = Modifier.fillMaxWidth().height(80.dp).scale(backScale),
                    shape = RoundedCornerShape(28.dp),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
                ) {
                    Text(i18n(R.string.terug_2), fontSize = 18.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}
