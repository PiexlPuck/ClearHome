package com.seniorenlauncher.ui.screens
import com.seniorenlauncher.util.i18n

import android.content.Context
import android.os.Build
import android.provider.ContactsContract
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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.seniorenlauncher.LauncherApp
import com.seniorenlauncher.data.model.*
import com.seniorenlauncher.ui.screens.setup.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.res.stringResource
import com.seniorenlauncher.R

@Composable
fun SetupWizardScreen(
    onFinished: () -> Unit,
    settingsVm: SettingsViewModel
) {
    val settings by settingsVm.settings.collectAsState()
    
    var flow by remember { mutableStateOf(WizardSetupFlow.NONE) }
    var caregiverStep by remember { mutableIntStateOf(1) }
    var seniorStep by remember { mutableIntStateOf(1) }
    var seniorDirect by remember { mutableStateOf(false) }

    val ctx = LocalContext.current
    var showLanguagePicker by remember { mutableStateOf(!com.seniorenlauncher.util.LocaleHelper.isChosen(ctx)) }

    if (!settings.privacyAccepted && showLanguagePicker) {
        val currentLang = com.seniorenlauncher.util.LocaleHelper.saved(ctx)
        LanguageSelectionScreen(
            currentLanguage = currentLang,
            onSelected = { code ->
                com.seniorenlauncher.util.LocaleHelper.save(ctx, code)
                com.seniorenlauncher.util.Str.refresh(ctx)
                settingsVm.updateLanguage(code)
                showLanguagePicker = false
                if (code != currentLang) {
                    (ctx as? android.app.Activity)?.recreate()
                }
            }
        )
        return
    }

    if (!settings.privacyAccepted) {
        PrivacyConsentScreen(
            onAccepted = { settingsVm.acceptPrivacy() },
            onChangeLanguage = { showLanguagePicker = true }
        )
        return
    }

    when (flow) {
        WizardSetupFlow.NONE -> {
            FlowSelectionScreen(onFlowSelected = {
                seniorDirect = (it == WizardSetupFlow.SENIOR)
                seniorStep = 1
                flow = it
            })
        }
        WizardSetupFlow.CAREGIVER -> {
            when (caregiverStep) {
                1 -> PermissionsSetupScreen(onNext = { caregiverStep = 2 }, isSenior = false)
                2 -> SystemPermissionsSetupScreen(onNext = { caregiverStep = 3 }, isSenior = false)
                3 -> DefaultAppsSetupScreen(onNext = { caregiverStep = 4 }, isSenior = false)
                4 -> SosSetupScreen(onNext = { caregiverStep = 5 }, settingsVm = settingsVm)
                5 -> FallDetectionSetupScreen(onNext = { caregiverStep = 6 }, settingsVm = settingsVm)
                6 -> SecuritySetupScreen(onNext = { caregiverStep = 7 }, settingsVm = settingsVm)
                7 -> HandoverScreen(onNext = { 
                    seniorDirect = false
                    flow = WizardSetupFlow.SENIOR
                    seniorStep = 1
                })
                else -> {}
            }
        }
        WizardSetupFlow.SENIOR -> {
            val contactDao = remember { LauncherApp.instance.database.contactDao() }
            val sosCount by contactDao.getSosContacts().collectAsState(initial = emptyList())

            when (seniorStep) {
                1 -> SeniorWelcomeStep(onNext = { seniorStep = if (seniorDirect) 2 else 5 })
                2 -> PermissionsSetupScreen(onNext = { seniorStep = 3 }, isSenior = true)
                3 -> SystemPermissionsSetupScreen(onNext = { seniorStep = 4 }, isSenior = true)
                4 -> DefaultAppsSetupScreen(onNext = { seniorStep = 5 }, isSenior = true)
                5 -> SeniorReadingStep(onNext = { seniorStep = 6 }, settingsVm = settingsVm)
                6 -> SeniorColorsStep(onNext = { seniorStep = 7 }, settingsVm = settingsVm)
                7 -> SeniorSwipeDirectionStep(onNext = { seniorStep = 8 }, settingsVm = settingsVm)
                8 -> {
                    if (sosCount.isNotEmpty()) {
                        LaunchedEffect(Unit) {
                            settingsVm.completeSetup()
                            onFinished()
                        }
                    } else {
                        SeniorEmergencyStep(onNext = { 
                            settingsVm.completeSetup()
                            onFinished()
                        })
                    }
                }
                else -> {}
            }
        }
    }
}

