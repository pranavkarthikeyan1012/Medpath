package com.example.ai

import android.graphics.Bitmap
import com.example.data.*
import com.example.ocr.MedicalOcrPipeline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class SymptomAssessmentResult(
    val urgencyLevel: String, // "EMERGENCY", "URGENT", "ROUTINE"
    val summaryTitle: String,
    val primaryAssessment: String,
    val immediateSteps: List<String>,
    val medicationSafetyNotes: List<String>,
    val redFlagWarnings: List<String>,
    val recommendedDoctorSpecialty: String,
    val rawAiResponse: String,
    val providerUsed: String = "SUKAM Clinical Engine",
    val fallbackNote: String? = null
)

data class AiChatResponse(
    val text: String,
    val providerUsed: String,
    val fallbackUsed: Boolean,
    val statusNote: String? = null
)

object GeminiSymptomCheckerService {
    val coordinator = AiCoordinator()

    suspend fun analyzeSymptoms(
        symptoms: String,
        duration: String,
        severity: String,
        profile: UserProfile?,
        activeMedications: List<MedicationItem>?,
        language: String = "English",
        preferredProviderId: String = HealthDataManager.preferredAiProvider.value
    ): SymptomAssessmentResult = withContext(Dispatchers.IO) {
        val minimalContext = if (profile != null || !activeMedications.isNullOrEmpty()) {
            AiContextBuilder.buildMinimalClinicalContext(
                profile = profile,
                activeMedications = activeMedications,
                dietaryPlans = HealthDataManager.dietaryPlans.value,
                recentEvents = HealthDataManager.medicalEvents.value
            )
        } else {
            ""
        }

        val systemPrompt = ClinicalSafetyGuardrails.buildSystemPrompt(
            language = language,
            minimalClinicalContext = minimalContext,
            isStructuredTriage = true
        )

        val userPrompt = buildString {
            appendLine("--- REPORTED SYMPTOMS ---")
            appendLine("Symptoms: $symptoms")
            appendLine("Duration: $duration")
            appendLine("Reported Severity: $severity")
            appendLine()
            appendLine("Respond ONLY with valid JSON containing these exact keys:")
            appendLine("{")
            appendLine("  \"urgencyLevel\": \"EMERGENCY\" or \"URGENT\" or \"ROUTINE\",")
            appendLine("  \"summaryTitle\": \"Short clinical summary in $language\",")
            appendLine("  \"primaryAssessment\": \"Empathetic preliminary clinical guidance in $language\",")
            appendLine("  \"immediateSteps\": [\"Step 1 in $language\", \"Step 2 in $language\", \"Step 3 in $language\"],")
            appendLine("  \"medicationSafetyNotes\": [\"Allergy or medication safety check in $language\"],")
            appendLine("  \"redFlagWarnings\": [\"When to call 108 or visit ER in $language\"],")
            appendLine("  \"recommendedDoctorSpecialty\": \"Medical specialty in $language\"")
            appendLine("}")
        }

        val outcome = coordinator.requestStructuredJson(
            preferredProviderId = preferredProviderId,
            systemPrompt = systemPrompt,
            userPrompt = userPrompt
        )

        if (!outcome.text.isNullOrBlank()) {
            val parsed = parseJsonResponse(
                jsonStr = outcome.text,
                language = language,
                symptoms = symptoms,
                duration = duration,
                severity = severity,
                profile = profile,
                activeMedications = activeMedications,
                providerUsed = outcome.providerUsed,
                fallbackNote = outcome.statusNote
            )
            // Enforce red-flag urgency floor if critical keywords detected
            if (ClinicalSafetyGuardrails.isRedFlagEmergency(symptoms) && parsed.urgencyLevel == "ROUTINE") {
                return@withContext parsed.copy(urgencyLevel = "URGENT")
            }
            return@withContext parsed
        }

        generateClinicalFallback(
            symptoms = symptoms,
            duration = duration,
            severity = severity,
            profile = profile,
            activeMedications = activeMedications,
            language = language,
            fallbackNote = outcome.statusNote
        )
    }

