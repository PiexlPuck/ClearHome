package com.seniorenlauncher.ui.screens.home
import com.seniorenlauncher.R
import com.seniorenlauncher.util.i18n

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.seniorenlauncher.data.model.QuickContact
import com.seniorenlauncher.ui.theme.SeniorenLauncherTheme
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun HomeTopBar(notificationCount: Int, onNotificationsClick: () -> Unit) {
    val context = LocalContext.current
    var currentTime by remember { mutableStateOf(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())) }
    var currentDate by remember { mutableStateOf(SimpleDateFormat("EEEE d MMMM", Locale.getDefault()).format(Date())) }
    
    var batteryLevel by remember { mutableIntStateOf(100) }
    var isCharging by remember { mutableStateOf(false) }
    var isWifiConnected by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            val now = Date()
            currentTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
            currentDate = SimpleDateFormat("EEEE d MMMM", Locale.getDefault()).format(now)
            
            val batteryStatus: Intent? = IntentFilter(Intent.ACTION_BATTERY_CHANGED).let { filter ->
                context.registerReceiver(null, filter)
            }
            batteryLevel = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val status = batteryStatus?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

            val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val network = connectivityManager.activeNetwork
            val capabilities = connectivityManager.getNetworkCapabilities(network)
            isWifiConnected = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true

            kotlinx.coroutines.delay(60000)
        }
    }

    Surface(
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Links: Status Capsule (Glass Effect)
                Surface(
                    shape = RoundedCornerShape(30.dp),
                    color = Color(0xFF1E293B).copy(alpha = 0.6f),
                    modifier = Modifier.weight(1f).height(58.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))
                ) {
                    Row(
                        Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Icon(
                            imageVector = if (isCharging) Icons.Default.BatteryChargingFull else if (batteryLevel < 20) Icons.Default.BatteryAlert else Icons.Default.BatteryFull,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                            tint = if (batteryLevel < 20 && !isCharging) Color(0xFFEF4444) else Color(0xFF10B981)
                        )
                        Text(
                            text = "$batteryLevel%",
                            fontSize = 18.sp,
                            maxLines = 1,
                            fontWeight = FontWeight.Black,
                            color = Color.White
                        )
                        Box(Modifier.width(1.dp).height(20.dp).background(Color.White.copy(alpha = 0.2f)))
                        Icon(
                            imageVector = if (isWifiConnected) Icons.Default.Wifi else Icons.Default.SignalCellularAlt,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                            tint = Color.White.copy(alpha = 0.7f)
                        )
                    }
                }

                // Rechts: Notification Avatar (Glass Effect)
                Surface(
                    onClick = onNotificationsClick,
                    modifier = Modifier.size(58.dp),
                    shape = CircleShape,
                    color = Color(0xFF1E293B).copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.Notifications,
                            contentDescription = i18n(R.string.meldingen_2),
                            modifier = Modifier.size(28.dp),
                            tint = if (notificationCount > 0) Color(0xFF6366F1) else Color.White.copy(alpha = 0.5f)
                        )
                        if (notificationCount > 0) {
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(2.dp)
                                    .size(22.dp),
                                shape = CircleShape,
                                color = Color(0xFFEF4444),
                                border = BorderStroke(2.dp, Color(0xFF0F172A))
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        "$notificationCount",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // Midden: Klok op volle breedte zodat hij nooit in de knel komt
            Text(
                currentTime,
                maxLines = 1,
                softWrap = false,
                fontSize = 46.sp,
                fontWeight = FontWeight.W900,
                color = Color.White,
                letterSpacing = (-1.5).sp
            )
            Text(
                currentDate.uppercase(),
                maxLines = 2,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
                color = Color(0xFF6366F1),
                letterSpacing = 1.5.sp
            )
        }
    }
}

@Composable
fun HomeSOSButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(36.dp),
        color = Color(0xFFEF4444),
        shadowElevation = 12.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 68.dp)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(Color(0xFFEF4444), Color(0xFF991B1B))
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(36.dp))
                .padding(horizontal = 20.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    Icons.Default.HealthAndSafety,
                    contentDescription = null,
                    modifier = Modifier.size(34.dp),
                    tint = Color.White
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    i18n(R.string.sos_hulp_nodig),
                    fontSize = 22.sp,
                    lineHeight = 26.sp,
                    maxLines = 2,
                    fontWeight = FontWeight.W900,
                    color = Color.White,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    letterSpacing = 0.8.sp
                )
            }
        }
    }
}

