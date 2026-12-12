package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.example.data.*
import com.example.ui.components.DemoDataBadge
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DietaryNutritionScreen(navController: NavController) {
    val plans by HealthDataManager.dietaryPlans.collectAsStateWithLifecycle()
    val profile by HealthDataManager.userProfile.collectAsStateWithLifecycle()
    val authSession by HealthDataManager.authSession.collectAsStateWithLifecycle()
    val notifPrefs by HealthDataManager.notificationPreferences.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Dietary & Nutrition Care", fontWeight = FontWeight.Bold)
                        Text(
                            "Clinician-Prescribed Plans Only",
                            style = MaterialTheme.typography.bodySmall,
                            color = MedPathTextSecondary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { navController.navigateUp() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Surface(
                    shape = ShapeCardLarge,
                    color = MedPathMintLight,
                    border = BorderStroke(1.dp, MedPathBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MedPathPrimary)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Dietary plans shown here are prescribed exclusively by licensed clinicians. Patients cannot create or modify prescribed clinical diets, and AI only explains terms.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MedPathTextPrimary
                        )
                    }
                }
            }

            if (plans.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = ShapeCardLarge,
                        border = BorderStroke(1.dp, MedPathBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.RestaurantMenu, contentDescription = null, tint = MedPathPrimary, modifier = Modifier.size(36.dp))
                            Text("No Prescribed Dietary Plans Yet", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Your SUKAM profile (${profile.id}) does not have an active physician-prescribed diet plan synced yet. When your treating doctor prescribes a therapeutic diet via an integrated portal, it will appear here automatically.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MedPathTextSecondary
                            )
                            OutlinedButton(
                                onClick = { navController.navigate("ai_chat") },
                                shape = ShapeButton,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.SmartToy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Ask AI General Nutrition Questions")
                            }
                            Button(
                                onClick = { navController.navigate("appointments") },
                                shape = ShapeButton,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.EventAvailable, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Book Physician / Nutrition Consult")
                            }
                        }
                    }
                }
            } else {
                items(plans, key = { it.id }) { plan ->
                    val status = plan.effectiveStatus()
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = ShapeCardLarge,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MedPathBorder)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = ShapeBadge,
                                    color = when (status) {
                                        DietaryPlanStatus.ACTIVE -> MedPathMint
                                        DietaryPlanStatus.EXPIRED -> MedPathWarningBg
                                        DietaryPlanStatus.DISCONTINUED -> MaterialTheme.colorScheme.errorContainer
                                    }
                                ) {
                                    Text(
                                        text = status.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = when (status) {
                                            DietaryPlanStatus.ACTIVE -> MedPathPrimary
                                            DietaryPlanStatus.EXPIRED -> MedPathWarningText
                                            DietaryPlanStatus.DISCONTINUED -> MaterialTheme.colorScheme.error
                                        },
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }

                                if (plan.isDemoData || authSession.isDemoMode) {
                                    DemoDataBadge()
                                }
                            }

                            Text(plan.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Prescribed by ${plan.prescribingDoctorName} (${plan.doctorCredentials})\n${plan.facilityName} • ${plan.prescribedDate}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MedPathTextSecondary
                            )

                            Surface(
                                shape = ShapeCard,
                                color = MedPathMintLight,
                                border = BorderStroke(1.dp, MedPathBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Clinical Focus: ${plan.clinicalFocus}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MedPathPrimaryDark)
                                    Text("Hydration Target: ${plan.hydrationTarget}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    Text("Doctor Instructions: ${plan.doctorInstructions}", style = MaterialTheme.typography.bodySmall, color = MedPathTextSecondary)
                                }
                            }

                            // Restrictions
                            if (plan.nutritionalRestrictions.isNotEmpty()) {
                                Text("Key Nutritional Restrictions", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                plan.nutritionalRestrictions.forEach { r ->
                                    Text("• $r", style = MaterialTheme.typography.bodySmall)
                                }
                            }

                            // Recommended vs Avoid
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    shape = ShapeCard,
                                    color = MedPathMintLight,
                                    border = BorderStroke(1.dp, status_taken_border),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("Recommended", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MedPathPrimary)
                                        plan.recommendedFoods.forEach { f ->
                                            Text("+ $f", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                                Surface(
                                    shape = ShapeCard,
                                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("Foods to Avoid", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                                        plan.foodsToAvoid.forEach { f ->
                                            Text("- $f", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = MedPathBorder)
                            Text("Scheduled Meals & Reminders", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                            if (!notifPrefs.mealRemindersEnabled) {
                                Text(
                                    "Dietary meal notifications are currently muted in Permissions & Privacy.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MedPathWarningText
                                )
                            }

                            plan.meals.forEach { meal ->
                                Surface(
                                    shape = ShapeCard,
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    border = BorderStroke(1.dp, MedPathBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(
                                                text = "${meal.category.displayName} • ${meal.timing}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MedPathPrimary
                                            )
                                            Text(meal.foodItem, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                            Text("Portion: ${meal.portionSize}", style = MaterialTheme.typography.bodySmall, color = MedPathTextSecondary)
                                            if (meal.preparationNotes.isNotBlank()) {
                                                Text(meal.preparationNotes, style = MaterialTheme.typography.labelSmall, color = MedPathTextSecondary)
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Switch(
                                                checked = meal.reminderEnabled,
                                                onCheckedChange = { enabled ->
                                                    HealthDataManager.toggleMealReminder(meal.id, enabled)
                                                },
                                                modifier = Modifier.testTag("meal_reminder_${meal.id}")
                                            )
                                            Text("Alert", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }

                            OutlinedButton(
                                onClick = { navController.navigate("ai_chat") },
                                shape = ShapeButton,
                                modifier = Modifier.fillMaxWidth().height(46.dp)
                            ) {
                                Icon(Icons.Default.HelpOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Explain Dietary Restrictions with SUKAM AI", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
