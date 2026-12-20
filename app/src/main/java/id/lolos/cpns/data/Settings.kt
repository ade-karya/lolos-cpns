package id.lolos.cpns.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Konfigurasi penyedia AI yang dipilih pengguna. Disimpan lokal di perangkat. */
data class AiConfig(
    val providerId: String = AiPresets.GEMINI,
    val apiKey: String = "",
    val model: String = "",
    val baseUrl: String = "",
) {
    val preset: ProviderPreset get() = AiPresets.byId(providerId)
    val effectiveBaseUrl: String get() = baseUrl.trim().ifEmpty { preset.defaultBaseUrl }
    val effectiveModel: String get() = model.trim().ifEmpty { preset.defaultModel }
    val isConfigured: Boolean get() = apiKey.isNotBlank() && effectiveModel.isNotBlank()
}

data class AppSettings(
    val ai: AiConfig = AiConfig(),
    val onboarded: Boolean = false,
    val dailyTarget: Int = 20,
)

/**
 * Penyimpanan pengaturan (SharedPreferences) yang diekspos sebagai StateFlow.
 * API key hanya tersimpan di penyimpanan privat aplikasi dan tidak pernah dikirim ke mana pun
 * selain penyedia AI yang dipilih.
 */
class SettingsStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("lolos_cpns_settings", Context.MODE_PRIVATE)
    private val lock = Any()
    private val _state = MutableStateFlow(load())
    val state: StateFlow<AppSettings> = _state.asStateFlow()

    fun current(): AppSettings = _state.value
    fun aiConfig(): AiConfig = _state.value.ai

    fun updateAi(config: AiConfig) {
        synchronized(lock) {
            val next = _state.value.copy(ai = config.copy(
                providerId = AiPresets.byId(config.providerId).id,
                apiKey = config.apiKey.trim(),
                model = config.model.trim(),
                baseUrl = config.baseUrl.trim(),
            ))
            persist(next)
            _state.value = next
        }
    }

    fun setOnboarded(value: Boolean) {
        synchronized(lock) {
            val next = _state.value.copy(onboarded = value)
            persist(next)
            _state.value = next
        }
    }

    fun setDailyTarget(value: Int) {
        synchronized(lock) {
            val next = _state.value.copy(dailyTarget = value.coerceIn(5, 200))
            persist(next)
            _state.value = next
        }
    }

    /**
     * Mengganti preset penyedia: model & baseUrl diisi ulang ke bawaan preset;
     * API key yang sudah diketik dipertahankan.
     */
    fun applyPreset(providerId: String): AiConfig {
        val preset = AiPresets.byId(providerId)
        val old = _state.value.ai
        val nextAi = old.copy(
            providerId = preset.id,
            model = preset.defaultModel,
            baseUrl = preset.defaultBaseUrl,
        )
        updateAi(nextAi)
        return _state.value.ai
    }

    private fun load(): AppSettings {
        val ai = AiConfig(
            providerId = prefs.getString(KEY_PROVIDER, AiPresets.GEMINI) ?: AiPresets.GEMINI,
            apiKey = prefs.getString(KEY_API_KEY, "") ?: "",
            model = prefs.getString(KEY_MODEL, "") ?: "",
            baseUrl = prefs.getString(KEY_BASE_URL, "") ?: "",
        )
        return AppSettings(
            ai = ai,
            onboarded = prefs.getBoolean(KEY_ONBOARDED, false),
            dailyTarget = prefs.getInt(KEY_DAILY_TARGET, 20).coerceIn(5, 200),
        )
    }

    private fun persist(s: AppSettings) {
        prefs.edit()
            .putString(KEY_PROVIDER, s.ai.providerId)
            .putString(KEY_API_KEY, s.ai.apiKey)
            .putString(KEY_MODEL, s.ai.model)
            .putString(KEY_BASE_URL, s.ai.baseUrl)
            .putBoolean(KEY_ONBOARDED, s.onboarded)
            .putInt(KEY_DAILY_TARGET, s.dailyTarget)
            .apply()
    }

    private companion object {
        const val KEY_PROVIDER = "ai_provider"
        const val KEY_API_KEY = "ai_api_key"
        const val KEY_MODEL = "ai_model"
        const val KEY_BASE_URL = "ai_base_url"
        const val KEY_ONBOARDED = "onboarded"
        const val KEY_DAILY_TARGET = "daily_target"
    }
}
