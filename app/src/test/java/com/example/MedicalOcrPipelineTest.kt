package com.example

import com.example.data.ExtractedDocumentData
import com.example.data.MedicalEvent
import com.example.ocr.DocumentCategory
import com.example.ocr.DuplicateRecordDetector
import com.example.ocr.MedicalOcrPipeline
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MedicalOcrPipelineTest {

    @Test
    fun `prescription text extracts medications doctor date cleanly`() {
        val sampleRx = """
            Rajiv Gandhi Govt General Hospital, Chennai
            Dr. S. Kavitha, MD
            Date: 14/09/2026
            Rx Prescription for Patient: Arun Kumar
            Tab. Metformin 500 mg Twice daily for 30 days
            Tab. Atorvastatin 10 mg Once daily at bedtime
        """.trimIndent()

        val result = MedicalOcrPipeline.analyzeText(sampleRx)
        assertTrue(result.isMedicalDocument)
        assertTrue(result.isReadable)
        assertEquals(DocumentCategory.PRESCRIPTION.label, result.documentType)
        assertTrue(result.prescribedMeds.any { it.name.contains("Metformin", ignoreCase = true) })
        assertTrue(result.doctorOrClinic.contains("Kavitha", ignoreCase = true) || result.doctorOrClinic.contains("Hospital", ignoreCase = true))
        assertEquals("14/09/2026", result.date)
    }

    @Test
    fun `lab report text classifies and extracts biomarkers`() {
        val sampleLab = """
            King Institute Biochemistry Laboratory
            Date: 05-10-2026
            Reference Range Report
            Serum Creatinine: 1.6 mg/dL
            HbA1c: 7.4 %
            Fasting Blood Glucose: 138 mg/dL
        """.trimIndent()

        val result = MedicalOcrPipeline.analyzeText(sampleLab)
        assertTrue(result.isMedicalDocument)
        assertTrue(result.isReadable)
        assertEquals(DocumentCategory.LAB_REPORT.label, result.documentType)
        assertTrue(result.labBiomarkers.isNotEmpty())
        assertTrue(result.labBiomarkers.any { it.testName.contains("Creatinine", ignoreCase = true) })
    }

    @Test
    fun `non medical and unreadable images are rejected safely`() {
        val groceryReceipt = """
            SUPERMARKET GROCERY BILL
            Fresh Tomatoes 1kg 40.00
            Cooking Oil 1L 165.00
            Thank you for shopping with us!
        """.trimIndent()
        val nonMed = MedicalOcrPipeline.analyzeText(groceryReceipt)
        assertFalse(nonMed.isMedicalDocument)
        assertEquals(DocumentCategory.NON_MEDICAL.label, nonMed.documentType)

        val blurry = "abc\n12"
        val unreadable = MedicalOcrPipeline.analyzeText(blurry)
        assertFalse(unreadable.isReadable)
        assertFalse(unreadable.isMedicalDocument)
        assertEquals(DocumentCategory.UNREADABLE.label, unreadable.documentType)
    }

    @Test
    fun `duplicate record detector catches similar timeline entries`() {
        val existing = listOf(
            MedicalEvent(
                id = "evt_1",
                date = "14/09/2026",
                type = "Prescription",
                title = "Medical Prescription Renewal Cardiology",
                finding = "Metformin 500mg",
                source = "Dr. Kavitha Hospital",
                relatedCondition = "Diabetes"
            )
        )

        val duplicateCandidate = ExtractedDocumentData(
            documentType = "Medical Prescription",
            title = "Medical Prescription Renewal Cardiology",
            doctorOrClinic = "Dr. Kavitha Hospital",
            date = "14/09/2026",
            clinicalSummary = "Refill",
            findings = listOf("Metformin"),
            isMedicalDocument = true,
            isReadable = true
        )
        assertNotNull(DuplicateRecordDetector.findPotentialDuplicate(duplicateCandidate, existing))

        val distinctCandidate = duplicateCandidate.copy(
            title = "Comprehensive Thyroid Function Panel",
            date = "22/10/2026",
            doctorOrClinic = "Apollo Diagnostics"
        )
        assertNull(DuplicateRecordDetector.findPotentialDuplicate(distinctCandidate, existing))
    }
}
