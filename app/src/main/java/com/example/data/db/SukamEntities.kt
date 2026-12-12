package com.example.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.*
import org.json.JSONArray

internal fun encodeStringList(list: List<String>): String = JSONArray(list).toString()

internal fun decodeStringList(json: String): List<String> {
    if (json.isBlank()) return emptyList()
    return try {
        val arr = JSONArray(json)
        List(arr.length()) { idx -> arr.optString(idx) }.filter { it.isNotBlank() }
    } catch (_: Exception) {
        emptyList()
    }
}

@Entity(
    tableName = "user_accounts",
    indices = [
        Index(value = ["emailNormalized"], unique = true),
        Index(value = ["phoneNormalized"], unique = true)
    ]
)
data class UserAccountEntity(
    @PrimaryKey
    val patientId: String,
    val fullName: String,
    val email: String,
    val emailNormalized: String,
    val phone: String,
    val phoneNormalized: String,
    val passwordHash: String,
    val passwordSalt: String,
    val dob: String,
    val age: Int,
    val gender: String,
    val district: String,
    val state: String,
    val address: String,
    val bloodGroup: String,
    val heightCm: Int,
    val weightKg: Double,
    val chronicConditionsJson: String,
    val pastSurgeriesJson: String,
    val currentMedicationNotes: String,
    val allergiesJson: String,
    val primaryCareFacility: String,
    val primaryPhysician: String,
    val profilePhotoUri: String?,
    val isDemoAccount: Boolean,
    val isVerified: Boolean,
    val abhaVerificationStatus: String,
    val preferredLanguage: String,
    val memberSince: String,
    val createdAtMs: Long,
    val updatedAtMs: Long
) {
    fun toUserProfile(contacts: List<EmergencyContact>): UserProfile {
        val primaryContact = contacts.firstOrNull { it.isPrimary } ?: contacts.firstOrNull()
        return UserProfile(
            id = patientId,
            name = fullName,
            email = email,
            phone = phone,
            age = age,
            gender = gender,
            bloodGroup = bloodGroup,
            heightCm = heightCm,
            weightKg = weightKg,
            primaryCareFacility = primaryCareFacility,
            primaryPhysician = primaryPhysician,
            emergencyContactName = primaryContact?.name ?: "",
            emergencyContactPhone = primaryContact?.phone ?: "",
            emergencyContactRelation = primaryContact?.relationship ?: "",
            allergies = decodeStringList(allergiesJson),
            memberSince = memberSince,
            isVerified = isVerified,
            dob = dob,
            district = district,
            state = state,
            address = address,
            chronicConditions = decodeStringList(chronicConditionsJson),
            pastSurgeries = decodeStringList(pastSurgeriesJson),
            currentMedicationNotes = currentMedicationNotes,
            emergencyContacts = contacts,
            profilePhotoUri = profilePhotoUri,
            isDemoAccount = isDemoAccount,
            abhaVerificationStatus = abhaVerificationStatus,
            preferredLanguage = preferredLanguage
        )
    }
}

@Entity(
    tableName = "emergency_contacts",
    indices = [Index(value = ["patientId"])]
)
data class EmergencyContactEntity(
    @PrimaryKey
    val id: String,
    val patientId: String,
    val name: String,
    val relationship: String,
    val phone: String,
    val isPrimary: Boolean
) {
    fun toDomain() = EmergencyContact(id, name, relationship, phone, isPrimary)

    companion object {
        fun fromDomain(patientId: String, contact: EmergencyContact) = EmergencyContactEntity(
            id = contact.id,
            patientId = patientId,
            name = contact.name,
            relationship = contact.relationship,
            phone = contact.phone,
            isPrimary = contact.isPrimary
        )
    }
}

