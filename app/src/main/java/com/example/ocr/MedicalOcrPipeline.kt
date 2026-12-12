package com.example.ocr

import android.graphics.Bitmap
import com.example.data.ExtractedBiomarker
import com.example.data.ExtractedDocumentData
import com.example.data.ExtractedMedication
import com.example.data.MedicalEvent
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

enum class DocumentCategory(val label: String, val isMedical: Boolean, val isReadable: Boolean) {
    PRESCRIPTION("Medical Prescription", true, true),
    LAB_REPORT("Laboratory Report", true, true),
    DISCHARGE_SUMMARY("Discharge Summary", true, true),
    MEDICAL_CERTIFICATE("Medical Certificate", true, true),
    DIAGNOSTIC_REPORT("Diagnostic Report", true, true),
    HOSPITAL_DOCUMENT("Hospital Document", true, true),
    OTHER_MEDICAL("Other Medical Document", true, true),
    NON_MEDICAL("Non-Medical Image", false, true),
    UNREADABLE("Unreadable / Unclear Image", false, false)
}

object DuplicateRecordDetector {
    fun findPotentialDuplicate(
        candidate: ExtractedDocumentData,
        existingEvents: List<MedicalEvent>
    ): MedicalEvent? {
        if (!candidate.isMedicalDocument || !candidate.isReadable) return null
        val candidateTitleNorm = normalizeTokens(candidate.title)
        val candidateSourceNorm = normalizeTokens(candidate.doctorOrClinic)
        val candidateDateNorm = candidate.date.trim().lowercase()

        for (event in existingEvents) {
            val eventTitleNorm = normalizeTokens(event.title)
            val eventSourceNorm = normalizeTokens(event.source)
            val eventDateNorm = event.date.trim().lowercase()

            val sameDate = candidateDateNorm.isNotBlank() && eventDateNorm == candidateDateNorm
            val titleJaccard = jaccardSimilarity(candidateTitleNorm, eventTitleNorm)
            val sourceJaccard = jaccardSimilarity(candidateSourceNorm, eventSourceNorm)

            if ((titleJaccard >= 0.72 && (sameDate || sourceJaccard >= 0.5)) ||
                (sameDate && titleJaccard >= 0.55 && sourceJaccard >= 0.55)
            ) {
                return event
            }
        }
        return null
    }

    private fun normalizeTokens(text: String): Set<String> {
        return text.lowercase()
            .replace(Regex("[^a-z0-9 ]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 3 }
            .toSet()
    }

    private fun jaccardSimilarity(a: Set<String>, b: Set<String>): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val intersection = a.intersect(b).size.toDouble()
        val union = a.union(b).size.toDouble()
        return if (union == 0.0) 0.0 else intersection / union
    }
}

object MedicalOcrPipeline {

    private val medicalKeywords = listOf(
        "rx", "prescription", "tab.", "tablet", "capsule", "cap.", "syrup", "inj.", "dosage",
        "mg", "mcg", "ml", "bd", "od", "tds", "hs", "diagnosis", "patient", "dr.", "doctor",
        "physician", "clinic", "hospital", "medical", "uhid", "suk-", "opd", "ipd",
        "lab", "laboratory", "pathology", "biochemistry", "hematology", "creatinine",
        "hba1c", "glucose", "cholesterol", "egfr", "hemoglobin", "platelet", "thyroid",
        "tsh", "reference range", "discharge summary", "admission", "fitness", "certificate",
        "radiology", "x-ray", "ultrasound", "mri", "ct scan", "ecg", "echo", "vitals", "bp"
    )

    suspend fun recognizeAndExtract(
        bitmap: Bitmap,
        localImageUri: String = ""
    ): ExtractedDocumentData {
        val rawText = runMlKitTextRecognition(bitmap)
        return analyzeText(rawText, localImageUri)
    }

    private suspend fun runMlKitTextRecognition(bitmap: Bitmap): String =
        suspendCancellableCoroutine { cont ->
            try {
                val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                val inputImage = InputImage.fromBitmap(bitmap, 0)
                recognizer.process(inputImage)
                    .addOnSuccessListener { visionText ->
                        if (cont.isActive) cont.resume(visionText.text ?: "")
                    }
                    .addOnFailureListener {
                        if (cont.isActive) cont.resume("")
                    }
            } catch (_: Throwable) {
                if (cont.isActive) cont.resume("")
            }
        }

