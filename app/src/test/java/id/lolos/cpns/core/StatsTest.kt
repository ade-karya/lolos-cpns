package id.lolos.cpns.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class StatsTest {

    private val utc = ZoneOffset.UTC
    private var seq = 0

    private fun obj(section: String, correct: Boolean): Question {
        val exam = if (section == Sections.SKB) ExamTypes.SKB else ExamTypes.SKD
        return Question(
            id = "q-${seq++}",
            exam = exam,
            section = section,
            topic = "Topik",
            stem = "Stem $section",
            options = (0..4).map { QuestionOption("Opsi $it") },
            answerIndex = 0,
        )
    }

    private fun tkp(score: Int): Question = Question(
        id = "q-${seq++}",
        exam = ExamTypes.SKD,
        section = Sections.TKP,
        topic = "TKP",
        stem = "Stem TKP",
        options = listOf(
            QuestionOption("A", score = 5),
            QuestionOption("B", score = 4),
            QuestionOption("C", score = 3),
            QuestionOption("D", score = 2),
            QuestionOption("E", score = 1),
        ),
        answerIndex = null,
    )

    private fun okTkp(): Pair<Question, Int?> = tkp(5) to 0

    private fun session(
        id: String,
        mode: String,
        qs: List<Pair<Question, Int?>>,
        finishedAt: Long?,
    ): Session {
        val sections = qs.map { it.first.section }.distinct().map { sec ->
            SectionSpec(sec, qs.count { it.first.section == sec }, if (Modes.isTimed(mode)) 60 else 0)
        }
        val exam = if (qs.isNotEmpty() && qs.all { it.first.exam == ExamTypes.SKB }) ExamTypes.SKB else ExamTypes.SKD
        val base = Session(
            id = id,
            config = SessionConfig(exam = exam, mode = mode, sections = sections, timed = Modes.isTimed(mode)),
            title = "Sesi $id",
            questions = qs.map { SessionQuestion(it.first, it.second) },
            startedAt = (finishedAt ?: 0L) - 60_000L,
            finishedAt = finishedAt,
        )
        return if (finishedAt != null) base.copy(summary = Scoring.summarize(base, 600)) else base
    }

    private fun at(y: Int, m: Int, d: Int, h: Int = 10): Long =
        LocalDate.of(y, m, d).atTime(h, 0).atZone(utc).toInstant().toEpochMilli()

    @Test
    fun emptySessionsProduceEmptyOverviewWithWeek() {
        val now = at(2026, 5, 10, 12)
        val stats = StatsCalculator.compute(emptyList(), now, utc)
        assertFalse(stats.hasData)
        assertEquals(0, stats.totalSessions)
        assertEquals(7, stats.last7Days.size)
        assertTrue(stats.last7Days.all { it.questions == 0 && it.sessions == 0 })
        assertEquals(LocalDate.of(2026, 5, 10), stats.last7Days.last().date)
        assertEquals(LocalDate.of(2026, 5, 4), stats.last7Days.first().date)
        assertEquals(listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min"), stats.last7Days.map { it.label })
        assertTrue(stats.recentSessions.isEmpty())
        assertTrue(stats.perSection.isEmpty())
    }

    @Test
    fun aggregatesSessionsSectionsAndStreak() {
        // "Hari ini" = 10 Mei 2026 (Minggu). Aktif: 10, 9, 8, dan 6 Mei → streak 3, studyDays 4.
        val sim1 = session(
            "sim1",
            Modes.SIMULASI_SKD,
            buildList {
                add(obj(Sections.TWK, true) to 0)
                add(obj(Sections.TWK, true) to 0)
                add(obj(Sections.TWK, false) to 1)
                add(tkp(5) to 0)
                add(tkp(3) to 2)
            },
            finishedAt = at(2026, 5, 10, 9),
        ) // TWK 10/15, TKP 8/10 → total 18/25, gagal PG

        val sim2 = session(
            "sim2",
            Modes.SIMULASI_SKD,
            buildList {
                repeat(13) { add(obj(Sections.TWK, true) to 0) } // 65 = PG
                repeat(16) { add(obj(Sections.TIU, true) to 0) } // 80 = PG
                repeat(34) { add(okTkp()) } // 170 ≥ 166
            },
            finishedAt = at(2026, 5, 9, 11),
        ) // 63 soal, 315/315, lulus semua PG

        val practice = session(
            "lat1",
            Modes.LATIHAN,
            listOf(obj(Sections.TIU, true) to 0, obj(Sections.TIU, false) to 2),
            finishedAt = at(2026, 5, 8, 8),
        )

        val tryout = session(
            "skb1",
            Modes.TRYOUT_SKB,
            listOf(obj(Sections.SKB, true) to 0, obj(Sections.SKB, true) to 0),
            finishedAt = at(2026, 5, 6, 8),
        )

        val unfinished = session(
            "run1",
            Modes.SIMULASI_SKD,
            listOf(obj(Sections.TWK, true) to 0),
            finishedAt = null,
        )

        val now = at(2026, 5, 10, 12)
        val stats = StatsCalculator.compute(listOf(sim1, practice, unfinished, sim2, tryout), now, utc)

        assertTrue(stats.hasData)
        assertEquals(4, stats.totalSessions)
        assertEquals(5 + 63 + 2 + 2, stats.totalQuestions)
        assertEquals(3 + 63 + 1 + 2, stats.totalCorrect)
        // total 18 + 315 + 5 + 10 = 348 dari 25 + 315 + 10 + 10 = 360 → 97%
        assertEquals(97, stats.averagePercent)
        assertEquals(2400L, stats.totalStudySec)
        assertEquals(4, stats.studyDays)
        assertEquals(3, stats.currentStreakDays)
        assertEquals(2, stats.simulationCount)
        assertEquals(1, stats.simulationPassed)
        assertEquals(315, stats.bestSkdScore)

        // per section
        assertEquals(listOf(Sections.TWK, Sections.TIU, Sections.TKP, Sections.SKB), stats.perSection.map { it.section })
        val twk = stats.perSection.first { it.section == Sections.TWK }
        assertEquals(16, twk.questions)
        assertEquals(15, twk.correct)
        assertEquals(75, twk.score)
        assertEquals(80, twk.maxScore)
        assertEquals(94, twk.accuracyPercent)
        val tiu = stats.perSection.first { it.section == Sections.TIU }
        assertEquals(18, tiu.questions)
        assertEquals(17, tiu.correct)
        assertEquals(85, tiu.score)
        assertEquals(90, tiu.maxScore)
        val tkp = stats.perSection.first { it.section == Sections.TKP }
        assertEquals(36, tkp.questions)
        assertEquals(35, tkp.correct)
        assertEquals(178, tkp.score)
        assertEquals(180, tkp.maxScore)
        val skb = stats.perSection.first { it.section == Sections.SKB }
        assertEquals(2, skb.questions)
        assertEquals(10, skb.score)
        assertEquals(100, skb.accuracyPercent)

        // 7 hari: 4..10 Mei → aktivitas 10=5, 9=63, 8=2, 7=0, 6=2, 5=0, 4=0.
        assertEquals(7, stats.last7Days.size)
        assertEquals(listOf(0, 0, 2, 0, 2, 63, 5), stats.last7Days.map { it.questions })
        assertEquals(listOf(0, 0, 1, 0, 1, 1, 1), stats.last7Days.map { it.sessions })

        // Riwayat terbaru dulu
        assertEquals(listOf("sim1", "sim2", "lat1", "skb1"), stats.recentSessions.map { it.id })
        assertEquals(false, stats.recentSessions.first { it.id == "sim1" }.passed)
        assertEquals(true, stats.recentSessions.first { it.id == "sim2" }.passed)
        assertNull(stats.recentSessions.first { it.id == "lat1" }.passed)
        assertNull(stats.recentSessions.first { it.id == "skb1" }.passed)
        assertEquals(Modes.TRYOUT_SKB, stats.recentSessions.first { it.id == "skb1" }.mode)
        assertEquals(72, stats.recentSessions.first { it.id == "sim1" }.percent) // 18/25
        assertEquals(50, stats.recentSessions.first { it.id == "lat1" }.percent) // 5/10
    }

    @Test
    fun streakUsesYesterdayWhenTodayHasNoActivity() {
        // now = 12 Mei; aktivitas 11 & 10 Mei → streak 2.
        val s1 = session("a", Modes.LATIHAN, listOf(obj(Sections.TIU, true) to 0), at(2026, 5, 11, 9))
        val s2 = session("b", Modes.LATIHAN, listOf(obj(Sections.TIU, true) to 0), at(2026, 5, 10, 9))
        val stats = StatsCalculator.compute(listOf(s1, s2), at(2026, 5, 12, 12), utc)
        assertEquals(2, stats.currentStreakDays)
        assertEquals(2, stats.studyDays)
        assertNull(stats.bestSkdScore)
        assertEquals(0, stats.simulationCount)
    }

    @Test
    fun streakResetsWhenLastActivityOlderThanYesterday() {
        val s1 = session("a", Modes.LATIHAN, listOf(obj(Sections.TIU, true) to 0), at(2026, 5, 9, 9))
        val stats = StatsCalculator.compute(listOf(s1), at(2026, 5, 12, 12), utc)
        assertEquals(0, stats.currentStreakDays)
        assertEquals(1, stats.studyDays)
    }

    @Test
    fun briefPercentHandlesZeroMax() {
        val brief = SessionBrief("x", "Judul", Modes.LATIHAN, ExamTypes.SKD, 0L, 0, 0, null)
        assertEquals(0, brief.percent)
        val brief2 = SessionBrief("y", "Judul", Modes.LATIHAN, ExamTypes.SKD, 0L, 311, 550, null)
        assertEquals(57, brief2.percent) // 56.545 → 57
        val brief3 = SessionBrief("z", "Judul", Modes.LATIHAN, ExamTypes.SKD, 0L, 5, 10, null)
        assertEquals(50, brief3.percent)
    }
}
