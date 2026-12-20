package id.lolos.cpns.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

/** Rekap satu subtes lintas sesi. */
data class SectionStat(
    val section: String,
    val questions: Int = 0,
    val correct: Int = 0,
    val score: Int = 0,
    val maxScore: Int = 0,
) {
    val accuracyPercent: Int get() = if (questions == 0) 0 else (correct * 100f / questions).roundToInt()
    val scorePercent: Int get() = if (maxScore == 0) 0 else (score * 100f / maxScore).roundToInt()
}

/** Aktivitas belajar satu hari (untuk grafik 7 hari). */
data class DayStat(
    val date: LocalDate,
    val label: String,
    val questions: Int = 0,
    val sessions: Int = 0,
)

/** Ringkasan satu sesi selesai untuk daftar riwayat. */
data class SessionBrief(
    val id: String,
    val title: String,
    val mode: String,
    val exam: String,
    val finishedAt: Long,
    val totalScore: Int,
    val maxScore: Int,
    val passed: Boolean? = null,
) {
    val percent: Int get() = if (maxScore <= 0) 0 else (totalScore * 100f / maxScore).roundToInt()
}

/** Angka-angka ringkas untuk Beranda & tab Statistik. */
data class StatsOverview(
    val totalSessions: Int = 0,
    val totalQuestions: Int = 0,
    val totalCorrect: Int = 0,
    val totalStudySec: Long = 0,
    val studyDays: Int = 0,
    val currentStreakDays: Int = 0,
    val averagePercent: Int = 0,
    val simulationCount: Int = 0,
    val simulationPassed: Int = 0,
    val bestSkdScore: Int? = null,
    val perSection: List<SectionStat> = emptyList(),
    val last7Days: List<DayStat> = emptyList(),
    val recentSessions: List<SessionBrief> = emptyList(),
) {
    val accuracyPercent: Int get() = if (totalQuestions == 0) 0 else (totalCorrect * 100f / totalQuestions).roundToInt()
    val hasData: Boolean get() = totalSessions > 0
}

/**
 * Agregasi statistik dari sesi-sesi yang sudah selesai. Fungsi murni (tanpa Android)
 * agar mudah diuji; sesi berjalan (finishedAt == null) diabaikan.
 */
object StatsCalculator {
    private val dayLabels = arrayOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")
    private val sectionOrder = listOf(Sections.TWK, Sections.TIU, Sections.TKP, Sections.SKB)

    fun compute(
        sessions: List<Session>,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): StatsOverview {
        val finished = sessions
            .filter { it.finishedAt != null }
            .sortedByDescending { it.finishedAt ?: 0L }
        val week = weekDays(now, zone)
        if (finished.isEmpty()) return StatsOverview(last7Days = week)

        val summaries = finished.map { s ->
            val summary = s.summary ?: Scoring.summarize(s, 0)
            s to summary
        }

        val perSection = LinkedHashMap<String, Triple<Int, Int, IntArray>>()
        var totalScore = 0
        var totalMax = 0
        var totalQuestions = 0
        var totalCorrect = 0
        var totalSec = 0L
        val activeDays = HashSet<LocalDate>()

        for ((s, summary) in summaries) {
            totalScore += summary.totalScore
            totalMax += summary.maxScore
            totalQuestions += summary.questionCount
            totalCorrect += summary.correctCount
            totalSec += summary.durationSec
            s.finishedAt?.let { activeDays += dayOf(it, zone) }
            for (sec in summary.perSection) {
                val cur = perSection[sec.section]
                if (cur == null) {
                    perSection[sec.section] = Triple(sec.total, sec.correct, intArrayOf(sec.score, sec.maxScore))
                } else {
                    perSection[sec.section] = Triple(
                        cur.first + sec.total,
                        cur.second + sec.correct,
                        intArrayOf(cur.third[0] + sec.score, cur.third[1] + sec.maxScore),
                    )
                }
            }
        }

        val orderedSections = perSection.entries
            .sortedBy { (key, _) ->
                val idx = sectionOrder.indexOf(key)
                if (idx >= 0) idx else sectionOrder.size
            }
            .map { (section, v) ->
                SectionStat(
                    section = section,
                    questions = v.first,
                    correct = v.second,
                    score = v.third[0],
                    maxScore = v.third[1],
                )
            }

        val simulations = summaries.filter { (s, _) -> s.config.mode == Modes.SIMULASI_SKD }
        val passed = simulations.count { (_, sum) -> sum.passed == true }
        val bestSkd = simulations.maxOfOrNull { (_, sum) -> sum.totalScore }

        // Hari aktif per tanggal lokal.
        val perDay = HashMap<LocalDate, IntArray>() // [questions, sessions]
        for (s in finished) {
            val date = dayOf(s.finishedAt ?: continue, zone)
            val summary = s.summary ?: Scoring.summarize(s, 0)
            val cur = perDay[date] ?: intArrayOf(0, 0)
            cur[0] += summary.questionCount
            cur[1] += 1
            perDay[date] = cur
        }

        val today = dayOf(now, zone)
        var streak = 0
        var cursor = if (activeDays.contains(today)) today else today.minusDays(1)
        while (activeDays.contains(cursor)) {
            streak += 1
            cursor = cursor.minusDays(1)
        }

        val last7 = (6 downTo 0).map { back ->
            val date = today.minusDays(back.toLong())
            val counts = perDay[date]
            DayStat(
                date = date,
                label = dayLabels[date.dayOfWeek.value - 1],
                questions = counts?.get(0) ?: 0,
                sessions = counts?.get(1) ?: 0,
            )
        }

        val recent = finished.take(8).map { s ->
            val sum = s.summary ?: Scoring.summarize(s, 0)
            SessionBrief(
                id = s.id,
                title = s.title,
                mode = s.config.mode,
                exam = s.config.exam,
                finishedAt = s.finishedAt ?: 0L,
                totalScore = sum.totalScore,
                maxScore = sum.maxScore,
                passed = sum.passed,
            )
        }

        return StatsOverview(
            totalSessions = finished.size,
            totalQuestions = totalQuestions,
            totalCorrect = totalCorrect,
            totalStudySec = totalSec,
            studyDays = activeDays.size,
            currentStreakDays = streak,
            averagePercent = if (totalMax <= 0) 0 else (totalScore * 100f / totalMax).roundToInt(),
            simulationCount = simulations.size,
            simulationPassed = passed,
            bestSkdScore = bestSkd,
            perSection = orderedSections,
            last7Days = last7,
            recentSessions = recent,
        )
    }

    private fun dayOf(epochMs: Long, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate()

    private fun weekDays(now: Long, zone: ZoneId): List<DayStat> {
        val today = dayOf(now, zone)
        return (6 downTo 0).map { back ->
            val date = today.minusDays(back.toLong())
            DayStat(date = date, label = dayLabels[date.dayOfWeek.value - 1])
        }
    }
}
