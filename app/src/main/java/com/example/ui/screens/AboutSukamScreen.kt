package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.ui.components.SukamWordmark
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutSukamScreen(navController: NavController) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("About SUKAM", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { navController.navigateUp() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = ShapeCardLarge,
                colors = CardDefaults.cardColors(containerColor = MedPathMintLight),
                border = BorderStroke(1.dp, MedPathBorder)
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SukamWordmark(showTamil = true, showSubtitle = true)
                    Text(
                        text = "\"Your Health. Your History. Your Next Step.\"",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MedPathPrimary
                    )
                    Text(
                        text = "SUKAM (சுகம்) is a unified digital healthcare platform designed for citizens across Tamil Nadu to connect medical history, daily medication & nutrition plans, document digitization, and regional care discovery.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MedPathTextPrimary
                    )
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = ShapeCardLarge,
                border = BorderStroke(1.dp, MedPathBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = MedPathPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Privacy & Data Governance", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    }
                    Text(
                        text = "• Unique SUKAM Patient ID (SUK-TN-XXXXXX) isolates each patient's records in local Room storage.\n• Salted PBKDF2-HMAC-SHA256 credential hashing & session persistence.\n• Scope-limited consent sharing with immediate revocation and full audit logs.\n• Android Photo Picker zero-permission media selection.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MedPathTextSecondary
                    )
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = ShapeCardLarge,
                border = BorderStroke(1.dp, MedPathBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MedPathPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("External Integration Status", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    }
                    Text(
                        text = "• ABHA / Aadhaar Verification: Extensible interface included; requires authorized UIDAI / NHA ABDM institutional gateway credentials.\n• Live SMS OTP Carrier: Local verification gateway active until an institutional SMS provider is connected.\n• Doctor Dietary Portal: Displays clinician-prescribed plans locally stored; requires hospital EHR sync for live clinic updates.\n• AI Guidance: Informational support only — never replaces licensed clinical consultation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MedPathTextSecondary
                    )
                }
            }

            Surface(
                shape = ShapeCard,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = MedPathPrimary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("SUKAM (சுகம்) Version 2.0.0 Android", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
