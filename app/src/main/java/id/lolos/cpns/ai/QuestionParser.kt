package id.lolos.cpns.ai

import id.lolos.cpns.core.Options
import id.lolos.cpns.core.Question
import id.lolos.cpns.core.QuestionOption
import id.lolos.cpns.core.Sections
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import java.util.UUID

/**
 * Parser output JSON dari model AI menjadi daftar [Question] yang valid.
 *
 * Toleran terhadap pembungkus yang umum (markdown fence, teks pembuka, objek
 * `{"questions": [...]}` atau array langsung), tetapi validasi butir soal ketat:
 * - tepat 5 opsi unik dan tidak kosong;
 * - TWK/TIU/SKB: kunci harus dapat dipetakan ke salah satu opsi (huruf, indeks, atau teks);
 * - TKP: kelima opsi punya skor berbeda tepat 1..5 (tanpa kunci tunggal).
 * Butir yang tidak valid dibuang agar generator bisa mengulang kekurangannya.
 */
object QuestionParser {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parse(
        raw: String,
        spec: GenerateSpec,
        idFactory: () -> String = { UUID.randomUUID().toString() },
    ): List<Question> {
        if (raw.isBlank()) return emptyList()
        return extractItems(raw).mapNotNull { item ->
            try {
                parseItem(item, spec, idFactory())
            } catch (_: Exception) {
                null
            }
        }
    }

    // ------------------------------------------------------------------
    // Ekstraksi JSON
    // ------------------------------------------------------------------

    private fun extractItems(raw: String): List<JsonObject> {
        val text = raw.trim()
        if (text.isEmpty()) return emptyList()
        val candidates = LinkedHashSet<JsonElement>()
        parseJson(text)?.let { candidates += it }
        val firstArr = text.indexOf('[')
        val lastArr = text.lastIndexOf(']')
        if (firstArr >= 0 && lastArr > firstArr) {
            parseJson(text.substring(firstArr, lastArr + 1))?.let { candidates += it }
        }
        val firstObj = text.indexOf('{')
        val lastObj = text.lastIndexOf('}')
        if (firstObj >= 0 && lastObj > firstObj) {
            parseJson(text.substring(firstObj, lastObj + 1))?.let { candidates += it }
        }
        for (candidate in candidates) {
            val objects = objectsOf(candidate)
            if (objects.isNotEmpty()) return objects
        }
        return emptyList()
    }

    private fun parseJson(text: String): JsonElement? = try {
        json.parseToJsonElement(text)
    } catch (_: Exception) {
        null
    }

    private fun objectsOf(element: JsonElement): List<JsonObject> = when (element) {
        is JsonArray -> element.mapNotNull { it as? JsonObject }
        is JsonObject -> {
            val array = QUESTION_KEYS.firstNotNullOfOrNull { key -> element[key] as? JsonArray }
            when {
                array != null -> array.mapNotNull { it as? JsonObject }
                element.hasAny(STEM_KEYS) -> listOf(element)
                else -> emptyList()
            }
        }
        else -> emptyList()
    }

    // ------------------------------------------------------------------
    // Satu butir soal
    // ------------------------------------------------------------------

    private fun parseItem(item: JsonObject, spec: GenerateSpec, id: String): Question? {
        val stem = item.stringOf(STEM_KEYS)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val options = parseOptions(item)
        if (options.size != 5) return null
        if (options.map { normalize(it.text) }.toSet().size != options.size) return null

        val topic = item.stringOf(TOPIC_KEYS)?.trim().orEmpty()
        val difficulty = item.stringOf(DIFFICULTY_KEYS)?.let { normalizeDifficulty(it) }
            ?: defaultDifficulty(spec)

        val isSkb = spec.section == Sections.SKB
        val fieldId = if (isSkb) spec.fieldId else null
        val formasi = if (isSkb) spec.formasi?.trim()?.takeIf { it.isNotEmpty() } else null

        if (spec.section == Sections.TKP) {
            val scores = options.map { it.score }
            if (scores.any { it == null }) return null
            if (scores.filterNotNull().sorted() != listOf(1, 2, 3, 4, 5)) return null
            return Question(
                id = id,
                exam = spec.exam,
                section = spec.section,
                topic = topic,
                stem = stem,
                options = options,
                answerIndex = null,
                difficulty = difficulty,
                fieldId = fieldId,
                formasi = formasi,
            )
        }

        val answer = resolveAnswer(item, options) ?: return null
        return Question(
            id = id,
            exam = spec.exam,
            section = spec.section,
            topic = topic,
            stem = stem,
            options = options,
            answerIndex = answer,
            difficulty = difficulty,
            fieldId = fieldId,
            formasi = formasi,
        )
    }

    private fun parseOptions(item: JsonObject): List<QuestionOption> {
        val element = OPTION_KEYS.firstNotNullOfOrNull { item[it] } ?: return emptyList()
        val rawOptions: List<QuestionOption> = when (element) {
            is JsonArray -> element.mapNotNull { parseOption(it) }
            is JsonObject -> element.entries
                .sortedBy { it.key }
                .mapNotNull { parseOption(it.value) }
            else -> emptyList()
        }
        val seen = HashSet<String>()
        return rawOptions.mapNotNull { option ->
            val text = cleanOptionText(option.text)
            if (text.isEmpty()) return@mapNotNull null
            if (!seen.add(normalize(text))) return@mapNotNull null
            option.copy(text = text)
        }
    }

