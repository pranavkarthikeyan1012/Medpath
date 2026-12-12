package com.example.ui.screens

import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.example.data.ExtractedDocumentData
import com.example.data.HealthDataManager
import com.example.ocr.DuplicateRecordDetector
import com.example.ocr.MedicalOcrPipeline
import com.example.ui.theme.*
import com.example.utils.PdfExportDialog
import com.example.utils.PdfExportResult
import com.example.utils.PdfExporter
import com.example.utils.ProfilePhotoManager
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UploadRecordsScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val existingEvents by HealthDataManager.medicalEvents.collectAsStateWithLifecycle()

    var isProcessing by remember { mutableStateOf(false) }
    var extractedResult by remember { mutableStateOf<ExtractedDocumentData?>(null) }
    var savedSuccess by remember { mutableStateOf(false) }
    var pdfExportResult by remember { mutableStateOf<PdfExportResult?>(null) }
    var showPdfExportDialog by remember { mutableStateOf(false) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            isProcessing = true
            savedSuccess = false
            scope.launch {
                try {
                    val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        val source = ImageDecoder.createSource(context.contentResolver, uri)
                        ImageDecoder.decodeBitmap(source)
                    } else {
                        @Suppress("DEPRECATION")
                        MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                    }
                    val savedPath = ProfilePhotoManager.saveProfilePhotoFromUri(context, uri, "upload_doc") ?: uri.toString()
                    extractedResult = MedicalOcrPipeline.recognizeAndExtract(bitmap, savedPath)
                } catch (e: Exception) {
                    Toast.makeText(context, "Could not process selected file: ${e.message}", Toast.LENGTH_SHORT).show()
                } finally {
                    isProcessing = false
                }
            }
        }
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
                title = { Text("Upload & Digitize Records", fontWeight = FontWeight.Bold) },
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                onClick = {
                    imagePickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                shape = ShapeCardLarge,
                color = MedPathMintLight,
                border = BorderStroke(1.5.dp, MedPathPrimary),
                modifier = Modifier.fillMaxWidth().height(175.dp).testTag("upload_picker_zone")
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(44.dp), tint = MedPathPrimary)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Select Prescription or Lab Report Image", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Uses Android Photo Picker (Zero Storage Permission Required)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MedPathTextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }

            OutlinedButton(
                onClick = { navController.navigate("ocr_scanner") },
                shape = ShapeButton,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Open Full Camera OCR & Review Studio", fontWeight = FontWeight.Bold)
            }

            if (isProcessing) {
                Surface(shape = ShapeCard, border = BorderStroke(1.dp, MedPathBorder), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Running on-device ML Kit text recognition...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            val res = extractedResult
            if (res != null && !isProcessing) {
                val dup = DuplicateRecordDetector.findPotentialDuplicate(res, existingEvents)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = ShapeCardLarge,
                    border = BorderStroke(1.dp, if (res.isMedicalDocument && res.isReadable) MedPathPrimary else MaterialTheme.colorScheme.error)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(res.documentType, fontWeight = FontWeight.Bold, color = MedPathPrimary)
                        Text(res.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("${res.doctorOrClinic} • ${res.date}", style = MaterialTheme.typography.bodySmall, color = MedPathTextSecondary)
                        Text(res.clinicalSummary, style = MaterialTheme.typography.bodySmall)

                        if (dup != null) {
                            Surface(shape = ShapeCard, color = MedPathWarningBg, border = BorderStroke(1.dp, MedPathWarningBorder)) {
                                Text(
                                    "Notice: Matches existing record '${dup.title}' (${dup.date}).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MedPathWarningText,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        if (res.isMedicalDocument && res.isReadable && !savedSuccess) {
                            Button(
                                onClick = {
                                    HealthDataManager.addExtractedRecordToHistory(res, addToMeds = true)
                                    savedSuccess = true
                                    Toast.makeText(context, "Saved to SUKAM Medical Timeline", Toast.LENGTH_SHORT).show()
                                },
                                shape = ShapeButton,
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text("Confirm & Save to Timeline", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            if (savedSuccess) {
                Button(
                    onClick = { navController.navigate("timeline") },
                    shape = ShapeButton,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("View Updated SUKAM Timeline", fontWeight = FontWeight.Bold)
                }
            }

            FilledTonalButton(
                onClick = {
                    val pdf = PdfExporter.exportMedicalSummary(context)
                    pdfExportResult = pdf
                    showPdfExportDialog = true
                },
                shape = ShapeButton,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Export Patient Clinical Summary PDF", fontWeight = FontWeight.Bold)
            }

            Text(
                text = "Documents are extracted on-device using Google ML Kit and persisted locally under your SUKAM Patient ID.",
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                color = MedPathTextSecondary
            )
        }
    }
}