    private fun parseJsonResponse(
        jsonStr: String,
        language: String,
        symptoms: String,
        duration: String,
        severity: String,
        profile: UserProfile?,
        activeMedications: List<MedicationItem>?,
        providerUsed: String,
        fallbackNote: String?
    ): SymptomAssessmentResult {
        return try {
            val cleanJson = jsonStr.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val obj = JSONObject(cleanJson)

            val immediateStepsList = mutableListOf<String>()
            val stepsArr = obj.optJSONArray("immediateSteps")
            if (stepsArr != null) {
                for (i in 0 until stepsArr.length()) {
                    immediateStepsList.add(stepsArr.getString(i))
                }
            }

            val medSafetyList = mutableListOf<String>()
            val medArr = obj.optJSONArray("medicationSafetyNotes")
            if (medArr != null) {
                for (i in 0 until medArr.length()) {
                    medSafetyList.add(medArr.getString(i))
                }
            }

            val redFlagsList = mutableListOf<String>()
            val rfArr = obj.optJSONArray("redFlagWarnings")
            if (rfArr != null) {
                for (i in 0 until rfArr.length()) {
                    redFlagsList.add(rfArr.getString(i))
                }
            }

            val allergyNote = if (profile != null && profile.allergies.isNotEmpty()) {
                "Avoid known allergies: ${profile.allergies.joinToString(", ")}."
            } else {
                "Verify active drug allergies before taking any new medication."
            }

            SymptomAssessmentResult(
                urgencyLevel = obj.optString("urgencyLevel", "ROUTINE").uppercase().let {
                    if (it in setOf("EMERGENCY", "URGENT", "ROUTINE")) it else "ROUTINE"
                },
                summaryTitle = obj.optString("summaryTitle", "Clinical Symptom Assessment"),
                primaryAssessment = obj.optString("primaryAssessment", "Symptoms evaluated in context of your health profile."),
                immediateSteps = if (immediateStepsList.isNotEmpty()) immediateStepsList else listOf(
                    "Rest and monitor symptoms closely",
                    "Check blood pressure or glucose if applicable",
                    "Stay adequately hydrated with clean water"
                ),
                medicationSafetyNotes = if (medSafetyList.isNotEmpty()) medSafetyList else listOf(
                    allergyNote,
                    "Do not independently alter prescribed dosages without physician advice."
                ),
                redFlagWarnings = if (redFlagsList.isNotEmpty()) redFlagsList else listOf(
                    "Shortness of breath or chest discomfort",
                    "Severe confusion, weakness, or loss of consciousness — dial 108 immediately"
                ),
                recommendedDoctorSpecialty = obj.optString("recommendedDoctorSpecialty", "General Physician"),
                rawAiResponse = jsonStr,
                providerUsed = providerUsed,
                fallbackNote = fallbackNote
            )
        } catch (_: Exception) {
            generateClinicalFallback(symptoms, duration, severity, profile, activeMedications, language, fallbackNote)
        }
    }

