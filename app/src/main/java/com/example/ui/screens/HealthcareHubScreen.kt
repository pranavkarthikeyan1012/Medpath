package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.example.data.HealthDataManager
import com.example.ui.components.AccessibilityDialog
import com.example.ui.components.AccessibilityTopBarAction
import com.example.ui.components.DemoDataBadge
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HealthcareHubScreen(navController: NavController) {
    val context = LocalContext.current
    val profile by HealthDataManager.userProfile.collectAsStateWithLifecycle()
    val selectedDistrict by HealthDataManager.selectedDistrict.collectAsStateWithLifecycle()
    val facilities by HealthDataManager.facilities.collectAsStateWithLifecycle()
    val appointments by HealthDataManager.appointments.collectAsStateWithLifecycle()

    var showAccessibilityDialog by remember { mutableStateOf(false) }

    val pendingVisits = appointments.count { !it.isCompleted }

    if (showAccessibilityDialog) {
        AccessibilityDialog(onDismissRequest = { showAccessibilityDialog = false })
    }

    Scaffold(
        containerColor = MedPathMintLight,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Healthcare Services",
                                fontWeight = FontWeight.Bold,
                                color = MedPathTextPrimary
                            )
                            if (profile.isDemoAccount) {
                                Spacer(modifier = Modifier.width(8.dp))
                                DemoDataBadge()
                            }
                        }
                        Text(
                            text = "Tamil Nadu Hospitals, PHCs, Pharmacies & Labs ($selectedDistrict)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MedPathTextSecondary
                        )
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
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Tamil Nadu Active District & Emergency Helpline Banner
            item {
                Surface(
                    shape = ShapeCardLarge,
                    color = Color.White,
                    border = BorderStroke(1.dp, MedPathBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.LocationOn, contentDescription = null, tint = MedPathPrimary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Column {
                                    Text("Active Care District", fontSize = 11.sp, color = MedPathTextSecondary)
                                    Text("$selectedDistrict, Tamil Nadu", fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = MedPathTextPrimary)
                                }
                            }
                            OutlinedButton(
                                onClick = { navController.navigate("permissions_privacy") },
                                shape = ShapeButton,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text("Change", fontSize = 12.sp)
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = MedPathBorder)
                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:108"))
                                    runCatching { context.startActivity(dialIntent) }
                                },
                                shape = ShapeButton,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("call_108_button")
                            ) {
                                Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("108 Ambulance", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:104"))
                                    runCatching { context.startActivity(dialIntent) }
                                },
                                shape = ShapeButton,
                                border = BorderStroke(1.dp, MedPathPrimary),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("call_104_button")
                            ) {
                                Icon(Icons.Default.SupportAgent, contentDescription = null, tint = MedPathPrimary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("104 TN Health", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = MedPathPrimary)
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "FACILITIES, PHARMACIES & LABS",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MedPathTextSecondary,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            item {
                HubNavigationCard(
                    title = "Emergency Hospitals & Beds",
                    subtitle = "Nearest trauma units, ER contacts & capacity overview",
                    icon = Icons.Default.LocalHospital,
                    badgeText = "Urgent",
                    tag = "healthcare_emergency_card",
                    accentError = true,
                    onClick = { navController.navigate("emergency_hospitals") }
                )
            }

            item {
                HubNavigationCard(
                    title = "Hospitals, Pharmacies & Diagnostic Labs",
                    subtitle = "Directory across Tamil Nadu Govt PHCs, hospitals & lab test bookings",
                    icon = Icons.Default.Explore,
                    badgeText = "${facilities.size} listed",
                    tag = "healthcare_facilities_card",
                    onClick = { navController.navigate("facilities") }
                )
            }

            item {
                Text(
                    text = "CARE COORDINATION",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MedPathTextSecondary,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            item {
                HubNavigationCard(
                    title = "Appointments & Lab Visits",
                    subtitle = "Scheduled consultations, fasting prep checklists & reminders",
                    icon = Icons.Default.CalendarMonth,
                    badgeText = if (pendingVisits > 0) "$pendingVisits Upcoming" else "Schedule",
                    tag = "healthcare_appointments_card",
                    onClick = { navController.navigate("appointments") }
                )
            }

            item {
                HubNavigationCard(
                    title = "Care Navigator & Trajectory",
                    subtitle = "Step-by-step clinical continuity guidance",
                    icon = Icons.Default.Route,
                    tag = "healthcare_navigator_card",
                    onClick = { navController.navigate("navigator") }
                )
            }

            item {
                HubNavigationCard(
                    title = "Current Clinical Context",
                    subtitle = "Active patient snapshot ready for clinician review",
                    icon = Icons.Default.MedicalServices,
                    tag = "healthcare_context_card",
                    onClick = { navController.navigate("context") }
                )
            }

            item {
                HubNavigationCard(
                    title = "AI Symptom Triage",
                    subtitle = "Structured emergency & routine symptom evaluation",
                    icon = Icons.Default.HealthAndSafety,
                    tag = "healthcare_symptom_card",
                    onClick = { navController.navigate("symptom_checker") }
                )
            }
        }
    }
}
