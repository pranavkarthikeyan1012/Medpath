package com.example.data

data class Patient(
    val name: String,
    val age: Int,
    val conditions: List<String>,
    val medications: List<String>
)

data class MedicalEvent(
    val id: String,
    val date: String,
    val type: String, // "Diagnosis", "Lab Result", "Prescription", "Procedure", "Consultation", "Hospitalization", "Discharge Summary", "Medical Certificate"
    val title: String,
    val finding: String,
    val source: String,
    val relatedCondition: String,
    val documentUrl: String = "",
    val localImageUri: String = "",
    val ocrCategory: String = "",
    val needsReview: Boolean = false,
    val confidence: String = "High",
    val severity: String = "Routine", // "Routine", "Attention", "Critical"
    val doctorName: String = "",
    val notes: String = "",
    val isDemoData: Boolean = false
)

data class EmergencyContact(
    val id: String,
    val name: String,
    val relationship: String,
    val phone: String,
    val isPrimary: Boolean = false
)

data class NotificationPreferences(
    val medicationsEnabled: Boolean = true,
    val appointmentsEnabled: Boolean = true,
    val mealRemindersEnabled: Boolean = true,
    val generalUpdatesEnabled: Boolean = true
)

enum class ConsentScope(val label: String, val description: String) {
    TIMELINE("Medical Timeline & History", "Diagnoses, past visits, and uploaded summaries"),
    MEDICATIONS("Medications & Allergies", "Active prescriptions, adherence, and drug allergies"),
    LABS("Lab Reports & Biomarkers", "Blood tests, KFT, HbA1c, and diagnostic panels"),
    DIETARY("Dietary & Nutrition Plans", "Doctor-prescribed meal schedule and restrictions"),
    EMERGENCY("Emergency Context", "Blood group, ICE contacts, and critical alerts")
}

enum class ConsentAccessType(val label: String) {
    ONE_TIME("One-Time Access"),
    RECURRING("Recurring Access")
}

enum class ConsentStatus(val label: String) {
    PENDING("Pending Review"),
    GRANTED("Active Consent"),
    DENIED("Denied"),
    REVOKED("Revoked"),
    EXPIRED("Expired")
}

data class ConsentRecord(
    val id: String,
    val patientId: String,
    val recipientName: String,
    val recipientType: String, // "Doctor", "Hospital", "Laboratory", "Pharmacy"
    val recipientIdentifier: String,
    val scopes: List<ConsentScope>,
    val purpose: String,
    val accessType: ConsentAccessType,
    val status: ConsentStatus,
    val requestedAtMs: Long,
    val grantedAtMs: Long? = null,
    val expiresAtMs: Long,
    val revokedAtMs: Long? = null
) {
    fun isCurrentlyActive(nowMs: Long = System.currentTimeMillis()): Boolean {
        return status == ConsentStatus.GRANTED && expiresAtMs > nowMs && revokedAtMs == null
    }
}

data class AuditLogEntry(
    val id: String,
    val patientId: String,
    val actor: String,
    val action: String, // "LOGIN", "PROFILE_UPDATED", "CONSENT_GRANTED", "CONSENT_REVOKED", "RECORD_ADDED", "RECORD_ACCESS"
    val resourceType: String,
    val details: String,
    val timestampMs: Long
)

enum class MealCategory(val displayName: String, val defaultTime: String) {
    BREAKFAST("Breakfast", "08:00 AM"),
    MID_MORNING("Mid-Morning Snack", "11:00 AM"),
    LUNCH("Lunch", "01:00 PM"),
    EVENING_SNACK("Evening Snack", "04:30 PM"),
    DINNER("Dinner", "08:00 PM"),
    OTHER("Other / Hydration", "09:30 PM")
}

enum class DietaryPlanStatus(val label: String) {
    ACTIVE("Active Plan"),
    EXPIRED("Expired"),
    DISCONTINUED("Discontinued")
}

data class DietaryMeal(
    val id: String,
    val planId: String,
    val category: MealCategory,
    val foodItem: String,
    val portionSize: String,
    val timing: String,
    val preparationNotes: String,
    val reminderEnabled: Boolean = false
)

data class DietaryPlan(
    val id: String,
    val patientId: String,
    val title: String,
    val prescribingDoctorName: String,
    val doctorCredentials: String,
    val facilityName: String,
    val prescribedDate: String,
    val validFromMs: Long,
    val validUntilMs: Long,
    val status: DietaryPlanStatus,
    val clinicalFocus: String, // e.g., "Glycemic Control & Renal-Safe Low Sodium"
    val nutritionalRestrictions: List<String>,
    val recommendedFoods: List<String>,
    val foodsToAvoid: List<String>,
    val hydrationTarget: String,
    val doctorInstructions: String,
    val isDemoData: Boolean = false,
    val meals: List<DietaryMeal> = emptyList()
) {
    fun effectiveStatus(nowMs: Long = System.currentTimeMillis()): DietaryPlanStatus {
        return when {
            status == DietaryPlanStatus.DISCONTINUED -> DietaryPlanStatus.DISCONTINUED
            validUntilMs > 0 && nowMs > validUntilMs -> DietaryPlanStatus.EXPIRED
            else -> status
        }
    }
}

