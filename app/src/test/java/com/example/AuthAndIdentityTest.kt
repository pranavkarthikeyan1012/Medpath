package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.auth.AuthService
import com.example.auth.RegistrationRequest
import com.example.data.ConsentAccessType
import com.example.data.ConsentRepository
import com.example.data.ConsentScope
import com.example.data.db.MedPathDatabase
import com.example.identity.PatientIdGenerator
import com.example.security.SecurityUtils
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuthAndIdentityTest {

    private lateinit var db: MedPathDatabase
    private var fakeNowMs: Long = 1_750_000_000_000L
    private lateinit var authService: AuthService
    private lateinit var consentRepository: ConsentRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, MedPathDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        authService = AuthService(
            userAccountDao = db.userAccountDao(),
            emergencyContactDao = db.emergencyContactDao(),
            consentDao = db.consentDao(),
            timeProvider = { fakeNowMs }
        )
        consentRepository = ConsentRepository(db.consentDao(), timeProvider = { fakeNowMs })
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `patient id format uniqueness and ownership guard`() {
        val existing = listOf(PatientIdGenerator.DEMO_PATIENT_ID, "SUK-TN-000002")
        val nextId = PatientIdGenerator.generateNextId(existing, "Tamil Nadu")
        assertEquals("SUK-TN-000003", nextId)
        assertTrue(PatientIdGenerator.isValidPatientId(nextId))
        assertFalse(PatientIdGenerator.isValidPatientId("MEDPATH-123"))

        // Knowing another user's ID must not grant access without verified consent
        assertTrue(PatientIdGenerator.canAccessPatientRecords(nextId, nextId, hasActiveVerifiedConsent = false))
        assertFalse(PatientIdGenerator.canAccessPatientRecords(nextId, "SUK-TN-000001", hasActiveVerifiedConsent = false))
        assertTrue(PatientIdGenerator.canAccessPatientRecords(nextId, "SUK-TN-000001", hasActiveVerifiedConsent = true))
    }

    @Test
    fun `pbkdf2 password hashing and verification`() {
        val salt = SecurityUtils.generateSalt()
        val hash = SecurityUtils.hashPassword("SukamCare#2026", salt)
        assertTrue(SecurityUtils.verifyPassword("SukamCare#2026", salt, hash))
        assertFalse(SecurityUtils.verifyPassword("WrongPassword1!", salt, hash))
    }

    @Test
    fun `registration creates unique id prevents duplicates and supports email login`() = runTest {
        val req = RegistrationRequest(
            fullName = "Meena Sundaram",
            email = "meena.s@example.in",
            phone = "9840011223",
            password = "SukamPassword1",
            confirmPassword = "SukamPassword1",
            dob = "20/08/1988",
            gender = "Female",
            district = "Madurai",
            state = "Tamil Nadu",
            bloodGroup = "O+ Positive",
            acceptedTerms = true
        )

        val regRes = authService.registerUser(req)
        assertTrue(regRes.success)
        val createdProfile = regRes.profile!!
        assertEquals("SUK-TN-000002", createdProfile.id)
        assertFalse(createdProfile.isDemoAccount)
        assertEquals("Madurai", createdProfile.district)

        // Duplicate email must fail
        val dupEmailRes = authService.registerUser(req.copy(phone = "9840099887"))
        assertFalse(dupEmailRes.success)
        assertTrue(dupEmailRes.errorMessage!!.contains("email", ignoreCase = true))

        // Duplicate phone must fail
        val dupPhoneRes = authService.registerUser(req.copy(email = "other@example.in"))
        assertFalse(dupPhoneRes.success)
        assertTrue(dupPhoneRes.errorMessage!!.contains("mobile", ignoreCase = true))

        // Email sign in works
        val loginRes = authService.loginWithEmail("MEENA.S@example.in", "SukamPassword1", rememberMe = true)
        assertTrue(loginRes.success)
        assertEquals(createdProfile.id, loginRes.profile?.id)
    }

    @Test
    fun `otp enforces resend cooldown 120s expiry and 5 attempt lockout`() = runTest {
        authService.registerUser(
            RegistrationRequest(
                fullName = "Karthik Raja",
                email = "karthik@example.in",
                phone = "9840123456",
                password = "Password123",
                confirmPassword = "Password123",
                dob = "10/03/1990",
                gender = "Male",
                district = "Coimbatore",
                acceptedTerms = true
            )
        )

        val firstOtp = authService.requestPhoneOtp("9840123456")
        assertTrue(firstOtp.success)
        assertNotNull(firstOtp.devVerificationCode)
        assertFalse(firstOtp.isLiveCarrierConfigured)

        // Immediate resend within 30s must be throttled
        fakeNowMs += 10_000L
        val throttled = authService.requestPhoneOtp("9840123456")
        assertFalse(throttled.success)
        assertTrue(throttled.statusMessage.contains("wait", ignoreCase = true))

        // Exceed 5 failed attempts -> lockout
        repeat(5) {
            val bad = authService.verifyPhoneOtp("9840123456", "000000", rememberMe = false)
            assertFalse(bad.success)
        }
        val locked = authService.verifyPhoneOtp("9840123456", firstOtp.devVerificationCode!!, rememberMe = false)
        assertFalse(locked.success)
        assertTrue(locked.errorMessage!!.contains("Locked", ignoreCase = true) || locked.errorMessage!!.contains("Too many", ignoreCase = true))

        // After 130s OTP expires completely
        fakeNowMs += 130_000L
        val refreshed = authService.requestPhoneOtp("9840123456")
        assertTrue(refreshed.success)
        fakeNowMs += 125_000L
        val expiredRes = authService.verifyPhoneOtp("9840123456", refreshed.devVerificationCode!!, rememberMe = false)
        assertFalse(expiredRes.success)
        assertTrue(expiredRes.errorMessage!!.contains("expired", ignoreCase = true))
    }

    @Test
    fun `password recovery updates credentials and demo account isolates real users`() = runTest {
        authService.registerUser(
            RegistrationRequest(
                fullName = "Lakshmi Narayanan",
                email = "lakshmi@example.in",
                phone = "9840555666",
                password = "OldPassword1",
                confirmPassword = "OldPassword1",
                dob = "05/01/1978",
                gender = "Female",
                district = "Salem",
                acceptedTerms = true
            )
        )

        val recovery = authService.requestPasswordRecovery("lakshmi@example.in")
        assertTrue(recovery.success)
        val resetRes = authService.completePasswordRecovery("lakshmi@example.in", recovery.devVerificationCode!!, "NewPassword9")
        assertTrue(resetRes.success)

        assertFalse(authService.loginWithEmail("lakshmi@example.in", "OldPassword1", false).success)
        assertTrue(authService.loginWithEmail("lakshmi@example.in", "NewPassword9", false).success)

        val demoRes = authService.loginDemoAccount()
        assertTrue(demoRes.success)
        assertEquals(PatientIdGenerator.DEMO_PATIENT_ID, demoRes.profile?.id)
        assertTrue(demoRes.profile?.isDemoAccount == true)

        // ID-only access check via ConsentRepository denies cross-patient reads
        val allowed = consentRepository.canAccessScope(
            authenticatedPatientId = "SUK-TN-000002",
            targetPatientId = PatientIdGenerator.DEMO_PATIENT_ID,
            requesterIdentifier = "SUK-TN-000002",
            scope = ConsentScope.TIMELINE
        )
        assertFalse(allowed)

        // Explicit consent enables scoped read only
        consentRepository.createConsentRequest(
            patientId = PatientIdGenerator.DEMO_PATIENT_ID,
            recipientName = "Authorized Doctor",
            recipientType = "Doctor",
            recipientIdentifier = "DR-TNMC-1001",
            scopes = listOf(ConsentScope.LABS),
            purpose = "Second Opinion",
            accessType = ConsentAccessType.RECURRING,
            durationHours = 24,
            autoGrant = true
        )
        assertTrue(
            consentRepository.canAccessScope(
                authenticatedPatientId = null,
                targetPatientId = PatientIdGenerator.DEMO_PATIENT_ID,
                requesterIdentifier = "DR-TNMC-1001",
                scope = ConsentScope.LABS
            )
        )
        assertFalse(
            consentRepository.canAccessScope(
                authenticatedPatientId = null,
                targetPatientId = PatientIdGenerator.DEMO_PATIENT_ID,
                requesterIdentifier = "DR-TNMC-1001",
                scope = ConsentScope.MEDICATIONS
            )
        )
    }
}
