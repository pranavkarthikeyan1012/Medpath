package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Emergency
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.example.data.HealthDataManager
import com.example.ui.components.AccessibilityDialog
import com.example.ui.components.AccessibilityTopBarAction
import com.example.ui.components.DemoDataBadge
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CareNavigatorScreen(navController: NavController) {
    val profile by HealthDataManager.userProfile.collectAsStateWithLifecycle()
    val facilities by HealthDataManager.facilities.collectAsStateWithLifecycle()
    val events by HealthDataManager.medicalEvents.collectAsStateWithLifecycle()
    val appointments by HealthDataManager.appointments.collectAsStateWithLifecycle()
    var showAccessibilityDialog by remember { mutableStateOf(false) }

    val primaryFacility = facilities.firstOrNull { it.isRecommendedEmergency }
        ?: facilities.firstOrNull()
    val nextVisit = appointments.firstOrNull { !it.isCompleted }

    if (showAccessibilityDialog) {
        AccessibilityDialog(onDismissRequest = { showAccessibilityDialog = false })
    }

    Scaffold(
        containerColor = MedPathMintLight,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("SUKAM Care Navigator", fontWeight = FontWeight.Bold, color = MedPathTextPrimary)
                        if (profile.isDemoAccount) {
                            Spacer(modifier = Modifier.width(8.dp))
                            DemoDataBadge()
                        }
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
                    AccessibilityTopBarAction(onOpenDialog = { showAccessibilityDialog = true })
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text("Suggested Care Destination", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MedPathTextPrimary)
                Spacer(modifier = Modifier.height(8.dp))

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MedPathMint,
                    border = BorderStroke(1.dp, MedPathBorder),
                    shape = ShapeCardLarge
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = nextVisit?.specialty ?: "General & Specialty Outpatient Care",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MedPathPrimary
                        )
                        Text(
                            text = nextVisit?.facilityName ?: primaryFacility?.name ?: profile.primaryCareFacility.ifBlank { "Nearest Tamil Nadu Govt Hospital" },
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MedPathTextPrimary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp), tint = MedPathPrimary)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (primaryFacility != null) "${primaryFacility.distanceKm} km • ${primaryFacility.type}" else "${profile.district}, ${profile.state}",
                                color = MedPathTextSecondary
                            )
                        }
                    }
                }
            }

            item {
                Text("Why Was This Suggested?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MedPathTextPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = Color.White,
                    border = BorderStroke(1.dp, MedPathBorder),
                    shape = ShapeCardLarge
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        val reasons = buildList {
                            if (profile.chronicConditions.isNotEmpty()) {
                                add("Active clinical conditions: ${profile.chronicConditions.joinToString(", ")}")
                            }
                            events.take(2).forEach { add("${it.date}: ${it.finding}") }
                            if (isEmpty()) add("Routine preventive care continuity in ${profile.district}, Tamil Nadu")
                        }
                        reasons.forEach { reason ->
                            Row(modifier = Modifier.padding(bottom = 8.dp), verticalAlignment = Alignment.Top) {
                                Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(18.dp), tint = MedPathPrimary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(reason, style = MaterialTheme.typography.bodyMedium, color = MedPathTextPrimary)
                            }
                        }
                    }
                }
            }

            item {
                Text("Documents & Preparation", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MedPathTextPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                val docs = nextVisit?.preparationChecklist?.takeIf { it.isNotEmpty() } ?: listOf(
                    "SUKAM Patient ID (${profile.id})",
                    "Recent lab findings and active medication list",
                    "Known allergy note: ${profile.allergies.ifEmpty { listOf("None") }.joinToString(", ")}"
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = Color.White,
                    border = BorderStroke(1.dp, MedPathBorder),
                    shape = ShapeCard
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        docs.forEach { doc ->
                            Text("- $doc", style = MaterialTheme.typography.bodyMedium, color = MedPathTextPrimary)
                        }
                    }
                }
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MedPathWarningBg,
                    border = BorderStroke(1.dp, MedPathWarningBorder),
                    shape = ShapeCard
                ) {
                    Text(
                        "Care navigation suggestions are informational and should be confirmed with a licensed healthcare professional.",
                        modifier = Modifier.padding(14.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MedPathWarningText
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                FilledTonalButton(
                    onClick = { navController.navigate("emergency_hospitals") },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = ShapeButton
                ) {
                    Icon(Icons.Default.Emergency, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color(0xFFDC2626))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Emergency Hospitals & Beds", fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { navController.navigate("facilities") },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = ShapeButton,
                    colors = ButtonDefaults.buttonColors(containerColor = MedPathPrimary)
                ) {
                    Text("Explore Tamil Nadu Facilities", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