    fun analyzeText(rawText: String, localImageUri: String = ""): ExtractedDocumentData {
        val cleaned = rawText.trim()
        val alnumCount = cleaned.count { it.isLetterOrDigit() }
        val lines = cleaned.lines().map { it.trim() }.filter { it.isNotBlank() }

        // 1. Readability check
        if (cleaned.length < 18 || alnumCount < 12 || lines.size < 2) {
            return ExtractedDocumentData(
                documentType = DocumentCategory.UNREADABLE.label,
                title = "Unreadable / Unclear Image",
                doctorOrClinic = "Unverified",
                date = "",
                clinicalSummary = "Unable to read sufficient text from this image. It may be blurry, too dark, blank, or low resolution.",
                findings = listOf("Retake in bright light holding the camera steady over the full page."),
                prescribedMeds = emptyList(),
                labBiomarkers = emptyList(),
                doctorAdvice = "Re-scan or choose a clearer photo before saving.",
                allergyWarnings = emptyList(),
                isMedicalDocument = false,
                isReadable = false,
                confidenceScore = 0.1f,
                uncertainFields = listOf("Full Document"),
                rawOcrText = cleaned,
                localImageUri = localImageUri
            )
        }

        val lower = cleaned.lowercase()
        val medicalHits = medicalKeywords.count { kw -> lower.contains(kw) }

        // 2. Non-medical classification check
        if (medicalHits < 2) {
            return ExtractedDocumentData(
                documentType = DocumentCategory.NON_MEDICAL.label,
                title = "Non-Medical Photo Detected",
                doctorOrClinic = "Not a Clinical Source",
                date = "",
                clinicalSummary = "This image does not appear to contain clinical prescriptions, diagnostic reports, or hospital documentation.",
                findings = listOf("Detected text preview: ${cleaned.take(120)}${if (cleaned.length > 120) "..." else ""}"),
                prescribedMeds = emptyList(),
                labBiomarkers = emptyList(),
                doctorAdvice = "Only verified healthcare documents should be saved to your SUKAM Medical Timeline.",
                allergyWarnings = emptyList(),
                isMedicalDocument = false,
                isReadable = true,
                confidenceScore = 0.25f,
                uncertainFields = listOf("Medical Classification"),
                rawOcrText = cleaned,
                localImageUri = localImageUri
            )
        }

        // 3. Classify Medical Category
        val category = classifyCategory(lower)

        // 4. Extract Fields
        val doctorOrClinic = extractDoctorOrClinic(lines)
        val extractedDate = extractDate(cleaned)
        val medications = extractMedications(lines)
        val biomarkers = extractBiomarkers(lines)
        val allergies = extractAllergies(lines)

        val uncertain = mutableListOf<String>()
        if (doctorOrClinic == "Unclear Source (Verify)") uncertain.add("Doctor / Clinic")
        if (extractedDate == "Verify Date") uncertain.add("Document Date")
        if (category == DocumentCategory.PRESCRIPTION && medications.isEmpty()) uncertain.add("Medications List")
        if (category == DocumentCategory.LAB_REPORT && biomarkers.isEmpty()) uncertain.add("Lab Biomarker Values")

        val title = buildTitle(category, lines, biomarkers, medications)
        val findings = buildFindings(lines, biomarkers, medications, category)
        val confidence = computeConfidence(medicalHits, medications.size, biomarkers.size, uncertain.size)

        val summary = buildString {
            append("${category.label} processed via SUKAM on-device OCR. ")
            if (medications.isNotEmpty()) append("${medications.size} medication entry(ies) detected. ")
            if (biomarkers.isNotEmpty()) append("${biomarkers.size} lab biomarker(s) parsed. ")
            if (uncertain.isNotEmpty()) {
                append("Please review highlighted fields before saving: ${uncertain.joinToString(", ")}.")
            } else {
                append("Review details and confirm to store in your chronological record.")
            }
        }

        val adviceLines = lines.filter { line ->
            val l = line.lowercase()
            l.contains("advice") || l.contains("avoid") || l.contains("hydration") ||
                l.contains("follow-up") || l.contains("follow up") || l.contains("repeat") ||
                l.contains("note:") || l.contains("diet")
        }.take(3)

        return ExtractedDocumentData(
            documentType = category.label,
            title = title,
            doctorOrClinic = doctorOrClinic,
            date = extractedDate,
            clinicalSummary = summary,
            findings = findings,
            prescribedMeds = medications,
            labBiomarkers = biomarkers,
            doctorAdvice = adviceLines.joinToString(" ").ifBlank { "Follow your physician's printed instructions." },
            allergyWarnings = allergies,
            isMedicalDocument = true,
            isReadable = true,
            confidenceScore = confidence,
            uncertainFields = uncertain,
            rawOcrText = cleaned,
            localImageUri = localImageUri
        )
    }