data class Document(
    val id: String,
    val name: String,
    val type: String,
    val date: String,
    val status: String
)

data class HealthcareFacility(
    val id: String,
    val name: String,
    val type: String,
    val distanceKm: Double,
    val departments: List<String>,
    val services: List<String>,
    val isEmergency24x7: Boolean = true,
    val emergencyPhone: String = "108 / 044-2249-2288",
    val travelTimeMinutes: Int = 10,
    val traumaLevel: String = "Level 1 Trauma Center",
    val icuBedsAvailable: Int = 4,
    val icuBedsTotal: Int = 20,
    val emergencyBedsAvailable: Int = 12,
    val emergencyBedsTotal: Int = 25,
    val generalBedsAvailable: Int = 30,
    val generalBedsTotal: Int = 75,
    val oxygenBedsAvailable: Int = 6,
    val erWaitTimeMinutes: Int = 8,
    val availableEmergencySlots: List<String> = listOf("ER Acute Bed Ready", "Specialist On-Call"),
    val address: String = "Main Medical Corridor, Chennai, Tamil Nadu",
    val hasAmbulanceService: Boolean = true,
    val isRecommendedEmergency: Boolean = false,
    val latitude: Double = 13.0827,
    val longitude: Double = 80.2707,
    val ownershipCategory: String = "", // "Government" or "Private"
    val isLiveOsmResult: Boolean = false,
    val hasIllustrativeBedTelemetry: Boolean = true
) {
    val isPublicGovernment: Boolean
        get() = ownershipCategory.equals("Government", ignoreCase = true) ||
            ownershipCategory.contains("Public", ignoreCase = true) ||
            type.contains("Government", ignoreCase = true) ||
            type.contains("Govt", ignoreCase = true) ||
            type.contains("Public", ignoreCase = true) ||
            name.contains("Government", ignoreCase = true) ||
            name.contains("Govt", ignoreCase = true) ||
            name.contains("UPHC", ignoreCase = true) ||
            name.contains("Primary Health Centre", ignoreCase = true) ||
            name.contains("Primary Health Center", ignoreCase = true) ||
            name.contains("General Hospital", ignoreCase = true) ||
            name.contains("ESIC", ignoreCase = true)
}

data class Doctor(
    val id: String,
    val name: String,
    val specialty: String,
    val facilityName: String,
    val qualification: String = "MBBS, MD",
    val experienceYears: Int = 14,
    val pastTreatedCondition: String,
    val lastTreatedDate: String,
    val phone: String = "+91 44 2249 2288",
    val availableDays: String = "Mon - Fri, 10:00 AM - 02:00 PM",
    val consultationFee: String = "₹600",
    val doctorNotes: String = ""
)

data class LabTest(
    val id: String,
    val name: String,
    val category: String,
    val testDescription: String,
    val fastingRequired: String,
    val reportTurnaround: String,
    val price: String,
    val homeSampleAvailable: Boolean = true,
    val isRecommendedForPatient: Boolean = false,
    val recommendedReason: String = ""
)

data class Pharmacy(
    val id: String,
    val name: String,
    val type: String,
    val address: String,
    val distanceKm: Double,
    val phone: String,
    val openHours: String,
    val homeDelivery: Boolean = true,
    val discountOffer: String = "Up to 70% off on generic medicines",
    val latitude: Double = 13.0827,
    val longitude: Double = 80.2707,
    val isLiveOsmResult: Boolean = false,
    val isGovernmentJanAushadhi: Boolean = false
)

fun formatDistanceLabel(distanceKm: Double): String {
    return if (distanceKm < 1.0) {
        val meters = (distanceKm * 1000.0).toInt().coerceAtLeast(10)
        "$meters m"
    } else {
        String.format(java.util.Locale.US, "%.1f km", distanceKm)
    }
}

data class ExtractedDocumentData(
    val documentType: String, // "Medical Prescription", "Laboratory Report", "Discharge Summary", "Medical Certificate", "Diagnostic Report", "Hospital Document", "Other Medical Document", "Non-Medical Image", "Unreadable / Unclear Image"
    val title: String,
    val doctorOrClinic: String,
    val date: String,
    val patientNameDetected: String = "",
    val clinicalSummary: String,
    val findings: List<String>,
    val prescribedMeds: List<ExtractedMedication> = emptyList(),
    val labBiomarkers: List<ExtractedBiomarker> = emptyList(),
    val doctorAdvice: String = "",
    val allergyWarnings: List<String> = emptyList(),
    val isMedicalDocument: Boolean = true,
    val isReadable: Boolean = true,
    val confidenceScore: Float = 0.9f,
    val uncertainFields: List<String> = emptyList(),
    val rawOcrText: String = "",
    val localImageUri: String = ""
)

