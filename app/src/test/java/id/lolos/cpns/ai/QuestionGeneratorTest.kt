package id.lolos.cpns.ai

import id.lolos.cpns.core.ExamTypes
import id.lolos.cpns.core.Sections
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuestionGeneratorTest {

    private class FakeAi(vararg responses: Any) : AiClient {
        val requests = mutableListOf<AiRequest>()
        private val queue = ArrayDeque(responses.toList())

        override suspend fun stream(request: AiRequest, onDelta: (String) -> Unit): String = generate(request)

        override suspend fun generate(request: AiRequest): String {
            requests += request
            val next = if (queue.size > 1) queue.removeFirst() else queue.firstOrNull() ?: ""
            if (next is Throwable) throw next
            return next as String
        }

        override suspend fun testConnection(): String = "fake-model"
    }

    private fun questionsJson(section: String, count: Int, offset: Int = 0): String {
        val tkp = section == Sections.TKP
        val items = (1..count).map { i ->
            val n = offset + i
            if (tkp) {
                """{"topic":"TKP","stem":"Skenario TKP nomor $n","options":[""" +
                    (1..5).joinToString(",") { s ->
                        """{"text":"Respons $s nomor $n","score":${6 - s},"note":"Alasan $s"}"""
                    } + """],"difficulty":"Sedang"}"""
            } else {
                """{"topic":"Topik","stem":"Soal nomor $n","options":["A$n","B$n","C$n","D$n","E$n"],"answer":"A","difficulty":"Sedang"}"""
            }
        }
        return """{"questions":[${items.joinToString(",")}]}"""
    }

    private fun spec(
        section: String = Sections.TIU,
        exam: String = ExamTypes.SKD,
        count: Int = 5,
        fieldId: String? = null,
        formasi: String? = null,
        difficulty: String? = "Campuran",
    ) = GenerateSpec(exam, section, count, fieldId, formasi, null, difficulty)

    @Test
    fun zeroCountSkipsAi() = runTest {
        val ai = FakeAi()
        val progress = mutableListOf<Pair<Float, String>>()
        val result = QuestionGeneratorImpl(ai, retryDelayMillis = 0)
            .generate(spec(count = 0)) { p, m -> progress += p to m }
        assertEquals(0, result.size)
        assertEquals(0, ai.requests.size)
        assertEquals(1f, progress.single().first)
    }

    @Test
    fun fillsCountAcrossBatchesWithDedupAndAvoidList() = runTest {
        val ai = FakeAi(questionsJson(Sections.TWK, 10, offset = 0), questionsJson(Sections.TWK, 10, offset = 10))
        val progress = mutableListOf<Pair<Float, String>>()

        val result = QuestionGeneratorImpl(ai, retryDelayMillis = 0)
            .generate(spec(section = Sections.TWK, count = 20)) { p, m -> progress += p to m }

        assertEquals(20, result.size)
        assertEquals(20, result.map { it.stem }.distinct().size)
        assertEquals(2, ai.requests.size)
        assertTrue(ai.requests.all { it.json })
        assertTrue(ai.requests[1].messages.last().content.contains("JANGAN mengulang"))
        assertTrue(ai.requests[1].messages.last().content.contains("Soal nomor 1"))
        assertEquals(1f, progress.last().first)
        assertTrue(progress.last().second.contains("siap (20 soal)"))
        assertTrue(progress.all { it.first in 0f..1f })
        assertTrue(progress.zipWithNext().all { (a, b) -> b.first >= a.first })
    }

    @Test
    fun deduplicatesRepeatedStems() = runTest {
        val batch = """
            {"questions":[
              {"stem":"Soal sama","options":["a","b","c","d","e"],"answer":"A"},
              {"stem":"Soal sama","options":["a","b","c","d","e"],"answer":"B"},
              {"stem":"Soal unik 1","options":["a","b","c","d","e"],"answer":"A"},
              {"stem":"Soal unik 2","options":["a","b","c","d","e"],"answer":"A"},
              {"stem":"Soal unik 3","options":["a","b","c","d","e"],"answer":"A"}
            ]}
        """.trimIndent()
        val ai = FakeAi(batch, questionsJson(Sections.TIU, 2, offset = 100))

        val result = QuestionGeneratorImpl(ai, retryDelayMillis = 0)
            .generate(spec(section = Sections.TIU, count = 5))

        assertEquals(5, result.size)
        assertEquals(4, result.count { it.stem != "Soal sama" })
        assertEquals(1, result.count { it.stem == "Soal sama" })
        assertEquals(2, ai.requests.size)
    }

    @Test
    fun retriesRateLimitThenSucceeds() = runTest {
        val ai = FakeAi(
            AiException("limit", AiException.Kind.RATE_LIMIT),
            questionsJson(Sections.TKP, 5),
        )

        val result = QuestionGeneratorImpl(ai, retryDelayMillis = 0)
            .generate(spec(section = Sections.TKP, count = 5))

        assertEquals(5, result.size)
        assertTrue(result.all { it.isTkp })
        assertEquals(2, ai.requests.size)
    }

    @Test
    fun nonRetryableErrorIsRethrown() = runTest {
        val ai = FakeAi(AiException("kunci salah", AiException.Kind.AUTH))

        val error = runCatching {
            QuestionGeneratorImpl(ai, retryDelayMillis = 0).generate(spec())
        }.exceptionOrNull()

        assertTrue(error is AiException)
        assertEquals(AiException.Kind.AUTH, (error as AiException).kind)
        assertEquals(1, ai.requests.size)
    }

    @Test
    fun givesUpAfterRepeatedInvalidResponses() = runTest {
        val ai = FakeAi("bukan json")

        val error = runCatching {
            QuestionGeneratorImpl(ai, retryDelayMillis = 0).generate(spec(count = 5))
        }.exceptionOrNull()

        assertTrue(error is AiException)
        assertEquals(AiException.Kind.PARSE, (error as AiException).kind)
        assertEquals(3, ai.requests.size)
    }

    @Test
    fun buildsSkbPromptWithFieldFormasiAndDifficulty() = runTest {
        val ai = FakeAi(questionsJson(Sections.SKB, 5))

        QuestionGeneratorImpl(ai, retryDelayMillis = 0).generate(
            spec(
                section = Sections.SKB,
                exam = ExamTypes.SKB,
                fieldId = "guru",
                formasi = "Guru Kelas SD",
                difficulty = "HOTS",
            ),
        )

        val request = ai.requests.single()
        assertTrue(request.system.orEmpty().contains("Seleksi Kompetensi Bidang"))
        val user = request.messages.single().content
        assertTrue(user.contains("Buatkan 5 soal"))
        assertTrue(user.contains("Guru Kelas SD"))
        assertTrue(user.contains("HOTS"))
        assertTrue(user.contains("\"answer\":\"A\""))
        assertEquals(false, user.contains("\"score\""))
    }

    @Test
    fun buildsTkpPromptWithScoringSchema() = runTest {
        val ai = FakeAi(questionsJson(Sections.TKP, 2))

        QuestionGeneratorImpl(ai, retryDelayMillis = 0)
            .generate(spec(section = Sections.TKP, count = 2))

        val user = ai.requests.single().messages.single().content
        assertTrue(user.contains("\"score\""))
        assertTrue(user.contains("WAJIB berbeda"))
        assertTrue(user.contains("Buatkan 2 soal"))
    }
}
