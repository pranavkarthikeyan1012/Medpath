package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import com.example.ai.GeminiSymptomCheckerService
import com.example.ai.SymptomAssessmentResult
import com.example.data.HealthDataManager
import com.example.data.MedicalEvent
import com.example.ui.components.AccessibilityDialog
import com.example.ui.components.AccessibilityTopBarAction
import com.example.ui.components.DemoDataBadge
import com.example.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SymptomCheckerScreen(navController: NavController) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val profile by HealthDataManager.userProfile.collectAsStateWithLifecycle()
    val medications by HealthDataManager.medications.collectAsStateWithLifecycle()
    val preferredProvider by HealthDataManager.preferredAiProvider.collectAsStateWithLifecycle()

    var showAccessibilityDialog by remember { mutableStateOf(false) }

    var symptomDescription by remember { mutableStateOf("") }
    var selectedDuration by remember { mutableStateOf("1-6 hours") }
    var selectedSeverity by remember { mutableStateOf("Moderate") }
    var includeProfileContext by remember { mutableStateOf(true) }

    var isAnalyzing by remember { mutableStateOf(false) }
    var assessmentResult by remember { mutableStateOf<SymptomAssessmentResult?>(null) }
    var isSavedToHistory by remember { mutableStateOf(false) }

    var selectedLanguage by remember { mutableStateOf("English") }
    var showLanguageMenu by remember { mutableStateOf(false) }

    val indianLanguages = listOf(
        "English",
        "தமிழ் (Tamil)",
        "हिन्दी (Hindi)",
        "తెలుగు (Telugu)",
        "ಕನ್ನಡ (Kannada)",
        "മലയാളം (Malayalam)",
        "বাংলা (Bengali)",
        "मराठी (Marathi)",
        "ગુજરાતી (Gujarati)",
        "ਪੰਜਾਬੀ (Punjabi)",
        "ଓଡ଼ିଆ (Odia)"
    )

    val quickSymptoms = listOf(
        "Dizziness & shakiness",
        "Unusual fatigue / weakness",
        "Frequent thirst & urination",
        "Shortness of breath",
        "Swollen feet or ankles",
        "Nausea / loss of appetite",
        "Headache with blurred vision",
        "Cold sweats & palpitations"
    )

    val durations = listOf("Under 1 hour", "1-6 hours", "1-2 days", "Over 1 week")
    val severities = listOf("Mild", "Moderate", "Severe")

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
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MedPathPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "SUKAM Symptom Checker",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                color = MedPathTextPrimary
                            )
                        }
                        Text(
                            "Provider: ${preferredProvider.uppercase()} with clinical fallback",
                            style = MaterialTheme.typography.bodySmall,
                            color = MedPathTextSecondary
                        )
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
                    Box {
                        AssistChip(
                            onClick = { showLanguageMenu = true },
                            shape = ShapeButton,
                            label = { Text(selectedLanguage.split(" ").first(), fontWeight = FontWeight.Bold) },
                            leadingIcon = { Icon(Icons.Default.Translate, contentDescription = "Language", modifier = Modifier.size(16.dp)) },
                            trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null) }
                        )
                        DropdownMenu(
                            expanded = showLanguageMenu,
                            onDismissRequest = { showLanguageMenu = false }
                        ) {
                            indianLanguages.forEach { lang ->
                                DropdownMenuItem(
                                    text = { Text(lang) },
                                    onClick = {
                                        selectedLanguage = lang
                                        showLanguageMenu = false
                                    }
                                )
                            }
                        }
                    }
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
            contentPadding = PaddingValues(top = 12.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = ShapeCard,
                    color = if (includeProfileContext) MedPathMint else Color.White,
                    border = BorderStroke(1.dp, MedPathBorder)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MedPathPrimary, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Data-Minimized Clinical Context", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MedPathTextPrimary)
                                        if (profile.isDemoAccount) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            DemoDataBadge()
                                        }
                                    }
                                    Text("No phone, email, or street address is sent to AI providers.", style = MaterialTheme.typography.labelSmall, color = MedPathTextSecondary)
                                }
                            }
                            Switch(
                                checked = includeProfileContext,
                                onCheckedChange = { includeProfileContext = it }
                            )
                        }

                        if (includeProfileContext) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${profile.age}y ${profile.gender} (${profile.district}, TN) • Conditions: ${profile.chronicConditions.ifEmpty { listOf("None") }.joinToString(", ")} • Allergies: ${profile.allergies.ifEmpty { listOf("None") }.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MedPathPrimaryDark
                            )
                        }
                    }
                }
            }

            item {
                Column {
                    Text(
                        text = "Common Symptoms (Tap to add)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MedPathTextSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(quickSymptoms) { symptom ->
                            SuggestionChip(
                                shape = ShapeButton,
                                onClick = {
                                    symptomDescription = if (symptomDescription.isBlank()) symptom else "$symptomDescription, $symptom"
                                },
                                label = { Text(symptom, style = MaterialTheme.typography.bodySmall) }
                            )
                        }
                    }
                }
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = ShapeCardLarge,
                    color = Color.White,
                    border = BorderStroke(1.dp, MedPathBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Describe What You Are Experiencing *",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MedPathTextPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Include triggers, timing relative to meals or medications, and associated fever or pain.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MedPathTextSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = symptomDescription,
                            onValueChange = { symptomDescription = it },
                            placeholder = { Text("e.g. Started feeling shaky and sweaty an hour after lunch with mild dizziness") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(112.dp)
                                .testTag("symptom_description_input"),
                            shape = ShapeInput
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Text("Onset / Duration", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(durations) { dur ->
                                FilterChip(
                                    selected = selectedDuration == dur,
                                    shape = ShapeButton,
                                    onClick = { selectedDuration = dur },
                                    label = { Text(dur, style = MaterialTheme.typography.bodySmall) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text("Perceived Severity", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            severities.forEach { sev ->
                                FilterChip(
                                    modifier = Modifier.weight(1f),
                                    shape = ShapeButton,
                                    selected = selectedSeverity == sev,
                                    onClick = { selectedSeverity = sev },
                                    label = {
                                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                            Text(sev, fontWeight = if (selectedSeverity == sev) FontWeight.Bold else FontWeight.Normal)
                                        }
                                    }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = {
                                if (symptomDescription.isNotBlank()) {
                                    isAnalyzing = true
                                    assessmentResult = null
                                    isSavedToHistory = false
                                    coroutineScope.launch {
                                        val result = GeminiSymptomCheckerService.analyzeSymptoms(
                                            symptoms = symptomDescription,
                                            duration = selectedDuration,
                                            severity = selectedSeverity,
                                            profile = if (includeProfileContext) profile else null,
                                            activeMedications = if (includeProfileContext) medications else null,
                                            language = selectedLanguage,
                                            preferredProviderId = preferredProvider
                                        )
                                        assessmentResult = result
                                        isAnalyzing = false
                                    }
                                }
                            },
                            enabled = symptomDescription.isNotBlank() && !isAnalyzing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("analyze_symptoms_button"),
                            shape = ShapeButton,
                            colors = ButtonDefaults.buttonColors(containerColor = MedPathPrimary)
                        ) {
                            if (isAnalyzing) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Running SUKAM Clinical Triage...", fontWeight = FontWeight.Bold)
                            } else {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Analyze Symptoms", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            if (assessmentResult != null) {
                val result = assessmentResult!!
                item {
                    val urgencyColor = when (result.urgencyLevel) {
                        "EMERGENCY" -> Color(0xFFDC2626)
                        "URGENT" -> MedPathWarningText
                        else -> MedPathPrimary
                    }
                    val urgencyBg = when (result.urgencyLevel) {
                        "EMERGENCY" -> Color(0xFFFEE2E2)
                        "URGENT" -> MedPathWarningBg
                        else -> MedPathMint
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = ShapeCardLarge,
                        color = Color.White,
                        border = BorderStroke(1.5.dp, urgencyColor)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Surface(
                                shape = ShapeCard,
                                color = urgencyBg,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = when (result.urgencyLevel) {
                                            "EMERGENCY" -> Icons.Default.Emergency
                                            "URGENT" -> Icons.Default.Warning
                                            else -> Icons.Default.CheckCircle
                                        },
                                        contentDescription = null,
                                        tint = urgencyColor,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = "TRIAGE LEVEL: ${result.urgencyLevel} • ${result.providerUsed}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = urgencyColor
                                        )
                                        Text(
                                            text = result.summaryTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MedPathTextPrimary
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Preliminary Clinical Guidance", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(result.primaryAssessment, style = MaterialTheme.typography.bodyMedium, color = MedPathTextPrimary)

                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = MedPathBorder)
                            Spacer(modifier = Modifier.height(12.dp))

                            Text("Recommended Immediate Steps", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MedPathPrimary)
                            Spacer(modifier = Modifier.height(6.dp))
                            result.immediateSteps.forEachIndexed { index, step ->
                                Row(modifier = Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
                                    Surface(
                                        shape = ShapeIconBox,
                                        color = MedPathMint,
                                        modifier = Modifier.size(20.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text("${index + 1}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MedPathPrimary)
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(step, style = MaterialTheme.typography.bodyMedium)
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            Surface(
                                shape = ShapeCard,
                                color = Color(0xFFF9FAF9),
                                border = BorderStroke(1.dp, MedPathBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Shield, contentDescription = null, tint = MedPathPrimary, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Medication & Allergy Safety", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    result.medicationSafetyNotes.forEach { note ->
                                        Text("- $note", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 2.dp))
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            Surface(
                                shape = ShapeCard,
                                color = Color(0xFFFEF2F2),
                                border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFDC2626), modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Red Flag Emergency Signs (108 / ER)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color(0xFFDC2626))
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    result.redFlagWarnings.forEach { warning ->
                                        Text("- $warning", style = MaterialTheme.typography.bodySmall, color = Color(0xFF7F1D1D), modifier = Modifier.padding(bottom = 2.dp))
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (result.urgencyLevel == "EMERGENCY" || result.urgencyLevel == "URGENT") {
                                    Button(
                                        onClick = { navController.navigate("emergency_hospitals") },
                                        modifier = Modifier.fillMaxWidth().height(48.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                                        shape = ShapeButton
                                    ) {
                                        Icon(Icons.Default.LocalHospital, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Find Nearby Emergency Hospitals", fontWeight = FontWeight.Bold)
                                    }
                                }

                                Button(
                                    onClick = {
                                        HealthDataManager.addMedicalEvent(
                                            MedicalEvent(
                                                id = "evt_sym_${System.currentTimeMillis() % 10000}",
                                                date = "Today",
                                                type = "Consultation",
                                                title = "Symptom Evaluation: ${result.summaryTitle}",
                                                finding = "Reported: $symptomDescription ($selectedDuration). Triage: ${result.urgencyLevel}. ${result.immediateSteps.firstOrNull() ?: ""}",
                                                source = "SUKAM AI Symptom Checker (${result.providerUsed})",
                                                relatedCondition = "Symptom Evaluation",
                                                severity = if (result.urgencyLevel == "EMERGENCY") "Critical" else if (result.urgencyLevel == "URGENT") "Attention" else "Routine",
                                                doctorName = result.recommendedDoctorSpecialty,
                                                notes = result.primaryAssessment.take(180)
                                            )
                                        )
                                        isSavedToHistory = true
                                        Toast.makeText(context, "Saved to Medical Timeline", Toast.LENGTH_SHORT).show()
                                    },
                                    enabled = !isSavedToHistory,
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                    shape = ShapeButton,
                                    colors = ButtonDefaults.buttonColors(containerColor = MedPathPrimary)
                                ) {
                                    Icon(
                                        if (isSavedToHistory) Icons.Default.Check else Icons.Default.BookmarkAdd,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (isSavedToHistory) "Saved to Medical Timeline" else "Save Assessment to Medical Timeline", fontWeight = FontWeight.Bold)
                                }

                                OutlinedButton(
                                    onClick = {
                                        symptomDescription = ""
                                        assessmentResult = null
                                        isSavedToHistory = false
                                    },
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                    shape = ShapeButton
                                ) {
                                    Text("Check Another Symptom")
                                }
                            }
                        }
                    }
                }
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = ShapeCard,
                    color = Color.White,
                    border = BorderStroke(1.dp, MedPathBorder)
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = MedPathTextSecondary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Clinical Disclaimer: SUKAM AI Symptom Checker provides preliminary educational triage guidance and medication safety reminders. It is not a medical diagnosis. In an emergency, dial 108 or Tamil Nadu Health Helpline 104 immediately.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MedPathTextSecondary
                        )
                    }
                }
            }
        }
    }
}