    private fun generateClinicalFallback(
        symptoms: String,
        duration: String,
        severity: String,
        profile: UserProfile?,
        activeMedications: List<MedicationItem>?,
        language: String = "English",
        fallbackNote: String? = null
    ): SymptomAssessmentResult {
        val lower = symptoms.lowercase()
        val isEmergency = ClinicalSafetyGuardrails.isRedFlagEmergency(lower)
        val isHypo = lower.contains("dizzy") || lower.contains("shake") || lower.contains("sweat") ||
            lower.contains("hunger") || lower.contains("trembling") || lower.contains("confusion")
        val isRenalOrDehydration = lower.contains("swelling") || lower.contains("ankle") ||
            lower.contains("urine") || lower.contains("fatigue") || lower.contains("flank")

        val urgency = when {
            isEmergency -> "EMERGENCY"
            isHypo || severity.contains("severe", ignoreCase = true) -> "URGENT"
            else -> "ROUTINE"
        }

        val conditionsLabel = profile?.chronicConditions?.takeIf { it.isNotEmpty() }?.joinToString(", ")
            ?: "general clinical profile"
        val allergiesLabel = profile?.allergies?.takeIf { it.isNotEmpty() }?.joinToString(", ")
            ?: "none documented"

        val title = when {
            isEmergency -> "Immediate Emergency Evaluation Recommended"
            isHypo -> "Possible Hypoglycemic Episode or Vital Fluctuation"
            isRenalOrDehydration -> "Metabolic & Fluid Balance Review Advised"
            else -> "Preliminary Symptom Evaluation & Guidance"
        }

        val assessment = buildString {
            append("Based on your reported symptoms ('$symptoms' over $duration)")
            if (profile != null) {
                append(" and your recorded history ($conditionsLabel), ")
            } else {
                append(", ")
            }
            when {
                isEmergency -> append("these symptoms represent acute warning signs requiring immediate in-person hospital evaluation. Dial 108 or visit the nearest emergency unit right away. ")
                isHypo -> append("these signs can indicate a sudden blood glucose drop or blood pressure fluctuation, especially if meals were delayed. Check capillary blood sugar or vitals promptly. ")
                else -> append("these symptoms should be monitored alongside hydration, rest, and routine clinical follow-up. ")
            }
            append("Do not self-administer over-the-counter medicines that conflict with allergies ($allergiesLabel).")
        }

        val steps = if (isHypo) {
            listOf(
                "Check blood glucose immediately with a glucometer if available.",
                "If blood sugar is below 70 mg/dL, consume 15g fast-acting carbohydrate (e.g., juice or glucose) and retest after 15 minutes.",
                "Sit or lie down safely to prevent falls from dizziness."
            )
        } else {
            listOf(
                "Record vital signs (temperature, pulse, blood pressure) if instruments are available.",
                "Maintain steady oral hydration unless fluid-restricted by your doctor.",
                "Seek clinician review if symptoms worsen over the next 6-12 hours."
            )
        }

        val medNotes = buildList {
            if (profile != null && profile.allergies.isNotEmpty()) {
                add("Allergy Alert: Strictly avoid ${profile.allergies.joinToString(", ")}.")
            }
            if (!activeMedications.isNullOrEmpty()) {
                val medsList = activeMedications.take(3).joinToString(", ") { it.name }
                add("Continue scheduled medications ($medsList) only as directed by your doctor; do not double doses.")
            } else {
                add("Consult a physician or pharmacist before taking new pain relievers or antibiotics.")
            }
        }

        val redFlags = listOf(
            "Chest pressure, radiating arm/jaw pain, or sudden breathlessness",
            "Confusion, slurred speech, weakness on one side, or fainting",
            "Dial Ambulance 108 or Tamil Nadu Health Helpline 104 immediately if red flags appear"
        )

        val localizedTitle = when {
            language.contains("Tamil") -> if (isEmergency) "உடனடி அவசர சிகிச்சை தேவை" else if (isHypo) "இரத்த சர்க்கரை குறைவு அறிகுறி மதிப்பீடு" else "SUKAM அறிகுறி மதிப்பீடு & வழிகாட்டல்"
            language.contains("Hindi") -> if (isEmergency) "तत्काल आपातकालीन जांच आवश्यक" else if (isHypo) "रक्त शर्करा कमी की संभावना" else "SUKAM प्रारंभिक लक्षण मूल्यांकन"
            else -> title
        }

        val localizedAssessment = when {
            language.contains("Tamil") ->
                "உங்கள் அறிகுறிகள் ('$symptoms') மற்றும் மருத்துவப் பின்னணி ($conditionsLabel) அடிப்படையில், மயக்கம் அல்லது சோர்வு இரத்த சர்க்கரை மாற்றம் அல்லது நீரிழப்பால் ஏற்படலாம். உடனடியாக மருத்துவ அளவுகளைப் பரிசோதித்து, மருத்துவர் ஆலோசனை இல்லாமல் வலி நிவாரணி மாத்திரைகளைத் தவிர்க்கவும். அவசர நிலையில் 108 அழைக்கவும்."
            language.contains("Hindi") ->
                "आपके लक्षणों ('$symptoms') और स्वास्थ्य इतिहास ($conditionsLabel) के आधार पर, चक्कर या कमजोरी रक्त शर्करा या पानी की कमी से हो सकती है। कृपया अपनी जांच कराएं और बिना डॉक्टर सलाह के कोई दवा न लें। आपातकाल में 108 डायल करें।"
            else -> assessment
        }

        return SymptomAssessmentResult(
            urgencyLevel = urgency,
            summaryTitle = localizedTitle,
            primaryAssessment = localizedAssessment,
            immediateSteps = steps,
            medicationSafetyNotes = medNotes,
            redFlagWarnings = redFlags,
            recommendedDoctorSpecialty = when {
                isEmergency -> "Emergency Medicine / Trauma Unit (Dial 108)"
                isHypo -> "Endocrinologist / Diabetologist"
                else -> "General Physician"
            },
            rawAiResponse = "SUKAM Offline Clinical Engine",
            providerUsed = "SUKAM Offline Clinical Engine",
            fallbackNote = fallbackNote
        )
    }

