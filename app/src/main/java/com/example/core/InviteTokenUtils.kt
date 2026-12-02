package com.example.core

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

object InviteTokenUtils {
    private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val secureRandom = SecureRandom()

    /**
     * Generates an unguessable human-shareable secret invite code (e.g. "FF-9K4P-X7M2-Q8R5").
     * Entropy: 12 chars from 32-char alphabet = 60 bits, hashed with SHA-256 for storage/lookup.
     */
    fun generateInviteCode(): String {
        val raw = buildString {
            repeat(12) {
                append(CODE_ALPHABET[secureRandom.nextInt(CODE_ALPHABET.length)])
            }
        }
        return "FF-${raw.substring(0, 4)}-${raw.substring(4, 8)}-${raw.substring(8, 12)}"
    }

    fun normalizeInviteCode(input: String): String {
        return input.trim().uppercase(Locale.US)
    }

    fun sha256Hex(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(value.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    /**
     * Deterministic Firestore document ID derived from SHA-256 of normalized invite code.
     * Matches firestore.rules isValidId() regex ^[a-zA-Z0-9_\-]+$ and 1..128 size.
     */
    fun inviteIdFromCode(rawCode: String): String {
        val normalized = normalizeInviteCode(rawCode)
        return "inv_${sha256Hex(normalized).take(32)}"
    }

    fun tokenHashFromCode(rawCode: String): String {
        return sha256Hex(normalizeInviteCode(rawCode))
    }

    fun isValidFamilyName(name: String): Boolean {
        val trimmed = name.trim()
        return trimmed.length in 2..60
    }

    fun isValidFamilyDescription(description: String): Boolean {
        return description.trim().length <= 240
    }

    fun isValidEmailOrBlank(email: String): Boolean {
        val trimmed = email.trim()
        if (trimmed.isEmpty()) return true
        return trimmed.length <= 254 &&
            trimmed.contains('@') &&
            trimmed.indexOf('@') > 0 &&
            trimmed.indexOf('.', trimmed.indexOf('@')) > trimmed.indexOf('@') + 1
    }
}
