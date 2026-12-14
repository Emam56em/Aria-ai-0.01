package com.example.security

import android.content.Context
import android.util.Log
import com.example.model.AiProviderChoice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "EncryptedSecretVault"
private const val PREFS_NAME = "aegis_encrypted_vault_prefs"
private const val KEY_OPENAI = "enc_openai_api_key"
private const val KEY_CLAUDE = "enc_claude_api_key"
private const val PREVIEW_OPENAI = "preview_openai"
private const val PREVIEW_CLAUDE = "preview_claude"

data class SecretVaultStatus(
    val hasOpenAiKey: Boolean = false,
    val openAiMasked: String? = null,
    val hasClaudeKey: Boolean = false,
    val claudeMasked: String? = null,
    val keystoreReady: Boolean = false,
)

class EncryptedSecretVault(
    context: Context,
    private val cipher: AegisCipher = AndroidKeystoreCipher(),
) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _status = MutableStateFlow(readStatus())
    val status: StateFlow<SecretVaultStatus> = _status.asStateFlow()

    fun saveApiKey(provider: AiProviderChoice, rawKey: String): Result<Unit> = runCatching {
        val cleaned = rawKey.trim()
        require(cleaned.length >= 12) { "API key appears too short." }
        val (prefKey, previewKey) = keysFor(provider)
        val encrypted = cipher.encrypt(cleaned)
        val masked = maskKey(cleaned)
        prefs.edit()
            .putString(prefKey, encrypted)
            .putString(previewKey, masked)
            .apply()
        _status.value = readStatus()
    }.onFailure {
        Log.e(TAG, "Failed to encrypt and save key for ${provider.wire}", it)
    }

    fun getApiKey(provider: AiProviderChoice): String? {
        val (prefKey, _) = keysForOrNull(provider) ?: return null
        val encrypted = prefs.getString(prefKey, null)?.takeIf { it.isNotBlank() } ?: return null
        return runCatching {
            cipher.decrypt(encrypted).takeIf { it.isNotBlank() }
        }.onFailure {
            Log.e(TAG, "Failed to decrypt key for ${provider.wire}", it)
        }.getOrNull()
    }

    fun clearApiKey(provider: AiProviderChoice) {
        val (prefKey, previewKey) = keysForOrNull(provider) ?: return
        prefs.edit()
            .remove(prefKey)
            .remove(previewKey)
            .apply()
        _status.value = readStatus()
    }

    fun hasKey(provider: AiProviderChoice): Boolean {
        val (prefKey, _) = keysForOrNull(provider) ?: return false
        return !prefs.getString(prefKey, null).isNullOrBlank()
    }

    fun refreshStatus() {
        _status.value = readStatus()
    }

    private fun readStatus(): SecretVaultStatus {
        val openAiCipher = prefs.getString(KEY_OPENAI, null)
        val claudeCipher = prefs.getString(KEY_CLAUDE, null)
        return SecretVaultStatus(
            hasOpenAiKey = !openAiCipher.isNullOrBlank(),
            openAiMasked = if (!openAiCipher.isNullOrBlank()) prefs.getString(PREVIEW_OPENAI, "••••") else null,
            hasClaudeKey = !claudeCipher.isNullOrBlank(),
            claudeMasked = if (!claudeCipher.isNullOrBlank()) prefs.getString(PREVIEW_CLAUDE, "••••") else null,
            keystoreReady = cipher.isKeyAvailable(),
        )
    }

    private fun keysFor(provider: AiProviderChoice): Pair<String, String> =
        keysForOrNull(provider) ?: error("Provider ${provider.wire} does not store an API key in this vault.")

    private fun keysForOrNull(provider: AiProviderChoice): Pair<String, String>? = when (provider) {
        AiProviderChoice.OPENAI -> KEY_OPENAI to PREVIEW_OPENAI
        AiProviderChoice.CLAUDE -> KEY_CLAUDE to PREVIEW_CLAUDE
        else -> null
    }

    private fun maskKey(raw: String): String {
        if (raw.length <= 10) return "••••${raw.takeLast(3)}"
        return "${raw.take(6)}••••${raw.takeLast(4)}"
    }
}
