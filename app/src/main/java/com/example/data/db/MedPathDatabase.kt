package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        MedicationEntity::class,
        UserAccountEntity::class,
        EmergencyContactEntity::class,
        MedicalEventEntity::class,
        ConsentRecordEntity::class,
        AuditLogEntity::class,
        DietaryPlanEntity::class,
        DietaryMealEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class MedPathDatabase : RoomDatabase() {
    abstract fun medicationDao(): MedicationDao
    abstract fun userAccountDao(): UserAccountDao
    abstract fun emergencyContactDao(): EmergencyContactDao
    abstract fun medicalEventDao(): MedicalEventDao
    abstract fun consentDao(): ConsentDao
    abstract fun dietaryDao(): DietaryDao

    companion object {
        @Volatile
        private var INSTANCE: MedPathDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS user_accounts (
                        patientId TEXT NOT NULL PRIMARY KEY,
                        fullName TEXT NOT NULL,
                        email TEXT NOT NULL,
                        emailNormalized TEXT NOT NULL,
                        phone TEXT NOT NULL,
                        phoneNormalized TEXT NOT NULL,
                        passwordHash TEXT NOT NULL,
                        passwordSalt TEXT NOT NULL,
                        dob TEXT NOT NULL,
                        age INTEGER NOT NULL,
                        gender TEXT NOT NULL,
                        district TEXT NOT NULL,
                        state TEXT NOT NULL,
                        address TEXT NOT NULL,
                        bloodGroup TEXT NOT NULL,
                        heightCm INTEGER NOT NULL,
                        weightKg REAL NOT NULL,
                        chronicConditionsJson TEXT NOT NULL,
                        pastSurgeriesJson TEXT NOT NULL,
                        currentMedicationNotes TEXT NOT NULL,
                        allergiesJson TEXT NOT NULL,
                        primaryCareFacility TEXT NOT NULL,
                        primaryPhysician TEXT NOT NULL,
                        profilePhotoUri TEXT,
                        isDemoAccount INTEGER NOT NULL,
                        isVerified INTEGER NOT NULL,
                        abhaVerificationStatus TEXT NOT NULL,
                        preferredLanguage TEXT NOT NULL,
                        memberSince TEXT NOT NULL,
                        createdAtMs INTEGER NOT NULL,
                        updatedAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_user_accounts_emailNormalized ON user_accounts(emailNormalized)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_user_accounts_phoneNormalized ON user_accounts(phoneNormalized)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS emergency_contacts (
                        id TEXT NOT NULL PRIMARY KEY,
                        patientId TEXT NOT NULL,
                        name TEXT NOT NULL,
                        relationship TEXT NOT NULL,
                        phone TEXT NOT NULL,
                        isPrimary INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_emergency_contacts_patientId ON emergency_contacts(patientId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS medical_events (
                        id TEXT NOT NULL PRIMARY KEY,
                        patientId TEXT NOT NULL,
                        date TEXT NOT NULL,
                        type TEXT NOT NULL,
                        title TEXT NOT NULL,
                        finding TEXT NOT NULL,
                        source TEXT NOT NULL,
                        relatedCondition TEXT NOT NULL,
                        documentUrl TEXT NOT NULL,
                        localImageUri TEXT NOT NULL,
                        ocrCategory TEXT NOT NULL,
                        needsReview INTEGER NOT NULL,
                        confidence TEXT NOT NULL,
                        severity TEXT NOT NULL,
                        doctorName TEXT NOT NULL,
                        notes TEXT NOT NULL,
                        isDemoData INTEGER NOT NULL,
                        createdAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_medical_events_patientId ON medical_events(patientId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS consent_records (
                        id TEXT NOT NULL PRIMARY KEY,
                        patientId TEXT NOT NULL,
                        recipientName TEXT NOT NULL,
                        recipientType TEXT NOT NULL,
                        recipientIdentifier TEXT NOT NULL,
                        scopesCsv TEXT NOT NULL,
                        purpose TEXT NOT NULL,
                        accessType TEXT NOT NULL,
                        status TEXT NOT NULL,
                        requestedAtMs INTEGER NOT NULL,
                        grantedAtMs INTEGER,
                        expiresAtMs INTEGER NOT NULL,
                        revokedAtMs INTEGER
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_consent_records_patientId ON consent_records(patientId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS audit_logs (
                        id TEXT NOT NULL PRIMARY KEY,
                        patientId TEXT NOT NULL,
                        actor TEXT NOT NULL,
                        action TEXT NOT NULL,
                        resourceType TEXT NOT NULL,
                        details TEXT NOT NULL,
                        timestampMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_audit_logs_patientId ON audit_logs(patientId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS dietary_plans (
                        id TEXT NOT NULL PRIMARY KEY,
                        patientId TEXT NOT NULL,
                        title TEXT NOT NULL,
                        prescribingDoctorName TEXT NOT NULL,
                        doctorCredentials TEXT NOT NULL,
                        facilityName TEXT NOT NULL,
                        prescribedDate TEXT NOT NULL,
                        validFromMs INTEGER NOT NULL,
                        validUntilMs INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        clinicalFocus TEXT NOT NULL,
                        nutritionalRestrictionsJson TEXT NOT NULL,
                        recommendedFoodsJson TEXT NOT NULL,
                        foodsToAvoidJson TEXT NOT NULL,
                        hydrationTarget TEXT NOT NULL,
                        doctorInstructions TEXT NOT NULL,
                        isDemoData INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_dietary_plans_patientId ON dietary_plans(patientId)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS dietary_meals (
                        id TEXT NOT NULL PRIMARY KEY,
                        planId TEXT NOT NULL,
                        category TEXT NOT NULL,
                        foodItem TEXT NOT NULL,
                        portionSize TEXT NOT NULL,
                        timing TEXT NOT NULL,
                        preparationNotes TEXT NOT NULL,
                        reminderEnabled INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_dietary_meals_planId ON dietary_meals(planId)")
            }
        }

        fun getDatabase(context: Context): MedPathDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    MedPathDatabase::class.java,
                    "medpath_database.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .addCallback(DatabaseCallback())
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private class DatabaseCallback : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                INSTANCE?.let { database ->
                    CoroutineScope(Dispatchers.IO).launch {
                        if (database.medicationDao().getAllMedications().isEmpty()) {
                            database.medicationDao().insertAll(initialMedications)
                        }
                    }
                }
            }
        }

        val initialMedications = listOf(
            MedicationEntity(
                id = "med_1",
                name = "Metformin Hydrochloride",
                dosage = "500 mg",
                frequency = "Twice daily",
                timeSlot = "Morning",
                scheduledTime = "08:00 AM",
                hour = 8,
                minute = 0,
                instruction = "Take with or immediately after breakfast",
                purpose = "Type 2 Diabetes glucose regulation",
                pillAppearance = "White oval tablet with '500' imprint",
                pillsRemaining = 18,
                refillDays = 9,
                isTaken = true,
                takenTimestamp = "08:14 AM",
                reminderEnabled = true
            ),
            MedicationEntity(
                id = "med_2",
                name = "Glimepiride",
                dosage = "1 mg",
                frequency = "Once daily",
                timeSlot = "Morning",
                scheduledTime = "08:00 AM",
                hour = 8,
                minute = 0,
                instruction = "Take with first main meal of the day",
                purpose = "Stimulates insulin secretion",
                pillAppearance = "Small pink oblong tablet",
                pillsRemaining = 8,
                refillDays = 4,
                isTaken = true,
                takenTimestamp = "08:15 AM",
                reminderEnabled = true
            ),
            MedicationEntity(
                id = "med_4",
                name = "Vitamin D3 + Calcium",
                dosage = "60,000 IU / 500 mg",
                frequency = "After lunch",
                timeSlot = "Afternoon",
                scheduledTime = "01:30 PM",
                hour = 13,
                minute = 30,
                instruction = "Take after lunch with plain water",
                purpose = "Bone health & metabolic support",
                pillAppearance = "Yellow softgel capsule",
                pillsRemaining = 14,
                refillDays = 14,
                isTaken = false,
                takenTimestamp = null,
                reminderEnabled = true
            ),
            MedicationEntity(
                id = "med_3",
                name = "Atorvastatin",
                dosage = "10 mg",
                frequency = "Once daily at bedtime",
                timeSlot = "Night",
                scheduledTime = "09:30 PM",
                hour = 21,
                minute = 30,
                instruction = "Take at bedtime with a glass of water",
                purpose = "Cholesterol & cardiovascular risk reduction",
                pillAppearance = "White round film-coated tablet",
                pillsRemaining = 24,
                refillDays = 24,
                isTaken = false,
                takenTimestamp = null,
                reminderEnabled = true
            )
        )
    }
}