@Entity(
    tableName = "medical_events",
    indices = [Index(value = ["patientId"])]
)
data class MedicalEventEntity(
    @PrimaryKey
    val id: String,
    val patientId: String,
    val date: String,
    val type: String,
    val title: String,
    val finding: String,
    val source: String,
    val relatedCondition: String,
    val documentUrl: String,
    val localImageUri: String,
    val ocrCategory: String,
    val needsReview: Boolean,
    val confidence: String,
    val severity: String,
    val doctorName: String,
    val notes: String,
    val isDemoData: Boolean,
    val createdAtMs: Long
) {
    fun toDomain() = MedicalEvent(
        id = id,
        date = date,
        type = type,
        title = title,
        finding = finding,
        source = source,
        relatedCondition = relatedCondition,
        documentUrl = documentUrl,
        localImageUri = localImageUri,
        ocrCategory = ocrCategory,
        needsReview = needsReview,
        confidence = confidence,
        severity = severity,
        doctorName = doctorName,
        notes = notes,
        isDemoData = isDemoData
    )

    companion object {
        fun fromDomain(patientId: String, event: MedicalEvent, createdAtMs: Long = System.currentTimeMillis()) =
            MedicalEventEntity(
                id = event.id,
                patientId = patientId,
                date = event.date,
                type = event.type,
                title = event.title,
                finding = event.finding,
                source = event.source,
                relatedCondition = event.relatedCondition,
                documentUrl = event.documentUrl,
                localImageUri = event.localImageUri,
                ocrCategory = event.ocrCategory,
                needsReview = event.needsReview,
                confidence = event.confidence,
                severity = event.severity,
                doctorName = event.doctorName,
                notes = event.notes,
                isDemoData = event.isDemoData,
                createdAtMs = createdAtMs
            )
    }
}

@Entity(
    tableName = "consent_records",
    indices = [Index(value = ["patientId"])]
)
data class ConsentRecordEntity(
    @PrimaryKey
    val id: String,
    val patientId: String,
    val recipientName: String,
    val recipientType: String,
    val recipientIdentifier: String,
    val scopesCsv: String,
    val purpose: String,
    val accessType: String,
    val status: String,
    val requestedAtMs: Long,
    val grantedAtMs: Long?,
    val expiresAtMs: Long,
    val revokedAtMs: Long?
) {
    fun toDomain(): ConsentRecord = ConsentRecord(
        id = id,
        patientId = patientId,
        recipientName = recipientName,
        recipientType = recipientType,
        recipientIdentifier = recipientIdentifier,
        scopes = scopesCsv.split(",").mapNotNull { name ->
            ConsentScope.entries.firstOrNull { it.name == name.trim() }
        },
        purpose = purpose,
        accessType = ConsentAccessType.entries.firstOrNull { it.name == accessType } ?: ConsentAccessType.ONE_TIME,
        status = ConsentStatus.entries.firstOrNull { it.name == status } ?: ConsentStatus.PENDING,
        requestedAtMs = requestedAtMs,
        grantedAtMs = grantedAtMs,
        expiresAtMs = expiresAtMs,
        revokedAtMs = revokedAtMs
    )

    companion object {
        fun fromDomain(record: ConsentRecord) = ConsentRecordEntity(
            id = record.id,
            patientId = record.patientId,
            recipientName = record.recipientName,
            recipientType = record.recipientType,
            recipientIdentifier = record.recipientIdentifier,
            scopesCsv = record.scopes.joinToString(",") { it.name },
            purpose = record.purpose,
            accessType = record.accessType.name,
            status = record.status.name,
            requestedAtMs = record.requestedAtMs,
            grantedAtMs = record.grantedAtMs,
            expiresAtMs = record.expiresAtMs,
            revokedAtMs = record.revokedAtMs
        )
    }
}

@Entity(
    tableName = "audit_logs",
    indices = [Index(value = ["patientId"])]
)
data class AuditLogEntity(
    @PrimaryKey
    val id: String,
    val patientId: String,
    val actor: String,
    val action: String,
    val resourceType: String,
    val details: String,
    val timestampMs: Long
) {
    fun toDomain() = AuditLogEntry(id, patientId, actor, action, resourceType, details, timestampMs)

    companion object {
        fun fromDomain(entry: AuditLogEntry) = AuditLogEntity(
            id = entry.id,
            patientId = entry.patientId,
            actor = entry.actor,
            action = entry.action,
            resourceType = entry.resourceType,
            details = entry.details,
            timestampMs = entry.timestampMs
        )
    }
}

