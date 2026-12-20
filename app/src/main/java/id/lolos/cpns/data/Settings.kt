package id.lolos.cpns.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import id.lolos.cpns.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.CancellationException
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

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

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lolos_cpns_settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
    produceMigrations = { context ->
        // Migrasi sekali dari SharedPreferences versi lama (kunci sama persis).
        listOf(SharedPreferencesMigration(context, "lolos_cpns_settings"))
    },
)

/**
 * Penyimpanan pengaturan berbasis DataStore Preferences.
 *
 * [state] mengekspos nilai terkini; [loaded] menjadi true setelah pembacaan awal
 * selesai. Penulisan bersifat optimistic: state lokal langsung diperbarui lalu
 * dipersistensikan di latar belakang.
 *
 * API key hanya tersimpan di penyimpanan privat aplikasi dan tidak pernah dikirim
 * ke mana pun selain penyedia AI yang dipilih.
 */
@Singleton
class SettingsStore @Inject constructor(
    @ApplicationContext context: Context,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val dataStore = context.applicationContext.settingsDataStore

    private val _state = MutableStateFlow(AppSettings())
    val state: StateFlow<AppSettings> = _state.asStateFlow()

    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    /**
     * Jumlah penulisan lokal yang sedang diproses. Selama > 0, emisi DataStore
     * diabaikan agar nilai lama tidak menimpa state optimistis (mis. saat mengetik cepat).
     */
    private val pendingWrites = AtomicInteger(0)
    private val writeMutex = Mutex()

    init {
        scope.launch {
            dataStore.data
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(emptyPreferences())
                }
                .collect { prefs ->
                    if (pendingWrites.get() == 0) {
                        _state.value = prefs.toSettings()
                    }
                    _loaded.value = true
                }
        }
    }

    /**
     * Satu penulis tunggal: edit diserialisasi [Mutex] dan blok membaca [_state] terbaru
     * saat dieksekusi, sehingga tulisan yang selesai terakhir selalu memuat nilai final.
     */
    private fun persist(block: (MutablePreferences, AppSettings) -> Unit) {
        scope.launch {
            try {
                writeMutex.withLock {
                    dataStore.edit { prefs -> block(prefs, _state.value) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Gagal menulis pengaturan tidak boleh mematikan aplikasi.
            } finally {
                pendingWrites.decrementAndGet()
            }
        }
    }

    fun current(): AppSettings = _state.value
    fun aiConfig(): AiConfig = _state.value.ai

    fun updateAi(config: AiConfig) {
        pendingWrites.incrementAndGet()
        _state.value = _state.value.copy(ai = sanitize(config))
        persist { prefs, settings ->
            prefs[KEY_PROVIDER] = settings.ai.providerId
            prefs[KEY_API_KEY] = settings.ai.apiKey
            prefs[KEY_MODEL] = settings.ai.model
            prefs[KEY_BASE_URL] = settings.ai.baseUrl
        }
    }

    fun setOnboarded(value: Boolean) {
        pendingWrites.incrementAndGet()
        _state.value = _state.value.copy(onboarded = value)
        persist { prefs, settings -> prefs[KEY_ONBOARDED] = settings.onboarded }
    }

    fun setDailyTarget(value: Int) {
        pendingWrites.incrementAndGet()
        _state.value = _state.value.copy(dailyTarget = value.coerceIn(TARGET_MIN, TARGET_MAX))
        persist { prefs, settings -> prefs[KEY_DAILY_TARGET] = settings.dailyTarget }
    }

    /**
     * Mengganti preset penyedia: model & baseUrl diisi ulang ke bawaan preset;
     * API key yang sudah diketik dipertahankan.
     */
    fun applyPreset(providerId: String): AiConfig {
        val preset = AiPresets.byId(providerId)
        val old = _state.value.ai
        updateAi(
            old.copy(
                providerId = preset.id,
                model = preset.defaultModel,
                baseUrl = preset.defaultBaseUrl,
            ),
        )
        return _state.value.ai
    }

    private fun sanitize(config: AiConfig): AiConfig = config.copy(
        providerId = AiPresets.byId(config.providerId).id,
        apiKey = config.apiKey.trim(),
        model = config.model.trim(),
        baseUrl = config.baseUrl.trim(),
    )

    private fun Preferences.toSettings(): AppSettings = AppSettings(
        ai = AiConfig(
            providerId = this[KEY_PROVIDER] ?: AiPresets.GEMINI,
            apiKey = this[KEY_API_KEY] ?: "",
            model = this[KEY_MODEL] ?: "",
            baseUrl = this[KEY_BASE_URL] ?: "",
        ),
        onboarded = this[KEY_ONBOARDED] ?: false,
        dailyTarget = (this[KEY_DAILY_TARGET] ?: 20).coerceIn(TARGET_MIN, TARGET_MAX),
    )

    private companion object {
        const val TARGET_MIN = 5
        const val TARGET_MAX = 100
        val KEY_PROVIDER = stringPreferencesKey("ai_provider")
        val KEY_API_KEY = stringPreferencesKey("ai_api_key")
        val KEY_MODEL = stringPreferencesKey("ai_model")
        val KEY_BASE_URL = stringPreferencesKey("ai_base_url")
        val KEY_ONBOARDED = booleanPreferencesKey("onboarded")
        val KEY_DAILY_TARGET = intPreferencesKey("daily_target")
    }
}
