package com.example.security

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class PasswordStrengthResult(
    val isValid: Boolean,
    val score: Int, // 0..4
    val label: String,
    val guidance: String
)

object SecurityUtils {
    private val secureRandom = SecureRandom()
    private const val PBKDF2_ITERATIONS = 10000
    private const val PBKDF2_KEY_LENGTH = 256

    fun generateSalt(): String {
        val bytes = ByteArray(16)
        secureRandom.nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun hashPassword(password: String, saltBase64: String): String {
        val salt = try {
            Base64.decode(saltBase64, Base64.NO_WRAP)
        } catch (_: Exception) {
            saltBase64.toByteArray(Charsets.UTF_8)
        }
        return try {
            val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, PBKDF2_KEY_LENGTH)
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val hash = factory.generateSecret(spec).encoded
            Base64.encodeToString(hash, Base64.NO_WRAP)
        } catch (_: Exception) {
            // Fallback only if PBKDF2 provider is unavailable
            val digest = MessageDigest.getInstance("SHA-256")
            digest.update(salt)
            val hash = digest.digest(password.toByteArray(Charsets.UTF_8))
            Base64.encodeToString(hash, Base64.NO_WRAP)
        }
    }

    fun verifyPassword(password: String, saltBase64: String, expectedHash: String): Boolean {
        if (password.isBlank() || expectedHash.isBlank()) return false
        val actualHash = hashPassword(password, saltBase64)
        return MessageDigest.isEqual(
            actualHash.toByteArray(Charsets.UTF_8),
            expectedHash.toByteArray(Charsets.UTF_8)
        )
    }

    fun generateSessionToken(): String {
        val bytes = ByteArray(32)
        secureRandom.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun generateNumericOtp(digits: Int = 6): String {
        val sb = StringBuilder(digits)
        repeat(digits) {
            sb.append(secureRandom.nextInt(10))
        }
        return sb.toString()
    }

    fun validatePasswordStrength(password: String): PasswordStrengthResult {
        if (password.length < 8) {
            return PasswordStrengthResult(
                isValid = false,
                score = 1,
                label = "Too short",
                guidance = "Password must be at least 8 characters with letters and numbers."
            )
        }
        var score = 1
        if (password.any { it.isUpperCase() } && password.any { it.isLowerCase() }) score++
        if (password.any { it.isDigit() }) score++
        if (password.any { !it.isLetterOrDigit() } || password.length >= 12) score++

        val hasLetter = password.any { it.isLetter() }
        val hasDigit = password.any { it.isDigit() }
        val isValid = password.length >= 8 && hasLetter && hasDigit
        val label = when {
            !isValid -> "Weak"
            score >= 4 -> "Strong"
            score == 3 -> "Good"
            else -> "Fair"
        }
        val guidance = if (isValid) {
            "Meets SUKAM account security requirements."
        } else {
            "Include at least one letter and one number (8+ characters)."
        }
        return PasswordStrengthResult(isValid = isValid, score = score, label = label, guidance = guidance)
    }

    fun isValidEmail(email: String): Boolean {
        val trimmed = email.trim()
        if (trimmed.isBlank()) return false
        val regex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
        return regex.matches(trimmed)
    }

    fun normalizePhone(phone: String): String {
        val digits = phone.filter { it.isDigit() }
        return when {
            digits.length == 10 -> "+91 $digits"
            digits.length == 12 && digits.startsWith("91") -> "+91 ${digits.substring(2)}"
            else -> phone.trim()
        }
    }

    fun isValidIndianMobile(phone: String): Boolean {
        val digits = phone.filter { it.isDigit() }
        val tenDigits = when {
            digits.length == 10 -> digits
            digits.length == 12 && digits.startsWith("91") -> digits.substring(2)
            else -> return false
        }
        return tenDigits.first() in '6'..'9'
    }

    fun calculateAgeFromDob(dob: String): Int? {
        val formats = listOf("dd/MM/yyyy", "yyyy-MM-dd", "dd-MM-yyyy", "MMM dd, yyyy")
        for (pattern in formats) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
                val date = sdf.parse(dob.trim()) ?: continue
                val birthCal = Calendar.getInstance().apply { time = date }
                val today = Calendar.getInstance()
                if (birthCal.after(today)) return null
                var age = today.get(Calendar.YEAR) - birthCal.get(Calendar.YEAR)
                if (today.get(Calendar.DAY_OF_YEAR) < birthCal.get(Calendar.DAY_OF_YEAR)) {
                    age--
                }
                return age.coerceIn(0, 125)
            } catch (_: Exception) {
            }
        }
        return null
    }
}
