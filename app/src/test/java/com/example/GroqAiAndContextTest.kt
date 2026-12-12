package com.example

import com.example.ai.*
import com.example.data.*
import kotlinx.coroutines.test.runTest
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GroqAiAndContextTest {

    @Test
    fun `ai context builder minimizes data and excludes direct PII`() {
        val profile = UserProfile(
            id = "SUK-TN-000005",
            name = "Secret Patient Name",
            email = "private.email@secret.in",
            phone = "+91 99999 88888",
            age = 48,
            gender = "Female",
            bloodGroup = "A+ Positive",
            heightCm = 162,
            weightKg = 64.0,
            primaryCareFacility = "Govt Hospital Salem",
            primaryPhysician = "Dr. Velu",
            emergencyContactName = "Ravi Kumar",
            emergencyContactPhone = "+91 88888 77777",
            emergencyContactRelation = "Spouse",
            allergies = listOf("Penicillin"),
            address = "99 Private Street, Salem",
            chronicConditions = listOf("Hypertension"),
            isDemoAccount = false
        )

        val contextText = AiContextBuilder.buildMinimalClinicalContext(
            profile = profile,
            activeMedications = listOf(
                MedicationItem(
                    id = "m1", name = "Amlodipine", dosage = "5 mg", frequency = "Once daily",
                    timeSlot = "Morning", scheduledTime = "08:00 AM", instruction = "After breakfast",
                    purpose = "Blood pressure control", pillAppearance = "White", pillsRemaining = 20, refillDays = 20
                )
            )
        )

        assertTrue(contextText.contains("48 years"))
        assertTrue(contextText.contains("Penicillin"))
        assertTrue(contextText.contains("Amlodipine"))
        // Strictly verify PII is excluded
        assertFalse(contextText.contains("private.email@secret.in"))
        assertFalse(contextText.contains("99999"))
        assertFalse(contextText.contains("99 Private Street"))
        assertFalse(contextText.contains("88888 77777"))
        assertFalse(contextText.contains("SUK-TN-000005"))
    }

    @Test
    fun `groq provider handles success bearer auth and 429 rate limit cooldown`() = runTest {
        var capturedAuthHeader: String? = null
        var nextStatusCode = 200
        var nextBody = """
            {"choices":[{"message":{"content":"Maintain hydration and avoid Penicillin derivatives."}}]}
        """.trimIndent()

        val mockClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                capturedAuthHeader = req.header("Authorization")
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(nextStatusCode)
                    .message(if (nextStatusCode == 200) "OK" else "Too Many Requests")
                    .apply {
                        if (nextStatusCode == 429) header("Retry-After", "45")
                    }
                    .body(nextBody.toResponseBody("application/json".toMediaType()))
                    .build()
            }
            .build()

        val provider = GroqAiProvider(
            apiKeyProvider = { "gsk_test_mock_key_123" },
            client = mockClient
        )

        val ok = provider.generateChatReply("System prompt", emptyList(), "Can I take ibuprofen?")
        assertEquals(AiResultStatus.SUCCESS, ok.status)
        assertEquals("Bearer gsk_test_mock_key_123", capturedAuthHeader)
        assertTrue(ok.data!!.contains("Penicillin"))

        // Trigger HTTP 429 rate limit
        nextStatusCode = 429
        nextBody = """{"error":{"message":"rate limit"}}"""
        val limited = provider.generateChatReply("System prompt", emptyList(), "Hello")
        assertEquals(AiResultStatus.RATE_LIMITED, limited.status)
        assertEquals(45, limited.retryAfterSeconds)

        // Immediate follow-up respects cooldown without hitting network
        val blocked = provider.generateChatReply("System prompt", emptyList(), "Hello again")
        assertEquals(AiResultStatus.RATE_LIMITED, blocked.status)
    }

    @Test
    fun `coordinator falls back cleanly when cloud providers unconfigured and guardrails add 108`() = runTest {
        val unconfiguredGroq = GroqAiProvider(apiKeyProvider = { "MY_GROQ_API_KEY" })
        val unconfiguredGemini = GeminiAiProvider(apiKeyProvider = { "MY_GEMINI_API_KEY" })
        val coordinator = AiCoordinator(unconfiguredGroq, unconfiguredGemini)

        val outcome = coordinator.requestChat(
            preferredProviderId = "groq",
            systemPrompt = "System",
            history = emptyList(),
            userMessage = "Chest pain"
        )
        assertNull(outcome.text)
        assertTrue(outcome.fallbackUsed)
        assertTrue(outcome.providerUsed.contains("Offline", ignoreCase = true))

        val enforced = ClinicalSafetyGuardrails.enforceSafetyPostProcessing(
            rawReply = "Please sit down and rest.",
            language = "English",
            isEmergencyQuery = ClinicalSafetyGuardrails.isRedFlagEmergency("I have severe chest pain and shortness of breath")
        )
        assertTrue(enforced.contains("108"))
    }
}
