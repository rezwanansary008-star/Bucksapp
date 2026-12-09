package com.rezwan.chat.util

import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object ValidationUtils {

    const val MAX_DISPLAY_NAME = 60
    const val MAX_BIO = 160
    const val MAX_MESSAGE = 2000
    const val MAX_GROUP_NAME = 60
    const val MAX_STATUS_TEXT = 500
    const val STATUS_EXPIRY_HOURS = 24L

    fun sanitizeSingleLine(input: String, maxLength: Int): String {
        return input
            .replace("\r", " ")
            .replace("\n", " ")
            .trim()
            .take(maxLength)
    }

    fun sanitizeMultiline(input: String, maxLength: Int): String {
        return input.trim().take(maxLength)
    }

    fun isValidEmail(email: String): Boolean {
        val trimmed = email.trim()
        return trimmed.length in 5..254 &&
            Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$").matches(trimmed)
    }

    fun sha256Email(email: String): String {
        val normalized = email.trim().lowercase(Locale.US)
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(normalized.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun deriveHandle(email: String?, displayName: String, uid: String): String {
        val raw = email?.substringBefore("@")?.lowercase(Locale.US)
            ?: displayName.lowercase(Locale.US)
        val cleaned = raw.replace(Regex("[^a-z0-9_.]"), "")
            .trim('.')
            .take(24)
        val suffix = uid.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "").take(4).ifEmpty { "01" }
        val candidate = if (cleaned.length >= 2) "${cleaned}_$suffix" else "user_$suffix"
        return candidate.take(32)
    }

    fun sanitizeHandle(input: String): String {
        return input.trim()
            .lowercase(Locale.US)
            .removePrefix("@")
            .replace(Regex("[^a-z0-9_.]"), "")
            .take(32)
    }

    fun deterministicChatId(uidA: String, uidB: String): String {
        require(uidA.isNotBlank() && uidB.isNotBlank() && uidA != uidB) {
            "Chat participants must be two distinct non-empty user IDs."
        }
        return if (uidA < uidB) "${uidA}_${uidB}" else "${uidB}_${uidA}"
    }

    fun isStatusActive(expiresAtMillis: Long, nowMillis: Long = System.currentTimeMillis()): Boolean {
        return expiresAtMillis > nowMillis
    }

    fun formatRelativeTime(timestampMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        if (timestampMillis <= 0L) return ""
        val diff = (nowMillis - timestampMillis).coerceAtLeast(0L)
        val minutes = TimeUnit.MILLISECONDS.toMinutes(diff)
        val hours = TimeUnit.MILLISECONDS.toHours(diff)
        return when {
            minutes < 1 -> "Just now"
            minutes < 60 -> "${minutes}m ago"
            hours < 24 -> "${hours}h ago"
            else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timestampMillis))
        }
    }

    fun formatMessageTime(timestampMillis: Long): String {
        if (timestampMillis <= 0L) return ""
        return SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(timestampMillis))
    }

    fun formatExpiryCountdown(expiresAtMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val remaining = expiresAtMillis - nowMillis
        if (remaining <= 0L) return "Expired"
        val hours = TimeUnit.MILLISECONDS.toHours(remaining)
        val minutes = TimeUnit.MILLISECONDS.toMinutes(remaining) % 60
        return when {
            hours > 0 -> "Expires in ${hours}h ${minutes}m"
            minutes > 0 -> "Expires in ${minutes}m"
            else -> "Expires in <1m"
        }
    }

    fun friendlyFirebaseError(throwable: Throwable): String {
        val msg = throwable.message ?: return "Something went wrong. Please try again."
        return when {
            msg.contains("PERMISSION_DENIED", ignoreCase = true) ->
                "You don't have permission for this action."
            msg.contains("UNAVAILABLE", ignoreCase = true) ||
                msg.contains("network", ignoreCase = true) ->
                "Network error. Check your connection and retry."
            msg.contains("NOT_FOUND", ignoreCase = true) ->
                "Requested record was not found."
            else -> msg
        }
    }
}