@Composable
fun LanguageSelectionScreen(
    currentLanguage: String,
    onSelected: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Spacer(Modifier.height(24.dp))

        Icon(
            Icons.Default.Language,
            contentDescription = null,
            modifier = Modifier.size(80.dp),
            tint = MaterialTheme.colorScheme.primary
        )

        Spacer(Modifier.height(24.dp))

        Text(
            text = "Taal / Language",
            fontSize = 32.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onBackground,
            lineHeight = 40.sp
        )

        Spacer(Modifier.height(12.dp))

        Text(
            text = "Kies uw taal / Choose your language",
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(36.dp))

        com.seniorenlauncher.util.LocaleHelper.SETUP_LANGUAGES.forEach { (code, name) ->
            val interactionSource = remember { MutableInteractionSource() }
            val pressed by interactionSource.collectIsPressedAsState()
            val scale by animateFloatAsState(
                targetValue = if (pressed) 0.96f else 1f,
                animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f)
            )
            val isCurrent = code == currentLanguage

            Button(
                onClick = { onSelected(code) },
                interactionSource = interactionSource,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .height(84.dp)
                    .scale(scale),
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(
                    width = if (isCurrent) 2.5.dp else 1.dp,
                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                ),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            ) {
                Text(
                    text = name,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun PrivacyConsentScreen(
    onAccepted: () -> Unit,
    onChangeLanguage: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(40.dp))
        
        Icon(
            Icons.Default.PrivacyTip,
            contentDescription = null,
            modifier = Modifier.size(80.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        
        Spacer(Modifier.height(32.dp))
        
        Text(
            text = stringResource(R.string.privacy_title).uppercase(),
            fontSize = 32.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onBackground,
            lineHeight = 40.sp
        )
        
        Spacer(Modifier.height(32.dp))
        
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(Modifier.padding(24.dp)) {
                PrivacyPoint(
                    icon = Icons.Default.Lock,
                    title = stringResource(R.string.privacy_promise_title),
                    description = stringResource(R.string.privacy_promise_desc)
                )
                
                Spacer(Modifier.height(20.dp))
                
                PrivacyPoint(
                    icon = Icons.Default.Gavel,
                    title = stringResource(R.string.privacy_processing_title),
                    description = stringResource(R.string.privacy_processing_desc)
                )
                
                Spacer(Modifier.height(20.dp))
                
                PrivacyPoint(
                    icon = Icons.Default.Info,
                    title = stringResource(R.string.privacy_rights_title),
                    description = stringResource(R.string.privacy_rights_desc)
                )

                Spacer(Modifier.height(20.dp))

                PrivacyPoint(
                    icon = Icons.Default.VerifiedUser,
                    title = stringResource(R.string.setup_license_title),
                    description = stringResource(R.string.setup_license_desc)
                )
            }
        }
        
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.height(32.dp))
        
        Text(
            text = i18n(R.string.door_op_de_knop_hieronder),
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
            fontWeight = FontWeight.Medium
        )
        
        Spacer(Modifier.height(24.dp))
        
        val interactionSource = remember { MutableInteractionSource() }
        val pressed by interactionSource.collectIsPressedAsState()
        val scale by animateFloatAsState(
            targetValue = if (pressed) 0.94f else 1f,
            animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f)
        )

        Button(
            onClick = onAccepted,
            interactionSource = interactionSource,
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
                .scale(scale),
            shape = RoundedCornerShape(28.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary)
        ) {
            Text(stringResource(R.string.privacy_accept).uppercase(), fontSize = 24.sp, fontWeight = FontWeight.Black)
        }

        Spacer(Modifier.height(12.dp))

        TextButton(onClick = onChangeLanguage) {
            Icon(Icons.Default.Language, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Taal / Language", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun FlowSelectionScreen(onFlowSelected: (WizardSetupFlow) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = i18n(R.string.welkom_nwie_stelt_deze_telefoon),
            fontSize = 32.sp,
            lineHeight = 42.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(bottom = 32.dp)
        )
        
        Card(
            modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Text(
                i18n(R.string.de_setup_bestaat_uit_twee),
                modifier = Modifier.padding(24.dp),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        SetupOptionCard(
            title = i18n(R.string.ik_ben_de_mantelzorger),
            description = i18n(R.string.ik_stel_dit_toestel_technisch),
            icon = Icons.Default.VolunteerActivism,
            color = Color(0xFF3B82F6),
            onClick = { onFlowSelected(WizardSetupFlow.CAREGIVER) }
        )

        Spacer(Modifier.height(24.dp))

        SetupOptionCard(
            title = i18n(R.string.ik_ben_de_gebruiker),
            description = i18n(R.string.ik_ga_deze_telefoon_direct),
            icon = Icons.Default.Person,
            color = Color(0xFF10B981),
            onClick = { onFlowSelected(WizardSetupFlow.SENIOR) }
        )
    }
}

@Composable
fun ContactPickerDialog(onDismiss: () -> Unit, onContactSelected: (String, String) -> Unit) {
    val context = LocalContext.current
    var contacts by remember { mutableStateOf(emptyList<Pair<String, String>>()) }
    var searchQuery by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(true) }
    
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val list = mutableListOf<Pair<String, String>>()
            val cursor = context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
                null, null, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
            )
            cursor?.use {
                val nameIdx = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = it.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (it.moveToNext()) {
                    val name = it.getString(nameIdx)
                    val num = it.getString(numIdx)
                    if (name != null && num != null) list.add(name to num)
                }
            }
            contacts = list.distinctBy { it.second.replace(" ", "") }
            isLoading = false
        }
    }

    val filteredContacts = remember(searchQuery, contacts) {
        if (searchQuery.isBlank()) contacts
        else contacts.filter { it.first.contains(searchQuery, ignoreCase = true) || it.second.contains(searchQuery) }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            Modifier.fillMaxWidth().fillMaxHeight(0.9f),
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(24.dp)) {
                Text(i18n(R.string.kies_een_contact), fontSize = 24.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface)
                
                Spacer(Modifier.height(20.dp))
                
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(i18n(R.string.zoek_op_naam_of_nummer), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                    leadingIcon = { Icon(Icons.Default.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                    shape = RoundedCornerShape(20.dp),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    )
                )

                Spacer(Modifier.height(20.dp))

                if (isLoading) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color(0xFF3B82F6))
                    }
                } else {
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(filteredContacts) { contact ->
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
                                    .clickable(interactionSource = interactionSource, indication = null) { 
                                        onContactSelected(contact.first, contact.second) 
                                    }
                                    .padding(vertical = 12.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier.size(56.dp).background(Color(0xFF3B82F6).copy(alpha = 0.2f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(contact.first.take(1).uppercase(), fontWeight = FontWeight.Black, fontSize = 24.sp, color = Color(0xFF3B82F6))
                                }
                                Spacer(Modifier.width(16.dp))
                                Column {
                                    Text(contact.first, fontSize = 20.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.onSurface)
                                    Text(contact.second, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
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
                    modifier = Modifier.fillMaxWidth().height(76.dp).scale(backScale),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
                ) {
                    Text(i18n(R.string.annuleren), fontWeight = FontWeight.Black, fontSize = 18.sp)
                }
            }
        }
    }
}