    private fun parseOption(element: JsonElement): QuestionOption? = when (element) {
        is JsonPrimitive -> element.contentOrNull?.let { QuestionOption(it) }
        is JsonObject -> {
            val text = element.stringOf(OPTION_TEXT_KEYS)?.trim().orEmpty()
            if (text.isEmpty()) {
                null
            } else {
                QuestionOption(
                    text = text,
                    score = element.intOf(SCORE_KEYS)?.takeIf { it in 1..5 },
                    note = element.stringOf(NOTE_KEYS)?.trim()?.takeIf { it.isNotEmpty() },
                )
            }
        }
        else -> null
    }

    private fun cleanOptionText(text: String): String = text
        .trim()
        .removePrefix("\"").removeSuffix("\"")
        .replace(Regex("^[A-Ea-e][.)]\\s+"), "")
        .replace(Regex("\\s+"), " ")
        .trim()

    // ------------------------------------------------------------------
    // Kunci jawaban
    // ------------------------------------------------------------------

    private fun resolveAnswer(item: JsonObject, options: List<QuestionOption>): Int? {
        val element = ANSWER_KEYS.firstNotNullOfOrNull { item[it] } ?: return null
        return resolveAnswerElement(element, options)
    }

    private fun resolveAnswerElement(element: JsonElement, options: List<QuestionOption>): Int? = when (element) {
        is JsonPrimitive -> {
            val number = element.intOrNull
                ?: element.contentOrNull?.trim()?.toIntOrNull()
            if (number != null) {
                normalizeIndex(number, options.size)
            } else {
                val text = element.contentOrNull?.trim().orEmpty()
                if (text.isEmpty()) {
                    null
                } else {
                    val byLetter = Options.indexOfLetter(text)?.takeIf { it in options.indices }
                    if (byLetter != null) {
                        byLetter
                    } else {
                        val norm = normalize(text)
                        val exact = options.indexOfFirst { normalize(it.text) == norm }
                        if (exact >= 0) {
                            exact
                        } else {
                            options.indexOfFirst { option ->
                                val optionNorm = normalize(option.text)
                                optionNorm.startsWith(norm) || norm.startsWith(optionNorm)
                            }.takeIf { it >= 0 }
                        }
                    }
                }
            }
        }
        is JsonObject -> {
            val inner = element["index"] ?: element["idx"] ?: element["letter"]
                ?: element["huruf"] ?: element["text"] ?: element["teks"]
            inner?.let { resolveAnswerElement(it, options) }
        }
        else -> null
    }

    /** Indeks 0-based bila masuk; selain itu anggap 1-based (mis. kunci "5" untuk opsi E). */
    private fun normalizeIndex(value: Int, size: Int): Int? = when {
        value in 0 until size -> value
        value in 1..size -> value - 1
        else -> null
    }

    // ------------------------------------------------------------------
    // Helper JSON & teks
    // ------------------------------------------------------------------

    private fun JsonObject.stringOf(keys: List<String>): String? =
        keys.firstNotNullOfOrNull { key -> (this[key] as? JsonPrimitive)?.contentOrNull }

    private fun JsonObject.intOf(keys: List<String>): Int? =
        keys.firstNotNullOfOrNull { key ->
            val primitive = this[key] as? JsonPrimitive ?: return@firstNotNullOfOrNull null
            primitive.intOrNull ?: primitive.contentOrNull?.trim()?.toDoubleOrNull()?.toInt()
        }

    private fun JsonObject.hasAny(keys: List<String>): Boolean = keys.any { this[it] != null }

    private fun normalize(text: String): String =
        text.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()

    private fun normalizeDifficulty(value: String): String {
        val clean = value.trim()
        return DIFFICULTIES.firstOrNull { it.equals(clean, ignoreCase = true) } ?: "Sedang"
    }

    private fun defaultDifficulty(spec: GenerateSpec): String {
        val requested = spec.difficulty?.trim()
        return DIFFICULTIES.firstOrNull { it.equals(requested, ignoreCase = true) } ?: "Sedang"
    }

    private val DIFFICULTIES = listOf("Mudah", "Sedang", "Sulit", "HOTS")

    private val QUESTION_KEYS = listOf("questions", "soal", "items", "data", "results", "list")
    private val STEM_KEYS = listOf("stem", "question", "soal", "pertanyaan", "text")
    private val TOPIC_KEYS = listOf("topic", "topik", "kategori", "category", "subtopic")
    private val OPTION_KEYS = listOf("options", "opsi", "pilihan", "choices", "answers", "jawaban")
    private val OPTION_TEXT_KEYS = listOf("text", "teks", "option", "opsi", "label", "content", "isi", "value")
    private val SCORE_KEYS = listOf("score", "skor", "nilai", "poin", "points", "weight")
    private val NOTE_KEYS = listOf("note", "catatan", "alasan", "reason", "explanation", "pembahasan", "penjelasan")
    private val ANSWER_KEYS = listOf(
        "answer", "kunci", "key", "correct", "correctAnswer", "jawaban", "answerIndex", "correctIndex", "index",
    )
    private val DIFFICULTY_KEYS = listOf("difficulty", "kesulitan", "level")
}
