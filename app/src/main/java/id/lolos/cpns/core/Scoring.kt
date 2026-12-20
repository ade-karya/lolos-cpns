package id.lolos.cpns.core

/**
 * Aturan penilaian CAT CPNS (murni, tanpa dependensi Android — dipakai bersama oleh
 * lapisan data, layar ujian, hasil, dan statistik).
 *
 * - TWK / TIU / SKB: benar = 5, salah atau tidak dijawab = 0.
 * - TKP: tiap opsi punya skor 1..5; skor soal = skor opsi yang dipilih (0 jika tidak dijawab).
 */
object Scoring {
    const val FULL_SCORE = 5
    const val TKP_MASTERY_MIN = 4

    /** Skor yang diperoleh untuk satu soal. */
    fun scoreFor(q: Question, selectedIndex: Int?): Int {
        if (selectedIndex == null || selectedIndex !in q.options.indices) return 0
        return if (q.isTkp) {
            (q.options[selectedIndex].score ?: 0).coerceIn(0, FULL_SCORE)
        } else {
            if (selectedIndex == q.answerIndex) FULL_SCORE else 0
        }
    }

    /** true/false untuk soal objektif (TWK/TIU/SKB); null untuk TKP. */
    fun isCorrect(q: Question, selectedIndex: Int?): Boolean? {
        if (q.isTkp) return null
        return selectedIndex != null && selectedIndex == q.answerIndex
    }

    /** Dianggap sudah dikuasai: objektif dijawab benar, atau TKP memperoleh skor >= 4. */
    fun isMastered(q: Question, selectedIndex: Int?): Boolean {
        if (selectedIndex == null || selectedIndex !in q.options.indices) return false
        return if (q.isTkp) scoreFor(q, selectedIndex) >= TKP_MASTERY_MIN else selectedIndex == q.answerIndex
    }

    /** Perlu masuk/tinggal di daftar review: belum dijawab, salah, atau TKP berskor <= 3. */
    fun needsReview(q: Question, selectedIndex: Int?): Boolean = !isMastered(q, selectedIndex)

    /** Menghitung ringkasan sesi. [reviewAdded] diisi pemanggil (biasanya lapisan data). */
    fun summarize(session: Session, durationSec: Long, reviewAdded: Int = 0): SessionSummary {
        val items = session.questions
        val isSimulasi = session.config.mode == Modes.SIMULASI_SKD

        val perSection = session.config.sections.map { spec ->
            val inSection = items.filter { it.q.section == spec.section }
            val score = inSection.sumOf { scoreFor(it.q, it.selectedIndex) }
            val maxScore = inSection.size * FULL_SCORE
            val pg = if (isSimulasi) PassingGrade.forSection(spec.section) else null
            SectionResult(
                section = spec.section,
                score = score,
                maxScore = maxScore,
                correct = inSection.count { scoreFor(it.q, it.selectedIndex) == FULL_SCORE },
                total = inSection.size,
                passingGrade = pg,
                passed = pg?.let { score >= it },
            )
        }

        val total = items.sumOf { scoreFor(it.q, it.selectedIndex) }
        val maxScore = items.size * FULL_SCORE
        val passed = if (isSimulasi) perSection.isNotEmpty() && perSection.all { it.passed == true } else null

        return SessionSummary(
            totalScore = total,
            maxScore = maxScore,
            passed = passed,
            perSection = perSection,
            correctCount = items.count { scoreFor(it.q, it.selectedIndex) == FULL_SCORE },
            questionCount = items.size,
            durationSec = durationSec,
            reviewAdded = reviewAdded,
        )
    }

    /** Nilai SKB dalam skala 100 (skor CAT dinormalisasi terhadap nilai maksimal). */
    fun normalized100(score: Int, maxScore: Int): Double =
        if (maxScore <= 0) 0.0 else score * 100.0 / maxScore
}
