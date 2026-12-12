package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
fun CurrentContextScreen(navController: NavController) {
    val profile by HealthDataManager.userProfile.collectAsStateWithLifecycle()
    val medications by HealthDataManager.medications.collectAsStateWithLifecycle()
    val events by HealthDataManager.medicalEvents.collectAsStateWithLifecycle()
    var showAccessibilityDialog by remember { mutableStateOf(false) }

    if (showAccessibilityDialog) {
        AccessibilityDialog(onDismissRequest = { showAccessibilityDialog = false })
    }

    Scaffold(
        containerColor = MedPathMintLight,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Current Clinical Context", fontWeight = FontWeight.Bold, color = MedPathTextPrimary)
                        if (profile.isDemoAccount) {
                            Spacer(modifier = Modifier.width(8.dp))
                            DemoDataBadge()
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { navController.navigateUp() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MedPathMint,
                    border = BorderStroke(1.dp, MedPathBorder),
                    shape = ShapeCardLarge
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Known Conditions & Allergies", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MedPathPrimaryDark)
                        Spacer(modifier = Modifier.height(8.dp))
                        val conditions = profile.chronicConditions.ifEmpty { listOf("No chronic conditions recorded") }
                        conditions.forEach { condition ->
                            Text("- $condition", style = MaterialTheme.typography.bodyMedium, color = MedPathTextPrimary)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Allergies: ${profile.allergies.ifEmpty { listOf("None documented") }.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MedPathPrimaryDark
                        )
                    }
                }
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = Color.White,
                    border = BorderStroke(1.dp, MedPathBorder),
                    shape = ShapeCardLarge
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Recent Clinical Findings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MedPathTextPrimary)
                        Spacer(modifier = Modifier.height(8.dp))
                        if (events.isEmpty()) {
                            Text("No clinical findings logged yet.", style = MaterialTheme.typography.bodyMedium, color = MedPathTextSecondary)
                        } else {
                            events.take(3).forEach { evt ->
                                Text("- ${evt.date}: ${evt.finding}", style = MaterialTheme.typography.bodyMedium, color = MedPathTextPrimary)
                            }
                        }
                    }
                }
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = Color.White,
                    border = BorderStroke(1.dp, MedPathBorder),
                    shape = ShapeCardLarge
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Current Medications", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MedPathTextPrimary)
                        Spacer(modifier = Modifier.height(8.dp))
                        if (medications.isEmpty()) {
                            Text("No active medications.", style = MaterialTheme.typography.bodyMedium, color = MedPathTextSecondary)
                        } else {
                            medications.forEach { med ->
                                Text("- ${med.name} (${med.dosage}, ${med.frequency})", style = MaterialTheme.typography.bodyMedium, color = MedPathTextPrimary)
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "SUKAM organizes your patient-authorized medical history to streamline outpatient visits and triage.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MedPathTextSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = { navController.navigate("navigator") },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = ShapeButton,
                    colors = ButtonDefaults.buttonColors(containerColor = MedPathPrimary)
                ) {
                    Text("Open Care Navigator", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
