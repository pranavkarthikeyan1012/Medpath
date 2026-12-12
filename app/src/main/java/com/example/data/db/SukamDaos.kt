package com.example.data.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface UserAccountDao {
    @Query("SELECT * FROM user_accounts WHERE patientId = :patientId LIMIT 1")
    suspend fun getAccountByPatientId(patientId: String): UserAccountEntity?

    @Query("SELECT * FROM user_accounts WHERE emailNormalized = :emailNormalized LIMIT 1")
    suspend fun getAccountByEmail(emailNormalized: String): UserAccountEntity?

    @Query("SELECT * FROM user_accounts WHERE phoneNormalized = :phoneNormalized LIMIT 1")
    suspend fun getAccountByPhone(phoneNormalized: String): UserAccountEntity?

    @Query("SELECT patientId FROM user_accounts")
    suspend fun getAllPatientIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAccount(account: UserAccountEntity)

    @Query("UPDATE user_accounts SET passwordHash = :hash, passwordSalt = :salt, updatedAtMs = :updatedAt WHERE patientId = :patientId")
    suspend fun updatePassword(patientId: String, hash: String, salt: String, updatedAt: Long)

    @Query("UPDATE user_accounts SET profilePhotoUri = :photoUri, updatedAtMs = :updatedAt WHERE patientId = :patientId")
    suspend fun updateProfilePhoto(patientId: String, photoUri: String?, updatedAt: Long)
}

@Dao
interface EmergencyContactDao {
    @Query("SELECT * FROM emergency_contacts WHERE patientId = :patientId ORDER BY isPrimary DESC")
    fun getContactsForPatientFlow(patientId: String): Flow<List<EmergencyContactEntity>>

    @Query("SELECT * FROM emergency_contacts WHERE patientId = :patientId ORDER BY isPrimary DESC")
    suspend fun getContactsForPatient(patientId: String): List<EmergencyContactEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertContact(contact: EmergencyContactEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(contacts: List<EmergencyContactEntity>)

    @Query("DELETE FROM emergency_contacts WHERE id = :id AND patientId = :patientId")
    suspend fun deleteContact(id: String, patientId: String)

    @Query("UPDATE emergency_contacts SET isPrimary = 0 WHERE patientId = :patientId")
    suspend fun clearPrimary(patientId: String)
}

@Dao
interface MedicalEventDao {
    @Query("SELECT * FROM medical_events WHERE patientId = :patientId ORDER BY createdAtMs DESC")
    suspend fun getEventsForPatient(patientId: String): List<MedicalEventEntity>

    @Query("SELECT * FROM medical_events WHERE patientId = :patientId ORDER BY createdAtMs DESC")
    fun getEventsForPatientFlow(patientId: String): Flow<List<MedicalEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEvent(event: MedicalEventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(events: List<MedicalEventEntity>)

    @Query("DELETE FROM medical_events WHERE id = :eventId AND patientId = :patientId")
    suspend fun deleteEvent(eventId: String, patientId: String)
}

@Dao
interface ConsentDao {
    @Query("SELECT * FROM consent_records WHERE patientId = :patientId ORDER BY requestedAtMs DESC")
    fun getConsentsForPatientFlow(patientId: String): Flow<List<ConsentRecordEntity>>

    @Query("SELECT * FROM consent_records WHERE patientId = :patientId ORDER BY requestedAtMs DESC")
    suspend fun getConsentsForPatient(patientId: String): List<ConsentRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConsent(consent: ConsentRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllConsents(consents: List<ConsentRecordEntity>)

    @Query("SELECT * FROM audit_logs WHERE patientId = :patientId ORDER BY timestampMs DESC LIMIT 100")
    fun getAuditLogsFlow(patientId: String): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_logs WHERE patientId = :patientId ORDER BY timestampMs DESC LIMIT 100")
    suspend fun getAuditLogs(patientId: String): List<AuditLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(entry: AuditLogEntity)
}

@Dao
interface DietaryDao {
    @Query("SELECT * FROM dietary_plans WHERE patientId = :patientId ORDER BY validFromMs DESC")
    suspend fun getPlansForPatient(patientId: String): List<DietaryPlanEntity>

    @Query("SELECT * FROM dietary_meals WHERE planId = :planId")
    suspend fun getMealsForPlan(planId: String): List<DietaryMealEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlan(plan: DietaryPlanEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMeals(meals: List<DietaryMealEntity>)

    @Query("UPDATE dietary_meals SET reminderEnabled = :enabled WHERE id = :mealId")
    suspend fun updateMealReminder(mealId: String, enabled: Boolean)

    @Query("UPDATE dietary_plans SET status = :status WHERE id = :planId")
    suspend fun updatePlanStatus(planId: String, status: String)
}
