package id.lolos.cpns.data

import androidx.room.withTransaction
import id.lolos.cpns.core.Modes
import id.lolos.cpns.core.Question
import id.lolos.cpns.core.Scoring
import id.lolos.cpns.core.Session
import id.lolos.cpns.core.SessionConfig
import id.lolos.cpns.core.SessionQuestion
import id.lolos.cpns.data.db.LolosDatabase
import id.lolos.cpns.data.db.ReviewItemEntity
import id.lolos.cpns.data.db.toEntity
import id.lolos.cpns.data.db.toReviewItem
import id.lolos.cpns.data.db.toSession
import id.lolos.cpns.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Implementasi [Repo] di atas Room.
 *
 * Data sesi disimpan utuh sebagai JSON (pertanyaan, jawaban, posisi, flag) plus
 * kolom ringkas untuk kueri; daftar review disimpan per soal. Jumlah review
 * diekspos sebagai [StateFlow] dari Flow Room, jadi UI ikut ter-update otomatis
 * setiap tabel berubah.
 *
 * Semua pemetaan JSON dijalankan di [Dispatchers.IO] agar thread utama tidak
 * pernah men-decode ratusan sesi.
 */
@Singleton
class RepositoryImpl @Inject constructor(
    private val db: LolosDatabase,
    @ApplicationScope scope: CoroutineScope,
) : Repo {

    private val sessionDao = db.sessionDao()
    private val reviewDao = db.reviewDao()

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    override val reviewCount: StateFlow<Int> = reviewDao.allFlow()
        .map { items -> items.count { it.toReviewItem(json) != null } }
        .catch { emit(0) }
        .stateIn(scope, SharingStarted.Eagerly, 0)

    // ---------------------------------------------------------------------
    // Sesi
    // ---------------------------------------------------------------------

    override suspend fun createSession(
        config: SessionConfig,
        questions: List<Question>,
        title: String,
    ): Session = withContext(Dispatchers.IO) {
        val session = Session(
            id = UUID.randomUUID().toString(),
            config = config,
            title = title,
            questions = questions.map { SessionQuestion(it) },
            startedAt = System.currentTimeMillis(),
        )
        val entity = session.toEntity(json)
        db.withTransaction {
            sessionDao.deleteUnfinished()
            sessionDao.upsert(entity)
        }
        session
    }

    override suspend fun getSession(id: String): Session? = withContext(Dispatchers.IO) {
        sessionDao.get(id)?.toSession(json)
    }

    override suspend fun getActiveSession(): Session? = withContext(Dispatchers.IO) {
        sessionDao.activeAll().firstNotNullOfOrNull { it.toSession(json) }
    }

    override suspend fun listFinishedSessions(limit: Int): List<Session> =
        withContext(Dispatchers.IO) {
            if (limit <= 0) return@withContext emptyList()
            sessionDao.finished(limit).mapNotNull { it.toSession(json) }
        }

    override suspend fun saveSession(session: Session) = withContext(Dispatchers.IO) {
        val entity = session.toEntity(json)
        db.withTransaction {
            val existing = sessionDao.get(session.id) ?: return@withTransaction
            // Hanya perbarui sesi yang belum selesai: mencegah simpan tertunda menimpa
            // sesi yang baru saja difinalisasi oleh finishSession.
            if (existing.finishedAt == null) {
                sessionDao.upsert(entity)
            }
        }
    }

    override suspend fun finishSession(session: Session, durationSec: Long): Session =
        withContext(Dispatchers.IO) {
            var result: Session? = null
            db.withTransaction {
                val existing = sessionDao.get(session.id)
                if (existing?.finishedAt != null) {
                    // Idempoten: sesi yang sudah selesai tidak dihitung ulang.
                    result = existing.toSession(json)
                        ?: session.copy(finishedAt = existing.finishedAt)
                    return@withTransaction
                }
                val now = System.currentTimeMillis()
                val finishedAt = session.finishedAt ?: now
                var reviewAdded = 0
                if (Modes.isTimed(session.config.mode)) {
                    for (sq in session.questions) {
                        val needs = Scoring.needsReview(sq.q, sq.selectedIndex)
                        if (syncReview(sq.q, needs, session.config.mode, now)) reviewAdded++
                    }
                }
                val summary = Scoring.summarize(
                    session.copy(finishedAt = finishedAt),
                    durationSec,
                    reviewAdded,
                )
                val updated = session.copy(finishedAt = finishedAt, summary = summary)
                sessionDao.upsert(updated.toEntity(json))
                result = updated
            }
            checkNotNull(result)
        }

    override suspend fun deleteSession(id: String) {
        sessionDao.delete(id)
    }

    override suspend fun clearAllData() {
        db.withTransaction {
            sessionDao.clear()
            reviewDao.clear()
        }
    }

    override suspend fun findQuestion(questionId: String): Question? =
        withContext(Dispatchers.IO) {
            reviewDao.get(questionId)?.let { entity ->
                try {
                    return@withContext json.decodeFromString(Question.serializer(), entity.questionJson)
                } catch (_: Exception) {
                    // JSON rusak: lanjut cari di sesi.
                }
            }
            for (entity in sessionDao.all()) {
                val session = entity.toSession(json) ?: continue
                session.questions.firstOrNull { it.q.id == questionId }?.let {
                    return@withContext it.q
                }
            }
            null
        }

    // ---------------------------------------------------------------------
    // Review
    // ---------------------------------------------------------------------

    override suspend fun listReviewItems(): List<ReviewItem> = withContext(Dispatchers.IO) {
        reviewDao.all().mapNotNull { it.toReviewItem(json) }
    }

    override suspend fun syncReviewForAnswer(
        question: Question,
        selectedIndex: Int?,
        mode: String,
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            syncReview(question, Scoring.needsReview(question, selectedIndex), mode, now)
        }
        Unit
    }

    override suspend fun removeReviewItem(questionId: String) {
        reviewDao.delete(questionId)
    }

    override suspend fun clearReviewItems() {
        reviewDao.clear()
    }

    /**
     * Sinkronisasi satu soal ke daftar review di dalam transaksi yang sedang berjalan.
     * Mengembalikan true bila item BARU ditambahkan.
     */
    private suspend fun syncReview(
        question: Question,
        needsReview: Boolean,
        mode: String,
        now: Long,
    ): Boolean {
        if (!needsReview) {
            reviewDao.delete(question.id)
            return false
        }
        val questionJson = json.encodeToString(Question.serializer(), question)
        if (reviewDao.get(question.id) != null) {
            reviewDao.increment(questionJson, question.section, question.topic, now, mode, question.id)
            return false
        }
        reviewDao.upsert(
            ReviewItemEntity(
                questionId = question.id,
                questionJson = questionJson,
                section = question.section,
                topic = question.topic,
                addedAt = now,
                wrongCount = 1,
                lastWrongAt = now,
                sourceMode = mode,
            ),
        )
        return true
    }
}
