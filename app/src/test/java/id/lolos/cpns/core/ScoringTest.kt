package id.lolos.cpns.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoringTest {

    private fun objective(section: String, answer: Int? = 0): Question {
        val exam = if (section == Sections.SKB) ExamTypes.SKB else ExamTypes.SKD
        return Question(
            id = "obj-$section-$answer-${idSeq++}",
            exam = exam,
            section = section,
            topic = "Topik",
            stem = "Stem soal $section",
            options = (0..4).map { QuestionOption("Opsi $it") },
            answerIndex = answer,
        )
    }

    private var idSeq = 0

    private fun tkp(): Question = Question(
        id = "tkp-${idSeq++}",
        exam = ExamTypes.SKD,
        section = Sections.TKP,
        topic = "Pelayanan Publik",
        stem = "Stem TKP",
        options = listOf(
            QuestionOption("A", score = 5, note = "terbaik"),
            QuestionOption("B", score = 4),
            QuestionOption("C", score = 3),
            QuestionOption("D", score = 2),
            QuestionOption("E", score = 1),
        ),
        answerIndex = null,
    )

    @Test
    fun objectiveScoring() {
        val q = objective(Sections.TWK, answer = 2)
        assertEquals(5, Scoring.scoreFor(q, 2))
        assertEquals(0, Scoring.scoreFor(q, 1))
        assertEquals(0, Scoring.scoreFor(q, null))
        assertEquals(0, Scoring.scoreFor(q, 9))
        assertEquals(true, Scoring.isCorrect(q, 2))
        assertEquals(false, Scoring.isCorrect(q, 1))
        assertEquals(false, Scoring.isCorrect(q, null))
        assertNull(Scoring.isCorrect(tkp(), 0))
        assertFalse(q.isTkp)
        assertTrue(tkp().isTkp)
    }

    @Test
    fun tkpScoringAndMastery() {
        val q = tkp()
        assertEquals(5, Scoring.scoreFor(q, 0))
        assertEquals(4, Scoring.scoreFor(q, 1))
        assertEquals(3, Scoring.scoreFor(q, 2))
        assertEquals(1, Scoring.scoreFor(q, 4))
        assertEquals(0, Scoring.scoreFor(q, null))
        assertEquals(0, Scoring.scoreFor(q, 7))

        assertTrue(Scoring.isMastered(q, 0))
        assertTrue(Scoring.isMastered(q, 1))
        assertFalse(Scoring.isMastered(q, 2))
        assertFalse(Scoring.isMastered(q, null))

        assertFalse(Scoring.needsReview(q, 0))
        assertFalse(Scoring.needsReview(q, 1))
        assertTrue(Scoring.needsReview(q, 2))
        assertTrue(Scoring.needsReview(q, null))
        assertEquals(0, q.bestOptionIndex)
    }

    @Test
    fun objectiveMasteryAndReview() {
        val q = objective(Sections.TIU, answer = 3)
        assertTrue(Scoring.isMastered(q, 3))
        assertFalse(Scoring.isMastered(q, 2))
        assertFalse(Scoring.needsReview(q, 3))
        assertTrue(Scoring.needsReview(q, 2))
        assertTrue(Scoring.needsReview(q, null))
        assertEquals(3, q.bestOptionIndex)
    }

    @Test
    fun summarizeSkdSimulationPassed() {
        val questions = buildList {
            repeat(30) { add(SessionQuestion(objective(Sections.TWK), selectedIndex = 0)) } // 150
            repeat(20) { add(SessionQuestion(objective(Sections.TIU), selectedIndex = 0)) } // 100
            repeat(15) { add(SessionQuestion(objective(Sections.TIU), selectedIndex = 1)) } // 0
            repeat(45) { add(SessionQuestion(tkp(), selectedIndex = 1)) } // 45 * 4 = 180
        }
        val session = Session(
            id = "s1",
            config = SessionConfig(
                exam = ExamTypes.SKD,
                mode = Modes.SIMULASI_SKD,
                sections = SkdFormat.sections,
                timed = true,
            ),
            title = "Simulasi CAT SKD",
            questions = questions,
            startedAt = 0L,
        )
        val summary = Scoring.summarize(session, durationSec = 5_000, reviewAdded = 7)

        assertEquals(110, summary.questionCount)
        assertEquals(550, summary.maxScore)
        assertEquals(150 + 100 + 180, summary.totalScore)
        assertEquals(7, summary.reviewAdded)
        assertEquals(5_000, summary.durationSec)
        assertEquals(50, summary.correctCount) // hanya skor penuh: 30 TWK + 20 TIU; TKP berskor 4 tidak dihitung

        val twk = summary.perSection.first { it.section == Sections.TWK }
        val tiu = summary.perSection.first { it.section == Sections.TIU }
        val tkp = summary.perSection.first { it.section == Sections.TKP }
        assertEquals(150, twk.score)
        assertEquals(150, twk.maxScore)
        assertEquals(65, twk.passingGrade)
        assertEquals(true, twk.passed)
        assertEquals(110, summary.perSection.sumOf { it.total })
        assertEquals(100, tiu.score)
        assertEquals(175, tiu.maxScore)
        assertEquals(80, tiu.passingGrade)
        assertEquals(true, tiu.passed)
        assertEquals(180, tkp.score)
        assertEquals(225, tkp.maxScore)
        assertEquals(166, tkp.passingGrade)
        assertEquals(true, tkp.passed)
        assertEquals(true, summary.passed)
    }

    @Test
    fun summarizeSkdSimulationFailsWhenOneSectionBelowPassingGrade() {
        fun passedQuestions(): List<SessionQuestion> = buildList {
            repeat(30) { add(SessionQuestion(objective(Sections.TWK), selectedIndex = 0)) } // 150
            repeat(16) { add(SessionQuestion(objective(Sections.TIU), selectedIndex = 0)) } // 80 (pas PG)
            repeat(19) { add(SessionQuestion(objective(Sections.TIU), selectedIndex = 2)) } // 0
            repeat(33) { add(SessionQuestion(tkp(), selectedIndex = 0)) } // 165
            repeat(12) { add(SessionQuestion(tkp(), selectedIndex = 4)) } // 12 → total TKP 177
        }
        val base = Session(
            id = "s2",
            config = SessionConfig(ExamTypes.SKD, Modes.SIMULASI_SKD, SkdFormat.sections, timed = true),
            title = "Simulasi",
            questions = passedQuestions(),
            startedAt = 0L,
        )
        val summary = Scoring.summarize(base, 1000)
        val tiu = summary.perSection.first { it.section == Sections.TIU }
        val tkp = summary.perSection.first { it.section == Sections.TKP }
        assertEquals(80, tiu.score)
        assertEquals(175, tiu.maxScore) // 35 soal TIU × 5
        assertEquals(true, tiu.passed)
        assertEquals(177, tkp.score)
        assertEquals(true, tkp.passed)
        assertEquals(true, summary.passed)

        // Turunkan satu jawaban TIU benar menjadi salah → TIU 75 < 80, simulasi gagal.
        val failedQuestions = passedQuestions().map { sq ->
            if (sq.q.section == Sections.TIU && sq.selectedIndex == 0) sq.copy(selectedIndex = 3) else sq
        }
        // Buat hanya 15 soal TIU benar dari 35; 5 soal pertama yang benar diubah jadi salah.
        var changed = 0
        val fail = passedQuestions().map { sq ->
            if (sq.q.section == Sections.TIU && sq.selectedIndex == 0 && changed < 1) {
                changed++
                sq.copy(selectedIndex = 4)
            } else sq
        }
        val summaryFail = Scoring.summarize(base.copy(id = "s3", questions = fail), 1000)
        assertEquals(75, summaryFail.perSection.first { it.section == Sections.TIU }.score)
        assertEquals(false, summaryFail.perSection.first { it.section == Sections.TIU }.passed)
        assertEquals(false, summaryFail.passed)
        assertEquals(true, summaryFail.perSection.first { it.section == Sections.TWK }.passed)
        assertEquals(true, summaryFail.perSection.first { it.section == Sections.TKP }.passed)
        assertEquals(110, failedQuestions.size)
    }

    @Test
    fun summarizeNonSimulationHasNoPassingGrade() {
        val q = objective(Sections.TIU, answer = 1)
        val session = Session(
            id = "s4",
            config = SessionConfig(
                ExamTypes.SKD, Modes.LATIHAN,
                listOf(SectionSpec(Sections.TIU, 2, 0)), timed = false,
            ),
            title = "Latihan TIU",
            questions = listOf(
                SessionQuestion(q, selectedIndex = 1),
                SessionQuestion(q.copy(id = "q2"), selectedIndex = null),
            ),
            startedAt = 0L,
        )
        val summary = Scoring.summarize(session, 30)
        assertEquals(5, summary.totalScore)
        assertEquals(10, summary.maxScore)
        assertNull(summary.passed)
        assertEquals(1, summary.correctCount)
        val sec = summary.perSection.single()
        assertNull(sec.passingGrade)
        assertNull(sec.passed)
        assertEquals(1, sec.correct)
        assertEquals(2, sec.total)
    }

    @Test
    fun normalized100() {
        assertEquals(100.0, Scoring.normalized100(400, 400), 0.0001)
        assertEquals(72.7272, Scoring.normalized100(400, 550), 0.001)
        assertEquals(0.0, Scoring.normalized100(10, 0), 0.0001)
    }
}
