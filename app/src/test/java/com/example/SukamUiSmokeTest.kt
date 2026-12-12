package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.navigation.compose.rememberNavController
import com.example.data.HealthDataManager
import com.example.ui.navigation.SukamBottomNavigation
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DietaryNutritionScreen
import com.example.ui.screens.FacilityExplorerScreen
import com.example.ui.screens.LandingScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MyHealthHubScreen
import com.example.ui.screens.PermissionsPrivacyScreen
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class SukamUiSmokeTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `landing screen renders sukam branding and tagline`() {
        composeTestRule.setContent {
            MyApplicationTheme {
                val navController = rememberNavController()
                LandingScreen(navController = navController)
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("SUKAM").assertIsDisplayed()
        composeTestRule.onNodeWithText("Your Health. Your History. Your Next Step.").assertIsDisplayed()
    }

    @Test
    fun `bottom navigation displays all five sukam tabs`() {
        composeTestRule.setContent {
            MyApplicationTheme {
                val navController = rememberNavController()
                SukamBottomNavigation(navController = navController, currentRoute = "dashboard")
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Home").assertIsDisplayed()
        composeTestRule.onNodeWithText("My Health").assertIsDisplayed()
        composeTestRule.onNodeWithText("AI Assistant").assertIsDisplayed()
        composeTestRule.onNodeWithText("Healthcare").assertIsDisplayed()
        composeTestRule.onNodeWithText("Profile").assertIsDisplayed()
    }

    @Test
    fun `permissions privacy and dietary screens render key clinical notices`() {
        composeTestRule.setContent {
            MyApplicationTheme {
                val navController = rememberNavController()
                PermissionsPrivacyScreen(navController = navController)
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Permissions & Privacy Hub").assertIsDisplayed()
        composeTestRule.onNodeWithText("Location Access (Hospitals, Pharmacies, Labs)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Manual Tamil Nadu District Fallback:").assertIsDisplayed()
    }

    @Test
    fun `dietary nutrition screen emphasizes clinician prescribed boundary`() {
        composeTestRule.setContent {
            MyApplicationTheme {
                val navController = rememberNavController()
                DietaryNutritionScreen(navController = navController)
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Dietary & Nutrition Care").assertIsDisplayed()
        composeTestRule.onNodeWithText("Clinician-Prescribed Plans Only").assertIsDisplayed()
    }

    @Test
    fun `my health hub preserves timeline and previous doctors with working actions`() {
        val initialEventCount = HealthDataManager.medicalEvents.value.size
        composeTestRule.setContent {
            MyApplicationTheme {
                val navController = rememberNavController()
                MyHealthHubScreen(navController = navController)
            }
        }
        composeTestRule.waitForIdle()

        // Quick clinical actions & preserved Timeline + Previous Doctors visible
        composeTestRule.onNodeWithTag("hub_quick_actions_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hub_quick_log_record").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hub_quick_export_pdf").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hub_active_medications_section").assertIsDisplayed()

        // Test interactive medication dose toggle
        val firstMed = HealthDataManager.medications.value.firstOrNull { !it.isTaken }
            ?: HealthDataManager.medications.value.first()
        val beforeTaken = firstMed.isTaken
        composeTestRule.onNodeWithTag("hub_med_toggle_${firstMed.id}").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        val afterTaken = HealthDataManager.medications.value.first { it.id == firstMed.id }.isTaken
        assertTrue(beforeTaken != afterTaken)

        // Test working Log Record modal saves a real event into Timeline
        composeTestRule.onNodeWithTag("hub_quick_log_record").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("quick_record_title_input").performTextInput("Annual Lipid Screening")
        composeTestRule.onNodeWithTag("quick_record_finding_input").performTextInput("LDL 98 mg/dL, within target")
        composeTestRule.onNodeWithTag("quick_record_save_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(HealthDataManager.medicalEvents.value.size == initialEventCount + 1)

        // Verify saved record appears in Timeline & Previous Doctors section is preserved
        composeTestRule.onNodeWithTag("hub_lazy_column").performScrollToIndex(4)
        composeTestRule.onNodeWithTag("hub_recent_timeline_section").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Annual Lipid Screening", substring = true).onFirst().assertIsDisplayed()
        composeTestRule.onNodeWithTag("hub_lazy_column").performScrollToIndex(5)
        composeTestRule.onNodeWithTag("hub_previous_doctors_section").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Previous Treating Doctors", substring = true).onFirst().assertIsDisplayed()
    }

    @Test
    fun `login screen requires access and consent before allowing sign in`() {
        HealthDataManager.setPreLoginAccessConsent(false)
        composeTestRule.setContent {
            MyApplicationTheme {
                val navController = rememberNavController()
                LoginScreen(navController = navController)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("prelogin_access_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("grant_all_permissions_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("prelogin_access_consent_checkbox").assertIsDisplayed()

        // Clicking sign in without consent opens required access dialog
        composeTestRule.onNodeWithTag("login_email_submit").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("prelogin_access_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Required App Access & Consent").assertIsDisplayed()
    }

    @Test
    fun `facility explorer ranks nearby public and private hospitals dynamically for user location`() {
        HealthDataManager.updateUserLocation(11.0168, 76.9558, "Coimbatore, Tamil Nadu")
        composeTestRule.setContent {
            MyApplicationTheme {
                val navController = rememberNavController()
                FacilityExplorerScreen(navController = navController)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("facility_location_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nearby_public_private_summary").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Coimbatore Medical College Hospital (CMCH - Govt)").onFirst().assertIsDisplayed()
        composeTestRule.onAllNodesWithText("PSG Hospitals (Coimbatore)").onFirst().assertIsDisplayed()
        composeTestRule.onNodeWithText("Public / Govt").assertIsDisplayed()
        composeTestRule.onNodeWithText("Private").assertIsDisplayed()
    }

    @Test
    fun `dashboard home displays patient medical timeline and balanced quick actions`() {
        composeTestRule.setContent {
            MyApplicationTheme {
                val navController = rememberNavController()
                DashboardScreen(navController = navController)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("dashboard_lazy_column").performScrollToIndex(4)
        composeTestRule.onNodeWithText("Medical Timeline").assertIsDisplayed()
        composeTestRule.onNodeWithText("View Complete Medical Timeline").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dashboard_lazy_column").performScrollToIndex(6)
        composeTestRule.onNodeWithText("Hospitals & Rx").assertIsDisplayed()
        composeTestRule.onNodeWithText("Care Path").assertIsDisplayed()
    }
}
