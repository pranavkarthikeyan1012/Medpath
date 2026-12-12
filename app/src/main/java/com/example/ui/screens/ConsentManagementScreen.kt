package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.example.data.*
import com.example.ui.components.PatientIdBadge
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConsentManagementScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val profile by HealthDataManager.userProfile.collectAsStateWithLifecycle()
    val consents by HealthDataManager.consents.collectAsStateWithLifecycle()
    val auditLogs by HealthDataManager.auditLogs.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(0) } // 0 = Consents, 1 = Grant New Share, 2 = Audit Log
    var recipientName by remember { mutableStateOf("") }
    var recipientType by remember { mutableStateOf("Doctor") }
    var recipientId by remember { mutableStateOf("") }
    var purpose by remember { mutableStateOf("Clinical Consultation & Follow-up") }
    var selectedScopes by remember { mutableStateOf(setOf(ConsentScope.TIMELINE, ConsentScope.MEDICATIONS)) }
    var accessType by remember { mutableStateOf(ConsentAccessType.RECURRING) }
    var durationHours by remember { mutableStateOf(24L) }

    // Security verifier test state
    var probePatientId by remember { mutableStateOf("SUK-TN-999999") }
    var probeResultMessage by remember { mutableStateOf<String?>(null) }

    val now = System.currentTimeMillis()
    val pendingConsents = consents.filter { it.status == ConsentStatus.PENDING }
    val activeConsents = consents.filter { it.isCurrentlyActive(now) }
    val historyConsents = consents.filter { !it.isCurrentlyActive(now) && it.status != ConsentStatus.PENDING }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Consent & Access Control", fontWeight = FontWeight.Bold) },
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
        ) {
            // Identity & Privacy Banner
            Surface(
                color = MedPathMintLight,
                border = BorderStroke(1.dp, MedPathBorder),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                shape = ShapeCard
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Your Data Vault Owner", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        PatientIdBadge(patientId = profile.id)
                    }
                    Text(
                        text = "Knowing your SUKAM Patient ID alone never grants access. Medical records are shared only with your explicit, scope-limited consent and can be revoked anytime.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MedPathTextSecondary
                    )
                }
            }

            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Consents (${pendingConsents.size + activeConsents.size})") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Share Access") }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Audit Log (${auditLogs.size})") }
                )
            }

            when (selectedTab) {
                0 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (pendingConsents.isNotEmpty()) {
                            item {
                                Text("Pending Access Requests (${pendingConsents.size})", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                            }
                            items(pendingConsents, key = { it.id }) { consent ->
                                ConsentCard(
                                    consent = consent,
                                    onGrant = { HealthDataManager.grantConsent(consent.id) },
                                    onDeny = { HealthDataManager.denyConsent(consent.id) },
                                    onRevoke = null
                                )
                            }
                        }

                        item {
                            Text("Active Consents (${activeConsents.size})", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                        }
                        if (activeConsents.isEmpty()) {
                            item {
                                Surface(shape = ShapeCard, border = BorderStroke(1.dp, MedPathBorder), modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        "No active external sharing grants. Tap 'Share Access' to grant scoped temporary access.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MedPathTextSecondary,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                        } else {
                            items(activeConsents, key = { it.id }) { consent ->
                                ConsentCard(
                                    consent = consent,
                                    onGrant = null,
                                    onDeny = null,
                                    onRevoke = {
                                        HealthDataManager.revokeConsent(consent.id)
                                        Toast.makeText(context, "Access revoked for ${consent.recipientName}", Toast.LENGTH_SHORT).show()
                                    }
                                )
                            }
                        }

                        if (historyConsents.isNotEmpty()) {
                            item {
                                Text("Past / Revoked / Expired (${historyConsents.size})", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                            }
                            items(historyConsents, key = { it.id }) { consent ->
                                ConsentCard(consent = consent, onGrant = null, onDeny = null, onRevoke = null)
                            }
                        }

                        // Access-Boundary Verification Tool
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = ShapeCardLarge,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                border = BorderStroke(1.dp, MedPathBorder)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Shield, contentDescription = null, tint = MedPathPrimary, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Verify ID-Only Access Block", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                    }
                                    OutlinedTextField(
                                        value = probePatientId,
                                        onValueChange = { probePatientId = it },
                                        label = { Text("Target Patient ID") },
                                        singleLine = true,
                                        shape = ShapeInput,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                val result = HealthDataManager.fetchPatientRecordsAuthorized(probePatientId)
                                                probeResultMessage = result.fold(
                                                    onSuccess = { "Authorized: ${it.size} records accessible for your active patient session ($probePatientId)." },
                                                    onFailure = { "Blocked by Consent Policy: ${it.message}" }
                                                )
                                            }
                                        },
                                        shape = ShapeButton,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Test Record Access Guard", fontWeight = FontWeight.Bold)
                                    }
                                    if (probeResultMessage != null) {
                                        Text(
                                            text = probeResultMessage!!,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = if (probeResultMessage!!.startsWith("Blocked")) MaterialTheme.colorScheme.error else MedPathPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // GRANT NEW SHARE FORM
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = ShapeCardLarge,
                                border = BorderStroke(1.dp, MedPathBorder)
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text("Grant Controlled Record Access", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                                    OutlinedTextField(
                                        value = recipientName,
                                        onValueChange = { recipientName = it },
                                        label = { Text("Doctor / Hospital / Lab Name *") },
                                        placeholder = { Text("e.g. Dr. Meenakshi, Apollo Greams") },
                                        shape = ShapeInput,
                                        modifier = Modifier.fillMaxWidth().testTag("consent_recipient_input")
                                    )

                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf("Doctor", "Hospital", "Diagnostic Lab", "Pharmacy", "Caregiver").forEach { kind ->
                                            FilterChip(
                                                selected = recipientType == kind,
                                                onClick = { recipientType = kind },
                                                label = { Text(kind, style = MaterialTheme.typography.labelSmall) }
                                            )
                                        }
                                    }

                                    OutlinedTextField(
                                        value = recipientId,
                                        onValueChange = { recipientId = it },
                                        label = { Text("Registration / Facility Code *") },
                                        placeholder = { Text("e.g. TNMC-2019-4481") },
                                        shape = ShapeInput,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    OutlinedTextField(
                                        value = purpose,
                                        onValueChange = { purpose = it },
                                        label = { Text("Purpose of Sharing *") },
                                        shape = ShapeInput,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    Text("Permitted Data Scopes", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    ConsentScope.entries.forEach { scopeItem ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Checkbox(
                                                checked = selectedScopes.contains(scopeItem),
                                                onCheckedChange = { checked ->
                                                    selectedScopes = if (checked) selectedScopes + scopeItem else selectedScopes - scopeItem
                                                }
                                            )
                                            Column {
                                                Text(scopeItem.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                            }
                                        }
                                    }

                                    Text("Access Type & Duration", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = accessType == ConsentAccessType.ONE_TIME,
                                            onClick = { accessType = ConsentAccessType.ONE_TIME },
                                            label = { Text("One-Time View") }
                                        )
                                        FilterChip(
                                            selected = accessType == ConsentAccessType.RECURRING,
                                            onClick = { accessType = ConsentAccessType.RECURRING },
                                            label = { Text("Time-Limited") }
                                        )
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(1L to "1 hr", 24L to "24 hrs", 72L to "3 days", 168L to "7 days").forEach { (hrs, lbl) ->
                                            FilterChip(
                                                selected = durationHours == hrs,
                                                onClick = { durationHours = hrs },
                                                label = { Text(lbl) }
                                            )
                                        }
                                    }

                                    Button(
                                        enabled = recipientName.isNotBlank() && recipientId.isNotBlank() && selectedScopes.isNotEmpty(),
                                        onClick = {
                                            HealthDataManager.requestOrShareConsent(
                                                recipientName = recipientName.trim(),
                                                recipientType = recipientType,
                                                recipientIdentifier = recipientId.trim(),
                                                scopes = selectedScopes.toList(),
                                                purpose = purpose.trim(),
                                                accessType = accessType,
                                                durationHours = durationHours,
                                                grantImmediately = true
                                            )
                                            recipientName = ""
                                            recipientId = ""
                                            selectedTab = 0
                                            Toast.makeText(context, "Scoped consent granted and logged", Toast.LENGTH_SHORT).show()
                                        },
                                        shape = ShapeButton,
                                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("consent_grant_submit")
                                    ) {
                                        Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Grant Scoped Consent", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    // AUDIT LOG VIEWER
                    val formatter = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (auditLogs.isEmpty()) {
                            item {
                                Surface(shape = ShapeCard, border = BorderStroke(1.dp, MedPathBorder), modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        "No audit activity recorded yet for ${profile.id}.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MedPathTextSecondary,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                        } else {
                            items(auditLogs, key = { it.id }) { entry ->
                                Surface(
                                    shape = ShapeCard,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MedPathBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(shape = ShapeTag, color = MedPathMint) {
                                                Text(
                                                    entry.action,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontWeight = FontWeight.Bold,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MedPathPrimary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            Text(
                                                formatter.format(Date(entry.timestampMs)),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MedPathTextSecondary
                                            )
                                        }
                                        Text(entry.details, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                        Text(
                                            "Actor: ${entry.actor} • Resource: ${entry.resourceType}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MedPathTextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConsentCard(
    consent: ConsentRecord,
    onGrant: (() -> Unit)?,
    onDeny: (() -> Unit)?,
    onRevoke: (() -> Unit)?
) {
    val dateFormat = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = ShapeCardLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MedPathBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(consent.recipientName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    Text("${consent.recipientType} • Ref: ${consent.recipientIdentifier}", style = MaterialTheme.typography.bodySmall, color = MedPathTextSecondary)
                }
                Surface(
                    shape = ShapeBadge,
                    color = when (consent.status) {
                        ConsentStatus.GRANTED -> MedPathMint
                        ConsentStatus.PENDING -> MedPathWarningBg
                        else -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                    }
                ) {
                    Text(
                        text = consent.status.name,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text("Purpose: ${consent.purpose}", style = MaterialTheme.typography.bodySmall)
            Text(
                text = "Scopes: ${consent.scopes.joinToString(", ") { it.label }}",
                style = MaterialTheme.typography.bodySmall,
                color = MedPathPrimaryDark,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "${consent.accessType.label} • Valid until ${dateFormat.format(Date(consent.expiresAtMs))}",
                style = MaterialTheme.typography.labelSmall,
                color = MedPathTextSecondary
            )

            if (onGrant != null && onDeny != null) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onGrant, shape = ShapeButton, modifier = Modifier.weight(1f)) {
                        Text("Approve & Grant", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(onClick = onDeny, shape = ShapeButton, modifier = Modifier.weight(1f)) {
                        Text("Deny")
                    }
                }
            }

            if (onRevoke != null) {
                OutlinedButton(
                    onClick = onRevoke,
                    shape = ShapeButton,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Revoke Access Immediately", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
