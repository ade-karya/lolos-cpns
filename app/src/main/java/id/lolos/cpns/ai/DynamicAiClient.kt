package id.lolos.cpns.ai

import id.lolos.cpns.data.SettingsStore
import okhttp3.OkHttpClient

/**
 * Memilih klien AI dari pengaturan terkini pada setiap panggilan.
 * Konfigurasi tidak disimpan agar perubahan di Pengaturan langsung berlaku.
 */
class DynamicAiClient(
    private val settings: SettingsStore,
    private val http: OkHttpClient = HttpSupport.defaultClient(),
) : AiClient {

    private fun currentClient(): AiClient {
        val config = settings.aiConfig()
        if (!config.isConfigured) {
            throw AiException(
                "API key atau model AI belum diatur. Buka tab Pengaturan untuk melengkapinya.",
                AiException.Kind.CONFIG,
            )
        }
        return if (config.preset.isGeminiNative) {
            GeminiClient(config, http)
        } else {
            OpenAiClient(config, http)
        }
    }

    override suspend fun stream(request: AiRequest, onDelta: (String) -> Unit): String =
        currentClient().stream(request, onDelta)

    override suspend fun generate(request: AiRequest): String =
        currentClient().generate(request)

    override suspend fun testConnection(): String =
        currentClient().testConnection()
}
