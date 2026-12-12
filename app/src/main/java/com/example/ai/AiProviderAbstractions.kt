package com.example.ai

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import com.example.data.*
import com.example.ocr.MedicalOcrPipeline
import java.util.Locale

enum class AiResultStatus {
    SUCCESS,
    RATE_LIMITED,
    UNCONFIGURED,
    NETWORK_ERROR,
    HTTP_ERROR,
    INVALID_RESPONSE
}

data class AiProviderResult<T>(
    val status: AiResultStatus,
    val data: T? = null,
    val providerId: String,
    val providerLabel: String,
    val errorMessage: String? = null,
    val retryAfterSeconds: Int? = null
)

data class AiConversationTurn(
    val role: String, // "user" or "assistant"
    val content: String
)

interface AiTextProvider {
    val providerId: String
    val displayName: String
    fun isConfigured(): Boolean

    suspend fun generateChatReply(
        systemPrompt: String,
        history: List<AiConversationTurn>,
        userMessage: String
    ): AiProviderResult<String>

    suspend fun generateStructuredJson(
        systemPrompt: String,
        userPrompt: String
    ): AiProviderResult<String>
}

interface VisionOcrProvider {
    suspend fun recognizeAndExtract(
        bitmap: Bitmap,
        localImageUri: String = ""
    ): ExtractedDocumentData
}

class MlKitVisionOcrProvider : VisionOcrProvider {
    override suspend fun recognizeAndExtract(
        bitmap: Bitmap,
        localImageUri: String
    ): ExtractedDocumentData {
        return MedicalOcrPipeline.recognizeAndExtract(
            bitmap = bitmap,
            localImageUri = localImageUri
        )
    }
}

interface SpeechToTextProvider {
    fun isRecognitionAvailable(context: Context): Boolean
    fun buildRecognitionIntent(languageLabel: String): Intent
}

class AndroidSpeechToTextProvider : SpeechToTextProvider {
    override fun isRecognitionAvailable(context: Context): Boolean {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        val activities = context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        return activities.isNotEmpty()
    }

    override fun buildRecognitionIntent(languageLabel: String): Intent {
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your symptom or health question")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTagFor(languageLabel))
        }
    }

    companion object {
        fun languageTagFor(languageLabel: String): String = when {
            languageLabel.contains("Hindi") -> "hi-IN"
            languageLabel.contains("Tamil") -> "ta-IN"
            languageLabel.contains("Telugu") -> "te-IN"
            languageLabel.contains("Kannada") -> "kn-IN"
            languageLabel.contains("Malayalam") -> "ml-IN"
            languageLabel.contains("Bengali") -> "bn-IN"
            languageLabel.contains("Marathi") -> "mr-IN"
            languageLabel.contains("Gujarati") -> "gu-IN"
            languageLabel.contains("Punjabi") -> "pa-IN"
            languageLabel.contains("Odia") -> "or-IN"
            else -> "en-IN"
        }
    }
}

interface TextToSpeechProvider {
    fun sanitizeForSpeech(rawText: String, languageLabel: String): String
    fun localeFor(languageLabel: String): Locale
}

class AndroidTextToSpeechProvider : TextToSpeechProvider {
    override fun localeFor(languageLabel: String): Locale = when {
        languageLabel.contains("Hindi") -> Locale.forLanguageTag("hi-IN")
        languageLabel.contains("Tamil") -> Locale.forLanguageTag("ta-IN")
        languageLabel.contains("Telugu") -> Locale.forLanguageTag("te-IN")
        languageLabel.contains("Kannada") -> Locale.forLanguageTag("kn-IN")
        languageLabel.contains("Malayalam") -> Locale.forLanguageTag("ml-IN")
        languageLabel.contains("Bengali") -> Locale.forLanguageTag("bn-IN")
        languageLabel.contains("Marathi") -> Locale.forLanguageTag("mr-IN")
        languageLabel.contains("Gujarati") -> Locale.forLanguageTag("gu-IN")
        languageLabel.contains("Punjabi") -> Locale.forLanguageTag("pa-IN")
        languageLabel.contains("Odia") -> Locale.forLanguageTag("or-IN")
        else -> Locale.ENGLISH
    }