    suspend fun chatWithAi(
        userMessage: String,
        language: String,
        chatHistory: List<ChatMessage>,
        profile: UserProfile?,
        activeMedications: List<MedicationItem>?
    ): String {
        return chatWithAiDetailed(
            userMessage = userMessage,
            language = language,
            chatHistory = chatHistory,
            profile = profile,
            activeMedications = activeMedications
        ).text
    }

    suspend fun chatWithAiDetailed(
        userMessage: String,
        language: String,
        chatHistory: List<ChatMessage>,
        profile: UserProfile?,
        activeMedications: List<MedicationItem>?,
        preferredProviderId: String = HealthDataManager.preferredAiProvider.value
    ): AiChatResponse = withContext(Dispatchers.IO) {
        val minimalContext = AiContextBuilder.buildMinimalClinicalContext(
            profile = profile,
            activeMedications = activeMedications,
            dietaryPlans = HealthDataManager.dietaryPlans.value,
            recentEvents = HealthDataManager.medicalEvents.value
        )

        val systemPrompt = ClinicalSafetyGuardrails.buildSystemPrompt(
            language = language,
            minimalClinicalContext = minimalContext,
            isStructuredTriage = false
        )

        val turns = chatHistory.takeLast(6).map { msg ->
            AiConversationTurn(
                role = if (msg.isFromUser) "user" else "assistant",
                content = msg.text
            )
        }

        val isEmergency = ClinicalSafetyGuardrails.isRedFlagEmergency(userMessage)
        val outcome = coordinator.requestChat(
            preferredProviderId = preferredProviderId,
            systemPrompt = systemPrompt,
            history = turns,
            userMessage = userMessage
        )

        if (!outcome.text.isNullOrBlank()) {
            val guarded = ClinicalSafetyGuardrails.enforceSafetyPostProcessing(
                rawReply = outcome.text,
                language = language,
                isEmergencyQuery = isEmergency
            )
            return@withContext AiChatResponse(
                text = guarded,
                providerUsed = outcome.providerUsed,
                fallbackUsed = outcome.fallbackUsed,
                statusNote = outcome.statusNote
            )
        }

        val fallbackText = ClinicalSafetyGuardrails.enforceSafetyPostProcessing(
            rawReply = getLocalFallbackChatResponse(userMessage, language, profile, activeMedications),
            language = language,
            isEmergencyQuery = isEmergency
        )

        AiChatResponse(
            text = fallbackText,
            providerUsed = "SUKAM Offline Clinical Engine",
            fallbackUsed = true,
            statusNote = outcome.statusNote
        )
    }

