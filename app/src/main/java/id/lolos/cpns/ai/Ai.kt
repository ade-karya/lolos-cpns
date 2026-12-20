package id.lolos.cpns.ai

import id.lolos.cpns.core.Question
import kotlinx.serialization.Serializable

/**
 * Kesalahan lapisan AI dengan pesan berbahasa Indonesia yang siap ditampilkan.
 * [kind] membantu UI menentukan tindakan (mis. buka pengaturan untuk CONFIG/AUTH).
 */
class AiException(
    message: String,
    val kind: Kind,
    val httpCode: Int? = null,
    cause: Throwable? = null,
) : Exception(message, cause) {
    enum class Kind { CONFIG, AUTH, RATE_LIMIT, NETWORK, SERVER, PARSE, EMPTY, CANCELLED, UNKNOWN }

    val isRetryable: Boolean
        get() = kind == Kind.RATE_LIMIT || kind == Kind.SERVER || kind == Kind.NETWORK
}

/** Pesan ramah pengguna untuk error apa pun dari lapisan AI. */
fun friendlyAiMessage(t: Throwable): String = when (t) {
    is AiException -> t.message?.takeIf { it.isNotBlank() } ?: "Terjadi kesalahan pada layanan AI."
    is java.net.UnknownHostException -> "Tidak ada koneksi internet. Periksa jaringan lalu coba lagi."
    is java.net.SocketTimeoutException -> "Koneksi ke AI terlalu lama merespons. Periksa jaringan lalu coba lagi."
    is java.net.ConnectException -> "Tidak dapat terhubung ke server AI. Periksa koneksi internet Anda."
    is kotlinx.coroutines.CancellationException -> "Dibatalkan."
    else -> t.message?.takeIf { it.isNotBlank() } ?: "Terjadi kesalahan. Coba lagi."
}

/** Satu pesan percakapan. role: [USER] atau [ASSISTANT]. */
data class ChatMessage(val role: String, val content: String) {
    companion object {
        const val USER = "user"
        const val ASSISTANT = "assistant"
    }
}

/** Permintaan teks ke model AI. */
data class AiRequest(
    val system: String? = null,
    val messages: List<ChatMessage>,
    /** true: minta output JSON (Gemini responseMimeType / OpenAI response_format json_object). */
    val json: Boolean = false,
    val maxOutputTokens: Int = 8192,
    /** Khusus Gemini: "minimal" | "low" | "medium" | "high" | "xhigh" (null = bawaan model). */
    val thinkingLevel: String? = null,
)

interface AiClient {
    /**
     * Mengirim permintaan secara streaming. [onDelta] dipanggil untuk tiap potongan teks jawaban
     * (bisa dari thread IO — UI harus membungkusnya dengan aman). Mengembalikan teks lengkap.
     * Melempar [AiException] bila gagal.
     */
    suspend fun stream(request: AiRequest, onDelta: (String) -> Unit): String

    suspend fun generate(request: AiRequest): String = stream(request) {}

    /**
     * Menguji konfigurasi saat ini dengan permintaan sangat kecil (stream, beberapa token).
     * Mengembalikan nama model yang merespons; melempar [AiException] bila gagal.
     */
    suspend fun testConnection(): String
}

/** Spesifikasi pembuatan soal oleh AI. */
data class GenerateSpec(
    val exam: String,               // ExamTypes.SKD / ExamTypes.SKB
    val section: String,            // Sections.TWK / TIU / TKP / SKB
    val count: Int,
    val fieldId: String? = null,    // SKB: id bidang (SkbFields)
    val formasi: String? = null,    // SKB: formasi/jabatan (opsional)
    val topic: String? = null,      // latihan: fokus topik tertentu (opsional)
    val difficulty: String? = null, // "Campuran" (default) | "Mudah" | "Sedang" | "Sulit" | "HOTS"
)

interface QuestionGenerator {
    /**
     * Menghasilkan tepat [GenerateSpec.count] soal valid. [onProgress] dipanggil dengan
     * progres 0f..1f dan label status berbahasa Indonesia (mis. "Menyusun TWK 15/30").
     * Melempar [AiException] bila gagal.
     */
    suspend fun generate(spec: GenerateSpec, onProgress: (Float, String) -> Unit = { _, _ -> }): List<Question>
}

/** Konteks satu soal untuk sesi tanya-jawab dengan AI. */
@Serializable
data class TutorContext(
    val question: Question,
    val selectedIndex: Int? = null,
    val earned: Int? = null,
    val mode: String = "",
    val sessionTitle: String = "",
)

interface Tutor {
    /**
     * Meminta tanggapan AI untuk [userMessage] dengan konteks soal [context].
     * [history] berisi percakapan sebelumnya (berurutan, tanpa pesan terbaru pengguna) —
     * pada panggilan pertama berisi pesan tersembunyi + jawaban pembuka (atau kosong).
     * Memanggil [onDelta] untuk tiap potongan jawaban dan mengembalikan teks lengkap.
     */
    suspend fun reply(
        context: TutorContext,
        history: List<ChatMessage>,
        userMessage: String,
        onDelta: (String) -> Unit,
    ): String
}