@Composable
fun HomeStatusCard(
    pendingMedsCount: Int,
    onMedsClick: () -> Unit
) {
    Surface(
        onClick = onMedsClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        shape = RoundedCornerShape(36.dp),
        color = Color(0xFF10B981).copy(alpha = 0.15f),
        border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.3f))
    ) {
        Row(
            Modifier.padding(28.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(64.dp).background(Color(0xFF10B981).copy(alpha = 0.2f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text("💊", fontSize = 36.sp)
            }
            Spacer(Modifier.width(24.dp))
            Column {
                Text(
                    i18n(R.string.herinnering_2),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.5.sp,
                    color = Color(0xFF10B981)
                )
                Text(
                    i18n(R.string.nog_medicijnen, pendingMedsCount), 
                    fontSize = 22.sp, 
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )
            }
        }
    }
}

fun getHomeWeatherEmoji(iconUrl: String): String {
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

@Composable
fun HomeModeSwitcher(
    isSpeedDial: Boolean,
    speedDialCount: Int,
    onSelectApps: () -> Unit,
    onSelectSpeedDial: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = Color(0xFF1E293B),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            HomeModeTab(
                selected = !isSpeedDial,
                label = i18n(R.string.home_tab_apps),
                icon = Icons.Default.Apps,
                activeColor = Color(0xFF3B82F6),
                onClick = onSelectApps,
                modifier = Modifier.weight(1f)
            )
            HomeModeTab(
                selected = isSpeedDial,
                label = if (speedDialCount > 0) "${i18n(R.string.home_tab_speed_dial)} ($speedDialCount)" else i18n(R.string.home_tab_speed_dial),
                icon = Icons.Default.Call,
                activeColor = Color(0xFF10B981),
                onClick = onSelectSpeedDial,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun HomeModeTab(
    selected: Boolean,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = if (selected) activeColor else Color.Transparent,
        modifier = modifier.heightIn(min = 50.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = if (selected) Color.White else Color(0xFFCBD5E1)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                fontSize = 16.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (selected) Color.White else Color(0xFFCBD5E1)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SpeedDialTile(
    contact: QuickContact,
    heightOverride: Dp,
    small: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
        label = "speedDialScale"
    )
    val tileColor = Color(contact.color)
    val compact = heightOverride < 120.dp
    val cornerRadius = if (compact) 28.dp else 36.dp
    val avatarSize = when {
        compact -> 48.dp
        small -> 54.dp
        else -> 68.dp
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(heightOverride)
            .scale(scale)
            .shadow(
                elevation = if (pressed) 2.dp else 8.dp,
                shape = RoundedCornerShape(cornerRadius),
                ambientColor = tileColor.copy(alpha = 0.3f),
                spotColor = tileColor
            )
            .clip(RoundedCornerShape(cornerRadius))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        tileColor.copy(alpha = 0.88f),
                        tileColor.copy(alpha = 0.98f)
                    )
                )
            )
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.2f),
                shape = RoundedCornerShape(cornerRadius)
            )
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = if (compact) 6.dp else 10.dp)
        ) {
            if (!contact.photoUri.isNullOrBlank()) {
                AsyncImage(
                    model = contact.photoUri,
                    contentDescription = contact.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(avatarSize)
                        .clip(CircleShape)
                        .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(avatarSize)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.2f))
                        .border(1.5.dp, Color.White.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    val displayGlyph = contact.emoji.ifBlank { contact.name.take(1).uppercase() }
                    Text(
                        text = displayGlyph,
                        fontSize = if (compact) 24.sp else if (small) 28.sp else 34.sp,
                        color = Color.White,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            Spacer(Modifier.height(if (compact) 4.dp else 8.dp))

            var labelSize by remember(contact.name, small, compact) {
                mutableStateOf(if (compact || small) 15f else 18f)
            }
            Text(
                text = contact.name.uppercase(),
                fontSize = labelSize.sp,
                fontWeight = FontWeight.Black,
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                letterSpacing = 0.5.sp,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { if (it.hasVisualOverflow && labelSize > 10f) labelSize -= 1f }
            )
        }

        // Top-right green call badge so users know a tap calls immediately
        Surface(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
                .size(if (compact) 26.dp else 32.dp),
            shape = CircleShape,
            color = Color(0xFF10B981),
            border = BorderStroke(1.5.dp, Color.White)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Call,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(if (compact) 14.dp else 18.dp)
                )
            }
        }

        if (contact.isSosContact) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFFEF4444),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.7f))
            ) {
                Text(
                    text = "SOS",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}
