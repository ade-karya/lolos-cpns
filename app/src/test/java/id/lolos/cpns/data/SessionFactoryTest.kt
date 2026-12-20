package id.lolos.cpns.data

import id.lolos.cpns.ai.GenerateSpec
import id.lolos.cpns.ai.QuestionGenerator
import id.lolos.cpns.core.ExamTypes
import id.lolos.cpns.core.Modes
import id.lolos.cpns.core.Question
import id.lolos.cpns.core.QuestionOption
import id.lolos.cpns.core.Sections
import id.lolos.cpns.core.Session
import id.lolos.cpns.core.SessionConfig
import id.lolos.cpns.core.SessionQuestion
import id.lolos.cpns.core.SkdFormat
import id.lolos.cpns.core.SkbFields
import id.lolos.cpns.core.SkbFormat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionFactoryTest {

    private class FakeRepo : Repo {
        val sessions = mutableListOf<Session>()
        var reviewItems: List<ReviewItem> = emptyList()
        var finishedCalls = 0
        val _reviewCount = MutableStateFlow(0)
        override val reviewCount: StateFlow<Int> = _reviewCount
        private var seq = 0

        override suspend fun createSession(config: SessionConfig, questions: List<Question>, title: String): Session {
            sessions.removeAll { it.finishedAt == null }
            val s = Session(
                id = "sesi-${++seq}",
                config = config,
                title = title,
                questions = questions.map { SessionQuestion(it) },
                startedAt = 1_000L,
            )
            sessions += s
            return s
        }

        override suspend fun getSession(id: String): Session? = sessions.firstOrNull { it.id == id }
        override suspend fun getActiveSession(): Session? = sessions.lastOrNull { it.finishedAt == null }
        override suspend fun saveSession(session: Session) {
            val i = sessions.indexOfFirst { it.id == session.id }
            if (i >= 0) sessions[i] = session
        }

        override suspend fun finishSession(session: Session, durationSec: Long): Session {
            finishedCalls++
            return session
        }

        override suspend fun deleteSession(id: String) {
            sessions.removeAll { it.id == id }
        }

        override suspend fun listFinishedSessions(limit: Int): List<Session> =
            sessions.filter { it.finishedAt != null }.take(limit)

        override suspend fun listReviewItems(): List<ReviewItem> = reviewItems
        override suspend fun syncReviewForAnswer(question: Question, selectedIndex: Int?, mode: String) = Unit
        override suspend fun removeReviewItem(questionId: String) = Unit
        override suspend fun clearReviewItems() {
            reviewItems = emptyList()
        }

        override suspend fun findQuestion(questionId: String): Question? =
            reviewItems.firstOrNull { it.question.id == questionId }?.question
                ?: sessions.flatMap { it.questions }.firstOrNull { it.q.id == questionId }?.q

        override suspend fun clearAllData() {
            sessions.clear()
            reviewItems = emptyList()
        }
    }

    private class FakeGenerator : QuestionGenerator {
        val specs = mutableListOf<GenerateSpec>()
        var onProgressHook: ((Float, String) -> Unit)? = null

        override suspend fun generate(spec: GenerateSpec, onProgress: (Float, String) -> Unit): List<Question> {
            specs += spec
            onProgressHook?.invoke(0f, "Menyusun ${Sections.label(spec.section)} 0/${spec.count}")
            val out = (1..spec.count).map { i -> question(spec, i) }
            onProgress(0.5f, "Menyusun ${Sections.label(spec.section)} ${spec.count / 2}/${spec.count}")
            onProgress(1f, "Soal ${Sections.label(spec.section)} siap (${spec.count} soal)")
            return out
        }

        private fun question(spec: GenerateSpec, i: Int): Question {
            val tkp = spec.section == Sections.TKP
            return Question(
                id = "${spec.section}-$i",
                exam = spec.exam,
                section = spec.section,
                topic = "Topik $i",
                stem = "Stem ${spec.section} nomor $i",
                options = if (tkp) {
                    (1..5).map { QuestionOption("Opsi $it", score = it, note = "alasan $it") }
                } else {
                    (0..4).map { QuestionOption("Opsi $it") }
                },
                answerIndex = if (tkp) null else 0,
                fieldId = spec.fieldId,
                formasi = spec.formasi,
            )
        }
    }

    @Test
    fun skdSimulationUsesOfficialFormat() = runTest {
        val repo = FakeRepo()
        val gen = FakeGenerator()
        val factory = SessionFactory(repo, gen)
        val progress = mutableListOf<Pair<Float, String>>()

        val session = factory.createSkdSimulation { p, m -> progress += p to m }

        assertEquals(ExamTypes.SKD, session.config.exam)
        assertEquals(Modes.SIMULASI_SKD, session.config.mode)
        assertTrue(session.config.timed)
        assertEquals(SkdFormat.sections, session.config.sections)
        assertEquals("Simulasi CAT SKD", session.title)
        assertEquals(110, session.questions.size)
        assertEquals(listOf(Sections.TWK, Sections.TIU, Sections.TKP), session.questions.map { it.q.section }.distinct())
        assertEquals(30, session.questions.count { it.q.section == Sections.TWK })
        assertEquals(35, session.questions.count { it.q.section == Sections.TIU })
        assertEquals(45, session.questions.count { it.q.section == Sections.TKP })
        assertEquals(110, session.questions.map { it.q.id }.distinct().size)

        // Generator dipanggil berurutan per subtes dengan jumlah resmi.
        assertEquals(listOf(Sections.TWK, Sections.TIU, Sections.TKP), gen.specs.map { it.section })
        assertEquals(listOf(30, 35, 45), gen.specs.map { it.count })
        assertTrue(gen.specs.all { it.exam == ExamTypes.SKD })

        // Progres: ada, dalam 0..1, tidak menurun, berakhir 1f.
        assertTrue(progress.size >= 5)
        assertTrue(progress.all { it.first in 0f..1f })
        assertTrue(progress.all { it.second.isNotBlank() })
        for (i in 1 until progress.size) {
            assertTrue("Progres menurun di indeks $i: ${progress[i - 1]} -> ${progress[i]}", progress[i].first >= progress[i - 1].first)
        }
        assertEquals(1f, progress.last().first)
        assertEquals("Semua soal siap", progress.last().second)
        assertTrue(progress.first().first == 0f)
        assertTrue(progress.first().second.contains("TWK"))
    }

    @Test
    fun skbTryoutMapsPaketFieldAndFormasi() = runTest {
        val repo = FakeRepo()
        val gen = FakeGenerator()
        val factory = SessionFactory(repo, gen)
        val field = SkbFields.byId("guru")
        val paket = SkbFormat.byId("ringkas")
        val progress = mutableListOf<Pair<Float, String>>()

        val session = factory.createSkbTryout(paket, field, "  Guru Kelas SD  ") { p, m -> progress += p to m }

        assertEquals(ExamTypes.SKB, session.config.exam)
        assertEquals(Modes.TRYOUT_SKB, session.config.mode)
        assertTrue(session.config.timed)
        assertEquals(field.id, session.config.fieldId)
        assertEquals(field.label, session.config.fieldLabel)
        assertEquals("Guru Kelas SD", session.config.formasi)
        assertEquals(1, session.config.sections.size)
        assertEquals(Sections.SKB, session.config.sections[0].section)
        assertEquals(40, session.config.sections[0].count)
        assertEquals(3600, session.config.sections[0].durationSec)
        assertEquals(40, session.questions.size)
        assertTrue(session.questions.all { it.q.exam == ExamTypes.SKB && it.q.section == Sections.SKB })
        assertTrue(session.title.contains(field.label))
        assertTrue(session.title.contains(paket.label))

        val spec = gen.specs.single()
        assertEquals(ExamTypes.SKB, spec.exam)
        assertEquals(Sections.SKB, spec.section)
        assertEquals(40, spec.count)
        assertEquals("guru", spec.fieldId)
        assertEquals("Guru Kelas SD", spec.formasi)
        assertEquals(1f, progress.last().first)
    }

    @Test
    fun skbTryoutBlankFormasiBecomesNull() = runTest {
        val repo = FakeRepo()
        val gen = FakeGenerator()
        val session = SessionFactory(repo, gen).createSkbTryout(
            SkbFormat.byId("penuh"), SkbFields.byId("kesehatan"), "   ",
        )
        assertNull(session.config.formasi)
        assertNull(gen.specs.single().formasi)
        assertEquals(80, session.questions.size)
        assertEquals(90 * 60, session.config.sections.single().durationSec)
    }

    @Test
    fun practiceUsesRequestedSectionTopicDifficulty() = runTest {
        val repo = FakeRepo()
        val gen = FakeGenerator()
        val factory = SessionFactory(repo, gen)
        val progress = mutableListOf<Pair<Float, String>>()

        val session = factory.createPractice(
            section = Sections.TKP,
            count = 15,
            topic = "  Pelayanan Publik ",
            difficulty = "HOTS",
            field = SkbFields.byId("guru"), // diabaikan untuk non-SKB
            formasi = "Abaikan",
        ) { p, m -> progress += p to m }

        assertEquals(ExamTypes.SKD, session.config.exam)
        assertEquals(Modes.LATIHAN, session.config.mode)
        assertFalse(session.config.timed)
        assertEquals("Pelayanan Publik", session.config.topic)
        assertNull(session.config.fieldId)
        assertNull(session.config.fieldLabel)
        assertNull(session.config.formasi)
        assertEquals(1, session.config.sections.size)
        assertEquals(Sections.TKP, session.config.sections[0].section)
        assertEquals(15, session.config.sections[0].count)
        assertEquals(0, session.config.sections[0].durationSec)
        assertEquals("Latihan TKP · Pelayanan Publik", session.title)
        assertEquals(15, session.questions.size)
        assertTrue(session.questions.all { it.q.section == Sections.TKP && it.q.isTkp })

        val spec = gen.specs.single()
        assertEquals(ExamTypes.SKD, spec.exam)
        assertEquals(15, spec.count)
        assertEquals("Pelayanan Publik", spec.topic)
        assertEquals("HOTS", spec.difficulty)
        assertNull(spec.fieldId)
        assertNull(spec.formasi)
        assertEquals(1f, progress.last().first)
    }

    @Test
    fun practiceSkbCarriesFieldAndFormasi() = runTest {
        val repo = FakeRepo()
        val gen = FakeGenerator()
        val field = SkbFields.byId("kesehatan")
        val session = SessionFactory(repo, gen).createPractice(
            section = Sections.SKB,
            count = 8,
            topic = "",
            difficulty = null,
            field = field,
            formasi = " Perawat Ahli Pertama ",
        )
        assertEquals(ExamTypes.SKB, session.config.exam)
        assertEquals(Modes.LATIHAN, session.config.mode)
        assertFalse(session.config.timed)
        assertEquals(field.id, session.config.fieldId)
        assertEquals(field.label, session.config.fieldLabel)
        assertEquals("Perawat Ahli Pertama", session.config.formasi)
        assertEquals("Latihan SKB", session.title)
        val spec = gen.specs.single()
        assertEquals(ExamTypes.SKB, spec.exam)
        assertEquals(field.id, spec.fieldId)
        assertEquals("Perawat Ahli Pertama", spec.formasi)
        assertEquals("Campuran", spec.difficulty)
        assertTrue(session.questions.all { it.q.exam == ExamTypes.SKB && it.q.fieldId == field.id })
    }

    @Test
    fun practiceCountIsClamped() = runTest {
        val repo = FakeRepo()
        val gen = FakeGenerator()
        val factory = SessionFactory(repo, gen)
        val low = factory.createPractice(section = Sections.TWK, count = 0)
        assertEquals(1, low.questions.size)
        val high = factory.createPractice(section = Sections.TIU, count = 999)
        assertEquals(50, high.questions.size)
        assertEquals("Latihan TWK", low.title)
        assertEquals("Latihan TIU", high.title)
    }

    @Test
    fun reviewSessionGroupsBySectionWithoutCallingAi() = runTest {
        val repo = FakeRepo()
        val gen = FakeGenerator()
        fun q(id: String, section: String): Question = Question(
            id = id,
            exam = if (section == Sections.SKB) ExamTypes.SKB else ExamTypes.SKD,
            section = section,
            topic = "Topik $id",
            stem = "Stem $id",
            options = (0..4).map { QuestionOption("Opsi $it") },
            answerIndex = if (section == Sections.TKP) null else 0,
            ).let { q ->
                if (section == Sections.TKP) q.copy(
                    options = (1..5).map { QuestionOption("Opsi $it", score = it) },
                ) else q
            }
        val items = listOf(
            ReviewItem(q("tkp1", Sections.TKP), addedAt = 1, wrongCount = 2, lastWrongAt = 50, sourceMode = Modes.SIMULASI_SKD),
            ReviewItem(q("twk1", Sections.TWK), addedAt = 2, wrongCount = 1, lastWrongAt = 40, sourceMode = Modes.LATIHAN),
            ReviewItem(q("skb1", Sections.SKB), addedAt = 3, wrongCount = 1, lastWrongAt = 30, sourceMode = Modes.TRYOUT_SKB),
            ReviewItem(q("twk2", Sections.TWK), addedAt = 4, wrongCount = 3, lastWrongAt = 20, sourceMode = Modes.LATIHAN),
        )
        repo.reviewItems = items
        val factory = SessionFactory(repo, gen)

        val session = factory.createReviewSession()

        assertTrue(gen.specs.isEmpty())
        assertEquals(Modes.REVIEW, session.config.mode)
        assertFalse(session.config.timed)
        assertEquals(ExamTypes.SKD, session.config.exam)
        assertEquals(listOf("twk1", "twk2", "tkp1", "skb1"), session.questions.map { it.q.id })
        assertEquals(listOf(Sections.TWK, Sections.TKP, Sections.SKB), session.config.sections.map { it.section })
        assertEquals(listOf(2, 1, 1), session.config.sections.map { it.count })
        assertTrue(session.config.sections.all { it.durationSec == 0 })
        assertEquals("Review Soal Salah (4 soal)", session.title)
    }

    @Test
    fun reviewSessionAllSkbUsesSkbExam() = runTest {
        val repo = FakeRepo()
        fun q(id: String): Question = Question(
            id = id, exam = ExamTypes.SKB, section = Sections.SKB, topic = "T",
            stem = "Stem $id", options = (0..4).map { QuestionOption("Opsi $it") }, answerIndex = 1,
        )
        repo.reviewItems = listOf(
            ReviewItem(q("a"), addedAt = 1, wrongCount = 1, lastWrongAt = 2, sourceMode = Modes.TRYOUT_SKB),
            ReviewItem(q("b"), addedAt = 1, wrongCount = 1, lastWrongAt = 1, sourceMode = Modes.LATIHAN),
        )
        val session = SessionFactory(repo, FakeGenerator()).createReviewSession()
        assertEquals(ExamTypes.SKB, session.config.exam)
        assertEquals(listOf(Sections.SKB), session.config.sections.map { it.section })
        assertEquals(listOf("a", "b"), session.questions.map { it.q.id })
    }

    @Test
    fun reviewSessionThrowsWhenEmpty() = runTest {
        val factory = SessionFactory(FakeRepo(), FakeGenerator())
        val error = runCatching { factory.createReviewSession() }.exceptionOrNull()
        assertNotNull(error)
        assertTrue(error is IllegalStateException)
        assertTrue(error!!.message!!.contains("review", ignoreCase = true))
    }
}
