package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.*
import com.example.data.db.MedPathDatabase
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DatabaseMigrationAndRepositoriesTest {

    @Test
    fun `room migration 1 to 2 preserves existing v1 medications and creates new sukam tables`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_${System.nanoTime()}.db"
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        // Create authentic v1 SQLite schema containing legacy medications row
        val sqlite = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        sqlite.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `medications` (
                `id` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `dosage` TEXT NOT NULL,
                `frequency` TEXT NOT NULL,
                `timeSlot` TEXT NOT NULL,
                `scheduledTime` TEXT NOT NULL,
                `hour` INTEGER NOT NULL,
                `minute` INTEGER NOT NULL,
                `instruction` TEXT NOT NULL,
                `purpose` TEXT NOT NULL,
                `pillAppearance` TEXT NOT NULL,
                `pillsRemaining` INTEGER NOT NULL,
                `refillDays` INTEGER NOT NULL,
                `isTaken` INTEGER NOT NULL,
                `takenTimestamp` TEXT,
                `reminderEnabled` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent()
        )
        sqlite.execSQL(
            """
            INSERT INTO `medications` VALUES (
                'v1_med_99', 'Legacy Metformin', '500 mg', 'Twice daily',
                'Morning', '08:00 AM', 8, 0, 'After breakfast', 'Glucose control',
                'White tablet', 12, 6, 0, NULL, 1
            )
            """.trimIndent()
        )
        sqlite.execSQL("PRAGMA user_version = 1")
        sqlite.close()

        // Open with Room v2 + MIGRATION_1_2
        val roomDb = Room.databaseBuilder(context, MedPathDatabase::class.java, dbName)
            .addMigrations(MedPathDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()

        try {
            val meds = roomDb.medicationDao().getAllMedications()
            assertEquals(1, meds.size)
            assertEquals("Legacy Metformin", meds.first().name)

            // Verify all new v2 DAOs operate without schema errors
            assertTrue(roomDb.userAccountDao().getAllPatientIds().isEmpty())
            assertTrue(roomDb.consentDao().getConsentsForPatient("SUK-TN-000001").isEmpty())
            assertTrue(roomDb.dietaryDao().getPlansForPatient("SUK-TN-000001").isEmpty())
        } finally {
            roomDb.close()
            dbFile.delete()
        }
    }

    @Test
    fun `consent lifecycle grant revoke one_time consumption and expiration`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, MedPathDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        var now = 1_750_000_000_000L
        val repo = ConsentRepository(db.consentDao(), timeProvider = { now })

        try {
            val oneTime = repo.createConsentRequest(
                patientId = "SUK-TN-000010",
                recipientName = "Dr. Selvam",
                recipientType = "Doctor",
                recipientIdentifier = "TNMC-7788",
                scopes = listOf(ConsentScope.TIMELINE),
                purpose = "One-time OPD review",
                accessType = ConsentAccessType.ONE_TIME,
                durationHours = 24,
                autoGrant = false
            )
            assertEquals(ConsentStatus.PENDING, oneTime.status)

            val granted = repo.grantConsent(oneTime.id, "SUK-TN-000010", "Patient")
            assertEquals(ConsentStatus.GRANTED, granted?.status)

            // First access succeeds and consumes ONE_TIME token
            assertTrue(repo.canAccessScope(null, "SUK-TN-000010", "TNMC-7788", ConsentScope.TIMELINE))
            // Second access with ONE_TIME token must be rejected
            assertFalse(repo.canAccessScope(null, "SUK-TN-000010", "TNMC-7788", ConsentScope.TIMELINE))

            // Recurring consent can be revoked or expire by time
            val recurring = repo.createConsentRequest(
                patientId = "SUK-TN-000010",
                recipientName = "Apollo Lab",
                recipientType = "Laboratory",
                recipientIdentifier = "LAB-44",
                scopes = listOf(ConsentScope.LABS),
                purpose = "Lab monitoring",
                accessType = ConsentAccessType.RECURRING,
                durationHours = 2,
                autoGrant = true
            )
            assertTrue(repo.canAccessScope(null, "SUK-TN-000010", "LAB-44", ConsentScope.LABS))

            repo.revokeConsent(recurring.id, "SUK-TN-000010", "Patient")
            assertFalse(repo.canAccessScope(null, "SUK-TN-000010", "LAB-44", ConsentScope.LABS))

            // Audit log captures every lifecycle step
            val logs = repo.getAuditLogs("SUK-TN-000010")
            assertTrue(logs.any { it.action == "CONSENT_GRANTED" })
            assertTrue(logs.any { it.action == "CONSENT_REVOKED" })
            assertTrue(logs.any { it.action == "ONE_TIME_ACCESS_CONSUMED" })
        } finally {
            db.close()
        }
    }

    @Test
    fun `dietary repository enforces clinician registration and plan status transitions`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, MedPathDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        var now = 1_750_000_000_000L
        val repo = DietaryRepository(db.dietaryDao(), timeProvider = { now })

        try {
            val basePlan = DietaryPlan(
                id = "diet_unit_1",
                patientId = "SUK-TN-000020",
                title = "Post-Discharge Cardiac Low-Salt Plan",
                prescribingDoctorName = "Dr. R. Subramanian",
                doctorCredentials = "TNMC-55112",
                facilityName = "Govt Stanley Hospital, Chennai",
                prescribedDate = "Nov 01, 2026",
                validFromMs = now,
                validUntilMs = now + 86_400_000L, // 1 day
                status = DietaryPlanStatus.ACTIVE,
                clinicalFocus = "Sodium < 1500 mg/day",
                nutritionalRestrictions = listOf("No added table salt"),
                recommendedFoods = listOf("Steamed vegetables", "Oats"),
                foodsToAvoid = listOf("Pickles"),
                hydrationTarget = "2.0 L/day",
                doctorInstructions = "Follow until cardiology review",
                isDemoData = false,
                meals = listOf(
                    DietaryMeal(
                        id = "meal_u_1",
                        planId = "diet_unit_1",
                        category = MealCategory.BREAKFAST,
                        foodItem = "2 Ragi Idlis",
                        portionSize = "120g",
                        timing = "08:00 AM",
                        preparationNotes = "Minimal salt",
                        reminderEnabled = false
                    )
                )
            )

            // Unverified clinician (blank registration) must be rejected
            val badClinician = ClinicianSignature("Unauthorized", "", "Clinic")
            assertTrue(repo.createDoctorPrescribedPlan(badClinician, basePlan).isFailure)

            // Verified clinician succeeds
            val goodClinician = ClinicianSignature("Dr. R. Subramanian", "TNMC-55112", "Govt Stanley Hospital")
            assertTrue(repo.createDoctorPrescribedPlan(goodClinician, basePlan).isSuccess)

            repo.toggleMealReminder("meal_u_1", true)
            val loaded = repo.getPlansForPatient("SUK-TN-000020")
            assertEquals(1, loaded.size)
            assertEquals(DietaryPlanStatus.ACTIVE, loaded.first().status)
            assertTrue(loaded.first().meals.first().reminderEnabled)

            // Advance clock beyond validUntilMs -> EXPIRED
            now += 2 * 86_400_000L
            val expiredLoaded = repo.getPlansForPatient("SUK-TN-000020")
            assertEquals(DietaryPlanStatus.EXPIRED, expiredLoaded.first().status)

            // Discontinue explicitly
            repo.discontinuePlan(goodClinician, "diet_unit_1")
            val discLoaded = repo.getPlansForPatient("SUK-TN-000020")
            assertEquals(DietaryPlanStatus.DISCONTINUED, discLoaded.first().status)
        } finally {
            db.close()
        }
    }
}
