package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.example.data.HealthDataManager
import com.example.data.HealthcareFacility
import com.example.data.formatDistanceLabel
import com.example.ui.components.AccessibilityDialog
import com.example.ui.components.AccessibilityTopBarAction
import com.example.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmergencyHospitalsScreen(navController: NavController) {
    val scope = rememberCoroutineScope()
    val facilities by HealthDataManager.facilities.collectAsStateWithLifecycle()
    val activeReservation by HealthDataManager.activeEmergencyReservation.collectAsStateWithLifecycle()
    val profile by HealthDataManager.userProfile.collectAsStateWithLifecycle()
    val locationName by HealthDataManager.locationName.collectAsStateWithLifecycle()
    val isRefreshingNearby by HealthDataManager.isLoadingNearbyHospitals.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showAccessibilityDialog by remember { mutableStateOf(false) }
    var facilityToReserve by remember { mutableStateOf<HealthcareFacility?>(null) }
    var selectedFilter by remember { mutableStateOf("All Nearby") }
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        if (com.example.location.NearbyHospitalFinder.hasLocationPermission(context)) {
            HealthDataManager.refreshLocationAndNearbyHospitals(context)
        }
    }

    val filterOptions = listOf("All Nearby", "Govt / Public", "Private", "ICU Beds Available", "ER Beds Available", "Trauma Level 1")

    val updatedFacilities = facilities.map { fac ->
        val dynamicDist = HealthDataManager.getDistanceKm(fac.latitude, fac.longitude)
        val travelMins = (dynamicDist * 2.5).toInt().coerceAtLeast(2)
        fac.copy(distanceKm = dynamicDist, travelTimeMinutes = travelMins)
    }

    val emergencyFacilities = updatedFacilities.filter { fac ->
        val matchesSearch = searchQuery.isBlank() ||
            fac.name.contains(searchQuery, ignoreCase = true) ||
            fac.type.contains(searchQuery, ignoreCase = true) ||
            fac.address.contains(searchQuery, ignoreCase = true) ||
            fac.departments.any { it.contains(searchQuery, ignoreCase = true) }

        val matchesFilter = when (selectedFilter) {
            "ICU Beds Available" -> fac.hasIllustrativeBedTelemetry && fac.icuBedsAvailable > 0
            "ER Beds Available" -> fac.hasIllustrativeBedTelemetry && fac.emergencyBedsAvailable > 0
            "Trauma Level 1" -> fac.traumaLevel.contains("Level 1", ignoreCase = true)
            "Govt / Public" -> fac.isPublicGovernment
            "Private" -> !fac.isPublicGovernment
            else -> true
        }

        matchesSearch && matchesFilter
    }.sortedBy { it.distanceKm }

    if (showAccessibilityDialog) {
        AccessibilityDialog(onDismissRequest = { showAccessibilityDialog = false })
    }

    if (facilityToReserve != null) {
        ReserveEmergencyBedDialog(
            facility = facilityToReserve!!,
            patientName = profile.name,
            allergies = profile.allergies,
            onDismiss = { facilityToReserve = null },
            onConfirm = { bedType, complaint ->
                HealthDataManager.reserveEmergencyBed(facilityToReserve!!.id, bedType, complaint)
                facilityToReserve = null
            }
        )
    }

    Scaffold(
        containerColor = MedPathMintLight,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.LocalHospital,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Emergency Hospitals & Beds", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        }
                        Text("Nearest ER & Trauma Centers", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = {
                    if (navController.previousBackStackEntry != null) {
                        IconButton(onClick = { navController.navigateUp() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    AccessibilityTopBarAction(
                        onOpenDialog = { showAccessibilityDialog = true }
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 10.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // SOS Emergency Hotline Banner
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = ShapeCardLarge,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Surface(
                                    shape = ShapeIconBox,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Emergency, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text("Immediate Life Threat?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                                    Text("Dial National Ambulance / Trauma 108", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                                }
                            }

                            Button(
                                onClick = {
                                    val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:108"))
                                    context.startActivity(dialIntent)
                                },
                                shape = ShapeButton,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                            ) {
                                Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Call 108", fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.error.copy(alpha = 0.3f))
                        Spacer(modifier = Modifier.height(10.dp))

                        // Fast Emergency Patient Medical Summary (Essential clinical data for EMTs/ER)
                        Surface(
                            shape = ShapeCard,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "PATIENT EMERGENCY TRIAGE CONTEXT:",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${profile.name} (${profile.age}y/${profile.gender}) • Blood Group: ${profile.bloodGroup}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Known Allergies: ${if (profile.allergies.isNotEmpty()) profile.allergies.joinToString(", ") else "None recorded"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "- Conditions: ${profile.chronicConditions.ifEmpty { listOf("None") }.joinToString(", ")} • Emergency: ${profile.emergencyContactName} (${profile.emergencyContactPhone})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Active Emergency Bed Reservation Banner (if reserved)
            if (activeReservation != null) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = ShapeCardLarge,
                        colors = CardDefaults.cardColors(containerColor = status_taken_bg),
                        border = BorderStroke(1.5.dp, status_taken_green)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = status_taken_green, modifier = Modifier.size(24.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("EMERGENCY BED RESERVED", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = status_taken_green)
                                }
                                Surface(
                                    shape = ShapeBadge,
                                    color = status_taken_green
                                ) {
                                    Text("HELD FOR 45 MIN", modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Text(activeReservation!!.facilityName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Allocated: ${activeReservation!!.bedType} • Arrival ETA: ~${activeReservation!!.etaMinutes} mins", style = MaterialTheme.typography.bodyMedium)
                            Text("Chief Complaint: ${activeReservation!!.chiefComplaint}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                            Spacer(modifier = Modifier.height(12.dp))

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        val gmmIntentUri = Uri.parse("geo:0,0?q=${Uri.encode(activeReservation!!.facilityName)}")
                                        val mapIntent = Intent(Intent.ACTION_VIEW, gmmIntentUri)
                                        context.startActivity(mapIntent)
                                    },
                                    modifier = Modifier.weight(1f).height(44.dp),
                                    shape = ShapeButton
                                ) {
                                    Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Directions", maxLines = 1)
                                }

                                OutlinedButton(
                                    onClick = { HealthDataManager.cancelEmergencyReservation() },
                                    modifier = Modifier.weight(1f).height(44.dp),
                                    shape = ShapeButton,
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                                ) {
                                    Text("Cancel", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            // Search Bar for Hospitals
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search hospitals by name, area, department...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear")
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = ShapeInput,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White
                    ),
                    singleLine = true
                )
            }

            // Quick Filter Chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filterOptions) { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = { Text(filter, fontWeight = if (selectedFilter == filter) FontWeight.Bold else FontWeight.Normal) }
                        )
                    }
                }
            }

            // Recommended Hospitals Section Header with Location & Live Refresh
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Nearby Emergency Facilities (${emergencyFacilities.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(locationName, style = MaterialTheme.typography.bodySmall, color = MedPathTextSecondary)
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                HealthDataManager.refreshLocationAndNearbyHospitals(context)
                            }
                        },
                        enabled = !isRefreshingNearby,
                        shape = ShapeButton,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isRefreshingNearby) "Locating..." else "Refresh GPS", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            // List of Emergency Facilities
            items(emergencyFacilities, key = { it.id }) { facility ->
                EmergencyFacilityCard(
                    facility = facility,
                    onReserveClick = { facilityToReserve = facility },
                    onCallClick = {
                        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${facility.emergencyPhone.split("/").first().trim()}"))
                        context.startActivity(dialIntent)
                    }
                )
            }
        }
    }
}

@Composable
fun EmergencyFacilityCard(
    facility: HealthcareFacility,
    onReserveClick: () -> Unit,
    onCallClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = ShapeCardLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            if (facility.isRecommendedEmergency) 2.dp else 1.dp,
            if (facility.isRecommendedEmergency) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (facility.isRecommendedEmergency) {
                        Surface(
                            shape = ShapeTag,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(bottom = 4.dp)
                        ) {
                            Text(
                                text = "NEAREST EMERGENCY CARE",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                    Text(
                        text = facility.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${facility.type} • ${facility.traumaLevel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = ShapeCard,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(formatDistanceLabel(facility.distanceKm), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text("~${facility.travelTimeMinutes} mins", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (facility.hasIllustrativeBedTelemetry) {
                Surface(
                    shape = ShapeCard,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("ESTIMATED BED CAPACITY", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(8.dp).clip(ShapeTag).background(status_taken_green))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Directory", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BedMetricPill(
                                modifier = Modifier.weight(1f),
                                label = "ICU Beds",
                                available = facility.icuBedsAvailable,
                                total = facility.icuBedsTotal,
                                isCritical = facility.icuBedsAvailable == 0
                            )
                            BedMetricPill(
                                modifier = Modifier.weight(1f),
                                label = "ER Acute Beds",
                                available = facility.emergencyBedsAvailable,
                                total = facility.emergencyBedsTotal,
                                isCritical = facility.emergencyBedsAvailable == 0
                            )
                            BedMetricPill(
                                modifier = Modifier.weight(1f),
                                label = "General Beds",
                                available = facility.generalBedsAvailable,
                                total = facility.generalBedsTotal,
                                isCritical = false
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(16.dp), tint = status_due_amber)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Est. ER Wait: ~${facility.erWaitTimeMinutes} mins",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Default.FlashOn, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Open Slots: ${facility.availableEmergencySlots.joinToString(" • ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Surface(
                    shape = ShapeCard,
                    color = MedPathMintLight,
                    border = BorderStroke(1.dp, MedPathBorder)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = MedPathPrimary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = if (facility.isPublicGovernment) "PUBLIC / GOVT HOSPITAL (LIVE NEARBY)" else "PRIVATE HOSPITAL (LIVE NEARBY)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MedPathPrimary
                            )
                            Text(
                                text = "${facility.address}. Call ER desk directly to confirm live ICU or acute bed availability.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MedPathTextSecondary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Action Buttons: Call ER & Pre-Alert ER
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onCallClick,
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = ShapeButton
                ) {
                    Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Call ER", fontWeight = FontWeight.Bold, maxLines = 1)
                }

                Button(
                    onClick = onReserveClick,
                    modifier = Modifier.weight(1.2f).height(46.dp),
                    shape = ShapeButton,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pre-Alert ER", fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun BedMetricPill(
    modifier: Modifier,
    label: String,
    available: Int,
    total: Int,
    isCritical: Boolean
) {
    val statusColor = when {
        isCritical || available == 0 -> MaterialTheme.colorScheme.error
        available <= 2 -> status_due_amber
        else -> status_taken_green
    }

    Surface(
        modifier = modifier,
        shape = ShapeCard,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "$available",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = statusColor
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
fun ReserveEmergencyBedDialog(
    facility: HealthcareFacility,
    patientName: String,
    allergies: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (bedType: String, complaint: String) -> Unit
) {
    var selectedBedType by remember { mutableStateOf("Emergency / ER Bed") }
    var chiefComplaint by remember { mutableStateOf("Acute shortness of breath & dizziness") }

    val bedOptions = listOf("Emergency / ER Bed", "ICU Bed", "Cardiac / Dialysis Bay", "General Ward")
    val complaintSuggestions = listOf(
        "Acute shortness of breath & dizziness",
        "Severe hypoglycemia / blood sugar drop",
        "Chest tightness / palpitations",
        "High fever with confusion",
        "Trauma / accidental injury"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = ShapeDialog,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Emergency, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Pre-Alert Emergency Room", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Notify ${facility.name} that patient $patientName is en route. Hospital staff will prepare triage bay and allocate a bed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Bed Type Selector
                Text("Select Required Bed Type:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    bedOptions.forEach { opt ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            RadioButton(
                                selected = selectedBedType == opt,
                                onClick = { selectedBedType = opt }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(opt, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                Text("Chief Emergency Complaint:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = chiefComplaint,
                    onValueChange = { chiefComplaint = it },
                    modifier = Modifier.fillMaxWidth(),
                    shape = ShapeInput
                )

                // Quick suggestions
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(complaintSuggestions) { suggestion ->
                        SuggestionChip(
                            onClick = { chiefComplaint = suggestion },
                            label = { Text(suggestion.take(24) + "...", style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                // Alert summary note
                Surface(
                    shape = ShapeCard,
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "Transmitted with alert:",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = "• Blood Group: B+ • Drug Allergies: ${allergies.joinToString(", ")} • Condition: Type 2 Diabetes",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedBedType, chiefComplaint) },
                shape = ShapeButton,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.height(48.dp)
            ) {
                Text("Confirm & Transmit Alert", fontWeight = FontWeight.Bold, color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shape = ShapeButton, modifier = Modifier.height(48.dp)) {
                Text("Cancel")
            }
        }
    )
}
