package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.example.data.HealthDataManager
import com.example.data.HealthcareFacility
import com.example.data.Pharmacy
import com.example.data.TamilNaduDirectory
import com.example.data.formatDistanceLabel
import com.example.ui.components.AccessibilityDialog
import com.example.ui.components.AccessibilityTopBarAction
import com.example.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FacilityExplorerScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val facilities by HealthDataManager.facilities.collectAsStateWithLifecycle()
    val pharmacies by HealthDataManager.pharmacies.collectAsStateWithLifecycle()
    val userLat by HealthDataManager.userLatitude.collectAsStateWithLifecycle()
    val userLng by HealthDataManager.userLongitude.collectAsStateWithLifecycle()
    val locationName by HealthDataManager.locationName.collectAsStateWithLifecycle()
    val isLocating by HealthDataManager.isLoadingNearbyHospitals.collectAsStateWithLifecycle()
    val discoverySource by HealthDataManager.nearbyDiscoverySource.collectAsStateWithLifecycle()
    val selectedDistrict by HealthDataManager.selectedDistrict.collectAsStateWithLifecycle()

    var showAccessibilityDialog by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf("All") }
    var searchQuery by remember { mutableStateOf("") }
    var showDistrictPicker by remember { mutableStateOf(false) }
    var locationPermissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        )
    }

    fun triggerLiveRefresh() {
        scope.launch {
            val gpsObtained = HealthDataManager.refreshLocationAndNearbyHospitals(context)
            if (gpsObtained) {
                Toast.makeText(
                    context,
                    "Updated nearby public & private hospitals for current location",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                Toast.makeText(
                    context,
                    "Refreshed hospitals for $selectedDistrict hub. Enable device GPS for live coordinates.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    LaunchedEffect(locationPermissionGranted) {
        if (locationPermissionGranted) {
            HealthDataManager.refreshLocationAndNearbyHospitals(context)
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        locationPermissionGranted = fineGranted || coarseGranted
        if (locationPermissionGranted) {
            triggerLiveRefresh()
        } else {
            Toast.makeText(
                context,
                "Location permission denied. You can choose your Tamil Nadu district manually.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    if (showAccessibilityDialog) {
        AccessibilityDialog(onDismissRequest = { showAccessibilityDialog = false })
    }

    if (showDistrictPicker) {
        AlertDialog(
            onDismissRequest = { showDistrictPicker = false },
            shape = ShapeDialog,
            title = { Text("Select Location Hub", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Choose a city/district to rank nearby public and private hospitals:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MedPathTextSecondary
                    )
                    TamilNaduDirectory.districtCoordinates.keys.forEach { district ->
                        Surface(
                            onClick = {
                                HealthDataManager.setManualDistrict(district)
                                showDistrictPicker = false
                            },
                            shape = ShapeButton,
                            color = if (selectedDistrict == district) MedPathMint else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, if (selectedDistrict == district) MedPathPrimary else MedPathBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(district, fontWeight = FontWeight.SemiBold)
                                if (selectedDistrict == district) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = MedPathPrimary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDistrictPicker = false }) { Text("Close") }
            }
        )
    }

    // Dynamic distance calculation and sorting relative to user's current coordinates
    val updatedFacilities = remember(facilities, userLat, userLng) {
        facilities.map { fac ->
            val dynamicDist = HealthDataManager.getDistanceKm(fac.latitude, fac.longitude)
            val travelMins = (dynamicDist * 2.5).toInt().coerceAtLeast(2)
            fac.copy(distanceKm = dynamicDist, travelTimeMinutes = travelMins)
        }.sortedBy { it.distanceKm }
    }

    val updatedPharmacies = remember(pharmacies, userLat, userLng) {
        pharmacies.map { pharm ->
            val dynamicDist = HealthDataManager.getDistanceKm(pharm.latitude, pharm.longitude)
            pharm.copy(distanceKm = dynamicDist)
        }.sortedBy { it.distanceKm }
    }

    val nearestGovtHospital = remember(updatedFacilities) {
        updatedFacilities.firstOrNull { it.isPublicGovernment }
    }
    val nearestPrivateHospital = remember(updatedFacilities) {
        updatedFacilities.firstOrNull { !it.isPublicGovernment }
    }
    val nearestPharmacy = remember(updatedPharmacies) {
        updatedPharmacies.firstOrNull()
    }

    val filteredFacilities = remember(updatedFacilities, searchQuery, selectedCategory) {
        updatedFacilities.filter { fac ->
            val matchesSearch = searchQuery.isBlank() ||
                fac.name.contains(searchQuery, ignoreCase = true) ||
                fac.type.contains(searchQuery, ignoreCase = true) ||
                fac.address.contains(searchQuery, ignoreCase = true) ||
                fac.departments.any { it.contains(searchQuery, ignoreCase = true) }

            val matchesCategory = when (selectedCategory) {
                "Public / Govt" -> fac.isPublicGovernment
                "Private" -> !fac.isPublicGovernment
                "24x7 Emergency" -> fac.isEmergency24x7
                "Pharmacies" -> false
                else -> true
            }

            matchesSearch && matchesCategory
        }
    }

    val filteredPharmacies = remember(updatedPharmacies, searchQuery, selectedCategory) {
        updatedPharmacies.filter { pharm ->
            val matchesSearch = searchQuery.isBlank() ||
                pharm.name.contains(searchQuery, ignoreCase = true) ||
                pharm.type.contains(searchQuery, ignoreCase = true) ||
                pharm.address.contains(searchQuery, ignoreCase = true)

            val matchesCategory = when (selectedCategory) {
                "Public / Govt" -> pharm.isGovernmentJanAushadhi ||
                    pharm.type.contains("Jan Aushadhi", ignoreCase = true) ||
                    pharm.type.contains("Government", ignoreCase = true)
                "Pharmacies" -> true
                "24x7 Emergency" -> pharm.openHours.contains("24", ignoreCase = true)
                "Private" -> false
                else -> true
            }

            matchesSearch && matchesCategory
        }
    }

    Scaffold(
        containerColor = MedPathMintLight,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Nearby Hospitals & Pharmacies",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            "Public & Private Facilities Near Current Location",
                            style = MaterialTheme.typography.bodySmall,
                            color = MedPathTextSecondary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { navController.navigateUp() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Live Location Banner
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("facility_location_banner"),
                    shape = ShapeCardLarge,
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, MedPathBorder)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Surface(
                                    shape = ShapeIconBox,
                                    color = if (locationPermissionGranted) status_taken_bg else status_due_bg,
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.MyLocation,
                                            contentDescription = null,
                                            tint = if (locationPermissionGranted) status_taken_green else status_due_amber,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = if (locationPermissionGranted) "CURRENT LOCATION ACTIVE" else "LOCATION PERMISSION OFF",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (locationPermissionGranted) status_taken_green else status_due_amber
                                    )
                                    Text(
                                        text = locationName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MedPathTextPrimary
                                    )
                                    Text(
                                        text = "%.4f N, %.4f E • %s".format(userLat, userLng, discoverySource),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MedPathTextSecondary
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Button(
                                onClick = {
                                    if (locationPermissionGranted) {
                                        triggerLiveRefresh()
                                    } else {
                                        locationPermissionLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION
                                            )
                                        )
                                    }
                                },
                                shape = ShapeButton,
                                enabled = !isLocating,
                                modifier = Modifier.testTag("facility_locate_button")
                            ) {
                                if (isLocating) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = Color.White
                                    )
                                } else {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        if (locationPermissionGranted) "Locate" else "Enable GPS",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        if (!locationPermissionGranted) {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { showDistrictPicker = true },
                                shape = ShapeButton,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.LocationCity, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Change District Hub ($selectedDistrict)", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            // Dynamic Nearby Public & Private Summary Card (Replaces old static Ramapuram card)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("nearby_public_private_summary"),
                    shape = ShapeCardLarge,
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, MedPathPrimary.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    imageVector = Icons.Default.Map,
                                    contentDescription = null,
                                    tint = MedPathPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Nearest Public & Private Care",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MedPathPrimary
                                )
                            }

                            FilledTonalButton(
                                onClick = {
                                    val geoUri = Uri.parse("geo:$userLat,$userLng?q=hospitals+near+me")
                                    val intent = Intent(Intent.ACTION_VIEW, geoUri)
                                    try {
                                        context.startActivity(intent)
                                    } catch (_: Exception) {
                                        val webUri = Uri.parse("https://www.google.com/maps/search/hospitals/@$userLat,$userLng,14z")
                                        context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
                                    }
                                },
                                shape = ShapeButton,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Map View", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }

                        Text(
                            text = "Closest facilities sorted by real-time distance from your current coordinates:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MedPathTextSecondary
                        )

                        if (nearestGovtHospital != null) {
                            Surface(
                                shape = ShapeCard,
                                color = status_taken_bg,
                                border = BorderStroke(1.dp, status_taken_border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "NEAREST PUBLIC / GOVT",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = status_taken_green
                                        )
                                        Text(nearestGovtHospital.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                        Text(nearestGovtHospital.address, style = MaterialTheme.typography.labelSmall, color = MedPathTextSecondary)
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        formatDistanceLabel(nearestGovtHospital.distanceKm),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = status_taken_green
                                    )
                                }
                            }
                        }

                        if (nearestPrivateHospital != null) {
                            Surface(
                                shape = ShapeCard,
                                color = MedPathMintLight,
                                border = BorderStroke(1.dp, MedPathBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "NEAREST PRIVATE HOSPITAL",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MedPathPrimaryDark
                                        )
                                        Text(nearestPrivateHospital.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                        Text(nearestPrivateHospital.address, style = MaterialTheme.typography.labelSmall, color = MedPathTextSecondary)
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        formatDistanceLabel(nearestPrivateHospital.distanceKm),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MedPathPrimary
                                    )
                                }
                            }
                        }

                        if (nearestPharmacy != null) {
                            Surface(
                                shape = ShapeCard,
                                color = Color(0xFFF6FBF8),
                                border = BorderStroke(1.dp, MedPathBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "NEAREST PHARMACY",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MedPathPrimary
                                        )
                                        Text(nearestPharmacy.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                        Text(nearestPharmacy.address, style = MaterialTheme.typography.labelSmall, color = MedPathTextSecondary)
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        formatDistanceLabel(nearestPharmacy.distanceKm),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MedPathPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Search Bar
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth().testTag("facility_search_input"),
                    shape = ShapeInput,
                    placeholder = { Text("Search nearby public, private hospitals or pharmacies...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White
                    )
                )
            }

            // Category Chips
            item {
                val categories = listOf("All", "Public / Govt", "Private", "Pharmacies", "24x7 Emergency")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categories) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            shape = ShapeTag,
                            label = { Text(cat, fontWeight = if (selectedCategory == cat) FontWeight.Bold else FontWeight.Normal) },
                            leadingIcon = {
                                when (cat) {
                                    "Public / Govt" -> Icon(Icons.Default.AccountBalance, contentDescription = null, modifier = Modifier.size(16.dp))
                                    "Pharmacies" -> Icon(Icons.Default.Medication, contentDescription = null, modifier = Modifier.size(16.dp))
                                    "24x7 Emergency" -> Icon(Icons.Default.Emergency, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                                    else -> Icon(Icons.Default.LocalHospital, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            }
                        )
                    }
                }
            }

            // Emergency SOS Shortcut
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = ShapeCardLarge,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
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
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("Emergency Bed Directory & ER", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                                Text("Priority trauma triage & 108 dispatch", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                        Button(
                            onClick = { navController.navigate("emergency_hospitals") },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            shape = ShapeButton
                        ) {
                            Text("ER Beds", fontWeight = FontWeight.Bold, color = Color.White)
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }

            // Section: Hospitals
            if (filteredFacilities.isNotEmpty() && selectedCategory != "Pharmacies") {
                item {
                    Text(
                        text = "Nearby Hospitals (${filteredFacilities.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MedPathTextPrimary
                    )
                }

                items(filteredFacilities, key = { it.id }) { facility ->
                    HospitalFacilityCard(
                        facility = facility,
                        context = context,
                        onViewLiveBeds = { navController.navigate("emergency_hospitals") }
                    )
                }
            }

            // Section: Pharmacies
            if (filteredPharmacies.isNotEmpty() && selectedCategory != "Private") {
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Pharmacies & Jan Aushadhi Kendras (${filteredPharmacies.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MedPathTextPrimary
                    )
                }

                items(filteredPharmacies, key = { it.id }) { pharmacy ->
                    PharmacyCard(pharmacy = pharmacy, context = context)
                }
            }

            if (filteredFacilities.isEmpty() && filteredPharmacies.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = ShapeCardLarge,
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, MedPathBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp).fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.SearchOff, contentDescription = null, modifier = Modifier.size(48.dp), tint = MedPathTextSecondary)
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("No healthcare centers match your filter", fontWeight = FontWeight.Bold)
                            Text("Try clearing search text or switching back to All.", style = MaterialTheme.typography.bodySmall, color = MedPathTextSecondary)
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = { searchQuery = ""; selectedCategory = "All" },
                                shape = ShapeButton
                            ) {
                                Text("Reset Filters")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HospitalFacilityCard(
    facility: HealthcareFacility,
    context: Context,
    onViewLiveBeds: () -> Unit
) {
    val isGovernment = facility.isPublicGovernment

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = ShapeCardLarge,
        border = BorderStroke(1.dp, if (isGovernment) MedPathPrimary.copy(alpha = 0.55f) else MedPathBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = facility.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MedPathTextPrimary
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = ShapeTag,
                            color = if (isGovernment) MedPathMint else MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            ) {
                                Icon(
                                    imageVector = if (isGovernment) Icons.Default.AccountBalance else Icons.Default.LocalHospital,
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp),
                                    tint = if (isGovernment) MedPathPrimary else MedPathTextSecondary
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isGovernment) "PUBLIC / GOVT" else "PRIVATE",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isGovernment) MedPathPrimary else MedPathTextSecondary
                                )
                            }
                        }

                        if (facility.isLiveOsmResult) {
                            Surface(
                                shape = ShapeTag,
                                color = status_taken_bg
                            ) {
                                Text(
                                    text = "LIVE NEARBY",
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = status_taken_green
                                )
                            }
                        }

                        if (facility.isEmergency24x7) {
                            Surface(
                                shape = ShapeTag,
                                color = MaterialTheme.colorScheme.errorContainer
                            ) {
                                Text(
                                    text = "24/7 ER",
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = ShapeCard,
                    color = MedPathMint
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = formatDistanceLabel(facility.distanceKm),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MedPathPrimary
                        )
                        Text(
                            text = "~${facility.travelTimeMinutes} min",
                            style = MaterialTheme.typography.labelSmall,
                            color = MedPathPrimaryDark
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp), tint = MedPathTextSecondary)
                Spacer(modifier = Modifier.width(4.dp))
                Text(facility.address, style = MaterialTheme.typography.bodySmall, color = MedPathTextSecondary)
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (facility.hasIllustrativeBedTelemetry) {
                Surface(
                    shape = ShapeCard,
                    color = MedPathMintLight,
                    border = BorderStroke(1.dp, MedPathBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Estimated Bed Capacity (Directory)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = "ICU: ${facility.icuBedsAvailable} • ER: ${facility.emergencyBedsAvailable} • General: ${facility.generalBedsAvailable}",
                                style = MaterialTheme.typography.bodySmall,
                                color = status_taken_green,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Surface(
                            shape = ShapeTag,
                            color = status_taken_bg
                        ) {
                            Text(
                                text = "ER Wait: ~${facility.erWaitTimeMinutes}m",
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = status_taken_green,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            } else {
                Surface(
                    shape = ShapeCard,
                    color = MedPathMintLight,
                    border = BorderStroke(1.dp, MedPathBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(16.dp), tint = MedPathPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Verified live nearby facility (OpenStreetMap). Call hospital desk to confirm current bed availability.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MedPathTextSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text("Departments & Scope:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            Text(
                text = facility.departments.joinToString(", "),
                style = MaterialTheme.typography.bodySmall,
                color = MedPathTextSecondary
            )

            if (isGovernment) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = ShapeTag,
                    color = MedPathMintLight,
                    border = BorderStroke(1.dp, MedPathBorder)
                ) {
                    Text(
                        text = "Public Healthcare • CMCHIS / PM-JAY Eligibility Supported",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MedPathPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val gmmIntentUri = Uri.parse("geo:${facility.latitude},${facility.longitude}?q=${Uri.encode(facility.name)}")
                            val mapIntent = Intent(Intent.ACTION_VIEW, gmmIntentUri)
                            try {
                                context.startActivity(mapIntent)
                            } catch (_: Exception) {
                                val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://maps.google.com/?q=${facility.latitude},${facility.longitude}"))
                                context.startActivity(browserIntent)
                            }
                        },
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = ShapeButton
                    ) {
                        Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Directions", fontWeight = FontWeight.Bold, maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = {
                            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${facility.emergencyPhone.split("/").first().trim()}"))
                            context.startActivity(dialIntent)
                        },
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = ShapeButton
                    ) {
                        Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Call", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }

                if (facility.isEmergency24x7) {
                    OutlinedButton(
                        onClick = onViewLiveBeds,
                        modifier = Modifier.fillMaxWidth().height(42.dp),
                        shape = ShapeButton,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f))
                    ) {
                        Icon(Icons.Default.Emergency, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Emergency Triage & Bed Info", fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun PharmacyCard(pharmacy: Pharmacy, context: Context) {
    val isJanAushadhi = pharmacy.isGovernmentJanAushadhi || pharmacy.type.contains("Jan Aushadhi", ignoreCase = true)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = ShapeCardLarge,
        border = BorderStroke(1.dp, if (isJanAushadhi) status_taken_border else MedPathBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(pharmacy.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = ShapeTag,
                            color = if (isJanAushadhi) status_taken_bg else MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = if (isJanAushadhi) "GOVT JAN AUSHADHI KENDRA" else pharmacy.type.uppercase(),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isJanAushadhi) status_taken_green else MedPathTextSecondary
                            )
                        }
                        if (pharmacy.isLiveOsmResult) {
                            Surface(
                                shape = ShapeTag,
                                color = MedPathMint
                            ) {
                                Text(
                                    text = "LIVE NEARBY",
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MedPathPrimary
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = ShapeCard,
                    color = MedPathMint
                ) {
                    Text(
                        text = formatDistanceLabel(pharmacy.distanceKm),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MedPathPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp), tint = MedPathTextSecondary)
                Spacer(modifier = Modifier.width(4.dp))
                Text(pharmacy.address, style = MaterialTheme.typography.bodySmall, color = MedPathTextSecondary)
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = ShapeTag,
                    color = status_taken_bg
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(12.dp), tint = status_taken_green)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = pharmacy.openHours,
                            style = MaterialTheme.typography.labelSmall,
                            color = status_taken_green,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (pharmacy.homeDelivery) {
                    Surface(
                        shape = ShapeTag,
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Icon(Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Delivery",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Surface(
                shape = ShapeCard,
                color = MedPathMintLight,
                border = BorderStroke(1.dp, MedPathBorder)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                ) {
                    Icon(Icons.Default.LocalOffer, contentDescription = null, modifier = Modifier.size(14.dp), tint = MedPathPrimary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = pharmacy.discountOffer,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MedPathPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val gmmIntentUri = Uri.parse("geo:${pharmacy.latitude},${pharmacy.longitude}?q=${Uri.encode(pharmacy.name)}")
                        val mapIntent = Intent(Intent.ACTION_VIEW, gmmIntentUri)
                        try {
                            context.startActivity(mapIntent)
                        } catch (_: Exception) {
                            val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://maps.google.com/?q=${pharmacy.latitude},${pharmacy.longitude}"))
                            context.startActivity(browserIntent)
                        }
                    },
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = ShapeButton
                ) {
                    Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Directions", fontWeight = FontWeight.Bold, maxLines = 1)
                }

                OutlinedButton(
                    onClick = {
                        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${pharmacy.phone.split("/").first().trim()}"))
                        context.startActivity(dialIntent)
                    },
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = ShapeButton
                ) {
                    Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Call", fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
}