    private fun getLocalFallbackChatResponse(
        message: String,
        language: String,
        profile: UserProfile?,
        activeMedications: List<MedicationItem>?
    ): String {
        val lower = message.lowercase()
        val patientName = profile?.name?.split(" ")?.firstOrNull() ?: "there"
        val district = profile?.district?.ifBlank { "Chennai" } ?: "Chennai"
        val conditions = profile?.chronicConditions?.takeIf { it.isNotEmpty() }?.joinToString(", ") ?: "general wellness"
        val allergies = profile?.allergies?.takeIf { it.isNotEmpty() }?.joinToString(", ") ?: "none recorded"
        val medsText = activeMedications?.takeIf { it.isNotEmpty() }?.take(3)
            ?.joinToString("; ") { "${it.name} (${it.dosage}, ${it.frequency})" }
            ?: "No active medications recorded"

        val isDiet = lower.contains("food") || lower.contains("eat") || lower.contains("diet") ||
            lower.contains("sugar") || lower.contains("rice") || lower.contains("water") || lower.contains("nutrition")
        val isMeds = lower.contains("metformin") || lower.contains("glimepiride") || lower.contains("atorvastatin") ||
            lower.contains("medicine") || lower.contains("tablet") || lower.contains("pill") || lower.contains("drug") || lower.contains("paracetamol")
        val isEmergency = ClinicalSafetyGuardrails.isRedFlagEmergency(lower) || lower.contains("emergency")
        val isKidney = lower.contains("kidney") || lower.contains("creatinine") || lower.contains("renal") || lower.contains("urine")
        val isDoctor = lower.contains("doctor") || lower.contains("hospital") || lower.contains("appointment") ||
            lower.contains("clinic") || lower.contains("pharmacy") || lower.contains("lab")

        return when {
            isEmergency -> when {
                language.contains("Tamil") ->
                    "அவசர எச்சரிக்கை: உங்கள் அறிகுறிகள் உடனடி மருத்துவ உதவி தேவைப்படும் நிலையைக் குறிக்கலாம். தயவுசெய்து உடனடியாக 108 ஆம்புலன்ஸ் அல்லது தமிழ்நாடு 104 உதவி எண்ணை அழைக்கவும் அல்லது $district அருகிலுள்ள அவசர மருத்துவமனைக்குச் செல்லவும்."
                language.contains("Hindi") ->
                    "आपातकालीन चेतावनी: ये लक्षण तत्काल अस्पताल मूल्यांकन का संकेत देते हैं। कृपया तुरंत 108 एम्बुलेंस या 104 हेल्पलाइन पर कॉल करें या $district के निकटतम आपातकालीन केंद्र जाएं।"
                else ->
                    "Emergency Alert: These symptoms warrant urgent in-person evaluation. Dial Ambulance 108 or Tamil Nadu Health Helpline 104 immediately, or visit the nearest emergency department in $district."
            }

            isKidney -> when {
                language.contains("Tamil") ->
                    "சிறுநீரக பாதுகாப்பு வழிகாட்டல்: உங்கள் பதிவு செய்யப்பட்ட மருத்துவப் பின்னணி ($conditions) அடிப்படையில் போதிய அளவு குடிநீர் அருந்துவதும், மருத்துவர் ஆலோசனையின்றி NSAID வலி நிவாரணிகளைத் தவிர்ப்பதும் முக்கியம். உங்கள் மருத்துவர் பரிந்துரைக்கும் நெப்ராலஜி பரிசோதனைகளைத் தொடர்ந்து மேற்கொள்ளவும்."
                language.contains("Hindi") ->
                    "किडनी स्वास्थ्य मार्गदर्शन: आपकी स्वास्थ्य पृष्ठभूमि ($conditions) को देखते हुए, पर्याप्त हाइड्रेशन बनाए रखें और बिना डॉक्टर की सलाह के दर्द निवारक दवाएं (NSAIDs) न लें।"
                else ->
                    "Renal & Hydration Guidance: Given your clinical history ($conditions), maintain regular hydration as permitted by your physician, avoid unprescribed NSAID painkillers (such as Ibuprofen), and keep scheduled follow-up lab panels."
            }

            isDiet -> when {
                language.contains("Tamil") ->
                    "உணவு & ஊட்டச்சத்து வழிகாட்டல்: நார்ச்சத்து நிறைந்த காய்கறிகள், கீரைகள், சிறுதானியங்கள் மற்றும் சமச்சீர் புரதத்தைத் தேர்வு செய்யவும். சர்க்கரை, அதிக உப்பு மற்றும் பதப்படுத்தப்பட்ட உணவுகளைக் குறைக்கவும். உங்கள் SUKAM 'Dietary & Nutrition' பிரிவில் மருத்துவர் பரிந்துரைத்த உணவுத் திட்டத்தைச் சரிபார்க்கவும்."
                language.contains("Hindi") ->
                    "आहार मार्गदर्शन: अपने भोजन में हरी सब्जियां, फाइबर और संतुलित अनाज शामिल करें। अधिक चीनी और नमक से बचें। डॉक्टर द्वारा निर्धारित विस्तृत योजना के लिए SUKAM आहार अनुभाग देखें।"
                else ->
                    "Nutrition Guidance: Prioritize fiber-rich vegetables, greens, whole grains, and controlled portions while limiting refined sugar and excess sodium. Review any clinician-prescribed meal plan in SUKAM's Dietary & Nutrition section before making dietary changes."
            }

            isMeds -> when {
                language.contains("Tamil") ->
                    "மருந்து பாதுகாப்பு தகவல்: உங்கள் பதிவு செய்யப்பட்ட மருந்துகள்: $medsText. பதிவு செய்யப்பட்ட ஒவ்வாமைகள்: $allergies. மருத்துவரின் அனுமதியின்றி மாத்திரை அளவை மாற்றவோ நிறுத்தவோ வேண்டாம்."
                language.contains("Hindi") ->
                    "दवा सुरक्षा जानकारी: आपकी सक्रिय दवाएं: $medsText। दर्ज एलर्जी: $allergies। डॉक्टर की सलाह के बिना दवा की खुराक न बदलें।"
                else ->
                    "Medication Safety Summary: Active regimen ($medsText). Documented allergies: $allergies. Always confirm over-the-counter medicines (including painkillers or antibiotics) with your doctor or pharmacist and never change prescribed doses independently."
            }

            isDoctor -> when {
                language.contains("Tamil") ->
                    "$district மாவட்ட சுகாதார வசதிகள்: SUKAM 'Healthcare' பிரிவின் வழியாக $district மாவட்டத்தில் உள்ள அரசு மருத்துவமனைகள், ஆரம்ப சுகாதார நிலையங்கள் (PHC), மருந்தகங்கள் மற்றும் ஆய்வகங்களைக் கண்டறியலாம்."
                language.contains("Hindi") ->
                    "$district स्वास्थ्य केंद्र: SUKAM के 'Healthcare' टैब से आप $district के सरकारी अस्पताल, प्राथमिक स्वास्थ्य केंद्र, फार्मेसी और लैब देख सकते हैं।"
                else ->
                    "Tamil Nadu Facility Discovery ($district): Open the SUKAM Healthcare tab to browse verified hospitals, Primary Health Centres (PHCs), pharmacies, and diagnostic laboratories near $district."
            }

            else -> when {
                language.contains("Tamil") ->
                    "வணக்கம் $patientName! நான் உங்கள் SUKAM (சுகம்) AI சுகாதார உதவியாளர். உங்கள் உடல்நல விவரங்கள் ($conditions), தற்போதைய மருந்துகள் மற்றும் ஒவ்வாமைகள் ($allergies) அடிப்படையில் அடிப்படை வழிகாட்டுதலை வழங்க முடியும். அறிகுறிகள், உணவு, மருந்துகள் அல்லது மருத்துவமனைகள் குறித்துக் கேட்கலாம்."
                language.contains("Hindi") ->
                    "नमस्ते $patientName! मैं आपका SUKAM (सुखम) AI स्वास्थ्य सहायक हूँ। आपकी प्रोफाइल ($conditions) और एलर्जी ($allergies) के संदर्भ में मैं लक्षण, दवा सुरक्षा, आहार और तमिलनाडु स्वास्थ्य सेवाओं पर जानकारी दे सकता हूँ।"
                else ->
                    "Hello $patientName, I am your SUKAM AI Health Assistant. I can help explain your active medications, highlight allergy precautions ($allergies), review preliminary symptoms, or help locate healthcare facilities in $district. Note: Guidance is educational and does not replace a licensed physician."
            }
        }
    }