    private fun classifyCategory(lower: String): DocumentCategory {
        return when {
            lower.contains("discharge summary") || (lower.contains("admission") && lower.contains("discharge")) ->
                DocumentCategory.DISCHARGE_SUMMARY
            lower.contains("medical certificate") || lower.contains("fitness certificate") || lower.contains("unfit for duty") ->
                DocumentCategory.MEDICAL_CERTIFICATE
            lower.contains("reference range") || lower.contains("biochemistry") || lower.contains("pathology") ||
                lower.contains("hba1c") || lower.contains("creatinine") || lower.contains("hematology") ||
                lower.contains("lab report") || lower.contains("laboratory") ->
                DocumentCategory.LAB_REPORT
            lower.contains("mri") || lower.contains("ct scan") || lower.contains("ultrasound") ||
                lower.contains("echocardiogram") || lower.contains("ecg") || lower.contains("radiology") ||
                lower.contains("x-ray") ->
                DocumentCategory.DIAGNOSTIC_REPORT
            lower.contains("rx") || lower.contains("prescription") || lower.contains("tab.") ||
                lower.contains("tablet") || lower.contains("capsule") ->
                DocumentCategory.PRESCRIPTION
            lower.contains("hospital") || lower.contains("opd") || lower.contains("ipd") ->
                DocumentCategory.HOSPITAL_DOCUMENT
            else -> DocumentCategory.OTHER_MEDICAL
        }
    }

    private fun extractDoctorOrClinic(lines: List<String>): String {
        val doctorLine = lines.firstOrNull {
            it.contains("Dr.", ignoreCase = true) || it.contains("Physician", ignoreCase = true)
        }
        val hospitalLine = lines.firstOrNull {
            val l = it.lowercase()
            l.contains("hospital") || l.contains("clinic") || l.contains("diagnostics") ||
                l.contains("medical college") || l.contains("health centre") || l.contains("pharmacy")
        }
        return when {
            doctorLine != null && hospitalLine != null && doctorLine != hospitalLine ->
                "${doctorLine.take(45)} (${hospitalLine.take(40)})"
            doctorLine != null -> doctorLine.take(70)
            hospitalLine != null -> hospitalLine.take(70)
            else -> "Unclear Source (Verify)"
        }
    }

    private fun extractDate(text: String): String {
        val patterns = listOf(
            Regex("""\b\d{1,2}[/-]\d{1,2}[/-]\d{2,4}\b"""),
            Regex("""\b(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\s+\d{1,2},?\s+\d{4}\b""", RegexOption.IGNORE_CASE),
            Regex("""\b\d{1,2}\s+(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\s+\d{4}\b""", RegexOption.IGNORE_CASE)
        )
        for (p in patterns) {
            val match = p.find(text)
            if (match != null) return match.value
        }
        return "Verify Date"
    }

    private fun extractMedications(lines: List<String>): List<ExtractedMedication> {
        val meds = mutableListOf<ExtractedMedication>()
        val medPattern = Regex("""(?i)(?:Tab\.?|Cap\.?|Syrup|Inj\.?|\d+\.)?\s*([A-Za-z][A-Za-z0-9 \-]{2,36}?)\s+(\d+(?:\.\d+)?\s*(?:mg|mcg|g|ml|IU))\b(.*)""")

        for (i in lines.indices) {
            val line = lines[i]
            val match = medPattern.find(line)
            if (match != null) {
                val rawName = match.groupValues[1].trim().removePrefix(".").trim()
                val lowerName = rawName.lowercase()
                // Skip biomarker lines that contain mg/dL etc.
                if (lowerName.contains("creatinine") || lowerName.contains("glucose") ||
                    lowerName.contains("sugar") || lowerName.contains("urea") ||
                    lowerName.contains("cholesterol") || lowerName.contains("reference")
                ) {
                    continue
                }
                val dosage = match.groupValues[2].trim()
                val trailing = (match.groupValues[3] + " " + (lines.getOrNull(i + 1) ?: "")).trim()
                val frequency = when {
                    trailing.contains("twice", ignoreCase = true) || trailing.contains("BD", ignoreCase = false) || trailing.contains("1-0-1") -> "Twice daily"
                    trailing.contains("thrice", ignoreCase = true) || trailing.contains("TDS", ignoreCase = false) || trailing.contains("1-1-1") -> "Three times daily"
                    trailing.contains("bedtime", ignoreCase = true) || trailing.contains("HS", ignoreCase = false) || trailing.contains("0-0-1") -> "Once daily at bedtime"
                    trailing.contains("once", ignoreCase = true) || trailing.contains("OD", ignoreCase = false) || trailing.contains("1-0-0") -> "Once daily"
                    else -> "As directed"
                }
                val durationMatch = Regex("""(?i)\bfor\s+\d+\s+(?:days?|weeks?|months?)\b""").find(trailing)
                meds.add(
                    ExtractedMedication(
                        name = rawName,
                        dosage = dosage,
                        frequency = frequency,
                        instructions = trailing.take(80).ifBlank { "Follow physician instructions" },
                        duration = durationMatch?.value ?: ""
                    )
                )
            }
        }
        return meds.distinctBy { it.name.lowercase() }
    }

