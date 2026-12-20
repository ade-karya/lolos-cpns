package id.lolos.cpns.data

/**
 * Daftar penyedia AI yang didukung.
 *
 * - [isGeminiNative] = true: memakai REST API Google Gemini (`generateContent` / `streamGenerateContent`).
 * - lainnya: API kompatibel OpenAI (`POST {baseUrl}/chat/completions`, streaming SSE).
 */
data class ProviderPreset(
    val id: String,
    val label: String,
    val description: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val modelSuggestions: List<String> = emptyList(),
    val keyUrl: String? = null,
    val keyHint: String = "",
    val isGeminiNative: Boolean = false,
)

object AiPresets {
    const val GEMINI = "gemini"
    const val OPENAI = "openai"
    const val OPENROUTER = "openrouter"
    const val DEEPSEEK = "deepseek"
    const val GROQ = "groq"
    const val CUSTOM = "custom"

    val gemini = ProviderPreset(
        id = GEMINI,
        label = "Google Gemini",
        description = "Rekomendasi — ada paket gratis di Google AI Studio.",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
        defaultModel = "gemini-helium",
        modelSuggestions = listOf(
            "gemini-helium", "gemini-3.8-flash", "gemini-3.6-flash",
            "gemini-3.5-flash-lite", "gemini-3.1-flash-lite",
        ),
        keyUrl = "https://aistudio.google.com/app/apikey",
        keyHint = "API key dari Google AI Studio (biasanya diawali AIza...)",
        isGeminiNative = true,
    )

    val openai = ProviderPreset(
        id = OPENAI,
        label = "OpenAI",
        description = "API resmi OpenAI (berbayar sesuai pemakaian).",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4.1-mini",
        modelSuggestions = listOf("gpt-4.1-mini", "gpt-4.1", "gpt-4o-mini"),
        keyUrl = "https://platform.openai.com/api-keys",
        keyHint = "API key OpenAI (diawali sk-...)",
    )

    val openrouter = ProviderPreset(
        id = OPENROUTER,
        label = "OpenRouter",
        description = "Satu kunci untuk banyak model (tersedia model gratis).",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        defaultModel = "google/gemini-2.5-flash",
        modelSuggestions = listOf(
            "google/gemini-2.5-flash", "deepseek/deepseek-chat-v3-0324:free",
            "meta-llama/llama-3.3-70b-instruct:free", "qwen/qwen-2.5-72b-instruct:free",
        ),
        keyUrl = "https://openrouter.ai/keys",
        keyHint = "API key OpenRouter (diawali sk-or-...)",
    )

    val deepseek = ProviderPreset(
        id = DEEPSEEK,
        label = "DeepSeek",
        description = "API DeepSeek (murah, model deepseek-chat).",
        defaultBaseUrl = "https://api.deepseek.com/v1",
        defaultModel = "deepseek-chat",
        modelSuggestions = listOf("deepseek-chat", "deepseek-reasoner"),
        keyUrl = "https://platform.deepseek.com/api_keys",
        keyHint = "API key DeepSeek (diawali sk-...)",
    )

    val groq = ProviderPreset(
        id = GROQ,
        label = "Groq",
        description = "Inferensi cepat dengan paket gratis.",
        defaultBaseUrl = "https://api.groq.com/openai/v1",
        defaultModel = "llama-3.3-70b-versatile",
        modelSuggestions = listOf("llama-3.3-70b-versatile", "llama-3.1-8b-instant", "qwen/qwen3-32b"),
        keyUrl = "https://console.groq.com/keys",
        keyHint = "API key Groq (diawali gsk_...)",
    )

    val custom = ProviderPreset(
        id = CUSTOM,
        label = "OpenAI-kompatibel",
        description = "Server lain yang kompatibel dengan /chat/completions.",
        defaultBaseUrl = "",
        defaultModel = "",
        keyUrl = null,
        keyHint = "API key server Anda",
    )

    val all: List<ProviderPreset> = listOf(gemini, openai, openrouter, deepseek, groq, custom)

    fun byId(id: String?): ProviderPreset = all.firstOrNull { it.id == id } ?: gemini
}
