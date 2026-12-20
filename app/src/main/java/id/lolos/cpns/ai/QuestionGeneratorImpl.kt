package id.lolos.cpns.ai

import id.lolos.cpns.core.Question
import id.lolos.cpns.core.Sections
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/**
 * Generator soal berbasis AI: meminta soal per batch kecil, memvalidasi lewat
 * [QuestionParser], membuang duplikat, dan mengulang kekurangan sampai jumlah
 * yang diminta terpenuhi.
 */
class QuestionGeneratorImpl(
    private val ai: AiClient,
    private val retryDelayMillis: Long = 1_200L,
) : QuestionGenerator {

    override suspend fun generate(
        spec: GenerateSpec,
        onProgress: (Float, String) -> Unit,
    ): List<Question> {
        if (spec.count <= 0) {
            onProgress(1f, "Tidak ada soal yang diminta")
            return emptyList()
        }
        val label = Sections.label(spec.section)
        val batchSize = batchSizeFor(spec.section)
        val maxAttempts = ((spec.count + batchSize - 1) / batchSize) * 2 + 4

        val collected = LinkedHashMap<String, Question>()
        var attempts = 0
        var consecutiveEmpty = 0

        onProgress(0f, "Menyiapkan $label…")
        while (collected.size < spec.count) {
            if (attempts >= maxAttempts) {
                throw AiException(
                    "AI belum berhasil menyusun soal $label yang valid. Coba lagi atau ganti model AI.",
                    AiException.Kind.PARSE,
                )
            }
            attempts++
            val need = minOf(batchSize, spec.count - collected.size)
            val avoid = collected.values.map { it.stem }.takeLast(16)
            val request = AiRequest(
                system = Prompts.generatorSystem(spec),
                messages = listOf(
                    ChatMessage(ChatMessage.USER, Prompts.generateQuestions(spec, need, avoid)),
                ),
                json = true,
                maxOutputTokens = 8192,
            )

            val raw = try {
                ai.generate(request)
            } catch (t: CancellationException) {
                throw t
            } catch (e: AiException) {
                val retryable = e.isRetryable || e.kind == AiException.Kind.EMPTY
                if (retryable && attempts < maxAttempts) {
                    delay(retryDelayMillis)
                    continue
                }
                throw e
            }

            var added = 0
            if (raw.isNotBlank()) {
                for (question in QuestionParser.parse(raw, spec)) {
                    if (collected.size >= spec.count) break
                    val key = dedupKey(question.stem)
                    if (key.isEmpty() || collected.containsKey(key)) continue
                    collected[key] = question
                    added++
                }
            }

            if (added == 0) {
                consecutiveEmpty++
                if (consecutiveEmpty >= 3) {
                    throw AiException(
                        "AI beberapa kali tidak menghasilkan soal $label yang valid. Coba lagi atau ganti model AI.",
                        AiException.Kind.PARSE,
                    )
                }
                delay(retryDelayMillis)
            } else {
                consecutiveEmpty = 0
                onProgress(
                    collected.size / spec.count.toFloat(),
                    "Menyusun $label ${collected.size}/${spec.count}",
                )
            }
        }

        onProgress(1f, "Soal $label siap (${spec.count} soal)")
        return collected.values.toList()
    }

    private fun batchSizeFor(section: String): Int = when (section) {
        Sections.TWK -> 15
        Sections.TIU -> 12
        Sections.TKP -> 15
        Sections.SKB -> 10
        else -> 10
    }

    private fun dedupKey(stem: String): String =
        stem.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()
}
