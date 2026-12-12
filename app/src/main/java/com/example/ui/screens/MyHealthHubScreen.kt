package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.utils.PdfExportDialog
import com.example.utils.PdfExportResult
import com.example.utils.PdfExporter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyHealthHubScreen(navController: NavController) {
    val context = LocalContext.current
    val profile by HealthDataManager.userProfile.collectAsStateWithLifecycle()
    val medications by HealthDataManager.medications.collectAsStateWithLifecycle()
    val events by HealthDataManager.medicalEvents.collectAsStateWithLifecycle()
    val previousDoctors by HealthDataManager.previousDoctors.collectAsStateWithLifecycle()
    val consents by HealthDataManager.consents.collectAsStateWithLifecycle()
    val dietaryPlans by HealthDataManager.dietaryPlans.collectAsStateWithLifecycle()

    var showAccessibilityDialog by remember { mutableStateOf(false) }
    var showQuickAddRecordDialog by remember { mutableStateOf(false) }
    var selectedTimelineEvent by remember { mutableStateOf<MedicalEvent?>(null) }
    var doctorForFollowUp by remember { mutableStateOf<Doctor?>(null) }
    var pdfResult by remember { mutableStateOf<PdfExportResult?>(null) }
    var showPdfDialog by remember { mutableStateOf(false) }
    var showAllDoctors by remember { mutableStateOf(false) }

    val pendingConsents = consents.count { it.status == ConsentStatus.PENDING }
    val activeDietCount = dietaryPlans.count { it.effectiveStatus() == DietaryPlanStatus.ACTIVE }
    val takenCount = medications.count { it.isTaken }

    if (showAccessibilityDialog) {
        AccessibilityDialog(onDismissRequest = { showAccessibilityDialog = false })
    }

    if (showPdfDialog && pdfResult != null) {
        PdfExportDialog(
            result = pdfResult!!,
            onDismiss = { showPdfDialog = false },
            onShare = { PdfExporter.shareSummary(context, pdfResult!!) },
            onCopyText = { PdfExporter.copySummaryText(context, pdfResult!!.formattedSummaryText) },
            onDownload = { PdfExporter.savePdfToDownloads(context, pdfResult!!) },
            onOpenPdf = { PdfExporter.openPdf(context, pdfResult!!) }
        )
    }

    if (showQuickAddRecordDialog) {
        QuickAddRecordDialog(
            onDismiss = { showQuickAddRecordDialog = false },
            onSave = { newEvent ->
                HealthDataManager.addMedicalEvent(newEvent)
                showQuickAddRecordDialog = false
                Toast.makeText(context, "Record added to Medical Timeline", Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (selectedTimelineEvent != null) {
        val evt = selectedTimelineEvent!!
        AlertDialog(
            onDismissRequest = { selectedTimelineEvent = null },
            shape = ShapeDialog,
            title = {
                Column {
                    Text(evt.type.uppercase(), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MedPathPrimary)
                    Text(evt.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Date: ${evt.date}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    if (evt.doctorName.isNotBlank()) {
                        Text("Clinician: ${evt.doctorName}", style = MaterialTheme.typography.bodySmall, color = MedPathTextSecondary)
                    }
                    Text("Source: ${evt.source}", style = MaterialTheme.typography.bodySmall, color = MedPathTextSecondary)
                    HorizontalDivider(color = MedPathBorder)
                    Text("Clinical Finding:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Text(evt.finding, style = MaterialTheme.typography.bodySmall)
                    if (evt.notes.isNotBlank()) {
                        Text("Notes:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Text(evt.notes, style = MaterialTheme.typography.bodySmall, color = MedPathTextSecondary)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        selectedTimelineEvent = null
                        navController.navigate("timeline")
                    },
                    shape = ShapeButton
                ) {
                    Text("Open Full Timeline")
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedTimelineEvent = null }) { Text("Close") }
            }
        )
    }

    if (doctorForFollowUp != null) {
        QuickFollowUpBookingDialog(
            doctor = doctorForFollowUp!!,
            onDismiss = { doctorForFollowUp = null },
            onConfirm = { newAppointment ->
                HealthDataManager.addAppointment(newAppointment)
                doctorForFollowUp = null
                Toast.makeText(context, "Follow-up scheduled with ${newAppointment.doctorName}", Toast.LENGTH_SHORT).show()
                navController.navigate("appointments")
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
                            Text(
                                text = "My Health Hub",
                                fontWeight = FontWeight.Bold,
                                color = MedPathTextPrimary
                            )
                            if (profile.isDemoAccount) {
                                Spacer(modifier = Modifier.width(8.dp))
                                DemoDataBadge()
                            }
                        }
                        Text(
                            text = "Timeline, previous doctors, medicines & records",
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
                .padding(horizontal = 16.dp)
                .testTag("hub_lazy_column"),
            contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PatientIdBadge(
                    patientId = profile.id,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Clickable Metric Tiles (Not Static Placeholders)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HubMetricBox(
                        label = "Records",
                        value = "${events.size}",
                        tag = "hub_metric_records",
                        onClick = { navController.navigate("timeline") },
                        modifier = Modifier.weight(1f)
                    )
                    HubMetricBox(
                        label = "Medications",
                        value = "$takenCount/${medications.size}",
                        tag = "hub_metric_meds",
                        onClick = { navController.navigate("medications") },
                        modifier = Modifier.weight(1f)
                    )
                    HubMetricBox(
                        label = "Doctors",
                        value = "${previousDoctors.size}",
                        tag = "hub_metric_doctors",
                        onClick = { navController.navigate("appointments") },
                        modifier = Modifier.weight(1f)
                    )
                    HubMetricBox(
                        label = "Consents",
                        value = if (pendingConsents > 0) "$pendingConsents New" else "${consents.size}",
                        tag = "hub_metric_consents",
                        onClick = { navController.navigate("consents") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Working Quick Actions 2x2 Grid
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("hub_quick_actions_row"),
                    shape = ShapeCardLarge,
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, MedPathBorder)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "QUICK CLINICAL ACTIONS",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MedPathTextSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QuickActionTile(
                                label = "Log Record",
                                icon = Icons.Default.AddCircleOutline,
                                tag = "hub_quick_log_record",
                                onClick = { showQuickAddRecordDialog = true },
                                modifier = Modifier.weight(1f)
                            )
                            QuickActionTile(
                                label = "Scan Document",
                                icon = Icons.Default.DocumentScanner,
                                tag = "hub_quick_scan_ocr",
                                onClick = { navController.navigate("ocr_scanner") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QuickActionTile(
                                label = "Upload File",
                                icon = Icons.Default.UploadFile,
                                tag = "hub_quick_upload",
                                onClick = { navController.navigate("upload") },
                                modifier = Modifier.weight(1f)
                            )
                            QuickActionTile(
                                label = "Export PDF",
                                icon = Icons.Default.PictureAsPdf,
                                tag = "hub_quick_export_pdf",
                                onClick = {
                                    pdfResult = PdfExporter.exportMedicalSummary(context)
                                    showPdfDialog = true
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Interactive Today's Medications Section
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("hub_active_medications_section"),
                    shape = ShapeCardLarge,
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, MedPathBorder)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Medication, contentDescription = null, tint = MedPathPrimary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Today's Medications ($takenCount/${medications.size})", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                            }
                            TextButton(
                                onClick = { navController.navigate("medications") },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("hub_medications_card")
                            ) {
                                Text("Manage All", fontWeight = FontWeight.Bold)
                            }
                        }

                        val priorityMeds = remember(medications) {
                            medications.sortedBy { it.isTaken }.take(3)
                        }
                        if (priorityMeds.isEmpty()) {
                            Text(
                                text = "No medications added yet. Tap Manage All to add your prescription.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MedPathTextSecondary
                            )
                        } else {
                            priorityMeds.forEach { med ->
                                Surface(
                                    shape = ShapeCard,
                                    color = if (med.isTaken) status_taken_bg else MedPathMintLight,
                                    border = BorderStroke(1.dp, if (med.isTaken) status_taken_border else MedPathBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${med.name} (${med.dosage})",
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MedPathTextPrimary
                                            )
                                            Text(
                                                text = "${med.scheduledTime} • ${med.instruction}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MedPathTextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        FilledTonalButton(
                                            onClick = { HealthDataManager.toggleMedicationTaken(med.id) },
                                            shape = ShapeButton,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.testTag("hub_med_toggle_${med.id}"),
                                            colors = ButtonDefaults.filledTonalButtonColors(
                                                containerColor = if (med.isTaken) MedPathMint else MedPathPrimary,
                                                contentColor = if (med.isTaken) MedPathPrimary else Color.White
                                            )
                                        ) {
                                            Text(
                                                text = if (med.isTaken) "Taken" else "Mark Taken",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Preserved & Interactive Medical Timeline Section
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("hub_recent_timeline_section"),
                    shape = ShapeCardLarge,
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, MedPathBorder)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Timeline, contentDescription = null, tint = MedPathPrimary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Medical Timeline (${events.size})", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                            }
                            Row {
                                TextButton(
                                    onClick = { showQuickAddRecordDialog = true },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text("+ Add", fontWeight = FontWeight.Bold)
                                }
                                TextButton(
                                    onClick = { navController.navigate("timeline") },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                    modifier = Modifier.testTag("hub_timeline_card")
                                ) {
                                    Text("Full Timeline", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        if (events.isEmpty()) {
                            Text(
                                text = "No clinical events logged yet. Tap + Add or Scan OCR to build your timeline.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MedPathTextSecondary
                            )
                        } else {
                            events.take(3).forEach { evt ->
                                Surface(
                                    onClick = { selectedTimelineEvent = evt },
                                    shape = ShapeCard,
                                    color = MedPathMintLight,
                                    border = BorderStroke(1.dp, MedPathBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                shape = ShapeTag,
                                                color = if (evt.severity == "Attention") MedPathWarningBg else MedPathMint
                                            ) {
                                                Text(
                                                    text = evt.type.uppercase(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (evt.severity == "Attention") MedPathWarningText else MedPathPrimary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            Text(evt.date, style = MaterialTheme.typography.labelSmall, color = MedPathTextSecondary)
                                        }
                                        Text(evt.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall, color = MedPathTextPrimary)
                                        Text(
                                            text = evt.finding,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MedPathTextSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Preserved & Interactive Previous Treating Doctors Section
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("hub_previous_doctors_section"),
                    shape = ShapeCardLarge,
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, MedPathBorder)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.MedicalServices, contentDescription = null, tint = MedPathPrimary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Previous Treating Doctors (${previousDoctors.size})", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                            }
                            TextButton(
                                onClick = { navController.navigate("appointments") },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("All Visits", fontWeight = FontWeight.Bold)
                            }
                        }

                        val doctorsToShow = if (showAllDoctors) previousDoctors else previousDoctors.take(2)
                        doctorsToShow.forEach { doc ->
                            Surface(
                                shape = ShapeCard,
                                color = MedPathMintLight,
                                border = BorderStroke(1.dp, MedPathBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(doc.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, color = MedPathTextPrimary)
                                            Text("${doc.specialty} • ${doc.facilityName}", style = MaterialTheme.typography.labelSmall, color = MedPathPrimary)
                                        }
                                        Text(doc.lastTreatedDate, style = MaterialTheme.typography.labelSmall, color = MedPathTextSecondary)
                                    }
                                    Text(
                                        text = "Treated for: ${doc.pastTreatedCondition}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MedPathTextSecondary
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${doc.phone}"))
                                                context.startActivity(dialIntent)
                                            },
                                            shape = ShapeButton,
                                            modifier = Modifier.weight(1f),
                                            contentPadding = PaddingValues(vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Call", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                        }
                                        Button(
                                            onClick = { doctorForFollowUp = doc },
                                            shape = ShapeButton,
                                            modifier = Modifier.weight(1.3f).testTag("hub_book_followup_${doc.id}"),
                                            contentPadding = PaddingValues(vertical = 6.dp)
                                        ) {
                                            Icon(Icons.Default.EventAvailable, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Book Follow-up", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }

                        if (previousDoctors.size > 2) {
                            TextButton(
                                onClick = { showAllDoctors = !showAllDoctors },
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            ) {
                                Text(
                                    text = if (showAllDoctors) "Show Fewer Doctors" else "Show All ${previousDoctors.size} Treating Doctors",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "CARE PLANS, ANALYSIS & SHARING",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MedPathTextSecondary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            item {
                HubNavigationCard(
                    title = "Dietary & Nutrition Care",
                    subtitle = "Clinician-prescribed meal plans & reminders",
                    icon = Icons.Default.RestaurantMenu,
                    badgeText = if (activeDietCount > 0) "$activeDietCount Active" else "View plans",
                    tag = "hub_dietary_card",
                    onClick = { navController.navigate("dietary") }
                )
            }

            item {
                HubNavigationCard(
                    title = "Clinical Profile Analysis",
                    subtitle = "Continuity index, lab flags & allergy cautions",
                    icon = Icons.Default.Analytics,
                    tag = "hub_analysis_card",
                    onClick = { navController.navigate("profile_analysis") }
                )
            }

            item {
                HubNavigationCard(
                    title = "Understand Your Prescription",
                    subtitle = "Plain-language purpose & safe administration notes",
                    icon = Icons.Default.Description,
                    tag = "hub_prescription_card",
                    onClick = { navController.navigate("prescription") }
                )
            }

            item {
                HubNavigationCard(
                    title = "Consent & Access Control",
                    subtitle = "Manage clinician shares, revocation & audit trail",
                    icon = Icons.Default.PrivacyTip,
                    badgeText = if (pendingConsents > 0) "$pendingConsents Pending" else "Protected",
                    tag = "hub_consents_card",
                    onClick = { navController.navigate("consents") }
                )
            }

            item {
                HubNavigationCard(
                    title = "Permissions & Privacy Hub",
                    subtitle = "Review location, notification, camera & mic controls",
                    icon = Icons.Default.VerifiedUser,
                    tag = "hub_permissions_card",
                    onClick = { navController.navigate("permissions_privacy") }
                )
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        shape = ShapeButton,
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MedPathMintLight,
            contentColor = MedPathTextPrimary
        ),
        border = BorderStroke(1.dp, MedPathBorder),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        modifier = modifier
            .height(48.dp)
            .testTag(tag)
    ) {
        Icon(icon, contentDescription = label, tint = MedPathPrimary, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = MedPathTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickAddRecordDialog(
    onDismiss: () -> Unit,
    onSave: (MedicalEvent) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf("Consultation") }
    var finding by remember { mutableStateOf("") }
    var doctorName by remember { mutableStateOf("") }
    var facility by remember { mutableStateOf("") }
    var date by remember { mutableStateOf("October 2026") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val recordTypes = listOf("Consultation", "Lab Result", "Prescription", "Diagnosis", "Procedure")

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = ShapeDialog,
            color = Color.White,
            border = BorderStroke(1.dp, MedPathBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Log Medical Record",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MedPathTextPrimary
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        recordTypes.forEach { type ->
                            FilterChip(
                                selected = selectedType == type,
                                onClick = { selectedType = type },
                                shape = ShapeTag,
                                label = { Text(type, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it; errorMsg = null },
                        label = { Text("Record Title *") },
                        placeholder = { Text("e.g., HbA1c Follow-up Lab") },
                        singleLine = true,
                        shape = ShapeInput,
                        modifier = Modifier.fillMaxWidth().testTag("quick_record_title_input")
                    )
                    OutlinedTextField(
                        value = finding,
                        onValueChange = { finding = it; errorMsg = null },
                        label = { Text("Key Finding / Summary *") },
                        placeholder = { Text("e.g., Fasting glucose 128 mg/dL") },
                        shape = ShapeInput,
                        modifier = Modifier.fillMaxWidth().testTag("quick_record_finding_input")
                    )
                    OutlinedTextField(
                        value = doctorName,
                        onValueChange = { doctorName = it },
                        label = { Text("Doctor Name (Optional)") },
                        singleLine = true,
                        shape = ShapeInput,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = facility,
                        onValueChange = { facility = it },
                        label = { Text("Hospital / Lab Name (Optional)") },
                        singleLine = true,
                        shape = ShapeInput,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = date,
                        onValueChange = { date = it },
                        label = { Text("Date") },
                        singleLine = true,
                        shape = ShapeInput,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (errorMsg != null) {
                        Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (title.isBlank() || finding.isBlank()) {
                                errorMsg = "Please enter both a record title and clinical finding."
                                return@Button
                            }
                            onSave(
                                MedicalEvent(
                                    id = "evt_quick_${System.currentTimeMillis()}",
                                    date = date.ifBlank { "Recent" },
                                    type = selectedType,
                                    title = title.trim(),
                                    finding = finding.trim(),
                                    source = facility.ifBlank { "Patient Logged in SUKAM" },
                                    relatedCondition = "Clinical Record",
                                    doctorName = doctorName.trim(),
                                    severity = "Routine",
                                    notes = "Added via My Health Hub"
                                )
                            )
                        },
                        shape = ShapeButton,
                        modifier = Modifier.testTag("quick_record_save_button")
                    ) {
                        Text("Save to Timeline", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickFollowUpBookingDialog(
    doctor: Doctor,
    onDismiss: () -> Unit,
    onConfirm: (AppointmentReminder) -> Unit
) {
    var dateText by remember { mutableStateOf("Next Monday") }
    var timeText by remember { mutableStateOf("10:30 AM") }
    var notes by remember { mutableStateOf("Follow-up for ${doctor.pastTreatedCondition}") }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = ShapeDialog,
        title = { Text("Book Follow-up Visit", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${doctor.name} (${doctor.specialty})", fontWeight = FontWeight.Bold, color = MedPathPrimary)
                Text(doctor.facilityName, style = MaterialTheme.typography.bodySmall, color = MedPathTextSecondary)
                OutlinedTextField(
                    value = dateText,
                    onValueChange = { dateText = it },
                    label = { Text("Preferred Date") },
                    singleLine = true,
                    shape = ShapeInput,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = timeText,
                    onValueChange = { timeText = it },
                    label = { Text("Preferred Time") },
                    singleLine = true,
                    shape = ShapeInput,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Visit Purpose / Notes") },
                    shape = ShapeInput,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        AppointmentReminder(
                            id = "apt_doc_${System.currentTimeMillis() % 100000}",
                            title = "${doctor.specialty} Follow-up",
                            doctorName = doctor.name,
                            specialty = doctor.specialty,
                            facilityName = doctor.facilityName,
                            departmentLocation = "OPD Consultation Desk",
                            date = dateText.ifBlank { "Upcoming" },
                            time = timeText.ifBlank { "10:30 AM" },
                            relativeDays = "Scheduled",
                            preparationChecklist = listOf("Carry recent labs & SUKAM ID", "Bring active medication list"),
                            notes = notes,
                            reminderEnabled = true,
                            isCompleted = false
                        )
                    )
                },
                shape = ShapeButton
            ) {
                Text("Confirm Visit", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
internal fun HubMetricBox(
    label: String,
    value: String,
    tag: String = "",
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = if (tag.isNotBlank()) modifier.testTag(tag) else modifier,
        shape = ShapeCard,
        color = Color.White,
        border = BorderStroke(1.dp, MedPathBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = MedPathPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                fontSize = 10.5.sp,
                color = MedPathTextSecondary
            )
        }
    }
}

@Composable
internal fun HubNavigationCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    badgeText: String? = null,
    tag: String,
    accentError: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = ShapeCardLarge,
        color = Color.White,
        border = BorderStroke(1.dp, if (accentError) Color(0xFFFCA5A5) else MedPathBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = ShapeIconBox,
                color = if (accentError) Color(0xFFFEE2E2) else MedPathMint,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (accentError) Color(0xFFDC2626) else MedPathPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MedPathTextPrimary,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!badgeText.isNullOrBlank()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = ShapeTag,
                            color = if (accentError) Color(0xFFFEE2E2) else MedPathMint
                        ) {
                            Text(
                                text = badgeText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (accentError) Color(0xFFDC2626) else MedPathPrimary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = MedPathTextSecondary
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Open",
                tint = MedPathTextSecondary
            )
        }
    }
}
