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
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.booleanOrNull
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

/** Klien REST native Google Gemini (`generateContent` / `streamGenerateContent`). */
internal class GeminiClient(
    private val config: AiConfig,
    private val http: OkHttpClient,
    private val json: Json = Json { ignoreUnknownKeys = true; isLenient = true },
) : AiClient {

    override suspend fun stream(request: AiRequest, onDelta: (String) -> Unit): String =
        runCall(request, stream = true, onDelta = onDelta, allowEmpty = false)

    override suspend fun generate(request: AiRequest): String =
        runCall(request, stream = false, onDelta = {}, allowEmpty = false)

    override suspend fun testConnection(): String {
        val probe = AiRequest(
            system = "Anda asisten.",
            messages = listOf(ChatMessage(ChatMessage.USER, "Balas persis: OK")),
            json = false,
            maxOutputTokens = 1024,
        )
        runCall(probe, stream = false, onDelta = {}, allowEmpty = true)
        return config.effectiveModel
    }

    private fun endpoint(stream: Boolean): String {
        val base = config.effectiveBaseUrl.trimEnd('/')
        val model = config.effectiveModel
        return if (stream) {
            "$base/models/$model:streamGenerateContent?alt=sse"
        } else {
            "$base/models/$model:generateContent"
        }
    }

    private fun buildBody(request: AiRequest): String = buildJsonObject {
        request.system?.let { sys ->
            putJsonObject("systemInstruction") {
                putJsonArray("parts") {
                    addJsonObject { put("text", sys) }
                }
            }
        }
        putJsonArray("contents") {
            request.messages.forEach { msg ->
                addJsonObject {
                    put("role", if (msg.role == ChatMessage.ASSISTANT) "model" else "user")
                    putJsonArray("parts") {
                        addJsonObject { put("text", msg.content) }
                    }
                }
            }
        }
        putJsonObject("generationConfig") {
            put("maxOutputTokens", JsonPrimitive(request.maxOutputTokens))
            if (request.json) {
                put("responseMimeType", "application/json")
            }
            request.thinkingLevel?.let { level ->
                putJsonObject("thinkingConfig") {
                    put("thinkingLevel", level)
                }
            }
        }
    }.toString()

    private suspend fun runCall(
        request: AiRequest,
        stream: Boolean,
        onDelta: (String) -> Unit,
        allowEmpty: Boolean,
    ): String = withContext(Dispatchers.IO) {
        val httpRequest = Request.Builder()
            .url(endpoint(stream))
            .header("x-goog-api-key", config.apiKey)
            .header("Content-Type", JSON_MEDIA_TYPE)
            .post(buildBody(request).toRequestBody(JSON_MEDIA))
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
                throw HttpSupport.mapHttpError(
                    resp.code,
                    HttpSupport.extractErrorMessage(errBody),
                    PROVIDER_NAME,
                )
            }

            var blocked = false
            val text: String
            if (stream) {
                val source = resp.body?.source()
                    ?: throw AiException(
                        "Model AI tidak mengembalikan teks. Coba lagi atau ganti model.",
                        AiException.Kind.EMPTY,
                    )
                val acc = StringBuilder()
                try {
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val line = source.readUtf8Line() ?: break
                        currentCoroutineContext().ensureActive()
                        val trimmed = line.trimStart()
                        if (!trimmed.startsWith("data:")) continue
                        val payload = trimmed.substring(5).trim()
                        if (payload.isEmpty() || payload == "[DONE]") continue
                        val obj = try {
                            json.parseToJsonElement(payload) as? JsonObject
                        } catch (_: Exception) {
                            null
                        } ?: continue
                        val chunk = parseChunk(obj)
                        if (chunk.blocked) blocked = true
                        if (chunk.text.isNotEmpty()) {
                            acc.append(chunk.text)
                            onDelta(chunk.text)
                        }
                    }
                } catch (e: IOException) {
                    currentCoroutineContext().ensureActive()
                    throw HttpSupport.mapIoException(e)
                }
                currentCoroutineContext().ensureActive()
                text = acc.toString()
            } else {
                val raw = try {
                    resp.body?.string().orEmpty()
                } catch (e: IOException) {
                    currentCoroutineContext().ensureActive()
                    throw HttpSupport.mapIoException(e)
                }
                val obj = try {
                    json.parseToJsonElement(raw) as? JsonObject
                } catch (_: Exception) {
                    null
                } ?: throw AiException(
                    "Respons model AI tidak dapat dibaca. Coba lagi atau ganti model.",
                    AiException.Kind.UNKNOWN,
                )
                val chunk = parseChunk(obj)
                blocked = chunk.blocked
                text = chunk.text
            }

            when {
                text.isNotBlank() -> text
                allowEmpty -> ""
                blocked -> throw AiException(
                    "Permintaan diblokir oleh filter keamanan model AI.",
                    AiException.Kind.SERVER,
                )
                else -> throw AiException(
                    "Model AI tidak mengembalikan teks. Coba lagi atau ganti model.",
                    AiException.Kind.EMPTY,
                )
            }
        } finally {
            try {
                response?.close()
            } catch (_: Throwable) {
            }
            handle.dispose()
        }
    }

    private data class Chunk(val text: String, val blocked: Boolean)

    private fun parseChunk(root: JsonObject): Chunk {
        var blocked = false
        val feedback = root["promptFeedback"] as? JsonObject
        val blockReason = (feedback?.get("blockReason") as? JsonPrimitive)?.contentOrNull
        if (!blockReason.isNullOrBlank()) blocked = true

        val sb = StringBuilder()
        val candidates = root["candidates"] as? JsonArray
        val first = candidates?.firstOrNull() as? JsonObject
        if (first != null) {
            val finishReason = (first["finishReason"] as? JsonPrimitive)?.contentOrNull
            if (finishReason != null && finishReason.uppercase() in SAFETY_FINISH_REASONS) {
                blocked = true
            }
            val parts = ((first["content"] as? JsonObject)?.get("parts")) as? JsonArray
            if (parts != null) {
                for (part in parts) {
                    val partObj = part as? JsonObject ?: continue
                    val thought = (partObj["thought"] as? JsonPrimitive)?.booleanOrNull ?: false
                    if (thought) continue
                    val textPrimitive = partObj["text"] as? JsonPrimitive ?: continue
                    val value = textPrimitive.contentOrNull ?: continue
                    sb.append(value)
                }
            }
        }
        return Chunk(sb.toString(), blocked)
    }

    private companion object {
        const val PROVIDER_NAME = "Google Gemini"
        val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
        const val JSON_MEDIA_TYPE = "application/json"

        val SAFETY_FINISH_REASONS = setOf(
            "SAFETY",
            "BLOCKLIST",
            "PROHIBITED_CONTENT",
            "SPII",
            "RECITATION",
            "IMAGE_SAFETY",
            "IMAGE_PROHIBITED_CONTENT",
            "IMAGE_RECITATION",
        )
    }
}
