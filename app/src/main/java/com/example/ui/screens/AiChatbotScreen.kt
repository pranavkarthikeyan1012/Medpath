package com.example.ui.screens

import android.app.Activity
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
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
import com.example.ai.AndroidSpeechToTextProvider
import com.example.ai.AndroidTextToSpeechProvider
import com.example.ai.GeminiSymptomCheckerService
import com.example.data.ChatMessage
import com.example.data.HealthDataManager
import com.example.ui.components.AccessibilityDialog
import com.example.ui.components.AccessibilityTopBarAction
import com.example.ui.components.DemoDataBadge
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiChatbotScreen(navController: NavController) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val chatMessages by HealthDataManager.chatMessages.collectAsStateWithLifecycle()
    val userProfile by HealthDataManager.userProfile.collectAsStateWithLifecycle()
    val medications by HealthDataManager.medications.collectAsStateWithLifecycle()
    val preferredProvider by HealthDataManager.preferredAiProvider.collectAsStateWithLifecycle()

    val sttProvider = remember { AndroidSpeechToTextProvider() }
    val ttsProvider = remember { AndroidTextToSpeechProvider() }
    val sttAvailable = remember(context) { sttProvider.isRecognitionAvailable(context) }

    var inputText by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var selectedLanguage by remember { mutableStateOf("English") }
    var showLanguageMenu by remember { mutableStateOf(false) }
    var showProviderMenu by remember { mutableStateOf(false) }
    var showAccessibilityDialog by remember { mutableStateOf(false) }
    var speakingMessageId by remember { mutableStateOf<String?>(null) }
    var lastProviderNote by remember { mutableStateOf<String?>(null) }
    var lastActiveProviderLabel by remember { mutableStateOf("Groq Llama 3.3 / Adaptive Fallback") }

    val listState = rememberLazyListState()

    var tts: TextToSpeech? by remember { mutableStateOf(null) }
    DisposableEffect(context) {
        val ttsInstance = TextToSpeech(context) { }
        tts = ttsInstance
        onDispose {
            ttsInstance.stop()
            ttsInstance.shutdown()
        }
    }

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

    val providerOptions = GeminiSymptomCheckerService.coordinator.availableProviderOptions()

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spokenText = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spokenText.isNullOrBlank()) {
                inputText = spokenText
            }
        }
    }

    fun startVoiceInput() {
        if (!sttAvailable) {
            Toast.makeText(context, "Speech recognition service unavailable on this device", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            speechLauncher.launch(sttProvider.buildRecognitionIntent(selectedLanguage))
        } catch (_: Exception) {
            Toast.makeText(context, "Unable to launch voice input", Toast.LENGTH_SHORT).show()
        }
    }

    fun speakText(id: String, text: String) {
        if (speakingMessageId == id) {
            tts?.stop()
            speakingMessageId = null
        } else {
            tts?.stop()
            tts?.language = ttsProvider.localeFor(selectedLanguage)
            val spokenText = ttsProvider.sanitizeForSpeech(text, selectedLanguage)
            tts?.speak(spokenText, TextToSpeech.QUEUE_FLUSH, null, id)
            speakingMessageId = id
        }
    }

    fun sendMessage(msg: String) {
        val trimmed = msg.trim()
        if (trimmed.isBlank() || isSending) return

        val nowTime = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
        val userMsg = ChatMessage(
            id = "msg_${System.currentTimeMillis()}",
            text = trimmed,
            isFromUser = true,
            timestamp = nowTime,
            language = selectedLanguage
        )
        HealthDataManager.addChatMessage(userMsg)
        inputText = ""
        isSending = true

        coroutineScope.launch {
            val response = GeminiSymptomCheckerService.chatWithAiDetailed(
                userMessage = trimmed,
                language = selectedLanguage,
                chatHistory = chatMessages,
                profile = userProfile,
                activeMedications = medications,
                preferredProviderId = preferredProvider
            )
            lastActiveProviderLabel = response.providerUsed
            lastProviderNote = response.statusNote

            val aiMsg = ChatMessage(
                id = "msg_${System.currentTimeMillis()}",
                text = response.text,
                isFromUser = false,
                timestamp = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date()),
                language = selectedLanguage
            )
            HealthDataManager.addChatMessage(aiMsg)
            isSending = false
            listState.animateScrollToItem(chatMessages.size)
        }
    }

    if (showAccessibilityDialog) {
        AccessibilityDialog(onDismissRequest = { showAccessibilityDialog = false })
    }

    Scaffold(
        containerColor = MedPathMintLight,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = ShapeIconBox,
                            color = MedPathMint,
                            border = BorderStroke(1.dp, MedPathBorder),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = "SUKAM AI",
                                    tint = MedPathPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                "SUKAM AI Assistant",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                color = MedPathTextPrimary
                            )
                            Text(
                                lastActiveProviderLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MedPathTextSecondary
                            )
                        }
                    }
                },
                actions = {
                    Box {
                        AssistChip(
                            onClick = { showLanguageMenu = true },
                            shape = ShapeButton,
                            label = { Text(selectedLanguage.split(" ").first(), fontWeight = FontWeight.Bold) },
                            leadingIcon = { Icon(Icons.Default.Translate, contentDescription = "Language", modifier = Modifier.size(15.dp)) },
                            trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null) },
                            modifier = Modifier.testTag("ai_language_button")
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
                                        val welcome = GeminiSymptomCheckerService.getWelcomeMessageInLanguage(lang, userProfile)
                                        HealthDataManager.updateWelcomeMessage(welcome, lang)
                                    }
                                )
                            }
                        }
                    }

                    AccessibilityTopBarAction(onOpenDialog = { showAccessibilityDialog = true })
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        },
        bottomBar = {
            Surface(
                color = Color.White,
                border = BorderStroke(1.dp, MedPathBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        item {
                            SuggestionChip(
                                shape = ShapeButton,
                                onClick = { sendMessage("I have mild dizziness and fatigue. Could this relate to my current regimen?") },
                                label = { Text("Dizziness & Fatigue?", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                        item {
                            SuggestionChip(
                                shape = ShapeButton,
                                onClick = { sendMessage("What Tamil Nadu meals fit my health profile and prescribed diet plan?") },
                                label = { Text("Diet & Nutrition Advice", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                        item {
                            SuggestionChip(
                                shape = ShapeButton,
                                onClick = { sendMessage("Are there allergy or OTC painkiller risks with my medicines?") },
                                label = { Text("Medication Safety", style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                        item {
                            SuggestionChip(
                                shape = ShapeButton,
                                onClick = { navController.navigate("symptom_checker") },
                                label = { Text("Structured Symptom Triage", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) }
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            onClick = { startVoiceInput() },
                            shape = ShapeButton,
                            color = if (sttAvailable) MedPathMint else Color(0xFFF3F4F6),
                            border = BorderStroke(1.dp, MedPathBorder),
                            modifier = Modifier
                                .size(46.dp)
                                .testTag("voice_input_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Mic,
                                    contentDescription = "Voice Input",
                                    tint = if (sttAvailable) MedPathPrimary else MedPathTextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = { Text("Ask about symptoms, meds, diet...") },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("ai_chat_input"),
                            shape = ShapeInput,
                            maxLines = 3,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MedPathPrimary,
                                unfocusedBorderColor = MedPathBorder
                            )
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        Surface(
                            onClick = { sendMessage(inputText) },
                            enabled = inputText.isNotBlank() && !isSending,
                            shape = ShapeButton,
                            color = if (inputText.isNotBlank()) MedPathPrimary else Color(0xFFE5EAE7),
                            modifier = Modifier
                                .size(46.dp)
                                .testTag("ai_send_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isSending) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "Send",
                                        tint = if (inputText.isNotBlank()) Color.White else MedPathTextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(8.dp))

                // Data-Minimized Context & Provider Banner
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = ShapeCard,
                    color = Color.White,
                    border = BorderStroke(1.dp, MedPathBorder)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MedPathPrimary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            "Anonymized Clinical Context Active",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MedPathPrimary
                                        )
                                        if (userProfile.isDemoAccount) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            DemoDataBadge()
                                        }
                                    }
                                    Text(
                                        "${userProfile.age}y ${userProfile.gender} • ${userProfile.district}, TN • ${userProfile.chronicConditions.ifEmpty { listOf("Routine profile") }.joinToString(", ")}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MedPathTextSecondary
                                    )
                                }
                            }

                            Box {
                                OutlinedButton(
                                    onClick = { showProviderMenu = true },
                                    shape = ShapeButton,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("ai_provider_selector")
                                ) {
                                    Text(
                                        text = providerOptions.firstOrNull { it.first == preferredProvider }?.first?.uppercase() ?: "GROQ",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MedPathPrimary
                                    )
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = "AI Engine", tint = MedPathPrimary)
                                }
                                DropdownMenu(
                                    expanded = showProviderMenu,
                                    onDismissRequest = { showProviderMenu = false }
                                ) {
                                    providerOptions.forEach { (id, label) ->
                                        DropdownMenuItem(
                                            text = { Text(label) },
                                            onClick = {
                                                HealthDataManager.setPreferredAiProvider(id)
                                                showProviderMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        if (!lastProviderNote.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                shape = ShapeTag,
                                color = MedPathWarningBg,
                                border = BorderStroke(1.dp, MedPathWarningBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Fallback notice: $lastProviderNote",
                                    fontSize = 11.sp,
                                    color = MedPathWarningText,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "AI Language (responds in selected script):",
                    style = MaterialTheme.typography.labelSmall,
                    color = MedPathTextSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(indianLanguages) { lang ->
                        FilterChip(
                            selected = selectedLanguage == lang,
                            shape = ShapeButton,
                            onClick = {
                                selectedLanguage = lang
                                val welcome = GeminiSymptomCheckerService.getWelcomeMessageInLanguage(lang, userProfile)
                                HealthDataManager.updateWelcomeMessage(welcome, lang)
                            },
                            label = { Text(lang, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            items(chatMessages, key = { it.id }) { message ->
                ChatBubble(
                    message = message,
                    isSpeaking = speakingMessageId == message.id,
                    onSpeakToggle = { speakText(message.id, message.text) }
                )
            }

            if (isSending) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = MedPathPrimary, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            "SUKAM AI is preparing response in $selectedLanguage...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MedPathTextSecondary
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
fun ChatBubble(
    message: ChatMessage,
    isSpeaking: Boolean,
    onSpeakToggle: () -> Unit
) {
    val isUser = message.isFromUser

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        Surface(
            shape = ShapeCard,
            color = if (isUser) MedPathPrimary else Color.White,
            border = if (!isUser) BorderStroke(1.dp, MedPathBorder) else null,
            modifier = Modifier.widthIn(max = 330.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isUser) Color.White else MedPathTextPrimary
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = message.timestamp,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUser) Color.White.copy(alpha = 0.75f) else MedPathTextSecondary
                    )

                    if (!isUser) {
                        IconButton(
                            onClick = onSpeakToggle,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = if (isSpeaking) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Read aloud",
                                tint = if (isSpeaking) Color(0xFFDC2626) else MedPathPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
