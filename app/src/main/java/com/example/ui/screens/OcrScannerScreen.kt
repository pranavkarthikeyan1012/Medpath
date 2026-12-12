package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.example.ai.GeminiSymptomCheckerService
import com.example.data.ExtractedDocumentData
import com.example.data.HealthDataManager
import com.example.data.MedicalEvent
import com.example.ocr.DocumentCategory
import com.example.ocr.DuplicateRecordDetector
import com.example.ocr.MedicalOcrPipeline
import com.example.ui.components.AccessibilityDialog
import com.example.ui.components.AccessibilityTopBarAction
import com.example.ui.theme.*
import com.example.utils.PdfExportDialog
import com.example.utils.PdfExportResult
import com.example.utils.PdfExporter
import com.example.utils.ProfilePhotoManager
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OcrScannerScreen(navController: NavController) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val existingEvents by HealthDataManager.medicalEvents.collectAsStateWithLifecycle()

    var showAccessibilityDialog by remember { mutableStateOf(false) }
    var isProcessing by remember { mutableStateOf(false) }
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var savedImageUri by remember { mutableStateOf("") }
    var extractedData by remember { mutableStateOf<ExtractedDocumentData?>(null) }

    // Editable review state before persisting
    var editableTitle by remember { mutableStateOf("") }
    var editableDoctor by remember { mutableStateOf("") }
    var editableDate by remember { mutableStateOf("") }
    var editableCategory by remember { mutableStateOf("") }
    var editableSummary by remember { mutableStateOf("") }
    var editableAdvice by remember { mutableStateOf("") }
    var categoryExpanded by remember { mutableStateOf(false) }

    var addMedsToTracker by remember { mutableStateOf(true) }
    var showSuccessDialog by remember { mutableStateOf(false) }
    var showInAppCameraScanner by remember { mutableStateOf(false) }
    var duplicateWarningEvent by remember { mutableStateOf<MedicalEvent?>(null) }
    var statusMessage by remember { mutableStateOf("") }
    var pdfExportResult by remember { mutableStateOf<PdfExportResult?>(null) }
    var showPdfExportDialog by remember { mutableStateOf(false) }

    fun populateReviewFields(data: ExtractedDocumentData) {
        extractedData = data
        editableTitle = data.title
        editableDoctor = data.doctorOrClinic
        editableDate = data.date
        editableCategory = data.documentType
        editableSummary = data.clinicalSummary
        editableAdvice = data.doctorAdvice
    }

    fun processBitmap(bitmap: Bitmap, imageUriString: String, sampleHint: String = "") {
        capturedBitmap = bitmap
        savedImageUri = imageUriString
        isProcessing = true
        statusMessage = "Running ML Kit text recognition & clinical classification..."
        coroutineScope.launch {
            val result = if (sampleHint.isNotBlank()) {
                GeminiSymptomCheckerService.extractMedicalDocument(bitmap = bitmap, sampleType = sampleHint)
                    .copy(localImageUri = imageUriString)
            } else {
                val parsed = MedicalOcrPipeline.recognizeAndExtract(bitmap, imageUriString)
                if (!parsed.isReadable || !parsed.isMedicalDocument) parsed else parsed
            }
            populateReviewFields(result)
            isProcessing = false
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        if (bitmap != null) {
            val saved = ProfilePhotoManager.saveProfileBitmap(context, bitmap, "ocr_doc") ?: ""
            processBitmap(bitmap, saved)
        }
    }

    fun tryOpenSystemCamera() {
        try {
            cameraLauncher.launch(null)
        } catch (_: Exception) {
            Toast.makeText(context, "Camera app unavailable. Opening SUKAM Document Viewfinder.", Toast.LENGTH_SHORT).show()
            showInAppCameraScanner = true
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            tryOpenSystemCamera()
        } else {
            showInAppCameraScanner = true
            Toast.makeText(context, "Camera denied — use Photo Picker or Document Viewfinder.", Toast.LENGTH_SHORT).show()
        }
    }

    // Play Policy compliant zero-permission Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val source = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(source)
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                val saved = ProfilePhotoManager.saveProfilePhotoFromUri(context, uri, "ocr_doc") ?: uri.toString()
                processBitmap(bitmap, saved)
            } catch (e: Exception) {
                Toast.makeText(context, "Unable to decode selected image: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun loadSample(sampleType: String) {
        val sampleBmp = createMedicalDocumentBitmap(sampleType)
        val saved = ProfilePhotoManager.saveProfileBitmap(context, sampleBmp, "sample_$sampleType") ?: ""
        processBitmap(sampleBmp, saved, sampleHint = sampleType)
    }

    fun commitEditedRecord() {
        val current = extractedData ?: return
        val edited = current.copy(
            documentType = editableCategory.ifBlank { current.documentType },
            title = editableTitle.ifBlank { current.title },
            doctorOrClinic = editableDoctor.ifBlank { current.doctorOrClinic },
            date = editableDate.ifBlank { current.date },
            clinicalSummary = editableSummary.ifBlank { current.clinicalSummary },
            doctorAdvice = editableAdvice,
            localImageUri = savedImageUri
        )
        HealthDataManager.addExtractedRecordToHistory(edited, addToMeds = addMedsToTracker)
        duplicateWarningEvent = null
        showSuccessDialog = true
    }

    if (showAccessibilityDialog) {
        AccessibilityDialog(onDismissRequest = { showAccessibilityDialog = false })
    }

    if (duplicateWarningEvent != null) {
        val dup = duplicateWarningEvent!!
        AlertDialog(
            onDismissRequest = { duplicateWarningEvent = null },
            shape = ShapeDialog,
            icon = { Icon(Icons.Default.ContentCopy, contentDescription = null, tint = MedPathWarningText) },
            title = { Text("Potential Duplicate Record", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "A similar record already exists in your SUKAM Timeline:\n\n\"${dup.title}\" (${dup.date} • ${dup.source}).\n\nDo you still want to save this as a separate record?",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(onClick = { commitEditedRecord() }, shape = ShapeButton) {
                    Text("Save Anyway", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { duplicateWarningEvent = null }) {
                    Text("Cancel Save")
                }
            }
        )
    }

    if (showInAppCameraScanner) {
        InAppCameraScannerDialog(
            onDismiss = { showInAppCameraScanner = false },
            onCapture = { docType ->
                showInAppCameraScanner = false
                loadSample(docType)
            },
            onTrySystemCamera = {
                showInAppCameraScanner = false
                tryOpenSystemCamera()
            },
            onPickFile = {
                showInAppCameraScanner = false
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
        )
    }

    if (showSuccessDialog) {
        AlertDialog(
            onDismissRequest = { showSuccessDialog = false },
            shape = ShapeDialog,
            icon = { Icon(Icons.Default.CheckCircle, contentDescription = null, tint = status_taken_green, modifier = Modifier.size(36.dp)) },
            title = { Text("Record Saved to SUKAM Timeline", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Document archived in your on-device medical timeline. ${if (addMedsToTracker && (extractedData?.prescribedMeds?.isNotEmpty() == true)) "Detected medications were also added to your daily tracker." else ""}"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSuccessDialog = false
                        navController.navigate("timeline")
                    },
                    shape = ShapeButton
                ) { Text("View Timeline") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showSuccessDialog = false
                    extractedData = null
                    capturedBitmap = null
                }) { Text("Scan Another") }
            }
        )
    }

    if (showPdfExportDialog && pdfExportResult != null) {
        PdfExportDialog(
            result = pdfExportResult!!,
            onDismiss = { showPdfExportDialog = false },
            onShare = { PdfExporter.shareSummary(context, pdfExportResult!!) },
            onCopyText = { PdfExporter.copySummaryText(context, pdfExportResult!!.formattedSummaryText) },
            onDownload = { PdfExporter.savePdfToDownloads(context, pdfExportResult!!) },
            onOpenPdf = { PdfExporter.openPdf(context, pdfExportResult!!) }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("SUKAM Document OCR Scanner", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Text("On-Device ML Kit Extraction & Verification", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    AccessibilityTopBarAction(onOpenDialog = { showAccessibilityDialog = true })
                }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = ShapeCardLarge,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MedPathBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = ShapeIconBox,
                            color = MedPathMint,
                            modifier = Modifier.size(52.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.DocumentScanner, contentDescription = null, tint = MedPathPrimary, modifier = Modifier.size(28.dp))
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text("Scan or Select Clinical Document", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Supports Prescriptions, Lab Reports, Discharge Summaries, Medical Certificates, and Diagnostic Reports via zero-permission Photo Picker or Camera.",
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                                    if (granted) tryOpenSystemCamera() else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("ocr_camera_button"),
                                shape = ShapeButton
                            ) {
                                Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Camera", fontWeight = FontWeight.Bold)
                            }

                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("ocr_picker_button"),
                                shape = ShapeButton
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Photo Picker", fontWeight = FontWeight.Bold)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Sample Clinical Templates:", style = MaterialTheme.typography.labelSmall, color = MedPathTextSecondary)
                        Spacer(modifier = Modifier.height(6.dp))

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = false,
                                    onClick = { loadSample("lab") },
                                    label = { Text("Renal Lab Report") },
                                    leadingIcon = { Icon(Icons.Default.Biotech, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                )
                            }
                            item {
                                FilterChip(
                                    selected = false,
                                    onClick = { loadSample("prescription") },
                                    label = { Text("Prescription Slip") },
                                    leadingIcon = { Icon(Icons.Default.Medication, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                )
                            }
                            item {
                                FilterChip(
                                    selected = false,
                                    onClick = { loadSample("discharge") },
                                    label = { Text("Discharge Summary") },
                                    leadingIcon = { Icon(Icons.Default.LocalHospital, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                )
                            }
                        }
                    }
                }
            }

            if (capturedBitmap != null) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = ShapeCard,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        border = BorderStroke(1.dp, MedPathBorder)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Document Preview", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(6.dp))
                            Image(
                                bitmap = capturedBitmap!!.asImageBitmap(),
                                contentDescription = "Scanned document preview",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(170.dp)
                                    .clip(ShapeCard)
                            )
                        }
                    }
                }
            }

            if (isProcessing) {
                item {
                    Surface(
                        shape = ShapeCard,
                        color = MedPathMintLight,
                        border = BorderStroke(1.dp, MedPathBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text("Extracting Document Fields...", fontWeight = FontWeight.Bold)
                                Text(statusMessage, style = MaterialTheme.typography.bodySmall, color = MedPathTextSecondary)
                            }
                        }
                    }
                }
            }

            if (extractedData != null && !isProcessing) {
                val data = extractedData!!
                if (!data.isReadable || !data.isMedicalDocument) {
                    // Reject non-medical or blurry/unreadable images honestly
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = ShapeCardLarge,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)),
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.ReportProblem, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(data.documentType, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                                }
                                Text(data.clinicalSummary, style = MaterialTheme.typography.bodyMedium)
                                data.findings.forEach { f ->
                                    Text("• $f", style = MaterialTheme.typography.bodySmall, color = MedPathTextSecondary)
                                }
                                Button(
                                    onClick = {
                                        extractedData = null
                                        capturedBitmap = null
                                    },
                                    shape = ShapeButton,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Retake / Choose Another Image", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                } else {
                    // Interactive Verification & Review Form
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = ShapeCardLarge,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.5.dp, MedPathPrimary)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Verified, contentDescription = null, tint = MedPathPrimary, modifier = Modifier.size(20.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Review Extracted Details", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = MedPathPrimary)
                                    }
                                    Surface(shape = ShapeBadge, color = MedPathMint) {
                                        Text(
                                            text = "${(data.confidenceScore * 100).toInt()}% Confidence",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MedPathPrimary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                if (data.uncertainFields.isNotEmpty()) {
                                    Surface(
                                        shape = ShapeCard,
                                        color = MedPathWarningBg,
                                        border = BorderStroke(1.dp, MedPathWarningBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Warning, contentDescription = null, tint = MedPathWarningText, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "Low confidence on: ${data.uncertainFields.joinToString(", ")}. Please verify or edit below.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MedPathWarningText
                                            )
                                        }
                                    }
                                }

                                ExposedDropdownMenuBox(
                                    expanded = categoryExpanded,
                                    onExpandedChange = { categoryExpanded = it }
                                ) {
                                    OutlinedTextField(
                                        value = editableCategory,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("Document Classification") },
                                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
                                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                                        shape = ShapeInput
                                    )
                                    ExposedDropdownMenu(
                                        expanded = categoryExpanded,
                                        onDismissRequest = { categoryExpanded = false }
                                    ) {
                                        DocumentCategory.entries.filter { it.isMedical }.forEach { cat ->
                                            DropdownMenuItem(
                                                text = { Text(cat.label) },
                                                onClick = {
                                                    editableCategory = cat.label
                                                    categoryExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = editableTitle,
                                    onValueChange = { editableTitle = it },
                                    label = { Text("Document Title") },
                                    shape = ShapeInput,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = editableDoctor,
                                        onValueChange = { editableDoctor = it },
                                        label = { Text("Doctor / Facility") },
                                        shape = ShapeInput,
                                        modifier = Modifier.weight(1.3f)
                                    )
                                    OutlinedTextField(
                                        value = editableDate,
                                        onValueChange = { editableDate = it },
                                        label = { Text("Date") },
                                        shape = ShapeInput,
                                        modifier = Modifier.weight(0.9f)
                                    )
                                }

                                OutlinedTextField(
                                    value = editableSummary,
                                    onValueChange = { editableSummary = it },
                                    label = { Text("Clinical Summary") },
                                    shape = ShapeInput,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                if (data.prescribedMeds.isNotEmpty()) {
                                    Text("Detected Medications:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    data.prescribedMeds.forEach { med ->
                                        Surface(shape = ShapeCard, color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                                            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.Medication, contentDescription = null, tint = MedPathPrimary, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Column {
                                                    Text(med.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                                    Text("${med.dosage} • ${med.frequency} ${if (med.duration.isNotBlank()) "• ${med.duration}" else ""}", style = MaterialTheme.typography.labelSmall, color = MedPathTextSecondary)
                                                }
                                            }
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(checked = addMedsToTracker, onCheckedChange = { addMedsToTracker = it })
                                        Text("Also add detected medicines to Medication Tracker", style = MaterialTheme.typography.bodySmall)
                                    }
                                }

                                Button(
                                    onClick = {
                                        val candidate = data.copy(
                                            documentType = editableCategory,
                                            title = editableTitle,
                                            doctorOrClinic = editableDoctor,
                                            date = editableDate
                                        )
                                        val dup = DuplicateRecordDetector.findPotentialDuplicate(candidate, existingEvents)
                                        if (dup != null) {
                                            duplicateWarningEvent = dup
                                        } else {
                                            commitEditedRecord()
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("ocr_save_button"),
                                    shape = ShapeButton
                                ) {
                                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Verify & Save to SUKAM Timeline", fontWeight = FontWeight.Bold)
                                }

                                FilledTonalButton(
                                    onClick = {
                                        val edited = data.copy(
                                            documentType = editableCategory,
                                            title = editableTitle,
                                            doctorOrClinic = editableDoctor,
                                            date = editableDate,
                                            clinicalSummary = editableSummary,
                                            doctorAdvice = editableAdvice
                                        )
                                        pdfExportResult = PdfExporter.exportPatientDocument(context, edited, capturedBitmap)
                                        showPdfExportDialog = true
                                    },
                                    modifier = Modifier.fillMaxWidth().height(46.dp),
                                    shape = ShapeButton
                                ) {
                                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Export Document as PDF", fontWeight = FontWeight.Bold)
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
fun InAppCameraScannerDialog(
    onDismiss: () -> Unit,
    onCapture: (docType: String) -> Unit,
    onTrySystemCamera: () -> Unit,
    onPickFile: () -> Unit
) {
    var selectedType by remember { mutableStateOf("prescription") }
    val infiniteTransition = rememberInfiniteTransition(label = "laser")
    val laserY by infiniteTransition.animateFloat(
        initialValue = 0.05f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(animation = tween(2200, easing = LinearEasing), repeatMode = RepeatMode.Reverse),
        label = "laser_y"
    )

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF0F141C)) {
            Column(modifier = Modifier.fillMaxSize().systemBarsPadding().padding(16.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White) }
                    Text("SUKAM Document Viewfinder", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onPickFile) { Icon(Icons.Default.PhotoLibrary, contentDescription = "Photo Picker", tint = Color.White) }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("prescription" to "Prescription", "lab" to "Lab Report", "discharge" to "Discharge").forEach { (key, label) ->
                        Surface(
                            shape = ShapeButton,
                            color = if (selectedType == key) MedPathPrimary else Color(0xFF1E2833),
                            modifier = Modifier.weight(1f).height(38.dp),
                            onClick = { selectedType = key }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(label, color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f).clip(ShapeCard).background(Color(0xFF151C24)).border(1.dp, Color(0xFF263238), ShapeCard),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Sample Template Ready (${selectedType.uppercase()})\nTap Capture or Open System Camera",
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Box(modifier = Modifier.fillMaxWidth().height(2.dp).fillMaxHeight(laserY).align(Alignment.TopCenter).background(MedPathMint))
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onTrySystemCamera, modifier = Modifier.weight(1f).height(48.dp), shape = ShapeButton) {
                        Text("Device Camera", color = Color.White)
                    }
                    Button(onClick = { onCapture(selectedType) }, modifier = Modifier.weight(1f).height(48.dp), shape = ShapeButton) {
                        Text("Scan Template", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

fun createMedicalDocumentBitmap(docType: String): Bitmap {
    val width = 800
    val height = 1050
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(android.graphics.Color.WHITE)

    val headerPaint = Paint().apply {
        isAntiAlias = true
        color = android.graphics.Color.rgb(8, 100, 63)
        textSize = 28f
        isFakeBoldText = true
        typeface = Typeface.DEFAULT_BOLD
    }
    val subHeaderPaint = Paint().apply {
        isAntiAlias = true
        color = android.graphics.Color.rgb(90, 100, 110)
        textSize = 19f
    }
    val linePaint = Paint().apply {
        color = android.graphics.Color.rgb(200, 210, 220)
        strokeWidth = 2f
    }
    val boldPaint = Paint().apply {
        isAntiAlias = true
        color = android.graphics.Color.BLACK
        textSize = 22f
        isFakeBoldText = true
    }
    val textPaint = Paint().apply {
        isAntiAlias = true
        color = android.graphics.Color.DKGRAY
        textSize = 20f
    }
    val redPaint = Paint().apply {
        isAntiAlias = true
        color = android.graphics.Color.rgb(190, 20, 20)
        textSize = 20f
        isFakeBoldText = true
    }

    var y = 60f
    val hospitalName = when (docType) {
        "prescription" -> "RAJIV GANDHI GOVT GENERAL HOSPITAL — CHENNAI"
        "lab" -> "SUBURBAN DIAGNOSTICS & CLINICAL BIOCHEMISTRY"
        else -> "KILPAUK MEDICAL COLLEGE HOSPITAL — DISCHARGE"
    }
    canvas.drawText(hospitalName, 40f, y, headerPaint)
    y += 30f
    canvas.drawText("Tamil Nadu Clinical Record • SUKAM Integrated Format", 40f, y, subHeaderPaint)
    y += 24f
    canvas.drawLine(40f, y, width - 40f, y, linePaint)
    y += 38f

    canvas.drawText("Patient: Arun Kumar • Age: 52 Yrs • SUK-TN-000001", 40f, y, boldPaint)
    y += 34f
    canvas.drawText("Treating Physician: Dr. S. Kavitha, MD (Nephrology) • Oct 05, 2026", 40f, y, textPaint)
    y += 34f
    canvas.drawText("ALLERGIES RECORDED: PENICILLIN, SULFA DRUGS", 40f, y, redPaint)
    y += 24f
    canvas.drawLine(40f, y, width - 40f, y, linePaint)
    y += 42f

    when (docType) {
        "prescription" -> {
            canvas.drawText("Rx CLINICAL PRESCRIPTION", 40f, y, headerPaint)
            y += 38f
            canvas.drawText("1. Tab. Metformin Hydrochloride 500 mg — Twice daily (BD) for 30 days", 40f, y, boldPaint)
            y += 34f
            canvas.drawText("2. Tab. Glimepiride 1 mg — Once daily (OD) with breakfast", 40f, y, boldPaint)
            y += 34f
            canvas.drawText("3. Tab. Atorvastatin 10 mg — Once daily at bedtime (HS)", 40f, y, boldPaint)
            y += 44f
            canvas.drawText("Advice: Maintain 2.2L water daily. Avoid NSAIDs.", 40f, y, redPaint)
        }
        "discharge" -> {
            canvas.drawText("DISCHARGE SUMMARY", 40f, y, headerPaint)
            y += 38f
            canvas.drawText("Admission: Oct 02, 2026 • Discharge: Oct 03, 2026", 40f, y, boldPaint)
            y += 34f
            canvas.drawText("Vitals: BP 124/80 mmHg, Random Glucose 132 mg/dL", 40f, y, textPaint)
            y += 34f
            canvas.drawText("Medications: Oral Rehydration Solution 1 sachet twice daily", 40f, y, textPaint)
        }
        else -> {
            canvas.drawText("BIOCHEMISTRY LABORATORY REPORT — KFT", 40f, y, headerPaint)
            y += 38f
            canvas.drawText("Serum Creatinine 1.58 mg/dL (0.7 - 1.3) ELEVATED", 40f, y, redPaint)
            y += 34f
            canvas.drawText("Estimated GFR 58 mL/min (> 60) ATTENTION", 40f, y, redPaint)
            y += 34f
            canvas.drawText("Fasting Glucose 136 mg/dL (70 - 99) MODERATE", 40f, y, textPaint)
            y += 34f
            canvas.drawText("HbA1c 7.3 % (< 7.0) ATTENTION", 40f, y, textPaint)
        }
    }

    y += 58f
    canvas.drawLine(40f, y, width - 40f, y, linePaint)
    y += 36f
    canvas.drawText("SUKAM OCR Verified Document Format", 40f, y, subHeaderPaint)
    return bitmap
}
