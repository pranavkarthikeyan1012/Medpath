package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.example.data.EmergencyContact
import com.example.data.HealthDataManager
import com.example.data.TamilNaduDirectory
import com.example.data.UserProfile
import com.example.security.SecurityUtils
import com.example.ui.components.AccessibilityDialog
import com.example.ui.components.AccessibilityTopBarAction
import com.example.ui.components.DemoDataBadge
import com.example.ui.components.PatientAvatar
import com.example.ui.components.PatientIdBadge
import com.example.ui.theme.*
import com.example.utils.PdfExportDialog
import com.example.utils.PdfExportResult
import com.example.utils.PdfExporter
import com.example.utils.ProfilePhotoManager
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserProfileScreen(navController: NavController) {
    val context = LocalContext.current
    val profile by HealthDataManager.userProfile.collectAsStateWithLifecycle()
    val authSession by HealthDataManager.authSession.collectAsStateWithLifecycle()
    val analysis by HealthDataManager.profileAnalysis.collectAsStateWithLifecycle()

    var showEditDialog by remember { mutableStateOf(false) }
    var showAccessibilityDialog by remember { mutableStateOf(false) }
    var showAllergiesDialog by remember { mutableStateOf(false) }
    var showPhotoSheet by remember { mutableStateOf(false) }
    var showAddContactDialog by remember { mutableStateOf<EmergencyContact?>(null) }
    var showNewContactDialog by remember { mutableStateOf(false) }
    var showAbdmDialog by remember { mutableStateOf(false) }
    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }
    var pdfExportResult by remember { mutableStateOf<PdfExportResult?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val saved = ProfilePhotoManager.saveProfilePhotoFromUri(context, uri, profile.id)
            if (saved != null) {
                HealthDataManager.updateProfilePhoto(saved)
                Toast.makeText(context, "Profile photo updated", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCaptureUri
        if (success && uri != null) {
            val saved = ProfilePhotoManager.saveProfilePhotoFromUri(context, uri, profile.id)
            if (saved != null) {
                HealthDataManager.updateProfilePhoto(saved)
                Toast.makeText(context, "Profile photo captured", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = ProfilePhotoManager.createCameraCaptureUri(context, profile.id)
            pendingCaptureUri = uri
            if (uri != null) cameraLauncher.launch(uri)
        } else {
            Toast.makeText(context, "Camera permission denied. Use Photo Picker instead.", Toast.LENGTH_LONG).show()
        }
    }

    if (showAccessibilityDialog) {
        AccessibilityDialog(onDismissRequest = { showAccessibilityDialog = false })
    }

    if (pdfExportResult != null) {
        PdfExportDialog(
            result = pdfExportResult!!,
            onDismiss = { pdfExportResult = null },
            onShare = {
                val res = pdfExportResult!!
                pdfExportResult = null
                PdfExporter.shareSummary(context, res)
            },
            onCopyText = {
                val res = pdfExportResult!!
                pdfExportResult = null
                PdfExporter.copySummaryText(context, res.formattedSummaryText)
            },
            onOpenPdf = {
                val res = pdfExportResult!!
                PdfExporter.openPdf(context, res)
            },
            onDownload = {
                PdfExporter.savePdfToDownloads(context, pdfExportResult!!)
            }
        )
    }

    if (showPhotoSheet) {
        AlertDialog(
            onDismissRequest = { showPhotoSheet = false },
            shape = ShapeDialog,
            title = { Text("Profile Photograph", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            showPhotoSheet = false
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = ShapeButton
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Choose from Photo Picker")
                    }
                    OutlinedButton(
                        onClick = {
                            showPhotoSheet = false
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                val uri = ProfilePhotoManager.createCameraCaptureUri(context, profile.id)
                                pendingCaptureUri = uri
                                if (uri != null) cameraLauncher.launch(uri)
                            } else {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = ShapeButton
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Take Photo with Camera")
                    }
                    if (!profile.profilePhotoUri.isNullOrBlank()) {
                        TextButton(
                            onClick = {
                                ProfilePhotoManager.deleteProfilePhoto(profile.profilePhotoUri)
                                HealthDataManager.updateProfilePhoto(null)
                                showPhotoSheet = false
                                Toast.makeText(context, "Profile photo removed", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Remove Current Photo", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPhotoSheet = false }) { Text("Close") }
            }
        )
    }

    if (showAllergiesDialog) {
        ManageAllergiesDialog(
            currentAllergies = profile.allergies,
            onDismiss = { showAllergiesDialog = false },
            onAddAllergy = { HealthDataManager.addAllergy(it) },
            onRemoveAllergy = { HealthDataManager.removeAllergy(it) }
        )
    }

    if (showEditDialog) {
        EditProfileDialog(
            currentProfile = profile,
            onDismiss = { showEditDialog = false },
            onSave = { updated ->
                HealthDataManager.updateProfile(updated)
                showEditDialog = false
                Toast.makeText(context, "SUKAM profile updated", Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (showNewContactDialog || showAddContactDialog != null) {
        EmergencyContactDialog(
            existing = showAddContactDialog,
            onDismiss = {
                showNewContactDialog = false
                showAddContactDialog = null
            },
            onSave = { contact ->
                HealthDataManager.addOrUpdateEmergencyContact(contact)
                showNewContactDialog = false
                showAddContactDialog = null
            }
        )
    }

    if (showAbdmDialog) {
        val capability = remember { HealthDataManager.identityVerificationProvider.getCapability() }
        AlertDialog(
            onDismissRequest = { showAbdmDialog = false },
            shape = ShapeDialog,
            title = { Text("Aadhaar / ABHA Verification Readiness", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = capability.summaryTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = capability.requirementNotice,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider(color = MedPathBorder)
                    Text(
                        text = "Missing Institutional Dependencies:",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    capability.missingDependencies.forEach { dep ->
                        Text("• $dep", style = MaterialTheme.typography.bodySmall)
                    }
                    Surface(
                        shape = ShapeCard,
                        color = MedPathMintLight,
                        border = BorderStroke(1.dp, MedPathBorder)
                    ) {
                        Text(
                            text = "SUKAM never prompts for, collects, or stores raw 12-digit Aadhaar numbers directly on device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MedPathPrimaryDark,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showAbdmDialog = false }, shape = ShapeButton) {
                    Text("Understood")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "SUKAM Profile",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleLarge
                    )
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
                    IconButton(
                        onClick = { showEditDialog = true },
                        modifier = Modifier.testTag("edit_profile_button")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit Profile", tint = MaterialTheme.colorScheme.primary)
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Patient Header Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = ShapeCardLarge,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box {
                                PatientAvatar(
                                    name = profile.name,
                                    photoUri = profile.profilePhotoUri,
                                    size = 64.dp
                                )
                                SmallFloatingActionButton(
                                    onClick = { showPhotoSheet = true },
                                    shape = ShapeIconBox,
                                    containerColor = MedPathMint,
                                    contentColor = MedPathPrimary,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(26.dp)
                                        .testTag("change_photo_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PhotoCamera,
                                        contentDescription = "Update profile photo",
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = profile.name,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (authSession.isDemoMode || profile.isDemoAccount) {
                                        DemoDataBadge()
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                PatientIdBadge(patientId = profile.id)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${profile.age} yrs • ${profile.gender} • ${profile.district}, ${profile.state}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = {
                                val res = PdfExporter.exportMedicalSummary(context)
                                pdfExportResult = res
                                Toast.makeText(context, "Medical Profile PDF generated (${res.fileSizeKb} KB)", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = ShapeButton
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Export SUKAM Summary PDF", fontWeight = FontWeight.Bold)
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { navController.navigate("consents") },
                                modifier = Modifier.weight(1f).height(44.dp),
                                shape = ShapeButton
                            ) {
                                Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Consents", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }

                            OutlinedButton(
                                onClick = { navController.navigate("permissions_privacy") },
                                modifier = Modifier.weight(1f).height(44.dp),
                                shape = ShapeButton
                            ) {
                                Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Permissions", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }

                            OutlinedButton(
                                onClick = { navController.navigate("profile_analysis") },
                                modifier = Modifier.weight(1f).height(44.dp),
                                shape = ShapeButton
                            ) {
                                Icon(Icons.Default.Analytics, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Analysis", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // ABDM / Aadhaar Identity Readiness Card (Honest, no unverified Aadhaar input)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = ShapeCardLarge,
                    colors = CardDefaults.cardColors(containerColor = MedPathMintLight),
                    border = BorderStroke(1.dp, MedPathBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = ShapeIconBox,
                            color = MedPathMint,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Badge, contentDescription = null, tint = MedPathPrimary)
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("National Health ID (ABHA / Aadhaar)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Status: ${profile.abhaVerificationStatus}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MedPathTextSecondary
                            )
                        }
                        TextButton(onClick = { showAbdmDialog = true }) {
                            Text("Details", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Demographics & Clinical Biometrics
            item {
                Text(
                    text = "Demographics & Clinical Profile",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = ShapeCardLarge,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            InfoTile(modifier = Modifier.weight(1f), label = "Date of Birth", value = profile.dob.ifBlank { "Not set" })
                            InfoTile(modifier = Modifier.weight(1f), label = "Blood Group", value = profile.bloodGroup)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            InfoTile(modifier = Modifier.weight(1f), label = "Height / Weight", value = "${profile.heightCm} cm • ${profile.weightKg} kg")
                            InfoTile(modifier = Modifier.weight(1f), label = "BMI Index", value = "${profile.bmi} (${profile.bmiCategory})")
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            InfoTile(modifier = Modifier.weight(1f), label = "District / State", value = "${profile.district}, ${profile.state}")
                            InfoTile(modifier = Modifier.weight(1f), label = "Continuity Score", value = "${analysis.continuityScore}/100")
                        }
                        if (profile.address.isNotBlank()) {
                            InfoTile(modifier = Modifier.fillMaxWidth(), label = "Residential Address", value = profile.address)
                        }
                        InfoTile(modifier = Modifier.fillMaxWidth(), label = "Primary Care Facility", value = profile.primaryCareFacility)
                        InfoTile(modifier = Modifier.fillMaxWidth(), label = "Attending Physician", value = profile.primaryPhysician)
                        if (profile.chronicConditions.isNotEmpty()) {
                            InfoTile(modifier = Modifier.fillMaxWidth(), label = "Chronic Conditions", value = profile.chronicConditions.joinToString(", "))
                        }
                        if (profile.pastSurgeries.isNotEmpty()) {
                            InfoTile(modifier = Modifier.fillMaxWidth(), label = "Past Surgeries", value = profile.pastSurgeries.joinToString(", "))
                        }
                        if (profile.currentMedicationNotes.isNotBlank()) {
                            InfoTile(modifier = Modifier.fillMaxWidth(), label = "Current Medication Notes", value = profile.currentMedicationNotes)
                        }
                    }
                }
            }

            // Contact & Multiple Emergency Contacts
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Contact & Emergency Network", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { showNewContactDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add ICE", fontWeight = FontWeight.Bold)
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = ShapeCardLarge,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        DetailRow(icon = Icons.Default.Email, label = "Email Address", value = profile.email)
                        DetailRow(icon = Icons.Default.Phone, label = "Mobile Number", value = profile.phone)
                        HorizontalDivider(color = MedPathBorder)

                        val contacts = profile.emergencyContacts.ifEmpty {
                            if (profile.emergencyContactName.isNotBlank()) {
                                listOf(
                                    EmergencyContact(
                                        id = "legacy",
                                        name = profile.emergencyContactName,
                                        relationship = profile.emergencyContactRelation,
                                        phone = profile.emergencyContactPhone,
                                        isPrimary = true
                                    )
                                )
                            } else emptyList()
                        }

                        if (contacts.isEmpty()) {
                            Text(
                                text = "No emergency contacts saved yet. Add a family member or caregiver.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MedPathTextSecondary
                            )
                        } else {
                            contacts.forEach { contact ->
                                Surface(
                                    shape = ShapeCard,
                                    color = MedPathMintLight,
                                    border = BorderStroke(1.dp, MedPathBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.ContactEmergency, contentDescription = null, tint = MedPathPrimary, modifier = Modifier.size(20.dp))
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(contact.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                                if (contact.isPrimary) {
                                                    Surface(shape = ShapeTag, color = MedPathMint) {
                                                        Text(
                                                            "PRIMARY",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MedPathPrimary,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                "${contact.relationship} • ${contact.phone}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MedPathTextSecondary
                                            )
                                        }
                                        IconButton(onClick = { showAddContactDialog = contact }) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit ${contact.name}", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { HealthDataManager.removeEmergencyContact(contact.id) }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete ${contact.name}", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Known Allergies
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Known Drug Allergies", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("${profile.allergies.size} active contraindications recorded", style = MaterialTheme.typography.bodySmall, color = MedPathTextSecondary)
                    }
                    OutlinedButton(onClick = { showAllergiesDialog = true }, shape = ShapeButton) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Manage", fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (profile.allergies.isEmpty()) {
                    Surface(
                        shape = ShapeCard,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MedPathBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No drug allergies recorded. Tap Manage to record adverse medication reactions.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MedPathTextSecondary,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        profile.allergies.forEach { allergy ->
                            Surface(
                                shape = ShapeCard,
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(allergy, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                                    }
                                    IconButton(onClick = { HealthDataManager.removeAllergy(allergy) }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Default.Close, contentDescription = "Remove $allergy", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // About & Sign Out
            item {
                OutlinedButton(
                    onClick = { navController.navigate("about_sukam") },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = ShapeButton
                ) {
                    Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("About SUKAM (சுகம்) Platform", fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = {
                        HealthDataManager.logout()
                        navController.navigate("landing") {
                            popUpTo(0) { inclusive = true }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("sign_out_button"),
                    shape = ShapeButton,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sign Out of SUKAM", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun InfoTile(modifier: Modifier = Modifier, label: String, value: String) {
    Surface(
        modifier = modifier,
        shape = ShapeCard,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MedPathBorder)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(2.dp))
            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun DetailRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileDialog(
    currentProfile: UserProfile,
    onDismiss: () -> Unit,
    onSave: (UserProfile) -> Unit
) {
    var name by remember { mutableStateOf(currentProfile.name) }
    var dob by remember { mutableStateOf(currentProfile.dob) }
    var gender by remember { mutableStateOf(currentProfile.gender) }
    var bloodGroup by remember { mutableStateOf(currentProfile.bloodGroup) }
    var phone by remember { mutableStateOf(currentProfile.phone) }
    var email by remember { mutableStateOf(currentProfile.email) }
    var district by remember { mutableStateOf(currentProfile.district) }
    var address by remember { mutableStateOf(currentProfile.address) }
    var height by remember { mutableStateOf(currentProfile.heightCm.toString()) }
    var weight by remember { mutableStateOf(currentProfile.weightKg.toString()) }
    var conditionsText by remember { mutableStateOf(currentProfile.chronicConditions.joinToString(", ")) }
    var surgeriesText by remember { mutableStateOf(currentProfile.pastSurgeries.joinToString(", ")) }
    var medNotes by remember { mutableStateOf(currentProfile.currentMedicationNotes) }
    var facility by remember { mutableStateOf(currentProfile.primaryCareFacility) }
    var physician by remember { mutableStateOf(currentProfile.primaryPhysician) }
    var districtExpanded by remember { mutableStateOf(false) }
    var confirmStep by remember { mutableStateOf(false) }

    if (confirmStep) {
        AlertDialog(
            onDismissRequest = { confirmStep = false },
            shape = ShapeDialog,
            title = { Text("Confirm Clinical Profile Update", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Saving changes updates your SUKAM Patient Profile, calculated age, and clinical context used by reminders and AI safety checks.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val updated = currentProfile.copy(
                            name = name.trim().ifBlank { currentProfile.name },
                            dob = dob.trim(),
                            age = SecurityUtils.calculateAgeFromDob(dob) ?: currentProfile.age,
                            gender = gender,
                            bloodGroup = bloodGroup,
                            phone = phone.trim(),
                            email = email.trim(),
                            district = district,
                            address = address.trim(),
                            heightCm = height.toIntOrNull() ?: currentProfile.heightCm,
                            weightKg = weight.toDoubleOrNull() ?: currentProfile.weightKg,
                            chronicConditions = conditionsText.split(",").map { it.trim() }.filter { it.isNotBlank() },
                            pastSurgeries = surgeriesText.split(",").map { it.trim() }.filter { it.isNotBlank() },
                            currentMedicationNotes = medNotes.trim(),
                            primaryCareFacility = facility.trim(),
                            primaryPhysician = physician.trim()
                        )
                        onSave(updated)
                    },
                    shape = ShapeButton
                ) {
                    Text("Confirm & Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmStep = false }) { Text("Back") }
            }
        )
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            shape = ShapeDialog,
            title = { Text("Edit SUKAM Profile", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name") }, shape = ShapeInput, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = dob, onValueChange = { dob = it }, label = { Text("Date of Birth (DD/MM/YYYY)") }, shape = ShapeInput, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Mobile Phone") }, shape = ShapeInput, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email Address") }, shape = ShapeInput, modifier = Modifier.fillMaxWidth())

                    ExposedDropdownMenuBox(expanded = districtExpanded, onExpandedChange = { districtExpanded = it }) {
                        OutlinedTextField(
                            value = district,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Tamil Nadu District") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = districtExpanded) },
                            modifier = Modifier.menuAnchor().fillMaxWidth(),
                            shape = ShapeInput
                        )
                        ExposedDropdownMenu(expanded = districtExpanded, onDismissRequest = { districtExpanded = false }) {
                            TamilNaduDirectory.districts.forEach { d ->
                                DropdownMenuItem(text = { Text(d) }, onClick = { district = d; districtExpanded = false })
                            }
                        }
                    }

                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") }, shape = ShapeInput, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = height, onValueChange = { height = it }, label = { Text("Height (cm)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), shape = ShapeInput, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = weight, onValueChange = { weight = it }, label = { Text("Weight (kg)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), shape = ShapeInput, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = bloodGroup, onValueChange = { bloodGroup = it }, label = { Text("Blood Group") }, shape = ShapeInput, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = conditionsText, onValueChange = { conditionsText = it }, label = { Text("Chronic Conditions (comma-separated)") }, shape = ShapeInput, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = surgeriesText, onValueChange = { surgeriesText = it }, label = { Text("Past Surgeries (comma-separated)") }, shape = ShapeInput, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = medNotes, onValueChange = { medNotes = it }, label = { Text("Medication Notes") }, shape = ShapeInput, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = facility, onValueChange = { facility = it }, label = { Text("Primary Care Facility") }, shape = ShapeInput, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = physician, onValueChange = { physician = it }, label = { Text("Attending Physician") }, shape = ShapeInput, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = { confirmStep = true }, shape = ShapeButton, modifier = Modifier.height(48.dp)) {
                    Text("Review & Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EmergencyContactDialog(
    existing: EmergencyContact?,
    onDismiss: () -> Unit,
    onSave: (EmergencyContact) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var relationship by remember { mutableStateOf(existing?.relationship ?: TamilNaduDirectory.emergencyRelationships.first()) }
    var isPrimary by remember { mutableStateOf(existing?.isPrimary ?: true) }
    var relExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = ShapeDialog,
        title = { Text(if (existing == null) "Add Emergency Contact" else "Edit Emergency Contact", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Contact Name *") }, shape = ShapeInput, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Mobile Phone *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), shape = ShapeInput, modifier = Modifier.fillMaxWidth())
                ExposedDropdownMenuBox(expanded = relExpanded, onExpandedChange = { relExpanded = it }) {
                    OutlinedTextField(
                        value = relationship,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Relationship") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = relExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                        shape = ShapeInput
                    )
                    ExposedDropdownMenu(expanded = relExpanded, onDismissRequest = { relExpanded = false }) {
                        TamilNaduDirectory.emergencyRelationships.forEach { rel ->
                            DropdownMenuItem(text = { Text(rel) }, onClick = { relationship = rel; relExpanded = false })
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isPrimary, onCheckedChange = { isPrimary = it })
                    Text("Set as primary ICE contact", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && phone.isNotBlank(),
                onClick = {
                    onSave(
                        EmergencyContact(
                            id = existing?.id ?: "ec_${UUID.randomUUID().toString().take(8)}",
                            name = name.trim(),
                            relationship = relationship,
                            phone = SecurityUtils.normalizePhone(phone),
                            isPrimary = isPrimary
                        )
                    )
                },
                shape = ShapeButton
            ) {
                Text("Save Contact", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ManageAllergiesDialog(
    currentAllergies: List<String>,
    onDismiss: () -> Unit,
    onAddAllergy: (String) -> Unit,
    onRemoveAllergy: (String) -> Unit
) {
    var newAllergyName by remember { mutableStateOf("") }
    val commonAllergies = listOf(
        "Penicillin", "Sulfa drugs", "Aspirin",
        "Ibuprofen (NSAIDs)", "Amoxicillin", "Codeine",
        "Contrast Dye", "Ciprofloxacin", "Cephalosporins"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = ShapeDialog,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Manage Drug Allergies", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Log medications causing adverse reactions so SUKAM safety guards can alert you automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newAllergyName,
                        onValueChange = { newAllergyName = it },
                        placeholder = { Text("e.g. Erythromycin (Rash)") },
                        modifier = Modifier.weight(1f),
                        shape = ShapeInput,
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (newAllergyName.isNotBlank()) {
                                onAddAllergy(newAllergyName.trim())
                                newAllergyName = ""
                            }
                        },
                        enabled = newAllergyName.isNotBlank(),
                        shape = ShapeButton
                    ) { Text("Add") }
                }

                val available = commonAllergies.filter { c -> currentAllergies.none { it.contains(c, ignoreCase = true) } }.take(6)
                if (available.isNotEmpty()) {
                    Text("Quick Add Common Allergens:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    available.chunked(2).forEach { pair ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            pair.forEach { allergen ->
                                FilterChip(
                                    selected = false,
                                    onClick = { onAddAllergy(allergen) },
                                    label = { Text("+ $allergen", style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MedPathBorder)
                Text("Current Active Allergies (${currentAllergies.size}):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                currentAllergies.forEach { allergy ->
                    Surface(
                        shape = ShapeCard,
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(allergy, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                            IconButton(onClick = { onRemoveAllergy(allergy) }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete $allergy", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, shape = ShapeButton, modifier = Modifier.height(48.dp)) {
                Text("Done", fontWeight = FontWeight.Bold)
            }
        }
    )
}