data class ExtractedMedication(
    val name: String,
    val dosage: String,
    val frequency: String,
    val instructions: String,
    val duration: String = ""
)

data class ExtractedBiomarker(
    val testName: String,
    val value: String,
    val unit: String,
    val referenceRange: String,
    val status: String // "Normal", "Elevated", "Attention"
)

data class ChatMessage(
    val id: String,
    val text: String,
    val isFromUser: Boolean,
    val timestamp: String,
    val language: String = "English",
    val clinicalUrgency: String? = null,
    val providerLabel: String = ""
)

data class EmergencyReservation(
    val id: String,
    val facilityId: String,
    val facilityName: String,
    val bedType: String,
    val etaMinutes: Int,
    val patientName: String,
    val chiefComplaint: String,
    val timestamp: String,
    val status: String = "Bed Held • ER Notified"
)

data class CareSuggestion(
    val department: String,
    val facility: HealthcareFacility,
    val relevantHistory: List<String>,
    val previousTests: List<String>,
    val documentsToCarry: List<String>,
    val priority: String
)

data class MedicationItem(
    val id: String,
    val name: String,
    val dosage: String,
    val frequency: String,
    val timeSlot: String,
    val scheduledTime: String,
    val instruction: String,
    val purpose: String,
    val pillAppearance: String,
    val pillsRemaining: Int,
    val refillDays: Int,
    val isTaken: Boolean = false,
    val takenTimestamp: String? = null,
    val reminderEnabled: Boolean = true
)

data class AppointmentReminder(
    val id: String,
    val title: String,
    val doctorName: String,
    val specialty: String,
    val facilityName: String,
    val departmentLocation: String,
    val date: String,
    val time: String,
    val relativeDays: String,
    val preparationChecklist: List<String>,
    val notes: String,
    val reminderEnabled: Boolean = true,
    val isCompleted: Boolean = false
)

data class AccessibilityPreferences(
    val fontScale: Float = 1.0f,
    val highContrast: Boolean = false,
    val largeTouchTargets: Boolean = true
)

data class UserProfile(
    val id: String,
    val name: String,
    val email: String,
    val phone: String,
    val age: Int,
    val gender: String,
    val bloodGroup: String,
    val heightCm: Int,
    val weightKg: Double,
    val primaryCareFacility: String,
    val primaryPhysician: String,
    val emergencyContactName: String,
    val emergencyContactPhone: String,
    val emergencyContactRelation: String,
    val allergies: List<String>,
    val memberSince: String = "September 2024",
    val isVerified: Boolean = true,
    val dob: String = "14/05/1974",
    val district: String = "Chennai",
    val state: String = "Tamil Nadu",
    val address: String = "Adyar, Chennai, Tamil Nadu",
    val chronicConditions: List<String> = listOf("Type 2 Diabetes Mellitus", "Mild Renal Surveillance"),
    val pastSurgeries: List<String> = emptyList(),
    val currentMedicationNotes: String = "Take diabetic tablets consistently with meals.",
    val emergencyContacts: List<EmergencyContact> = emptyList(),
    val profilePhotoUri: String? = null,
    val isDemoAccount: Boolean = true,
    val abhaVerificationStatus: String = "Not Linked (Requires ABDM Gateway)",
    val preferredLanguage: String = "English"
) {
    val patientId: String get() = id

    val bmi: Double
        get() {
            val heightInMeters = heightCm / 100.0
            return if (heightInMeters > 0) Math.round((weightKg / (heightInMeters * heightInMeters)) * 10.0) / 10.0 else 0.0
        }
    val bmiCategory: String
        get() = when {
            bmi < 18.5 -> "Underweight"
            bmi < 25.0 -> "Normal"
            bmi < 30.0 -> "Overweight"
            else -> "Obese"
        }
}

data class HealthBiomarker(
    val name: String,
    val value: String,
    val unit: String,
    val referenceRange: String,
    val status: String,
    val lastTestedDate: String,
    val trend: String
)

data class ProfileAnalysis(
    val continuityScore: Int,
    val scoreGrade: String,
    val adherenceScore: Int,
    val recordCompletenessScore: Int,
    val preventiveCareScore: Int,
    val keyFindings: List<AnalysisFinding>,
    val careGaps: List<CareGap>,
    val biomarkers: List<HealthBiomarker>,
    val lifestyleRecommendations: List<String>,
    val synthesizedSummary: String
)

data class AnalysisFinding(
    val category: String,
    val severity: String,
    val title: String,
    val description: String,
    val actionItem: String
)

data class CareGap(
    val title: String,
    val dueDate: String,
    val urgency: String,
    val reason: String
)

data class AuthSession(
    val isLoggedIn: Boolean = false,
    val authMethod: String = "None", // "Email", "Phone", "Demo Account"
    val userIdentifier: String = "",
    val patientId: String = "",
    val sessionToken: String = "",
    val expiresAtMs: Long = 0L,
    val rememberMe: Boolean = false,
    val isDemoMode: Boolean = false
)

