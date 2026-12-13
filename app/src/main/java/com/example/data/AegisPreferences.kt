package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AegisLanguage
import com.example.model.PersonaTone
import com.example.model.ReasoningMode
import com.example.model.VoiceEmotion
import com.example.model.VoiceProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.aegisDataStore by preferencesDataStore(name = "aegis_local_prefs")

data class LocalPrefsSnapshot(
    val callSign: String = "কমান্ডার",
    val language: AegisLanguage = AegisLanguage.BN,
    val personaTone: PersonaTone = PersonaTone.WARM,
    val reasoningMode: ReasoningMode = ReasoningMode.BALANCED,
    val speechRate: Float = 0.98f,
    val voiceAutoSpeak: Boolean = true,
    val voiceProfile: VoiceProfile = VoiceProfile.AOEDE,
    val voiceEmotion: VoiceEmotion = VoiceEmotion.EMPATHETIC,
    val wakeWordEnabled: Boolean = false,
    val favoriteApps: Set<String> = emptySet(),
)

class AegisPreferences(private val context: Context) {
    private object Keys {
        val CALL_SIGN = stringPreferencesKey("call_sign")
        val LANGUAGE = stringPreferencesKey("language_code")
        val PERSONA_TONE = stringPreferencesKey("persona_tone")
        val REASONING_MODE = stringPreferencesKey("reasoning_mode")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val VOICE_AUTO_SPEAK = booleanPreferencesKey("voice_auto_speak")
        val VOICE_PROFILE = stringPreferencesKey("voice_profile")
        val VOICE_EMOTION = stringPreferencesKey("voice_emotion")
        val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        val FAVORITE_APPS = stringSetPreferencesKey("favorite_apps")
    }

    val prefsFlow: Flow<LocalPrefsSnapshot> = context.applicationContext.aegisDataStore.data.map { prefs ->
        LocalPrefsSnapshot(
            callSign = prefs[Keys.CALL_SIGN]?.takeIf { it.isNotBlank() } ?: "কমান্ডার",
            language = AegisLanguage.fromCode(prefs[Keys.LANGUAGE]),
            personaTone = PersonaTone.fromWire(prefs[Keys.PERSONA_TONE]),
            reasoningMode = ReasoningMode.fromWire(prefs[Keys.REASONING_MODE]),
            speechRate = (prefs[Keys.SPEECH_RATE] ?: 0.98f).coerceIn(0.75f, 1.35f),
            voiceAutoSpeak = prefs[Keys.VOICE_AUTO_SPEAK] ?: true,
            voiceProfile = VoiceProfile.fromApiName(prefs[Keys.VOICE_PROFILE]),
            voiceEmotion = VoiceEmotion.fromWire(prefs[Keys.VOICE_EMOTION]),
            wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: false,
            favoriteApps = prefs[Keys.FAVORITE_APPS] ?: emptySet(),
        )
    }

    suspend fun updateProfile(
        callSign: String,
        language: AegisLanguage,
        tone: PersonaTone,
        reasoningMode: ReasoningMode,
        voiceAutoSpeak: Boolean,
        voiceProfile: VoiceProfile,
        voiceEmotion: VoiceEmotion,
    ) {
        val safeCallSign = callSign.trim().take(60).ifEmpty { "কমান্ডার" }
        context.applicationContext.aegisDataStore.edit { prefs ->
            prefs[Keys.CALL_SIGN] = safeCallSign
            prefs[Keys.LANGUAGE] = language.code
            prefs[Keys.PERSONA_TONE] = tone.wire
            prefs[Keys.REASONING_MODE] = reasoningMode.wire
            prefs[Keys.VOICE_AUTO_SPEAK] = voiceAutoSpeak
            prefs[Keys.VOICE_PROFILE] = voiceProfile.apiName
            prefs[Keys.VOICE_EMOTION] = voiceEmotion.wire
        }
    }

    suspend fun setSpeechRate(rate: Float) {
        context.applicationContext.aegisDataStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.75f, 1.35f) }
    }

    suspend fun setWakeWordEnabled(enabled: Boolean) {
        context.applicationContext.aegisDataStore.edit { it[Keys.WAKE_WORD_ENABLED] = enabled }
    }

    suspend fun toggleFavoriteApp(packageName: String) {
        context.applicationContext.aegisDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_APPS].orEmpty().toMutableSet()
            if (!current.remove(packageName) && current.size < 12) {
                current.add(packageName)
            }
            prefs[Keys.FAVORITE_APPS] = current
        }
    }
}
