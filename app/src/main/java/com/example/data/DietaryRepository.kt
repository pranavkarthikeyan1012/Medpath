package com.example.data

import com.example.data.db.DietaryDao
import com.example.data.db.DietaryMealEntity
import com.example.data.db.DietaryPlanEntity
import com.example.identity.PatientIdGenerator

/**
 * Architectural boundary separating clinician-only dietary plan authoring from patient viewing.
 * Patients and AI assistants can NEVER author or overwrite doctor-prescribed dietary plans.
 */
data class ClinicianSignature(
    val doctorName: String,
    val medicalRegistrationNo: String, // e.g., TNMC-XXXX
    val facilityName: String
)

interface DoctorDietaryPortalInterface {
    suspend fun createDoctorPrescribedPlan(
        clinician: ClinicianSignature,
        plan: DietaryPlan
    ): Result<DietaryPlan>

    suspend fun discontinuePlan(
        clinician: ClinicianSignature,
        planId: String
    ): Result<Unit>
}

class DietaryRepository(
    private val dietaryDao: DietaryDao,
    private val timeProvider: () -> Long = { System.currentTimeMillis() }
) : DoctorDietaryPortalInterface {

    suspend fun getPlansForPatient(patientId: String): List<DietaryPlan> {
        val entities = dietaryDao.getPlansForPatient(patientId)
        val now = timeProvider()
        return entities.map { planEntity ->
            val meals = dietaryDao.getMealsForPlan(planEntity.id).map { it.toDomain() }
            val domain = planEntity.toDomain(meals)
            val effective = domain.effectiveStatus(now)
            if (effective != domain.status) {
                dietaryDao.updatePlanStatus(domain.id, effective.name)
                domain.copy(status = effective)
            } else {
                domain
            }
        }
    }

    suspend fun toggleMealReminder(mealId: String, enabled: Boolean) {
        dietaryDao.updateMealReminder(mealId, enabled)
    }

    override suspend fun createDoctorPrescribedPlan(
        clinician: ClinicianSignature,
        plan: DietaryPlan
    ): Result<DietaryPlan> {
        if (clinician.medicalRegistrationNo.isBlank()) {
            return Result.failure(IllegalArgumentException("Verified clinician registration number is required."))
        }
        val verifiedPlan = plan.copy(prescribingDoctorName = clinician.doctorName, facilityName = clinician.facilityName)
        dietaryDao.upsertPlan(DietaryPlanEntity.fromDomain(verifiedPlan))
        dietaryDao.upsertMeals(verifiedPlan.meals.map { DietaryMealEntity.fromDomain(it) })
        return Result.success(verifiedPlan)
    }

    override suspend fun discontinuePlan(clinician: ClinicianSignature, planId: String): Result<Unit> {
        if (clinician.medicalRegistrationNo.isBlank()) {
            return Result.failure(IllegalArgumentException("Verified clinician registration number is required."))
        }
        dietaryDao.updatePlanStatus(planId, DietaryPlanStatus.DISCONTINUED.name)
        return Result.success(Unit)
    }

    suspend fun seedDemoPlansIfNeeded(patientId: String) {
        if (patientId != PatientIdGenerator.DEMO_PATIENT_ID) return
        if (dietaryDao.getPlansForPatient(patientId).isNotEmpty()) return

        val now = timeProvider()
        val planId = "diet_tn_demo_1"
        val demoPlan = DietaryPlan(
            id = planId,
            patientId = patientId,
            title = "Type 2 Diabetes & Renal-Safe Low Sodium Nutrition Plan",
            prescribingDoctorName = "Dr. S. Kavitha, MD (Nephrology)",
            doctorCredentials = "TNMC Reg #44812 • Clinical Nutrition Protocol",
            facilityName = "Rajiv Gandhi Govt General Hospital, Chennai",
            prescribedDate = "September 20, 2026",
            validFromMs = now - 10L * 24 * 60 * 60 * 1000,
            validUntilMs = now + 80L * 24 * 60 * 60 * 1000,
            status = DietaryPlanStatus.ACTIVE,
            clinicalFocus = "Glycemic Stabilization + Stage-2 Renal Creatinine Surveillance",
            nutritionalRestrictions = listOf(
                "Low Sodium (< 2,000 mg/day — avoid pickles, papad, salted snacks)",
                "Moderate Potassium awareness (leach/boil root vegetables if needed)",
                "Low Glycemic Index carbohydrates (avoid refined white sugar & fruit juices)",
                "Avoid OTC NSAIDs / herbal kidney-stressing decoctions"
            ),
            recommendedFoods = listOf(
                "Ragi (finger millet) / Foxtail millet idli & dosa (fermented)",
                "Steamed green leafy keerai (Murungai, Ponnanganni) in moderate portions",
                "Moong dal / Roasted Bengal gram protein paired with fiber",
                "Unsweetened buttermilk (Neer Mor) & plain water",
                "Bitter gourd (Pavakkai), snake gourd, bottle gourd (Sorakkai)"
            ),
            foodsToAvoid = listOf(
                "Sweetened coffee/tea, bakery items, white rice in excess (>1 cup/meal)",
                "High-sodium pickles, dried salted fish, instant noodles, canned soups",
                "Deep-fried snacks (vada, bajji, samosa) & carbonated drinks",
                "Excessive red meat or concentrated protein supplements"
            ),
            hydrationTarget = "2.2 – 2.5 Liters/day of plain water (unless clinician advises fluid restriction)",
            doctorInstructions = "Never skip breakfast after morning Glimepiride 1mg. Pair every carbohydrate serving with fiber or dal protein to blunt glucose spikes. Bring 7-day meal & fasting glucose log to your Sep 28 Nephrology review.",
            isDemoData = true,
            meals = listOf(
                DietaryMeal(
                    id = "meal_1",
                    planId = planId,
                    category = MealCategory.BREAKFAST,
                    foodItem = "2 Millet / Ragi Idlis + Thin Moong Sambar",
                    portionSize = "2 medium idlis (120g) + 1 small bowl sambar",
                    timing = "08:00 AM",
                    preparationNotes = "Take with morning Metformin 500mg + Glimepiride 1mg; minimal oil & salt.",
                    reminderEnabled = true
                ),
                DietaryMeal(
                    id = "meal_2",
                    planId = planId,
                    category = MealCategory.MID_MORNING,
                    foodItem = "Diluted Buttermilk (Neer Mor) or 1 Small Guava",
                    portionSize = "200 mL glass or 1 medium guava (100g)",
                    timing = "11:00 AM",
                    preparationNotes = "No added salt in buttermilk; use crushed curry leaves & ginger.",
                    reminderEnabled = false
                ),
                DietaryMeal(
                    id = "meal_3",
                    planId = planId,
                    category = MealCategory.LUNCH,
                    foodItem = "Small Portion Parboiled Hand-Pounded Rice + Bottle Gourd Kootu + Keerai",
                    portionSize = "3/4 cup cooked rice + 1 cup vegetable kootu + 1/2 cup greens",
                    timing = "01:15 PM",
                    preparationNotes = "Avoid appalam/pickles. Take Vitamin D3 + Calcium after lunch.",
                    reminderEnabled = true
                ),
                DietaryMeal(
                    id = "meal_4",
                    planId = planId,
                    category = MealCategory.EVENING_SNACK,
                    foodItem = "Steamed Sundal (Sprouted Green Gram) + Unsweetened Green/Herbal Tea",
                    portionSize = "1/2 cup boiled sundal (60g)",
                    timing = "04:45 PM",
                    preparationNotes = "Prevents late-afternoon hypoglycemic dip before dinner.",
                    reminderEnabled = false
                ),
                DietaryMeal(
                    id = "meal_5",
                    planId = planId,
                    category = MealCategory.DINNER,
                    foodItem = "2 Whole Wheat Phulkas or Wheat Dosa + Ridge Gourd Vegetable Stir-Fry",
                    portionSize = "2 small phulkas + 1 bowl low-oil poriyal",
                    timing = "07:45 PM",
                    preparationNotes = "Eat at least 90 mins before bedtime Atorvastatin 10mg.",
                    reminderEnabled = true
                )
            )
        )
        dietaryDao.upsertPlan(DietaryPlanEntity.fromDomain(demoPlan))
        dietaryDao.upsertMeals(demoPlan.meals.map { DietaryMealEntity.fromDomain(it) })
    }
}
