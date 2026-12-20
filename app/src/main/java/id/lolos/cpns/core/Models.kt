package id.lolos.cpns.core

import kotlinx.serialization.Serializable

/**
 * Satu opsi jawaban.
 * [score] dan [note] hanya diisi untuk soal TKP (skor 1..5 + alasan singkat penilaian).
 */
@Serializable
data class QuestionOption(
    val text: String,
    val score: Int? = null,
    val note: String? = null,
)

/**
 * Satu butir soal. Untuk TWK/TIU/SKB kunci ada di [answerIndex] (0..4).
 * Untuk TKP, [answerIndex] = null dan skor tiap opsi ada di [QuestionOption.score].
 */
@Serializable
data class Question(
    val id: String,
    val exam: String,                 // ExamTypes.SKD / ExamTypes.SKB
    val section: String,              // Sections.TWK / TIU / TKP / SKB
    val topic: String = "",
    val stem: String,
    val options: List<QuestionOption>,
    val answerIndex: Int? = null,     // 0..4 untuk TWK/TIU/SKB; null untuk TKP
    val difficulty: String = "Sedang",
    val fieldId: String? = null,      // SKB: id bidang (lihat SkbFields)
    val formasi: String? = null,      // SKB: formasi/jabatan (opsional)
) {
    val isTkp: Boolean get() = section == Sections.TKP

    /** Indeks opsi terbaik: kunci untuk soal objektif, opsi berskor tertinggi untuk TKP. */
    val bestOptionIndex: Int?
        get() = if (isTkp) {
            options.indices.maxByOrNull { options[it].score ?: 0 }
        } else {
            answerIndex
        }
}

/** Spesifikasi satu subtes dalam sebuah sesi. */
@Serializable
data class SectionSpec(
    val section: String,
    val count: Int,
    val durationSec: Int,
)

/** Konfigurasi sesi (simulasi, tryout, latihan, review). */
@Serializable
data class SessionConfig(
    val exam: String,                    // ExamTypes.SKD / ExamTypes.SKB
    val mode: String,                    // Modes.*
    val sections: List<SectionSpec>,
    val timed: Boolean,                  // true: timer per subtes (seperti CAT); false: latihan/review dengan umpan balik langsung
    val fieldId: String? = null,         // SKB
    val fieldLabel: String? = null,      // SKB
    val formasi: String? = null,         // SKB
    val topic: String? = null,           // latihan: fokus topik (opsional)
)

/** Soal beserta jawaban pengguna di dalam sebuah sesi. */
@Serializable
data class SessionQuestion(
    val q: Question,
    val selectedIndex: Int? = null,
    val flagged: Boolean = false,
)

/** Ringkasan hasil satu subtes. */
@Serializable
data class SectionResult(
    val section: String,
    val score: Int,
    val maxScore: Int,
    val correct: Int,                    // jumlah soal dengan skor penuh (5)
    val total: Int,
    val passingGrade: Int? = null,       // hanya untuk simulasi SKD
    val passed: Boolean? = null,
)

/** Ringkasan hasil satu sesi (dihitung oleh [Scoring.summarize]). */
@Serializable
data class SessionSummary(
    val totalScore: Int,
    val maxScore: Int,
    val passed: Boolean? = null,         // hanya untuk simulasi SKD
    val perSection: List<SectionResult>,
    val correctCount: Int,               // jumlah soal berskor penuh (5)
    val questionCount: Int,
    val durationSec: Long,
    val reviewAdded: Int = 0,            // berapa soal masuk daftar review saat sesi selesai
)

/** Satu sesi belajar (simulasi, tryout, latihan, atau review). */
@Serializable
data class Session(
    val id: String,
    val config: SessionConfig,
    val title: String,
    val questions: List<SessionQuestion>,
    val startedAt: Long,
    val finishedAt: Long? = null,         // null = sesi masih berjalan (bisa dilanjutkan)
    val sectionEndsAt: Long? = null,      // timed: epoch ms kapan subtes aktif berakhir
    val currentSectionIndex: Int = 0,     // timed: indeks subtes aktif di config.sections
    val currentQuestionIndex: Int = 0,    // timed: indeks global soal di session.questions (di dalam subtes aktif)
    val practiceIndex: Int = 0,           // latihan/review: indeks soal yang sedang dikerjakan
    val summary: SessionSummary? = null,
)

/** Jumlah soal yang sudah dijawab (punya pilihan). */
val Session.answeredCount: Int
    get() = questions.count { it.selectedIndex != null }

/** Helper huruf opsi: 0 -> "A", dst. */
object Options {
    val LETTERS: List<String> = listOf("A", "B", "C", "D", "E", "F")

    fun letter(index: Int?): String =
        if (index != null && index in LETTERS.indices) LETTERS[index] else "–"

    fun indexOfLetter(value: String): Int? {
        val v = value.trim().uppercase()
        if (v.isEmpty()) return null
        val idx = LETTERS.indexOf(v)
        if (idx >= 0) return idx
        return v.toIntOrNull()?.takeIf { it in 0..4 }
    }
}
