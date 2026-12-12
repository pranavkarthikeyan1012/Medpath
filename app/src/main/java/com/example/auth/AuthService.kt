package com.example.auth

import com.example.data.AuthSession
import com.example.data.EmergencyContact
import com.example.data.UserProfile
import com.example.data.db.*
import com.example.identity.PatientIdGenerator
import com.example.security.SecurityUtils
import java.util.UUID

data class RegistrationRequest(
    val fullName: String,
    val email: String,
    val phone: String,
    val password: String,
    val confirmPassword: String,
    val dob: String,
    val gender: String,
    val district: String,
    val state: String = "Tamil Nadu",
    val address: String = "",
    val bloodGroup: String = "Unknown",
    val emergencyContactName: String = "",
    val emergencyContactPhone: String = "",
    val emergencyContactRelation: String = "Spouse",
    val profilePhotoUri: String? = null,
    val acceptedTerms: Boolean
)

data class AuthResult(
    val success: Boolean,
    val session: AuthSession? = null,
    val profile: UserProfile? = null,
    val errorMessage: String? = null,
    val infoMessage: String? = null
)

data class OtpDispatchResult(
    val success: Boolean,
    val normalizedTarget: String,
    val expiresInSeconds: Int,
    val resendCooldownSeconds: Int,
    val isLiveCarrierConfigured: Boolean,
    val devVerificationCode: String?, // Surfaced explicitly only when no live SMS/email gateway exists
    val statusMessage: String
)

interface OtpDispatchGateway {
    val isLiveGatewayConfigured: Boolean
    fun dispatchOtp(target: String, code: String, channel: String): OtpDispatchResult
}

class LocalDevOtpGateway : OtpDispatchGateway {
    override val isLiveGatewayConfigured: Boolean = false

    override fun dispatchOtp(target: String, code: String, channel: String): OtpDispatchResult {
        return OtpDispatchResult(
            success = true,
            normalizedTarget = target,
            expiresInSeconds = 120,
            resendCooldownSeconds = 30,
            isLiveCarrierConfigured = false,
            devVerificationCode = code,
            statusMessage = "External $channel SMS/Email gateway is not configured in this standalone build. Use local verification code [$code] (expires in 2 min)."
        )
    }
}

private data class PendingOtpChallenge(
    val normalizedTarget: String,
    val code: String,
    val issuedAtMs: Long,
    val expiresAtMs: Long,
    val attempts: Int = 0,
    val lockedUntilMs: Long = 0L
)