    fun getWelcomeMessageInLanguage(
        language: String,
        profile: UserProfile? = HealthDataManager.userProfile.value
    ): String {
        val patientName = profile?.name?.split(" ")?.firstOrNull() ?: "there"
        val district = profile?.district?.ifBlank { "Chennai" } ?: "Chennai"
        return when {
            language.contains("Tamil") ->
                "வணக்கம் $patientName! நான் உங்கள் SUKAM (சுகம்) AI சுகாதார உதவியாளர். உங்கள் மருத்துவப் பதிவுகள், மருந்துகள், உணவுத் திட்டம் மற்றும் $district மாவட்ட மருத்துவமனைத் தகவல்களுக்கு ஏற்ப வழிகாட்டுதலை வழங்குகிறேன்.\n\nகுறிப்பு: இது மருத்துவ ஆலோசனைக்கான தகவல் உதவி மட்டுமே; அவசர நிலையில் 108 அழைக்கவும்."
            language.contains("Hindi") ->
                "नमस्ते $patientName! मैं आपका SUKAM (सुखम) AI स्वास्थ्य सहायक हूँ। मैं आपकी स्वास्थ्य प्रोफ़ाइल, दवाओं, आहार और $district की स्वास्थ्य सेवाओं के संदर्भ में आपकी सहायता कर सकता हूँ।\n\nनोट: यह केवल शैक्षिक मार्गदर्शन है; आपातकाल में 108 डायल करें।"
            language.contains("Telugu") ->
                "నమస్కారం $patientName! నేను మీ SUKAM (సుగం) AI ఆరోగ్య సహాయకుడిని. మీ ఆరోగ్య వివరాలు, మందులు మరియు $district ఆసుపత్రి సేవల గురించి సహాయం చేయగలను."
            language.contains("Kannada") ->
                "ನಮಸ್ಕಾರ $patientName! ನಾನು ನಿಮ್ಮ SUKAM (ಸುಖಂ) AI ಆರೋಗ್ಯ ಸಹಾಯಕ. ನಿಮ್ಮ ಆರೋಗ್ಯ ದಾಖಲೆಗಳು ಮತ್ತು ಔಷಧಿಗಳ ಬಗ್ಗೆ ಪ್ರಾಥಮಿಕ ಮಾರ್ಗದರ್ಶನ ನೀಡಬಲ್ಲೆ."
            language.contains("Malayalam") ->
                "നമസ്കാരം $patientName! ഞാൻ നിങ്ങളുടെ SUKAM (സുഖം) AI ആരോഗ്യ സഹായിയാണ്. നിങ്ങളുടെ ആരോഗ്യ വിവരങ്ങളും മരുന്നുകളും സംബന്ധിച്ച് സഹായിക്കാം."
            else ->
                "Hello $patientName! I am your SUKAM (சுகம்) AI Health Assistant. I can answer questions using your active medications, allergies, and Tamil Nadu care context ($district).\n\nNote: SUKAM AI guidance is informational and does not substitute for clinical diagnosis. Call 108 in an emergency."
        }
    }

