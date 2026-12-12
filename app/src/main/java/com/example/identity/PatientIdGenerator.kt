package com.example.identity

/**
 * Generates and validates unique SUKAM Patient IDs (e.g., SUK-TN-000001)
 * and enforces strict patient-record ownership checks.
 */
object PatientIdGenerator {
    const val DEMO_PATIENT_ID = "SUK-TN-000001"
    private val ID_REGEX = Regex("^SUK-[A-Z]{2}-\\d{6}$")

    fun stateCodeFor(state: String): String {
        return when (state.trim().lowercase()) {
            "tamil nadu", "" -> "TN"
            "puducherry" -> "PY"
            "kerala" -> "KL"
            "karnataka" -> "KA"
            "andhra pradesh" -> "AP"
            "telangana" -> "TS"
            "maharashtra" -> "MH"
            "delhi" -> "DL"
            else -> "IN"
        }
    }

    fun isValidPatientId(patientId: String): Boolean = ID_REGEX.matches(patientId.trim())

    fun generateNextId(existingIds: Collection<String>, state: String = "Tamil Nadu"): String {
        val code = stateCodeFor(state)
        val existingNumbers = existingIds
            .mapNotNull { id ->
                val parts = id.split("-")
                parts.lastOrNull()?.toIntOrNull()
            }
            .toSet()

        // Reserve 1 for Arun Kumar Demo Patient ID (SUK-TN-000001)
        var candidate = (existingNumbers.maxOrNull() ?: 1) + 1
        if (candidate < 2) candidate = 2
        while (candidate in existingNumbers) {
            candidate++
        }
        return "SUK-$code-%06d".format(candidate)
    }

    /**
     * Prevents accessing another patient's medical records merely by knowing their Patient ID.
     * Access is permitted only when the caller owns the record OR holds an explicit active consent.
     */
    fun canAccessPatientRecords(
        authenticatedPatientId: String?,
        targetPatientId: String,
        hasActiveVerifiedConsent: Boolean = false
    ): Boolean {
        if (authenticatedPatientId.isNullOrBlank() || targetPatientId.isBlank()) return false
        if (authenticatedPatientId == targetPatientId) return true
        return hasActiveVerifiedConsent
    }
}
