package com.example.identity

/**
 * Architectural boundary for optional Aadhaar / ABHA (Ayushman Bharat Digital Mission)
 * identity verification.
 *
 * COMPLIANCE & SECURITY NOTICE:
 * - SUKAM MUST NOT collect, transmit, or locally store raw 12-digit Aadhaar numbers without
 *   official UIDAI AUA/KUA or NHA ABDM authorization and a compliant backend gateway.
 * - Aadhaar verification is strictly optional and separate from ordinary email/phone authentication.
 */
enum class IdentityVerificationStatus {
    NOT_LINKED,
    AUTHORIZATION_REQUIRED,
    CONSENT_PENDING,
    VERIFIED_ABHA,
    FAILED
}

data class AbhaVerificationCapability(
    val isLiveGatewayConfigured: Boolean,
    val status: IdentityVerificationStatus,
    val summaryTitle: String,
    val requirementNotice: String,
    val missingDependencies: List<String>
)

data class AbhaVerificationResult(
    val success: Boolean,
    val status: IdentityVerificationStatus,
    val abhaAddress: String? = null,
    val message: String
)

interface NationalIdentityVerificationProvider {
    fun getCapability(): AbhaVerificationCapability

    suspend fun initiateAbhaVerification(
        patientId: String,
        abhaAddressOrToken: String?,
        explicitUserConsent: Boolean
    ): AbhaVerificationResult
}

/**
 * Default non-privileged implementation.
 * Reports exact missing institutional/government dependencies without fabricating live verification
 * or collecting raw Aadhaar numbers.
 */
class AbdmVerificationStub : NationalIdentityVerificationProvider {
    override fun getCapability(): AbhaVerificationCapability {
        return AbhaVerificationCapability(
            isLiveGatewayConfigured = false,
            status = IdentityVerificationStatus.AUTHORIZATION_REQUIRED,
            summaryTitle = "Optional ABHA / Aadhaar Verification (Integration Interface Ready)",
            requirementNotice = "Live Aadhaar or ABHA OTP verification requires authorized UIDAI / ABDM (NHA) credentials and a secure server-side gateway. Raw Aadhaar numbers are never collected or stored on-device.",
            missingDependencies = listOf(
                "ABDM Health ID / M1 Sandbox or Production Client Credentials (NHA India)",
                "Authorized Backend Token & Consent Gateway (no client-side secret exposure)",
                "UIDAI e-KYC / ABHA OTP Consent Callback Endpoint"
            )
        )
    }

    override suspend fun initiateAbhaVerification(
        patientId: String,
        abhaAddressOrToken: String?,
        explicitUserConsent: Boolean
    ): AbhaVerificationResult {
        if (!explicitUserConsent) {
            return AbhaVerificationResult(
                success = false,
                status = IdentityVerificationStatus.CONSENT_PENDING,
                message = "Explicit patient consent is required before initiating ABHA identity linking."
            )
        }
        return AbhaVerificationResult(
            success = false,
            status = IdentityVerificationStatus.AUTHORIZATION_REQUIRED,
            message = "ABDM/UIDAI authorization is not provisioned in this build. Your SUKAM Patient ID ($patientId) remains active for local and facility care without Aadhaar."
        )
    }
}
