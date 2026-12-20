package id.lolos.cpns.ai

import id.lolos.cpns.core.ExamTypes
import id.lolos.cpns.core.Sections
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuestionParserTest {

    private var idSeq = 0

    private fun ids(): () -> String = { "id-${++idSeq}" }

    private fun spec(
        section: String = Sections.TIU,
        exam: String = ExamTypes.SKD,
        fieldId: String? = null,
        formasi: String? = null,
        difficulty: String? = "Campuran",
    ) = GenerateSpec(
        exam = exam,
        section = section,
        count = 5,
        fieldId = fieldId,
        formasi = formasi,
        difficulty = difficulty,
    )

    private fun options(count: Int = 5): String =
        (1..count).joinToString(",") { "\"Opsi $it\"" }

    @Test
    fun parsesFencedWrappedJson() {
        val raw = """
            Berikut soalnya:
            ```json
            {"questions":[{"topic":"Silogisme","stem":"Semua A adalah B. Semua B adalah C.","options":[${options()}],"answer":"C","difficulty":"Sulit"}]}
            ```
        """.trimIndent()

        val result = QuestionParser.parse(raw, spec(), ids())

        assertEquals(1, result.size)
        val q = result.single()
        assertEquals("id-1", q.id)
        assertEquals(ExamTypes.SKD, q.exam)
        assertEquals(Sections.TIU, q.section)
        assertEquals("Silogisme", q.topic)
        assertEquals(2, q.answerIndex)
        assertEquals("Sulit", q.difficulty)
        assertEquals(5, q.options.size)
        assertEquals(listOf("Opsi 1", "Opsi 2", "Opsi 3", "Opsi 4", "Opsi 5"), q.options.map { it.text })
        assertNull(q.options[0].score)
        assertNull(q.fieldId)
        assertNull(q.formasi)
    }

    @Test
    fun parsesBareArrayAndAnswerVariants() {
        val raw = """
            [
              {"stem":"Soal 1","options":[${options()}],"answer":"B"},
              {"stem":"Soal 2","options":[${options()}],"answer":3},
              {"stem":"Soal 3","options":[${options()}],"answer":"Opsi 4"},
              {"stem":"Soal 4","options":[${options()}],"answer":"e"},
              {"stem":"Soal 5","options":[${options()}],"answer":"opsi 1"}
            ]
        """.trimIndent()

        val result = QuestionParser.parse(raw, spec())

        assertEquals(5, result.size)
        assertEquals(listOf(1, 3, 3, 4, 0), result.map { it.answerIndex })
    }

    @Test
    fun acceptsObjectKeyedOptions() {
        val raw = """
            {"stem":"Ibu kota Indonesia?","options":{"A":"Bandung","B":"Surabaya","C":"Jakarta","D":"Medan","E":"Makassar"},"answer":"D"}
        """.trimIndent()

        val q = QuestionParser.parse(raw, spec()).single()

        assertEquals(listOf("Bandung", "Surabaya", "Jakarta", "Medan", "Makassar"), q.options.map { it.text })
        assertEquals(3, q.answerIndex)
    }

    @Test
    fun stripsOptionLetterPrefixes() {
        val raw = """
            {"stem":"S","options":["A. Satu","B) Dua","C. Tiga","D. Empat","E. Lima"],"answer":"A"}
        """.trimIndent()

        val q = QuestionParser.parse(raw, spec()).single()

        assertEquals(listOf("Satu", "Dua", "Tiga", "Empat", "Lima"), q.options.map { it.text })
    }

    @Test
    fun tkpParsesScoresAndNotesWithoutKey() {
        fun item(scores: List<Int?>, notes: Boolean = true): String {
            val opts = scores.mapIndexed { i, score ->
                buildString {
                    append("{\"text\":\"Respons ${i + 1}\"")
                    if (score != null) append(",\"score\":$score")
                    if (notes) append(",\"note\":\"Alasan ${i + 1}\"")
                    append('}')
                }
            }
            return """{"stem":"Kamu petugas loket. Ada antrean panjang.","options":[${opts.joinToString(",")}]}"""
        }

        val raw = """{"questions":[${item(listOf(5, 4, 3, 2, 1))},${item(listOf(5, 5, 3, 2, 1))},${item(listOf(5, 4, 3, 2, null))}]}"""

        val result = QuestionParser.parse(raw, spec(section = Sections.TKP))

        assertEquals(1, result.size)
        val q = result.single()
        assertTrue(q.isTkp)
        assertNull(q.answerIndex)
        assertEquals(listOf(5, 4, 3, 2, 1), q.options.map { it.score })
        assertEquals("Alasan 1", q.options[0].note)
        assertEquals(0, q.bestOptionIndex)
    }

    @Test
    fun dropsInvalidItems() {
        val raw = """
            {"questions":[
              {"stem":"Valid","options":[${options()}],"answer":"A"},
              {"stem":"Kurang opsi","options":["a","b","c","d"],"answer":"A"},
              {"stem":"Opsi duplikat","options":["a","a","c","d","e"],"answer":"A"},
              {"stem":"Tanpa kunci","options":[${options()}]},
              {"options":[${options()}],"answer":"A"},
              {"stem":"Kunci tidak cocok","options":[${options()}],"answer":"Z"},
              {"stem":"   ","options":[${options()}],"answer":"A"}
            ]}
        """.trimIndent()

        val result = QuestionParser.parse(raw, spec())

        assertEquals(1, result.size)
        assertEquals("Valid", result.single().stem)
    }

    @Test
    fun appliesSpecToSkbQuestions() {
        val raw = """{"stem":"Soal SKB guru","options":[${options()}],"answer":"A"}"""

        val q = QuestionParser.parse(
            raw,
            spec(
                section = Sections.SKB,
                exam = ExamTypes.SKB,
                fieldId = "guru",
                formasi = "  Guru Kelas SD  ",
                difficulty = "HOTS",
            ),
        ).single()

        assertEquals(ExamTypes.SKB, q.exam)
        assertEquals(Sections.SKB, q.section)
        assertEquals("guru", q.fieldId)
        assertEquals("Guru Kelas SD", q.formasi)
        assertEquals("HOTS", q.difficulty)
    }

    @Test
    fun ignoresFieldForNonSkbAndFallsBackToSedang() {
        val raw = """{"stem":"Soal TWK","options":[${options()}],"answer":"A","difficulty":"Luar biasa"}"""

        val q = QuestionParser.parse(
            raw,
            spec(section = Sections.TWK, fieldId = "guru", formasi = "X", difficulty = "Sulit"),
        ).single()

        assertNull(q.fieldId)
        assertNull(q.formasi)
        assertEquals("Sedang", q.difficulty)
    }

    @Test
    fun returnsEmptyForBlankOrGarbage() {
        assertEquals(0, QuestionParser.parse("", spec()).size)
        assertEquals(0, QuestionParser.parse("   ", spec()).size)
        assertEquals(0, QuestionParser.parse("tidak ada json di sini", spec()).size)
        assertEquals(0, QuestionParser.parse("{\"foo\": 1}", spec()).size)
    }
}
