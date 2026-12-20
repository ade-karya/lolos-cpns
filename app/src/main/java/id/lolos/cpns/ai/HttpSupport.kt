package id.lolos.cpns.ai

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.OkHttpClient
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

/** Utilitas HTTP bersama untuk klien AI (tanpa dependensi Android). */
internal object HttpSupport {

    fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    fun mapHttpError(code: Int, providerMessage: String?, providerName: String): AiException {
        val detail = clipMessage(providerMessage)
        val suffix = if (detail != null) " Pesan penyedia: $detail" else ""
        return when (code) {
            400 -> AiException(
                "Permintaan ditolak (400) oleh $providerName. Periksa nama model/base URL.$suffix",
                AiException.Kind.CONFIG,
                httpCode = code,
            )
            401, 403 -> AiException(
                "API key ditolak (${code}) oleh $providerName. Periksa kembali API key di Pengaturan.$suffix",
                AiException.Kind.AUTH,
                httpCode = code,
            )
            404 -> AiException(
                "Model atau endpoint tidak ditemukan (404). Periksa nama model & base URL.$suffix",
                AiException.Kind.CONFIG,
                httpCode = code,
            )
            429 -> AiException(
                "Kuota/batas permintaan tercapai (429). Tunggu sebentar lalu coba lagi, atau ganti model/penyedia.$suffix",
                AiException.Kind.RATE_LIMIT,
                httpCode = code,
            )
            408 -> AiException(
                "Server $providerName terlalu lama merespons (408). Coba lagi beberapa saat lagi.$suffix",
                AiException.Kind.SERVER,
                httpCode = code,
            )
            in 500..599 -> AiException(
                "Server $providerName sedang bermasalah ($code). Coba lagi beberapa saat lagi.$suffix",
                AiException.Kind.SERVER,
                httpCode = code,
            )
            else -> AiException(
                "Permintaan ke $providerName gagal (HTTP $code). Coba lagi atau periksa pengaturan.$suffix",
                AiException.Kind.UNKNOWN,
                httpCode = code,
            )
        }
    }

    fun mapIoException(e: IOException): Throwable = when (e) {
        is SocketTimeoutException -> AiException(
            "Koneksi ke server AI terlalu lama merespons. Periksa jaringan lalu coba lagi.",
            AiException.Kind.NETWORK,
            cause = e,
        )
        is UnknownHostException -> AiException(
            "Tidak ada koneksi internet atau alamat server AI tidak ditemukan. Periksa jaringan lalu coba lagi.",
            AiException.Kind.NETWORK,
            cause = e,
        )
        is ConnectException -> AiException(
            "Tidak dapat terhubung ke server AI. Periksa koneksi internet Anda lalu coba lagi.",
            AiException.Kind.NETWORK,
            cause = e,
        )
        else -> AiException(
            "Koneksi ke server AI terputus. Periksa jaringan lalu coba lagi.",
            AiException.Kind.NETWORK,
            cause = e,
        )
    }

    /** Mengambil pesan error dari body JSON penyedia (error.message / error / message). */
    fun extractErrorMessage(body: String): String? {
        if (body.isBlank()) return null
        val text = body.trim()
        if (!text.startsWith("{")) return null
        return try {
            val root = Json.parseToJsonElement(text) as? JsonObject ?: return null
            val errorEl: JsonElement? = root["error"]
            val fromError = when (errorEl) {
                is JsonObject -> stringOf(errorEl["message"]) ?: stringOf(errorEl["error"])
                is JsonPrimitive -> errorEl.contentOrNull
                else -> null
            }
            val fromMessage = stringOf(root["message"])
            fromError?.takeIf { it.isNotBlank() } ?: fromMessage?.takeIf { it.isNotBlank() }
        } catch (_: Throwable) {
            null
        }
    }

    private fun stringOf(el: JsonElement?): String? = when (el) {
        is JsonPrimitive -> el.contentOrNull
        else -> null
    }

    private fun clipMessage(message: String?): String? {
        val clean = message?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
        if (clean.isEmpty()) return null
        return if (clean.length <= MAX_DETAIL) clean else clean.take(MAX_DETAIL - 1) + "…"
    }

    private const val MAX_DETAIL = 240
}