    private fun extractBiomarkers(lines: List<String>): List<ExtractedBiomarker> {
        val results = mutableListOf<ExtractedBiomarker>()
        val bioPattern = Regex(
            """(?i)([A-Za-z][A-Za-z0-9 ()/%-]{2,34}?)\s*[:=\-]?\s+(\d+(?:\.\d+)?)\s*(mg/dL|mL/min|%|mmHg|g/dL|U/L|mEq/L)(?=\s|$|[,;.)\]])(.*)"""
        )
        for (line in lines) {
            val match = bioPattern.find(line) ?: continue
            val name = match.groupValues[1].trim().trimEnd(':', '-', '=')
            val value = match.groupValues[2].trim()
            val unit = match.groupValues[3].trim()
            val rest = match.groupValues[4].trim()
            val status = when {
                rest.contains("ELEVATED", ignoreCase = true) || rest.contains("HIGH", ignoreCase = true) -> "Elevated"
                rest.contains("ATTENTION", ignoreCase = true) || rest.contains("LOW", ignoreCase = true) ||
                    rest.contains("MODERATE", ignoreCase = true) || rest.contains("ABNORMAL", ignoreCase = true) -> "Attention"
                else -> "Normal"
            }
            val refMatch = Regex("""\b\d+(?:\.\d+)?\s*[-–]\s*\d+(?:\.\d+)?\b|[<>]\s*\d+(?:\.\d+)?""").find(rest)
            results.add(
                ExtractedBiomarker(
                    testName = name,
                    value = value,
                    unit = unit,
                    referenceRange = refMatch?.value ?: "See Lab Ref",
                    status = status
                )
            )
        }
        return results
    }

    private fun extractAllergies(lines: List<String>): List<String> {
        return lines.filter {
            it.contains("allergy", ignoreCase = true) || it.contains("allergies", ignoreCase = true) ||
                it.contains("avoid nsaid", ignoreCase = true) || it.contains("contraindication", ignoreCase = true)
        }.take(3)
    }

    private fun buildTitle(
        category: DocumentCategory,
        lines: List<String>,
        biomarkers: List<ExtractedBiomarker>,
        medications: List<ExtractedMedication>
    ): String {
        return when (category) {
            DocumentCategory.PRESCRIPTION -> {
                if (medications.isNotEmpty()) "${category.label}: ${medications.take(2).joinToString(" + ") { it.name }}"
                else category.label
            }
            DocumentCategory.LAB_REPORT -> {
                if (biomarkers.isNotEmpty()) "${category.label}: ${biomarkers.take(2).joinToString(", ") { it.testName }}"
                else category.label
            }
            else -> lines.firstOrNull { it.length in 10..55 } ?: category.label
        }
    }

    private fun buildFindings(
        lines: List<String>,
        biomarkers: List<ExtractedBiomarker>,
        medications: List<ExtractedMedication>,
        category: DocumentCategory
    ): List<String> {
        val list = mutableListOf<String>()
        biomarkers.take(4).forEach { b ->
            list.add("${b.testName}: ${b.value} ${b.unit} [${b.status}]")
        }
        medications.take(4).forEach { m ->
            list.add("${m.name} ${m.dosage} (${m.frequency})")
        }
        if (list.isEmpty()) {
            lines.filter { it.length > 14 }.take(4).forEach { list.add(it.take(90)) }
        }
        if (list.isEmpty()) list.add("${category.label} extracted")
        return list
    }

    private fun computeConfidence(hits: Int, medCount: Int, bioCount: Int, uncertainCount: Int): Float {
        val base = 0.55f + (hits.coerceAtMost(8) * 0.04f) + ((medCount + bioCount).coerceAtMost(4) * 0.04f)
        val penalty = uncertainCount * 0.1f
        return (base - penalty).coerceIn(0.35f, 0.98f)
    }
}