class AuthService(
    private val userAccountDao: UserAccountDao,
    private val emergencyContactDao: EmergencyContactDao,
    private val consentDao: ConsentDao,
    private val otpGateway: OtpDispatchGateway = LocalDevOtpGateway(),
    private val timeProvider: () -> Long = { System.currentTimeMillis() }
) {
    private val otpChallenges = mutableMapOf<String, PendingOtpChallenge>()
    private val recoveryChallenges = mutableMapOf<String, PendingOtpChallenge>()

    suspend fun ensureDemoAccountSeeded() {
        val existing = userAccountDao.getAccountByPatientId(PatientIdGenerator.DEMO_PATIENT_ID)
        if (existing != null) return

        val now = timeProvider()
        val salt = SecurityUtils.generateSalt()
        val hash = SecurityUtils.hashPassword("password123", salt)
        val demoEntity = UserAccountEntity(
            patientId = PatientIdGenerator.DEMO_PATIENT_ID,
            fullName = "Arun Kumar",
            email = "arun.kumar@sukam.tn.gov.in",
            emailNormalized = "arun.kumar@sukam.tn.gov.in",
            phone = "+91 98765 43210",
            phoneNormalized = "+91 9876543210",
            passwordHash = hash,
            passwordSalt = salt,
            dob = "14/05/1974",
            age = 52,
            gender = "Male",
            district = "Chennai",
            state = "Tamil Nadu",
            address = "42 Gandhi Nagar, Adyar, Chennai, Tamil Nadu",
            bloodGroup = "B+ Positive",
            heightCm = 174,
            weightKg = 78.5,
            chronicConditionsJson = encodeStringList(listOf("Type 2 Diabetes Mellitus", "Mild Renal Surveillance")),
            pastSurgeriesJson = encodeStringList(emptyList()),
            currentMedicationNotes = "Metformin 500mg BD, Glimepiride 1mg OD, Atorvastatin 10mg HS",
            allergiesJson = encodeStringList(listOf("Penicillin (Mild rash)", "Sulfa drugs")),
            primaryCareFacility = "Rajiv Gandhi Govt General Hospital, Chennai",
            primaryPhysician = "Dr. S. Kavitha, MD (Nephrology)",
            profilePhotoUri = null,
            isDemoAccount = true,
            isVerified = true,
            abhaVerificationStatus = "Not Linked (Demo Profile)",
            preferredLanguage = "English",
            memberSince = "March 2024",
            createdAtMs = now,
            updatedAtMs = now
        )
        userAccountDao.upsertAccount(demoEntity)
        if (emergencyContactDao.getContactsForPatient(demoEntity.patientId).isEmpty()) {
            emergencyContactDao.upsertContact(
                EmergencyContactEntity(
                    id = "ec_demo_1",
                    patientId = demoEntity.patientId,
                    name = "Priya Kumar",
                    relationship = "Spouse",
                    phone = "+91 98765 12345",
                    isPrimary = true
                )
            )
        }
    }

    suspend fun registerUser(request: RegistrationRequest): AuthResult {
        if (request.fullName.trim().length < 2) {
            return AuthResult(false, errorMessage = "Please enter your full name (minimum 2 characters).")
        }
        val normalizedEmail = request.email.trim().lowercase()
        if (!SecurityUtils.isValidEmail(normalizedEmail)) {
            return AuthResult(false, errorMessage = "Please enter a valid email address.")
        }
        if (!SecurityUtils.isValidIndianMobile(request.phone)) {
            return AuthResult(false, errorMessage = "Please enter a valid 10-digit Indian mobile number.")
        }
        val normalizedPhone = SecurityUtils.normalizePhone(request.phone)

        val strength = SecurityUtils.validatePasswordStrength(request.password)
        if (!strength.isValid) {
            return AuthResult(false, errorMessage = strength.guidance)
        }
        if (request.password != request.confirmPassword) {
            return AuthResult(false, errorMessage = "Passwords do not match.")
        }
        val calculatedAge = SecurityUtils.calculateAgeFromDob(request.dob)
            ?: return AuthResult(false, errorMessage = "Enter a valid Date of Birth in DD/MM/YYYY format.")
        if (request.district.isBlank()) {
            return AuthResult(false, errorMessage = "Please select your Tamil Nadu district.")
        }
        if (!request.acceptedTerms) {
            return AuthResult(false, errorMessage = "Please review and accept the SUKAM Privacy & Terms Notice.")
        }

        // Duplicate prevention
        if (userAccountDao.getAccountByEmail(normalizedEmail) != null) {
            return AuthResult(false, errorMessage = "An account with this email is already registered.")
        }
        if (userAccountDao.getAccountByPhone(normalizedPhone) != null) {
            return AuthResult(false, errorMessage = "An account with this mobile number is already registered.")
        }

        val now = timeProvider()
        val existingIds = userAccountDao.getAllPatientIds()
        val patientId = PatientIdGenerator.generateNextId(existingIds, request.state)
        val salt = SecurityUtils.generateSalt()
        val passwordHash = SecurityUtils.hashPassword(request.password, salt)

        val entity = UserAccountEntity(
            patientId = patientId,
            fullName = request.fullName.trim(),
            email = request.email.trim(),
            emailNormalized = normalizedEmail,
            phone = normalizedPhone,
            phoneNormalized = normalizedPhone,
            passwordHash = passwordHash,
            passwordSalt = salt,
            dob = request.dob.trim(),
            age = calculatedAge,
            gender = request.gender.ifBlank { "Prefer not to say" },
            district = request.district.trim(),
            state = request.state.ifBlank { "Tamil Nadu" },
            address = request.address.trim().ifBlank { "${request.district.trim()}, ${request.state.ifBlank { "Tamil Nadu" }}" },
            bloodGroup = request.bloodGroup.ifBlank { "Unknown" },
            heightCm = 170,
            weightKg = 68.0,
            chronicConditionsJson = encodeStringList(emptyList()),
            pastSurgeriesJson = encodeStringList(emptyList()),
            currentMedicationNotes = "",
            allergiesJson = encodeStringList(emptyList()),
            primaryCareFacility = "${request.district} Government Medical College Hospital",
            primaryPhysician = "Unassigned",
            profilePhotoUri = request.profilePhotoUri,
            isDemoAccount = false,
            isVerified = true,
            abhaVerificationStatus = "Not Linked (Requires ABDM Gateway)",
            preferredLanguage = "English",
            memberSince = "November 2026",
            createdAtMs = now,
            updatedAtMs = now
        )
        userAccountDao.upsertAccount(entity)

        val contacts = if (request.emergencyContactName.isNotBlank() && request.emergencyContactPhone.isNotBlank()) {
            val contact = EmergencyContactEntity(
                id = "ec_${UUID.randomUUID().toString().take(8)}",
                patientId = patientId,
                name = request.emergencyContactName.trim(),
                relationship = request.emergencyContactRelation.ifBlank { "Spouse" },
                phone = SecurityUtils.normalizePhone(request.emergencyContactPhone),
                isPrimary = true
            )
            emergencyContactDao.upsertContact(contact)
            listOf(contact.toDomain())
        } else emptyList()

        consentDao.insertAuditLog(
            AuditLogEntity(
                id = "aud_${UUID.randomUUID().toString().take(8)}",
                patientId = patientId,
                actor = request.fullName.trim(),
                action = "ACCOUNT_REGISTERED",
                resourceType = "PatientProfile",
                details = "Registered SUKAM Patient ID $patientId (${request.district}, ${request.state})",
                timestampMs = now
            )
        )

        val session = createSession(
            patientId = patientId,
            authMethod = "Email",
            identifier = request.email.trim(),
            rememberMe = true,
            isDemo = false,
            now = now
        )

        return AuthResult(
            success = true,
            session = session,
            profile = entity.toUserProfile(contacts),
            infoMessage = "SUKAM Patient ID $patientId created successfully."
        )
    }

    suspend fun loginWithEmail(email: String, password: String, rememberMe: Boolean): AuthResult {
        ensureDemoAccountSeeded()
        val normalizedEmail = email.trim().lowercase()
        if (!SecurityUtils.isValidEmail(normalizedEmail)) {
            return AuthResult(false, errorMessage = "Enter a valid email address.")
        }
        val account = userAccountDao.getAccountByEmail(normalizedEmail)
            ?: return AuthResult(false, errorMessage = "No SUKAM account found for $normalizedEmail. Please register first.")

        if (!SecurityUtils.verifyPassword(password, account.passwordSalt, account.passwordHash)) {
            return AuthResult(false, errorMessage = "Incorrect password. Please check your credentials or use Forgot Password.")
        }

        val now = timeProvider()
        val contacts = emergencyContactDao.getContactsForPatient(account.patientId).map { it.toDomain() }
        consentDao.insertAuditLog(
            AuditLogEntity(
                id = "aud_${UUID.randomUUID().toString().take(8)}",
                patientId = account.patientId,
                actor = account.fullName,
                action = "LOGIN",
                resourceType = "Session",
                details = "Signed in via Email & Password",
                timestampMs = now
            )
        )
        return AuthResult(
            success = true,
            session = createSession(account.patientId, "Email", account.email, rememberMe, account.isDemoAccount, now),
            profile = account.toUserProfile(contacts)
        )
    }

    fun requestPhoneOtp(rawPhone: String): OtpDispatchResult {
        if (!SecurityUtils.isValidIndianMobile(rawPhone)) {
            return OtpDispatchResult(
                success = false,
                normalizedTarget = rawPhone,
                expiresInSeconds = 0,
                resendCooldownSeconds = 0,
                isLiveCarrierConfigured = otpGateway.isLiveGatewayConfigured,
                devVerificationCode = null,
                statusMessage = "Enter a valid 10-digit Indian mobile number."
            )
        }
        val normalized = SecurityUtils.normalizePhone(rawPhone)
        val now = timeProvider()
        val existing = otpChallenges[normalized]
        if (existing != null && now - existing.issuedAtMs < 30_000L) {
            val remaining = ((30_000L - (now - existing.issuedAtMs)) / 1000L).coerceAtLeast(1)
            return OtpDispatchResult(
                success = false,
                normalizedTarget = normalized,
                expiresInSeconds = ((existing.expiresAtMs - now) / 1000L).toInt().coerceAtLeast(0),
                resendCooldownSeconds = remaining.toInt(),
                isLiveCarrierConfigured = otpGateway.isLiveGatewayConfigured,
                devVerificationCode = null,
                statusMessage = "Please wait ${remaining}s before requesting another OTP."
            )
        }

        val code = SecurityUtils.generateNumericOtp(6)
        otpChallenges[normalized] = PendingOtpChallenge(
            normalizedTarget = normalized,
            code = code,
            issuedAtMs = now,
            expiresAtMs = now + 120_000L
        )
        return otpGateway.dispatchOtp(normalized, code, "SMS")
    }

    suspend fun verifyPhoneOtp(rawPhone: String, enteredOtp: String, rememberMe: Boolean): AuthResult {
        ensureDemoAccountSeeded()
        val normalized = SecurityUtils.normalizePhone(rawPhone)
        val challenge = otpChallenges[normalized]
            ?: return AuthResult(false, errorMessage = "Request an OTP first.")

        val now = timeProvider()
        if (challenge.lockedUntilMs > now) {
            val waitSec = ((challenge.lockedUntilMs - now) / 1000L).coerceAtLeast(1)
            return AuthResult(false, errorMessage = "Too many failed attempts. Try again in ${waitSec}s.")
        }
        if (now > challenge.expiresAtMs) {
            otpChallenges.remove(normalized)
            return AuthResult(false, errorMessage = "OTP expired. Please request a new code.")
        }
        if (enteredOtp.trim() != challenge.code) {
            val nextAttempts = challenge.attempts + 1
            val lockUntil = if (nextAttempts >= 5) now + 60_000L else 0L
            otpChallenges[normalized] = challenge.copy(attempts = nextAttempts, lockedUntilMs = lockUntil)
            val remaining = (5 - nextAttempts).coerceAtLeast(0)
            return AuthResult(
                false,
                errorMessage = if (lockUntil > 0L) "Too many failed OTP attempts. Locked for 60s." else "Invalid OTP code ($remaining attempts remaining)."
            )
        }

        otpChallenges.remove(normalized)
        val account = userAccountDao.getAccountByPhone(normalized)
            ?: return AuthResult(false, errorMessage = "Mobile verified, but no account is registered for $normalized. Complete registration to get your SUKAM Patient ID.")

        val contacts = emergencyContactDao.getContactsForPatient(account.patientId).map { it.toDomain() }
        consentDao.insertAuditLog(
            AuditLogEntity(
                id = "aud_${UUID.randomUUID().toString().take(8)}",
                patientId = account.patientId,
                actor = account.fullName,
                action = "LOGIN",
                resourceType = "Session",
                details = "Signed in via Phone OTP",
                timestampMs = now
            )
        )
        return AuthResult(
            success = true,
            session = createSession(account.patientId, "Phone", normalized, rememberMe, account.isDemoAccount, now),
            profile = account.toUserProfile(contacts)
        )
    }

    fun requestPasswordRecovery(emailOrPhone: String): OtpDispatchResult {
        val key = emailOrPhone.trim().lowercase()
        if (key.isBlank()) {
            return OtpDispatchResult(false, key, 0, 0, false, null, "Enter your registered email or mobile.")
        }
        val code = SecurityUtils.generateNumericOtp(6)
        val now = timeProvider()
        recoveryChallenges[key] = PendingOtpChallenge(key, code, now, now + 180_000L)
        return otpGateway.dispatchOtp(emailOrPhone.trim(), code, "Recovery")
    }

    suspend fun completePasswordRecovery(
        emailOrPhone: String,
        verificationCode: String,
        newPassword: String
    ): AuthResult {
        ensureDemoAccountSeeded()
        val key = emailOrPhone.trim().lowercase()
        val challenge = recoveryChallenges[key]
            ?: return AuthResult(false, errorMessage = "Request a recovery verification code first.")
        val now = timeProvider()
        if (now > challenge.expiresAtMs) {
            recoveryChallenges.remove(key)
            return AuthResult(false, errorMessage = "Recovery code expired. Request a new one.")
        }
        if (verificationCode.trim() != challenge.code) {
            return AuthResult(false, errorMessage = "Invalid recovery verification code.")
        }
        val strength = SecurityUtils.validatePasswordStrength(newPassword)
        if (!strength.isValid) {
            return AuthResult(false, errorMessage = strength.guidance)
        }

        val account = userAccountDao.getAccountByEmail(key)
            ?: userAccountDao.getAccountByPhone(SecurityUtils.normalizePhone(emailOrPhone))
            ?: return AuthResult(false, errorMessage = "No registered SUKAM account matches $emailOrPhone.")

        val newSalt = SecurityUtils.generateSalt()
        val newHash = SecurityUtils.hashPassword(newPassword, newSalt)
        userAccountDao.updatePassword(account.patientId, newHash, newSalt, now)
        recoveryChallenges.remove(key)

        consentDao.insertAuditLog(
            AuditLogEntity(
                id = "aud_${UUID.randomUUID().toString().take(8)}",
                patientId = account.patientId,
                actor = account.fullName,
                action = "PASSWORD_RESET",
                resourceType = "Credentials",
                details = "Password updated via recovery verification",
                timestampMs = now
            )
        )
        return AuthResult(true, infoMessage = "Password reset successful. Sign in with your new password.")
    }

    suspend fun loginDemoAccount(): AuthResult {
        ensureDemoAccountSeeded()
        val account = userAccountDao.getAccountByPatientId(PatientIdGenerator.DEMO_PATIENT_ID)!!
        val contacts = emergencyContactDao.getContactsForPatient(account.patientId).map { it.toDomain() }
        val now = timeProvider()
        consentDao.insertAuditLog(
            AuditLogEntity(
                id = "aud_${UUID.randomUUID().toString().take(8)}",
                patientId = account.patientId,
                actor = account.fullName,
                action = "DEMO_SESSION_STARTED",
                resourceType = "Session",
                details = "Opened SUKAM sample patient demo (${account.patientId})",
                timestampMs = now
            )
        )
        return AuthResult(
            success = true,
            session = createSession(account.patientId, "Demo Account", account.email, rememberMe = false, isDemo = true, now = now),
            profile = account.toUserProfile(contacts)
        )
    }

    private fun createSession(
        patientId: String,
        authMethod: String,
        identifier: String,
        rememberMe: Boolean,
        isDemo: Boolean,
        now: Long
    ): AuthSession {
        val ttlMs = if (rememberMe) 7L * 24 * 60 * 60 * 1000 else 12L * 60 * 60 * 1000
        return AuthSession(
            isLoggedIn = true,
            authMethod = authMethod,
            userIdentifier = identifier,
            patientId = patientId,
            sessionToken = SecurityUtils.generateSessionToken(),
            expiresAtMs = now + ttlMs,
            rememberMe = rememberMe,
            isDemoMode = isDemo
        )
    }
}
