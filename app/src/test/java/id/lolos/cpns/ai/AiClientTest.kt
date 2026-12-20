package id.lolos.cpns.ai

import id.lolos.cpns.data.AiConfig
import id.lolos.cpns.data.AiPresets
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiClientTest {

    private fun geminiConfig(server: MockWebServer) = AiConfig(
        providerId = AiPresets.GEMINI,
        apiKey = "test-key",
        model = "gemini-helium",
        baseUrl = server.url("/v1beta").toString().trimEnd('/'),
    )

    private fun openAiConfig(server: MockWebServer) = AiConfig(
        providerId = AiPresets.OPENAI,
        apiKey = "sk-test",
        model = "gpt-test",
        baseUrl = server.url("/v1").toString().trimEnd('/'),
    )

    @Test
    fun geminiStreamsSseSkippingThoughts() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(
                MockResponse()
                    .setHeader("Content-Type", "text/event-stream")
                    .setBody(
                        """
                        data: {"candidates":[{"content":{"parts":[{"text":"Halo "}]}}]}

                        data: {"candidates":[{"content":{"parts":[{"text":"dunia"}]}}]}

                        data: {"candidates":[{"content":{"parts":[{"thought":true,"text":"berpikir..."}]}}]}

                        """.trimIndent(),
                    ),
            )
            val client = GeminiClient(geminiConfig(server), HttpSupport.defaultClient())
            val deltas = mutableListOf<String>()

            val text = client.stream(
                AiRequest(
                    system = "Anda tutor.",
                    messages = listOf(ChatMessage(ChatMessage.USER, "Halo")),
                    json = true,
                    maxOutputTokens = 123,
                ),
                deltas::add,
            )

            assertEquals("Halo dunia", text)
            assertEquals(listOf("Halo ", "dunia"), deltas)

            val recorded = server.takeRequest()
            assertEquals(
                "/v1beta/models/gemini-helium:streamGenerateContent?alt=sse",
                recorded.path,
            )
            assertEquals("test-key", recorded.getHeader("x-goog-api-key"))
            val body = recorded.body.readUtf8()
            assertTrue(body.contains("\"systemInstruction\""))
            assertTrue(body.contains("\"responseMimeType\":\"application/json\""))
            assertTrue(body.contains("\"maxOutputTokens\":123"))
            assertTrue(body.contains("\"role\":\"user\""))
            assertFalse(body.contains("temperature"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun geminiGeneratesNonStreaming() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(
                MockResponse()
                    .setHeader("Content-Type", "application/json")
                    .setBody("""{"candidates":[{"content":{"parts":[{"text":"Jawaban lengkap"}]}}]}"""),
            )
            val client = GeminiClient(geminiConfig(server), HttpSupport.defaultClient())

            val text = client.generate(AiRequest(messages = listOf(ChatMessage(ChatMessage.USER, "Halo"))))

            assertEquals("Jawaban lengkap", text)
            assertEquals("/v1beta/models/gemini-helium:generateContent", server.takeRequest().path)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun openAiStreamsSseAndRetriesWithoutResponseFormat() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(
                MockResponse().setResponseCode(400)
                    .setBody("""{"error":{"message":"response_format unsupported"}}"""),
            )
            server.enqueue(
                MockResponse()
                    .setHeader("Content-Type", "text/event-stream")
                    .setBody(
                        "data: {\"choices\":[{\"delta\":{\"content\":\"Hai \"}}]}\n\n" +
                            "data: {\"choices\":[{\"delta\":{\"content\":\"kamu\"}}]}\n\n" +
                            "data: [DONE]\n\n",
                    ),
            )
            val client = OpenAiClient(openAiConfig(server), HttpSupport.defaultClient())
            val deltas = mutableListOf<String>()

            val text = client.stream(
                AiRequest(messages = listOf(ChatMessage(ChatMessage.USER, "Halo")), json = true),
                deltas::add,
            )

            assertEquals("Hai kamu", text)
            assertEquals(listOf("Hai ", "kamu"), deltas)

            val first = server.takeRequest()
            val second = server.takeRequest()
            assertEquals("/v1/chat/completions", first.path)
            assertEquals("Bearer sk-test", first.getHeader("Authorization"))
            val firstBody = first.body.readUtf8()
            assertTrue(firstBody.contains("\"response_format\""))
            assertTrue(firstBody.contains("\"stream\":true"))
            assertTrue(firstBody.contains("\"model\":\"gpt-test\""))
            assertTrue(firstBody.contains("\"max_tokens\""))
            assertFalse(second.body.readUtf8().contains("\"response_format\""))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun openAiMapsAuthError() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(
                MockResponse().setResponseCode(401)
                    .setBody("""{"error":{"message":"invalid api key"}}"""),
            )
            val client = OpenAiClient(openAiConfig(server), HttpSupport.defaultClient())

            val error = runCatching {
                client.generate(AiRequest(messages = listOf(ChatMessage(ChatMessage.USER, "x"))))
            }.exceptionOrNull()

            assertTrue(error is AiException)
            val ai = error as AiException
            assertEquals(AiException.Kind.AUTH, ai.kind)
            assertEquals(401, ai.httpCode)
            assertTrue(ai.message.orEmpty().contains("invalid api key"))
            assertFalse(ai.isRetryable)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun geminiMapsRateLimitError() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(MockResponse().setResponseCode(429).setBody("""{"error":{"message":"quota"}}"""))
            val client = GeminiClient(geminiConfig(server), HttpSupport.defaultClient())

            val error = runCatching {
                client.generate(AiRequest(messages = listOf(ChatMessage(ChatMessage.USER, "x"))))
            }.exceptionOrNull()

            assertTrue(error is AiException)
            val ai = error as AiException
            assertEquals(AiException.Kind.RATE_LIMIT, ai.kind)
            assertTrue(ai.isRetryable)
        } finally {
            server.shutdown()
        }
    }
}
