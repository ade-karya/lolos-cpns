package id.lolos.cpns.data

import id.lolos.cpns.core.Question
import id.lolos.cpns.core.Session
import id.lolos.cpns.core.SessionConfig
import id.lolos.cpns.core.Scoring
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable

/** Satu soal yang tersimpan di daftar "Review Soal Salah". */
@Serializable
data class ReviewItem(
    val question: Question,
    val addedAt: Long,
    val wrongCount: Int = 1,
    val lastWrongAt: Long,
    val sourceMode: String = "",
)

/**
 * Kontrak repositori data lokal (SQLite). Implementasi: [RepositoryImpl].
 *
 * Aturan sinkronisasi review:
 * - Mode timed (simulasi/tryout): review disinkronkan saat [finishSession] untuk semua soal.
 * - Mode tidak timed (latihan/review): review disinkronkan per jawaban lewat [syncReviewForAnswer].
 * - [Scoring.needsReview] menentukan soal masuk/tinggal di daftar review.
 * - Saat mode review, soal yang sudah dikuasai ([Scoring.isMastered]) dihapus dari daftar review.
 */
interface Repo {

    /** Membuat sesi baru (id UUID, startedAt = sekarang, finishedAt = null). Sesi belum selesai lain dihapus. */
    suspend fun createSession(config: SessionConfig, questions: List<Question>, title: String): Session

    suspend fun getSession(id: String): Session?

    /** Sesi terbaru yang belum selesai (finishedAt == null), atau null. */
    suspend fun getActiveSession(): Session?

    /** Menyimpan perubahan sesi (jawaban, posisi, flag, dll). Tidak menyentuh daftar review. */
    suspend fun saveSession(session: Session)

    /**
     * Menyelesaikan sesi: menghitung ringkasan ([Scoring.summarize]), mengisi finishedAt (bila null),
     * menyimpan, lalu menyinkronkan review untuk mode timed. Mengembalikan sesi final (dengan summary).
     */
    suspend fun finishSession(session: Session, durationSec: Long): Session

    suspend fun deleteSession(id: String)

    /** Sesi yang sudah selesai, terbaru dulu (berdasarkan finishedAt). */
    suspend fun listFinishedSessions(limit: Int = 200): List<Session>

    /** Daftar review, terbaru dulu (lastWrongAt DESC). */
    suspend fun listReviewItems(): List<ReviewItem>

    /** Jumlah item review saat ini; diperbarui setiap daftar review berubah. */
    val reviewCount: StateFlow<Int>

    /** Dipanggil saat satu jawaban dinilai pada mode latihan/review (lihat aturan di atas). */
    suspend fun syncReviewForAnswer(question: Question, selectedIndex: Int?, mode: String)

    suspend fun removeReviewItem(questionId: String)

    suspend fun clearReviewItems()

    /** Mencari soal berdasarkan id: cek daftar review dulu, lalu seluruh sesi (terbaru dulu). */
    suspend fun findQuestion(questionId: String): Question?

    /** Menghapus seluruh sesi dan daftar review. */
    suspend fun clearAllData()
}