@Entity(
    tableName = "dietary_plans",
    indices = [Index(value = ["patientId"])]
)
data class DietaryPlanEntity(
    @PrimaryKey
    val id: String,
    val patientId: String,
    val title: String,
    val prescribingDoctorName: String,
    val doctorCredentials: String,
    val facilityName: String,
    val prescribedDate: String,
    val validFromMs: Long,
    val validUntilMs: Long,
    val status: String,
    val clinicalFocus: String,
    val nutritionalRestrictionsJson: String,
    val recommendedFoodsJson: String,
    val foodsToAvoidJson: String,
    val hydrationTarget: String,
    val doctorInstructions: String,
    val isDemoData: Boolean
) {
    fun toDomain(meals: List<DietaryMeal>) = DietaryPlan(
        id = id,
        patientId = patientId,
        title = title,
        prescribingDoctorName = prescribingDoctorName,
        doctorCredentials = doctorCredentials,
        facilityName = facilityName,
        prescribedDate = prescribedDate,
        validFromMs = validFromMs,
        validUntilMs = validUntilMs,
        status = DietaryPlanStatus.entries.firstOrNull { it.name == status } ?: DietaryPlanStatus.ACTIVE,
        clinicalFocus = clinicalFocus,
        nutritionalRestrictions = decodeStringList(nutritionalRestrictionsJson),
        recommendedFoods = decodeStringList(recommendedFoodsJson),
        foodsToAvoid = decodeStringList(foodsToAvoidJson),
        hydrationTarget = hydrationTarget,
        doctorInstructions = doctorInstructions,
        isDemoData = isDemoData,
        meals = meals
    )

    companion object {
        fun fromDomain(plan: DietaryPlan) = DietaryPlanEntity(
            id = plan.id,
            patientId = plan.patientId,
            title = plan.title,
            prescribingDoctorName = plan.prescribingDoctorName,
            doctorCredentials = plan.doctorCredentials,
            facilityName = plan.facilityName,
            prescribedDate = plan.prescribedDate,
            validFromMs = plan.validFromMs,
            validUntilMs = plan.validUntilMs,
            status = plan.status.name,
            clinicalFocus = plan.clinicalFocus,
            nutritionalRestrictionsJson = encodeStringList(plan.nutritionalRestrictions),
            recommendedFoodsJson = encodeStringList(plan.recommendedFoods),
            foodsToAvoidJson = encodeStringList(plan.foodsToAvoid),
            hydrationTarget = plan.hydrationTarget,
            doctorInstructions = plan.doctorInstructions,
            isDemoData = plan.isDemoData
        )
    }
}

@Entity(
    tableName = "dietary_meals",
    indices = [Index(value = ["planId"])]
)
data class DietaryMealEntity(
    @PrimaryKey
    val id: String,
    val planId: String,
    val category: String,
    val foodItem: String,
    val portionSize: String,
    val timing: String,
    val preparationNotes: String,
    val reminderEnabled: Boolean
) {
    fun toDomain() = DietaryMeal(
        id = id,
        planId = planId,
        category = MealCategory.entries.firstOrNull { it.name == category } ?: MealCategory.OTHER,
        foodItem = foodItem,
        portionSize = portionSize,
        timing = timing,
        preparationNotes = preparationNotes,
        reminderEnabled = reminderEnabled
    )

    companion object {
        fun fromDomain(meal: DietaryMeal) = DietaryMealEntity(
            id = meal.id,
            planId = meal.planId,
            category = meal.category.name,
            foodItem = meal.foodItem,
            portionSize = meal.portionSize,
            timing = meal.timing,
            preparationNotes = meal.preparationNotes,
            reminderEnabled = meal.reminderEnabled
        )
    }
}
