package com.example.data

import com.example.data.db.AuditLogEntity
import com.example.data.db.ConsentDao
import com.example.data.db.ConsentRecordEntity
import com.example.identity.PatientIdGenerator
import java.util.UUID

/**
 * Enforces explicit patient consent and maintains an immutable-style audit trail
 * for all sharing and access decisions.
 */
class ConsentRepository(
    private val consentDao: ConsentDao,
    private val timeProvider: () -> Long = { System.currentTimeMillis() }
) {
    suspend fun getConsents(patientId: String): List<ConsentRecord> {
        val now = timeProvider()
        return consentDao.getConsentsForPatient(patientId).map { entity ->
            val domain = entity.toDomain()
            if (domain.status == ConsentStatus.GRANTED && domain.expiresAtMs <= now) {
                val expired = domain.copy(status = ConsentStatus.EXPIRED)
                consentDao.upsertConsent(ConsentRecordEntity.fromDomain(expired))
                expired
            } else {
                domain
            }
        }
    }

    suspend fun getAuditLogs(patientId: String): List<AuditLogEntry> {
        return consentDao.getAuditLogs(patientId).map { it.toDomain() }
    }

    suspend fun createConsentRequest(
        patientId: String,
        recipientName: String,
        recipientType: String,
        recipientIdentifier: String,
        scopes: List<ConsentScope>,
        purpose: String,
        accessType: ConsentAccessType,
        durationHours: Long,
        autoGrant: Boolean = false
    ): ConsentRecord {
        val now = timeProvider()
        val expiresAt = now + (durationHours.coerceAtLeast(1L) * 60L * 60L * 1000L)
        val record = ConsentRecord(
            id = "cns_${UUID.randomUUID().toString().take(8)}",
            patientId = patientId,
            recipientName = recipientName.trim(),
            recipientType = recipientType,
            recipientIdentifier = recipientIdentifier.trim(),
            scopes = scopes,
            purpose = purpose.trim(),
            accessType = accessType,
            status = if (autoGrant) ConsentStatus.GRANTED else ConsentStatus.PENDING,
            requestedAtMs = now,
            grantedAtMs = if (autoGrant) now else null,
            expiresAtMs = expiresAt
        )
        consentDao.upsertConsent(ConsentRecordEntity.fromDomain(record))
        consentDao.insertAuditLog(
            AuditLogEntity(
                id = "aud_${UUID.randomUUID().toString().take(8)}",
                patientId = patientId,
                actor = recipientName.trim(),
                action = if (autoGrant) "CONSENT_GRANTED" else "CONSENT_REQUESTED",
                resourceType = scopes.joinToString(", ") { it.name },
                details = "${if (autoGrant) "Patient shared" else "Requested"} (${accessType.label}) for: $purpose",
                timestampMs = now
            )
        )
        return record
    }

    suspend fun grantConsent(consentId: String, patientId: String, actorName: String): ConsentRecord? {
        val now = timeProvider()
        val current = consentDao.getConsentsForPatient(patientId).firstOrNull { it.id == consentId }?.toDomain()
            ?: return null
        val updated = current.copy(status = ConsentStatus.GRANTED, grantedAtMs = now, revokedAtMs = null)
        consentDao.upsertConsent(ConsentRecordEntity.fromDomain(updated))
        consentDao.insertAuditLog(
            AuditLogEntity(
                id = "aud_${UUID.randomUUID().toString().take(8)}",
                patientId = patientId,
                actor = actorName,
                action = "CONSENT_GRANTED",
                resourceType = updated.scopes.joinToString(", ") { it.name },
                details = "Approved ${updated.recipientName} (${updated.accessType.label})",
                timestampMs = now
            )
        )
        return updated
    }

    suspend fun denyConsent(consentId: String, patientId: String, actorName: String): ConsentRecord? {
        val now = timeProvider()
        val current = consentDao.getConsentsForPatient(patientId).firstOrNull { it.id == consentId }?.toDomain()
            ?: return null
        val updated = current.copy(status = ConsentStatus.DENIED)
        consentDao.upsertConsent(ConsentRecordEntity.fromDomain(updated))
        consentDao.insertAuditLog(
            AuditLogEntity(
                id = "aud_${UUID.randomUUID().toString().take(8)}",
                patientId = patientId,
                actor = actorName,
                action = "CONSENT_DENIED",
                resourceType = updated.scopes.joinToString(", ") { it.name },
                details = "Denied request from ${updated.recipientName}",
                timestampMs = now
            )
        )
        return updated
    }

    suspend fun revokeConsent(consentId: String, patientId: String, actorName: String): ConsentRecord? {
        val now = timeProvider()
        val current = consentDao.getConsentsForPatient(patientId).firstOrNull { it.id == consentId }?.toDomain()
            ?: return null
        val updated = current.copy(status = ConsentStatus.REVOKED, revokedAtMs = now)
        consentDao.upsertConsent(ConsentRecordEntity.fromDomain(updated))
        consentDao.insertAuditLog(
            AuditLogEntity(
                id = "aud_${UUID.randomUUID().toString().take(8)}",
                patientId = patientId,
                actor = actorName,
                action = "CONSENT_REVOKED",
                resourceType = updated.scopes.joinToString(", ") { it.name },
                details = "Revoked access for ${updated.recipientName}",
                timestampMs = now
            )
        )
        return updated
    }

    /**
     * Checks whether a given requester may read a specific scope for [targetPatientId].
     * Enforces patient ownership + verified consent expiration/revocation rules.
     */
    suspend fun canAccessScope(
        authenticatedPatientId: String?,
        targetPatientId: String,
        requesterIdentifier: String,
        scope: ConsentScope
    ): Boolean {
        if (PatientIdGenerator.canAccessPatientRecords(authenticatedPatientId, targetPatientId, false)) {
            return true
        }
        val now = timeProvider()
        val consents = getConsents(targetPatientId)
        val match = consents.firstOrNull { consent ->
            consent.recipientIdentifier.equals(requesterIdentifier, ignoreCase = true) &&
                consent.isCurrentlyActive(now) &&
                consent.scopes.contains(scope)
        } ?: return false

        if (match.accessType == ConsentAccessType.ONE_TIME) {
            // Consume one-time consent after verification
            val consumed = match.copy(status = ConsentStatus.EXPIRED, expiresAtMs = now)
            consentDao.upsertConsent(ConsentRecordEntity.fromDomain(consumed))
            consentDao.insertAuditLog(
                AuditLogEntity(
                    id = "aud_${UUID.randomUUID().toString().take(8)}",
                    patientId = targetPatientId,
                    actor = match.recipientName,
                    action = "ONE_TIME_ACCESS_CONSUMED",
                    resourceType = scope.name,
                    details = "One-time access fulfilled for ${match.recipientName}",
                    timestampMs = now
                )
            )
        }
        return true
    }

    suspend fun seedDemoConsentsIfNeeded(patientId: String) {
        if (consentDao.getConsentsForPatient(patientId).isNotEmpty()) return
        val now = timeProvider()
        val demoConsents = listOf(
            ConsentRecord(
                id = "cns_demo_1",
                patientId = patientId,
                recipientName = "Dr. S. Kavitha, MD (Nephrology)",
                recipientType = "Doctor",
                recipientIdentifier = "TNMC-DOC-44812",
                scopes = listOf(ConsentScope.TIMELINE, ConsentScope.LABS, ConsentScope.MEDICATIONS, ConsentScope.DIETARY),
                purpose = "Scheduled Nephrology & Creatinine follow-up review",
                accessType = ConsentAccessType.RECURRING,
                status = ConsentStatus.GRANTED,
                requestedAtMs = now - 3L * 24 * 60 * 60 * 1000,
                grantedAtMs = now - 3L * 24 * 60 * 60 * 1000,
                expiresAtMs = now + 30L * 24 * 60 * 60 * 1000
            ),
            ConsentRecord(
                id = "cns_demo_2",
                patientId = patientId,
                recipientName = "Apollo Diagnostics — Adyar Lab",
                recipientType = "Laboratory",
                recipientIdentifier = "TN-LAB-0891",
                scopes = listOf(ConsentScope.LABS),
                purpose = "Verify prior HbA1c & Serum Creatinine baseline",
                accessType = ConsentAccessType.ONE_TIME,
                status = ConsentStatus.PENDING,
                requestedAtMs = now - 4L * 60 * 60 * 1000,
                expiresAtMs = now + 7L * 24 * 60 * 60 * 1000
            )
        )
        consentDao.upsertAllConsents(demoConsents.map { ConsentRecordEntity.fromDomain(it) })
        consentDao.insertAuditLog(
            AuditLogEntity(
                id = "aud_demo_1",
                patientId = patientId,
                actor = "Arun Kumar",
                action = "CONSENT_GRANTED",
                resourceType = "TIMELINE, LABS, MEDICATIONS, DIETARY",
                details = "Approved Dr. S. Kavitha, MD for 30-day specialist follow-up",
                timestampMs = now - 3L * 24 * 60 * 60 * 1000
            )
        )
    }
}