    // Delegates real bitmaps to the local ML Kit medical OCR pipeline, and preserves sample template previews
    suspend fun extractMedicalDocument(
        bitmap: Bitmap? = null,
        sampleType: String = ""
    ): ExtractedDocumentData = withContext(Dispatchers.IO) {
        if (bitmap != null) {
            return@withContext MedicalOcrPipeline.recognizeAndExtract(bitmap = bitmap)
        }
        return@withContext getSampleExtractedDocument(sampleType.ifBlank { "prescription" })
    }

    private fun getSampleExtractedDocument(sampleType: String): ExtractedDocumentData {
        return when (sampleType) {
            "prescription" -> ExtractedDocumentData(
                documentType = "Prescription",
                title = "Prescription Refill & Renal Safety Update (Demo Sample)",
                doctorOrClinic = "Dr. S. Kavitha, MD — Rajiv Gandhi Govt General Hospital, Chennai",
                date = "October 05, 2026",
                clinicalSummary = "Illustrative demo prescription renewal. Metformin adjusted to 500mg twice daily with meals alongside allergy precautions.",
                findings = listOf(
                    "Metformin Hydrochloride 500mg — Take twice daily with meals",
                    "Glimepiride 1mg — Take once daily with breakfast",
                    "Hydration advisory: 2.5L water daily to support renal clearance"
                ),
                prescribedMeds = listOf(
                    ExtractedMedication("Metformin Hydrochloride", "500 mg", "Twice daily", "Take with or right after meals"),
                    ExtractedMedication("Glimepiride", "1 mg", "Once daily", "Take with morning breakfast")
                ),
                labBiomarkers = emptyList(),
                doctorAdvice = "Avoid unprescribed NSAID painkillers. Return for repeat eGFR test in 3 months.",
                allergyWarnings = listOf("Patient has Penicillin & Sulfa drug allergies. Do not substitute with Amoxicillin or Co-trimoxazole.")
            )
            "discharge" -> ExtractedDocumentData(
                documentType = "Hospitalization",
                title = "Observation Discharge Summary (Demo Sample)",
                doctorOrClinic = "Govt Multi Super Speciality Hospital, Omandurar Estate",
                date = "October 02, 2026",
                clinicalSummary = "Illustrative observation summary for mild dehydration. IV saline stabilized vitals and glucose.",
                findings = listOf(
                    "Admitted for 12-hour observation and rehydration",
                    "Discharge vitals: BP 124/80 mmHg, Pulse 76 bpm, Random glucose 132 mg/dL",
                    "Creatinine stable at 1.58 mg/dL"
                ),
                prescribedMeds = listOf(
                    ExtractedMedication("Oral Rehydration Solution (ORS)", "1 sachet", "Twice daily", "Mix in 1 liter clean water")
                ),
                labBiomarkers = listOf(
                    ExtractedBiomarker("Blood Urea Nitrogen", "22", "mg/dL", "7 - 20", "Elevated"),
                    ExtractedBiomarker("Serum Creatinine", "1.58", "mg/dL", "0.7 - 1.3", "Elevated")
                ),
                doctorAdvice = "Continue oral hydration and resume diabetic medicines with regular meals.",
                allergyWarnings = emptyList()
            )
            else -> ExtractedDocumentData(
                documentType = "Lab Result",
                title = "Renal & Metabolic Panel (Demo Sample)",
                doctorOrClinic = "King Institute & State Lab Diagnostics, Guindy, Chennai",
                date = "October 05, 2026",
                clinicalSummary = "Illustrative metabolic & renal surveillance report showing Creatinine 1.58 mg/dL, eGFR 58 mL/min, and HbA1c 7.3%.",
                findings = listOf(
                    "Serum Creatinine: 1.58 mg/dL (Ref: 0.7 - 1.3 mg/dL) — Mild Elevation",
                    "Estimated GFR: 58 mL/min (Ref: > 60 mL/min) — Stage 2 Mild Reduction",
                    "Fasting Plasma Glucose: 136 mg/dL (Ref: 70 - 99 mg/dL)",
                    "HbA1c: 7.3% (Ref: < 7.0%)"
                ),
                prescribedMeds = emptyList(),
                labBiomarkers = listOf(
                    ExtractedBiomarker("Serum Creatinine", "1.58", "mg/dL", "0.7 - 1.3", "Elevated"),
                    ExtractedBiomarker("Estimated GFR", "58", "mL/min", "> 60", "Attention"),
                    ExtractedBiomarker("Fasting Blood Glucose", "136", "mg/dL", "70 - 99", "Elevated"),
                    ExtractedBiomarker("HbA1c", "7.3", "%", "< 7.0", "Attention")
                ),
                doctorAdvice = "Consult treating physician before adjusting oral hypoglycemics.",
                allergyWarnings = emptyList()
            )
        }
    }
}