    override fun sanitizeForSpeech(rawText: String, languageLabel: String): String {
        var clean = rawText.replace("(", " ").replace(")", " ")

        when {
            languageLabel.contains("Tamil") -> {
                clean = clean
                    .replace(Regex("(?i)\\bmg\\s*/\\s*d[Ll]\\b"), " மில்லிகிராம் ")
                    .replace(Regex("(?i)\\bmg\\b"), " மில்லிகிராம் ")
            }
            languageLabel.contains("Hindi") -> {
                clean = clean
                    .replace(Regex("(?i)\\bmg\\s*/\\s*d[Ll]\\b"), " मिलीग्राम प्रति डेसीलीटर ")
                    .replace(Regex("(?i)\\bmg\\b"), " मिलीग्राम ")
            }
            else -> {
                clean = clean
                    .replace(Regex("(?i)\\bmg\\s*/\\s*d[Ll]\\b"), " milligrams per deciliter ")
                    .replace(Regex("(?i)\\bmg\\b"), " milligrams ")
            }
        }

        clean = clean
            .replace(Regex("(\\d+)\\.(\\d+)"), "$1 point $2")
            .replace(Regex("[*#•_~`\\[\\]{}<>|/\\\\^=+]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return clean
    }
}

/**
 * Builds a strictly data-minimized clinical context for cloud LLM calls.
 * Excludes direct PII such as phone numbers, email addresses, home street addresses,
 * emergency contact numbers, passwords/PINs, ABHA IDs, and session tokens.
 */
object AiContextBuilder {
    fun buildMinimalClinicalContext(
        profile: UserProfile?,
        activeMedications: List<MedicationItem>? = null,
        dietaryPlans: List<DietaryPlan>? = null,
        recentEvents: List<MedicalEvent>? = null
    ): String = buildString {
        if (profile != null) {
            appendLine("--- ANONYMIZED PATIENT CLINICAL PROFILE ---")
            appendLine("Demographics: ${profile.age} years, ${profile.gender}, Blood Group ${profile.bloodGroup}")
            appendLine("Region: ${profile.district}, ${profile.state}")
            if (profile.chronicConditions.isNotEmpty()) {
                appendLine("Chronic Conditions: ${profile.chronicConditions.joinToString(", ")}")
            }
            if (profile.allergies.isNotEmpty()) {
                appendLine("CRITICAL ALLERGIES (NEVER suggest related drugs): ${profile.allergies.joinToString(", ")}")
            }
            if (profile.isDemoAccount) {
                appendLine("Profile Classification: Demo / Illustrative Patient Profile")
            }
        }

        if (!activeMedications.isNullOrEmpty()) {
            appendLine("--- ACTIVE MEDICATION REGIMEN ---")
            activeMedications.take(10).forEach { med ->
                appendLine("- ${med.name} (${med.dosage}, ${med.frequency}): ${med.purpose}")
            }
        }

        val activeDiet = dietaryPlans?.firstOrNull { it.effectiveStatus() == DietaryPlanStatus.ACTIVE }
        if (activeDiet != null) {
            appendLine("--- CLINICIAN-PRESCRIBED DIETARY PLAN ---")
            appendLine("${activeDiet.title} (Prescribed by ${activeDiet.prescribingDoctorName}): ${activeDiet.clinicalFocus}")
        }

        if (!recentEvents.isNullOrEmpty()) {
            appendLine("--- RECENT VERIFIED CLINICAL FINDINGS ---")
            recentEvents.take(3).forEach { evt ->
                appendLine("- [${evt.date}] ${evt.title}: ${evt.finding}")
            }
        }
    }
}

object ClinicalSafetyGuardrails {
    private val EMERGENCY_KEYWORDS = listOf(
        "chest pain", "chest pressure", "chest tightness", "cannot breathe",
        "can't breathe", "shortness of breath", "difficulty breathing", "unconscious",
        "fainting", "fainted", "seizure", "convulsion", "slurred speech", "stroke",
        "paralysis", "heavy bleeding", "severe bleeding", "heart attack", "anaphylaxis"
    )

    fun isRedFlagEmergency(text: String): Boolean {
        val lower = text.lowercase()
        return EMERGENCY_KEYWORDS.any { lower.contains(it) }
    }

    fun buildSystemPrompt(
        language: String,
        minimalClinicalContext: String,
        isStructuredTriage: Boolean = false
    ): String = buildString {
        appendLine("You are the SUKAM AI Health Assistant for Tamil Nadu citizens.")
        appendLine("CORE SAFETY RULES:")
        appendLine("1. Never provide a definitive medical diagnosis; frame insights as preliminary clinical guidance.")
        appendLine("2. Never instruct the patient to abruptly stop or alter prescribed medication dosages without physician consultation.")
        appendLine("3. Always respect documented patient allergies and renal/metabolic cautions.")
        appendLine("4. For red-flag symptoms (chest pain, breathing difficulty, stroke signs, unconsciousness, severe bleeding), immediately instruct calling Ambulance 108 (or Tamil Nadu Health Helpline 104) and visiting the nearest emergency hospital.")
        appendLine("5. Keep responses factual, calm, concise, and free of emojis.")
        if (language != "English") {
            appendLine("6. Respond 100% in $language using its authentic native script.")
        }
        if (isStructuredTriage) {
            appendLine("7. Return ONLY valid JSON matching the requested schema, without markdown fences.")
        }
        if (minimalClinicalContext.isNotBlank()) {
            appendLine()
            appendLine(minimalClinicalContext)
        }
    }

    fun enforceSafetyPostProcessing(
        rawReply: String,
        language: String,
        isEmergencyQuery: Boolean
    ): String {
        val cleaned = rawReply
            .replace(Regex("[\\uD83C-\\uDBFF\\uDC00-\\uDFFF]+"), "")
            .trim()

        if (isEmergencyQuery && !cleaned.contains("108")) {
            val escalation = when {
                language.contains("Tamil") ->
                    "\n\nஅவசர வழிகாட்டுதல்: உயிருக்கு ஆபத்தான அறிகுறிகள் இருப்பின் உடனடியாக 108 ஆம்புலன்ஸ் அல்லது 104 மருத்துவ உதவி எண்ணை அழைக்கவும்."
                language.contains("Hindi") ->
                    "\n\nआपातकालीन चेतावनी: गंभीर लक्षण होने पर तुरंत 108 एम्बुलेंस या 104 हेल्पलाइन पर कॉल करें।"
                else ->
                    "\n\nEmergency Escalation: If you are experiencing acute warning signs, dial Ambulance 108 (or Tamil Nadu Health Helpline 104) or go to the nearest emergency trauma unit immediately."
            }
            return cleaned + escalation
        }
        return cleaned
    }
}
