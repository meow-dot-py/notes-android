package dev.nestorida.notes.vault

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom

enum class TriggerMatch {
    NONE,
    FIRST_TIME_SETUP,
    UNLOCK_VAULT
}

class VaultTriggerManager(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isConfigured(): Boolean = prefs.getBoolean(KEY_CONFIGURED, false)

    fun checkTrigger(rawQuery: String): TriggerMatch {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return TriggerMatch.NONE

        if (!isConfigured()) {
            return if (trimmed.equals(BOOTSTRAP_CODE, ignoreCase = true)) {
                TriggerMatch.FIRST_TIME_SETUP
            } else {
                TriggerMatch.NONE
            }
        }

        val saltB64 = prefs.getString(KEY_SALT, null) ?: return TriggerMatch.NONE
        val expectedHashB64 = prefs.getString(KEY_HASH, null) ?: return TriggerMatch.NONE
        val salt = Base64.decode(saltB64, Base64.NO_WRAP)
        val expectedHash = Base64.decode(expectedHashB64, Base64.NO_WRAP)
        val actualHash = hashCode(salt, trimmed)

        return if (MessageDigest.isEqual(actualHash, expectedHash)) {
            TriggerMatch.UNLOCK_VAULT
        } else {
            TriggerMatch.NONE
        }
    }

    fun setTriggerCode(newCode: String) {
        val clean = newCode.trim()
        require(clean.length >= 2) { "Code must be at least 2 characters" }
        require(!clean.equals(BOOTSTRAP_CODE, ignoreCase = true)) { "Choose a different secret code" }

        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = hashCode(salt, clean)

        prefs.edit()
            .putBoolean(KEY_CONFIGURED, true)
            .putString(KEY_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(KEY_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
            .apply()
    }

    private fun hashCode(salt: ByteArray, code: String): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        digest.update(code.toByteArray(Charsets.UTF_8))
        return digest.digest()
    }

    companion object {
        private const val PREFS_NAME = "notes_vault_meta"
        private const val KEY_CONFIGURED = "trigger_configured"
        private const val KEY_SALT = "trigger_salt"
        private const val KEY_HASH = "trigger_hash"
        const val BOOTSTRAP_CODE = ":setup"
    }
}
