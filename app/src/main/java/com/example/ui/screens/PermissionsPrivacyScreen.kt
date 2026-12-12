package com.example.ui.screens

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.example.data.HealthDataManager
import com.example.data.TamilNaduDirectory
import com.example.ui.theme.*
import com.example.utils.PermissionStatusHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionsPrivacyScreen(navController: NavController) {
    val context = LocalContext.current
    var snapshot by remember { mutableStateOf(PermissionStatusHelper.getSnapshot(context)) }
    val notifPrefs by HealthDataManager.notificationPreferences.collectAsStateWithLifecycle()
    val selectedDistrict by HealthDataManager.selectedDistrict.collectAsStateWithLifecycle()
    var districtExpanded by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        snapshot = PermissionStatusHelper.getSnapshot(context)
        Toast.makeText(
            context,
            if (granted) "Permission granted" else "Permission denied — fallback options remain available",
            Toast.LENGTH_SHORT
        ).show()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Permissions & Privacy Hub", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { navController.navigateUp() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { snapshot = PermissionStatusHelper.getSnapshot(context) }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh permission status")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Surface(
                    shape = ShapeCardLarge,
                    color = MedPathMintLight,
                    border = BorderStroke(1.dp, MedPathBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.PrivacyTip, contentDescription = null, tint = MedPathPrimary)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "SUKAM requests only essential runtime permissions when a feature needs them. Every permission has a non-blocking manual fallback.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MedPathTextPrimary
                        )
                    }
                }
            }

            // 1. Location + Manual TN District Fallback
            item {
                PermissionCard(
                    icon = Icons.Default.LocationOn,
                    title = "Location Access (Hospitals, Pharmacies, Labs)",
                    isGranted = snapshot.anyLocationGranted,
                    statusLabel = if (snapshot.anyLocationGranted) "GPS Active" else "Manual District Mode",
                    explanation = "Used to calculate nearby emergency hospitals, blood banks, pharmacies, and diagnostic centres. If denied, select any Tamil Nadu district manually.",
                    actionLabel = if (snapshot.anyLocationGranted) "Refresh Status" else "Allow Location",
                    onAction = {
                        if (!snapshot.anyLocationGranted) {
                            permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                        } else {
                            snapshot = PermissionStatusHelper.getSnapshot(context)
                        }
                    },
                    onOpenSettings = { PermissionStatusHelper.openAppSettings(context) }
                ) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Manual Tamil Nadu District Fallback:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    ExposedDropdownMenuBox(
                        expanded = districtExpanded,
                        onExpandedChange = { districtExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = selectedDistrict,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Active District") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = districtExpanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth().testTag("manual_district_selector"),
                            shape = ShapeInput
                        )
                        ExposedDropdownMenu(
                            expanded = districtExpanded,
                            onDismissRequest = { districtExpanded = false }
                        ) {
                            TamilNaduDirectory.districts.forEach { d ->
                                DropdownMenuItem(
                                    text = { Text(d) },
                                    onClick = {
                                        HealthDataManager.setManualDistrict(d)
                                        districtExpanded = false
                                        Toast.makeText(context, "Active healthcare district set to $d", Toast.LENGTH_SHORT).show()
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // 2. Notifications & Category Controls
            item {
                PermissionCard(
                    icon = Icons.Default.NotificationsActive,
                    title = "Notifications & Clinical Reminders",
                    isGranted = snapshot.notificationsGranted,
                    statusLabel = if (snapshot.notificationsGranted) "Allowed" else "Notifications Off",
                    explanation = "Delivers scheduled medication alerts, appointment check-ins, and doctor-prescribed dietary meal reminders. Exact alarms status: ${if (snapshot.exactAlarmsAllowed) "Allowed" else "Inexact fallback"}.",
                    actionLabel = if (snapshot.notificationsGranted) "Manage OS Settings" else "Enable Notifications",
                    onAction = {
                        if (!snapshot.notificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            PermissionStatusHelper.openAppSettings(context)
                        }
                    },
                    onOpenSettings = { PermissionStatusHelper.openAppSettings(context) }
                ) {
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = MedPathBorder)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Notification Categories", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    CategorySwitchRow(
                        label = "Medication Reminders",
                        checked = notifPrefs.medicationsEnabled,
                        onCheckedChange = {
                            HealthDataManager.updateNotificationPreferences(notifPrefs.copy(medicationsEnabled = it))
                        }
                    )
                    CategorySwitchRow(
                        label = "Appointment Alerts",
                        checked = notifPrefs.appointmentsEnabled,
                        onCheckedChange = {
                            HealthDataManager.updateNotificationPreferences(notifPrefs.copy(appointmentsEnabled = it))
                        }
                    )
                    CategorySwitchRow(
                        label = "Dietary Meal Reminders",
                        checked = notifPrefs.mealRemindersEnabled,
                        onCheckedChange = {
                            HealthDataManager.updateNotificationPreferences(notifPrefs.copy(mealRemindersEnabled = it))
                        }
                    )
                    CategorySwitchRow(
                        label = "Consent & Security Alerts",
                        checked = notifPrefs.generalUpdatesEnabled,
                        onCheckedChange = {
                            HealthDataManager.updateNotificationPreferences(notifPrefs.copy(generalUpdatesEnabled = it))
                        }
                    )
                }
            }

            // 3. Camera
            item {
                PermissionCard(
                    icon = Icons.Default.CameraAlt,
                    title = "Camera (Document OCR & Profile Photo)",
                    isGranted = snapshot.cameraGranted,
                    statusLabel = if (snapshot.cameraGranted) "Granted" else "Not Granted",
                    explanation = "Used only when capturing paper prescriptions, lab reports, or a profile picture directly via your camera. Photo Picker remains available without Camera access.",
                    actionLabel = if (snapshot.cameraGranted) "App Settings" else "Grant Camera",
                    onAction = {
                        if (!snapshot.cameraGranted) {
                            permissionLauncher.launch(Manifest.permission.CAMERA)
                        } else {
                            PermissionStatusHelper.openAppSettings(context)
                        }
                    },
                    onOpenSettings = { PermissionStatusHelper.openAppSettings(context) }
                )
            }

            // 4. Zero-Permission Photo Picker
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = ShapeCardLarge,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MedPathBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = MedPathPrimary)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Media & Document Gallery Selection", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                            }
                            Surface(shape = ShapeBadge, color = MedPathMint) {
                                Text(
                                    "Zero-Permission",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MedPathPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = "SUKAM uses the privacy-preserving Android Photo Picker (PickVisualMedia) so it never requests broad storage permissions to scan or upload records.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MedPathTextSecondary
                        )
                    }
                }
            }

            // 5. Microphone
            item {
                PermissionCard(
                    icon = Icons.Default.Mic,
                    title = "Microphone (Voice Symptom Input)",
                    isGranted = snapshot.microphoneGranted,
                    statusLabel = if (snapshot.microphoneGranted) "Granted" else "Not Granted",
                    explanation = "Optional speech-to-text input for the SUKAM AI Care Assistant and Symptom Triage. Text keyboard input works anytime if declined.",
                    actionLabel = if (snapshot.microphoneGranted) "App Settings" else "Grant Microphone",
                    onAction = {
                        if (!snapshot.microphoneGranted) {
                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        } else {
                            PermissionStatusHelper.openAppSettings(context)
                        }
                    },
                    onOpenSettings = { PermissionStatusHelper.openAppSettings(context) }
                )
            }
        }
    }
}

@Composable
private fun PermissionCard(
    icon: ImageVector,
    title: String,
    isGranted: Boolean,
    statusLabel: String,
    explanation: String,
    actionLabel: String,
    onAction: () -> Unit,
    onOpenSettings: () -> Unit,
    extraContent: (@Composable ColumnScope.() -> Unit)? = null
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = ShapeCardLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MedPathBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Surface(shape = ShapeIconBox, color = MedPathMint, modifier = Modifier.size(34.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(icon, contentDescription = null, tint = MedPathPrimary, modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                }
                Surface(
                    shape = ShapeBadge,
                    color = if (isGranted) MedPathMint else MedPathWarningBg,
                    border = BorderStroke(1.dp, if (isGranted) status_taken_border else MedPathWarningBorder)
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isGranted) MedPathPrimary else MedPathWarningText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(explanation, style = MaterialTheme.typography.bodySmall, color = MedPathTextSecondary)

            extraContent?.invoke(this)

            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onAction,
                    shape = ShapeButton,
                    modifier = Modifier.weight(1f).height(44.dp)
                ) {
                    Text(actionLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onOpenSettings,
                    shape = ShapeButton,
                    modifier = Modifier.height(44.dp)
                ) {
                    Text("OS Settings", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun CategorySwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
