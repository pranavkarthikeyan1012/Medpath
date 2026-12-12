package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Medication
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
import com.example.ui.components.DemoDataBadge
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrescriptionExplanationScreen(navController: NavController) {
    val medications by HealthDataManager.medications.collectAsStateWithLifecycle()
    val profile by HealthDataManager.userProfile.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = MedPathMintLight,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Understand Your Prescription",
                            fontWeight = FontWeight.Bold,
                            color = MedPathTextPrimary
                        )
                        Text(
                            "SUKAM Patient Medication Education",
                            style = MaterialTheme.typography.labelSmall,
                            color = MedPathTextSecondary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { navController.navigateUp() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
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
            contentPadding = PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                if (profile.isDemoAccount) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DemoDataBadge()
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "Illustrative prescription schedule",
                            style = MaterialTheme.typography.bodySmall,
                            color = MedPathTextSecondary
                        )
                    }
                }
            }

            if (medications.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = ShapeCardLarge,
                        color = Color.White,
                        border = BorderStroke(1.dp, MedPathBorder)
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text(
                                "No Active Prescriptions",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MedPathTextPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                "Add your prescribed medicines in Medications or scan a prescription slip using SUKAM OCR.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MedPathTextSecondary
                            )
                        }
                    }
                }
            } else {
                items(medications, key = { it.id }) { med ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = ShapeCardLarge,
                        color = Color.White,
                        border = BorderStroke(1.dp, MedPathBorder)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = ShapeIconBox,
                                    color = MedPathMint,
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.Medication,
                                            contentDescription = null,
                                            tint = MedPathPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        "${med.name} (${med.dosage})",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MedPathTextPrimary
                                    )
                                    Text(
                                        "${med.frequency} • ${med.scheduledTime}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MedPathTextSecondary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("Purpose", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MedPathPrimary)
                            Text(med.purpose.ifBlank { "As directed by your physician." }, style = MaterialTheme.typography.bodyMedium, color = MedPathTextPrimary)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Administration Guidance", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MedPathPrimary)
                            Text(med.instruction.ifBlank { "Follow your doctor's prescribed dosage." }, style = MaterialTheme.typography.bodyMedium, color = MedPathTextPrimary)
                        }
                    }
                }
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = ShapeCard,
                    color = MedPathWarningBg,
                    border = BorderStroke(1.dp, MedPathWarningBorder)
                ) {
                    Text(
                        "Safety Reminder: Never stop, double, or substitute prescribed medications independently. Documented allergies: ${profile.allergies.ifEmpty { listOf("None") }.joinToString(", ")}.",
                        modifier = Modifier.padding(14.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MedPathWarningText
                    )
                }
            }
        }
    }
}
