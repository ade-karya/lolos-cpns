package id.lolos.cpns.ai

import id.lolos.cpns.data.AiConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException

/** Klien REST kompatibel OpenAI (`POST {baseUrl}/chat/completions`, SSE streaming). */
internal class OpenAiClient(
    private val config: AiConfig,
    private val http: OkHttpClient,
    private val json: Json = Json { ignoreUnknownKeys = true; isLenient = true },
) : AiClient {

    override suspend fun stream(request: AiRequest, onDelta: (String) -> Unit): String =
        runCall(
            request = request,
            stream = true,
            onDelta = onDelta,
            maxTokens = request.maxOutputTokens,
            allowEmpty = false,
        )

    override suspend fun generate(request: AiRequest): String =
        runCall(
            request = request,
            stream = false,
            onDelta = {},
            maxTokens = request.maxOutputTokens,
            allowEmpty = false,
        )

    override suspend fun testConnection(): String {
        val probe = AiRequest(
            system = null,
            messages = listOf(ChatMessage(ChatMessage.USER, "Balas persis: OK")),
            json = false,
            maxOutputTokens = 0,
        )
        runCall(
            request = probe,
            stream = false,
            onDelta = {},
            maxTokens = null,
            allowEmpty = true,
        )
        return config.effectiveModel
    }

    private fun endpoint(): String = config.effectiveBaseUrl.trimEnd('/') + "/chat/completions"

    private fun buildBody(
        request: AiRequest,
        stream: Boolean,
        maxTokens: Int?,
        includeResponseFormat: Boolean,
    ): String = buildJsonObject {
        put("model", config.effectiveModel)
        putJsonArray("messages") {
            request.system?.let { sys ->
                addJsonObject {
                    put("role", "system")
                    put("content", sys)
                }
            }
            request.messages.forEach { msg ->
                addJsonObject {
                    put("role", msg.role)
                    put("content", msg.content)
                }
            }
        }
        put("stream", stream)
        if (maxTokens != null) {
            put("max_tokens", JsonPrimitive(maxTokens))
        }
        if (includeResponseFormat && request.json) {
            putJsonObject("response_format") {
                put("type", "json_object")
            }
        }
    }.toString()

    private suspend fun runCall(
        request: AiRequest,
        stream: Boolean,
        onDelta: (String) -> Unit,
        maxTokens: Int?,
        allowEmpty: Boolean,
    ): String = withContext(Dispatchers.IO) {
        var includeResponseFormat = request.json
        var retriedWithoutFormat = false

        while (true) {
            currentCoroutineContext().ensureActive()
            val payload = buildBody(request, stream, maxTokens, includeResponseFormat)
            val httpRequest = Request.Builder()
                .url(endpoint())
                .header("Authorization", "Bearer ${config.apiKey}")
                .header("Content-Type", "application/json")
                .header("X-Title", "Lolos CPNS")
                .post(payload.toRequestBody(JSON_MEDIA))
                .build()
            val call = http.newCall(httpRequest)
            val handle = currentCoroutineContext().job.invokeOnCompletion { cause ->
                if (cause != null) call.cancel()
            }
            var response: Response? = null
            try {
                response = try {
                    call.execute()
                } catch (e: IOException) {
                    currentCoroutineContext().ensureActive()
                    throw HttpSupport.mapIoException(e)
                }
                val resp = response

                if (!resp.isSuccessful) {
                    val errBody = try {
                        resp.body?.string().orEmpty()
                    } catch (e: IOException) {
                        currentCoroutineContext().ensureActive()
                        ""
                    }
                    if (resp.code == 400 && includeResponseFormat && !retriedWithoutFormat) {
                        retriedWithoutFormat = true
                        includeResponseFormat = false
                        continue
                    }
                    throw HttpSupport.mapHttpError(
                        resp.code,
                        HttpSupport.extractErrorMessage(errBody),
                        PROVIDER_NAME,
                    )
                }

                val contentType = resp.header("Content-Type")?.lowercase().orEmpty()
                val text: String = if (stream) {
                    if (contentType.contains("text/event-stream")) {
                        readSse(resp, onDelta)
                    } else {
                        readStreamBody(resp, onDelta)
                    }
                } else {
                    readWhole(resp)
                }

                if (text.isBlank() && !allowEmpty) {
                    throw AiException(
                        "Model AI tidak mengembalikan teks. Coba lagi atau ganti model.",
                        AiException.Kind.EMPTY,
                    )
                }
                return@withContext text
            } finally {
                try {
                    response?.close()
                } catch (_: Throwable) {
                }
                handle.dispose()
            }
        }
        @Suppress("UNREACHABLE_CODE")
        throw IllegalStateException("tidak tercapai")
    }

    private suspend fun readBodyText(resp: Response): String = try {
        resp.body?.string().orEmpty()
    } catch (e: IOException) {
        currentCoroutineContext().ensureActive()
        throw HttpSupport.mapIoException(e)
    }

    private suspend fun readWhole(resp: Response): String {
        val raw = readBodyText(resp)
        val root = try {
            json.parseToJsonElement(raw) as? JsonObject
        } catch (_: Exception) {
            null
        } ?: return ""
        return extractMessageContent(root)
    }

    /** Server membalas JSON non-SSE walau diminta stream; bila ternyata SSE, tetap diurai. */
    private suspend fun readStreamBody(resp: Response, onDelta: (String) -> Unit): String {
        val raw = readBodyText(resp)
        currentCoroutineContext().ensureActive()
        val root = try {
            json.parseToJsonElement(raw) as? JsonObject
        } catch (_: Exception) {
            null
        }
        if (root != null) {
            val text = extractMessageContent(root)
            if (text.isNotEmpty()) onDelta(text)
            return text
        }
        return parseSseText(raw, onDelta)
    }

    private suspend fun readSse(resp: Response, onDelta: (String) -> Unit): String {
        val source = resp.body?.source() ?: return ""
        val acc = StringBuilder()
        try {
            while (true) {
                currentCoroutineContext().ensureActive()
                val line = source.readUtf8Line() ?: break
                currentCoroutineContext().ensureActive()
                val trimmed = line.trim()
                if (!trimmed.startsWith("data:")) continue
                val payload = trimmed.substring(5).trim()
                if (payload == "[DONE]") break
                if (payload.isEmpty()) continue
                val chunk = parseDelta(payload) ?: continue
                if (chunk.isNotEmpty()) {
                    acc.append(chunk)
                    onDelta(chunk)
                }
            }
        } catch (e: IOException) {
            currentCoroutineContext().ensureActive()
            throw HttpSupport.mapIoException(e)
        }
        currentCoroutineContext().ensureActive()
        return acc.toString()
    }

    private suspend fun parseSseText(raw: String, onDelta: (String) -> Unit): String {
        val acc = StringBuilder()
        for (line in raw.lineSequence()) {
            currentCoroutineContext().ensureActive()
            val trimmed = line.trim()
            if (!trimmed.startsWith("data:")) continue
            val payload = trimmed.substring(5).trim()
            if (payload == "[DONE]") break
            if (payload.isEmpty()) continue
            val chunk = parseDelta(payload) ?: continue
            if (chunk.isNotEmpty()) {
                acc.append(chunk)
                onDelta(chunk)
            }
        }
        return acc.toString()
    }

    private fun parseDelta(payload: String): String? {
        val obj = try {
            json.parseToJsonElement(payload) as? JsonObject
        } catch (_: Exception) {
            null
        } ?: return null
        val choices = obj["choices"] as? JsonArray ?: return null
        val first = choices.firstOrNull() as? JsonObject ?: return null
        val delta = first["delta"] as? JsonObject ?: return null
        val content = delta["content"] as? JsonPrimitive ?: return null
        return content.contentOrNull ?: ""
    }

    private fun extractMessageContent(root: JsonObject): String {
        val choices = root["choices"] as? JsonArray ?: return ""
        val first = choices.firstOrNull() as? JsonObject ?: return ""
        val message = first["message"] as? JsonObject ?: return ""
        val content = message["content"] as? JsonPrimitive ?: return ""
        return content.contentOrNull ?: ""
    }

    private companion object {
        const val PROVIDER_NAME = "Penyedia AI"
        val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }
}
