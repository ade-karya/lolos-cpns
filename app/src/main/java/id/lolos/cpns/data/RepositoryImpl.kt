package id.lolos.cpns.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import id.lolos.cpns.core.Modes
import id.lolos.cpns.core.Question
import id.lolos.cpns.core.Scoring
import id.lolos.cpns.core.Session
import id.lolos.cpns.core.SessionConfig
import id.lolos.cpns.core.SessionQuestion
import id.lolos.cpns.core.SessionSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.util.UUID

/**
 * Implementasi [Repo] berbasis SQLite lokal (tanpa Room).
 *
 * Semua akses database dijalankan di [Dispatchers.IO]; operasi tulis diserialisasi
 * dengan [Mutex] agar aman dipanggil dari beberapa coroutine sekaligus.
 */
class RepositoryImpl(context: Context) : Repo {

    private val helper = DbHelper(context)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }
    private val writeMutex = Mutex()

    private val _reviewCount = MutableStateFlow(0)
    override val reviewCount: StateFlow<Int> = _reviewCount.asStateFlow()

    init {
        _reviewCount.value = try {
            countReview()
        } catch (e: Exception) {
            0
        }
    }

    // ---------------------------------------------------------------------
    // Sesi
    // ---------------------------------------------------------------------

    override suspend fun createSession(
        config: SessionConfig,
        questions: List<Question>,
        title: String,
    ): Session = withContext(Dispatchers.IO) {
        writeMutex.withLock {
            val session = Session(
                id = UUID.randomUUID().toString(),
                config = config,
                title = title,
                questions = questions.map { SessionQuestion(it) },
                startedAt = System.currentTimeMillis(),
                finishedAt = null,
                sectionEndsAt = null,
                currentSectionIndex = 0,
                currentQuestionIndex = 0,
                practiceIndex = 0,
                summary = null,
            )
            val db = helper.writableDatabase
            db.beginTransaction()
            try {
                db.delete(TABLE_SESSIONS, "finished_at IS NULL", null)
                insertSessionRow(db, session)
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            session
        }
    }

    override suspend fun getSession(id: String): Session? = withContext(Dispatchers.IO) {
        helper.readableDatabase.rawQuery(
            "SELECT $SESSION_COLUMNS FROM $TABLE_SESSIONS WHERE id = ? LIMIT 1",
            arrayOf(id),
        ).use { c ->
            if (c.moveToFirst()) readSessionRow(c) else null
        }
    }

    override suspend fun getActiveSession(): Session? = withContext(Dispatchers.IO) {
        helper.readableDatabase.rawQuery(
            "SELECT $SESSION_COLUMNS FROM $TABLE_SESSIONS WHERE finished_at IS NULL ORDER BY started_at DESC",
            null,
        ).use { c ->
            var found: Session? = null
            while (c.moveToNext()) {
                val s = readSessionRow(c)
                if (s != null) {
                    found = s
                    break
                }
            }
            found
        }
    }

    override suspend fun listFinishedSessions(limit: Int): List<Session> = withContext(Dispatchers.IO) {
        if (limit <= 0) return@withContext emptyList()
        helper.readableDatabase.rawQuery(
            "SELECT $SESSION_COLUMNS FROM $TABLE_SESSIONS WHERE finished_at IS NOT NULL " +
                "ORDER BY finished_at DESC LIMIT ?",
            arrayOf(limit.toString()),
        ).use { c ->
            val out = ArrayList<Session>()
            while (c.moveToNext()) {
                val s = readSessionRow(c)
                if (s != null) out.add(s)
            }
            out
        }
    }

    override suspend fun saveSession(session: Session) {
        withContext(Dispatchers.IO) {
            writeMutex.withLock {
                // Hanya perbarui sesi yang belum selesai: mencegah simpan tertunda menimpa
                // sesi yang baru saja difinalisasi oleh finishSession.
                updateSessionRow(helper.writableDatabase, session, onlyUnfinished = true)
            }
        }
    }

    override suspend fun finishSession(session: Session, durationSec: Long): Session =
        withContext(Dispatchers.IO) {
            writeMutex.withLock {
                val db = helper.writableDatabase
                val now = System.currentTimeMillis()
                val finishedAt = session.finishedAt ?: now
                var finalSession: Session? = null
                db.beginTransaction()
                try {
                    var reviewAdded = 0
                    if (Modes.isTimed(session.config.mode)) {
                        for (sq in session.questions) {
                            val needs = Scoring.needsReview(sq.q, sq.selectedIndex)
                            if (syncReview(db, sq.q, needs, session.config.mode, now)) {
                                reviewAdded++
                            }
                        }
                    }
                    val summary = Scoring.summarize(
                        session.copy(finishedAt = finishedAt),
                        durationSec,
                        reviewAdded,
                    )
                    val updated = session.copy(finishedAt = finishedAt, summary = summary)
                    updateSessionRow(db, updated)
                    db.setTransactionSuccessful()
                    finalSession = updated
                } finally {
                    db.endTransaction()
                }
                // Transaksi sudah selesai: perbarui jumlah review.
                refreshReviewCount()
                checkNotNull(finalSession)
            }
        }

    override suspend fun deleteSession(id: String) {
        withContext(Dispatchers.IO) {
            writeMutex.withLock {
                helper.writableDatabase.delete(TABLE_SESSIONS, "id = ?", arrayOf(id))
            }
        }
    }

    override suspend fun clearAllData() {
        withContext(Dispatchers.IO) {
            writeMutex.withLock {
                val db = helper.writableDatabase
                db.beginTransaction()
                try {
                    db.delete(TABLE_SESSIONS, null, null)
                    db.delete(TABLE_REVIEW, null, null)
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
                refreshReviewCount()
            }
        }
    }

    override suspend fun findQuestion(questionId: String): Question? = withContext(Dispatchers.IO) {
        val db = helper.readableDatabase
        val fromReview: Question? = db.rawQuery(
            "SELECT question_json FROM $TABLE_REVIEW WHERE question_id = ? LIMIT 1",
            arrayOf(questionId),
        ).use { c ->
            if (!c.moveToFirst() || c.isNull(0)) {
                null
            } else {
                val raw = c.getString(0)
                if (raw == null) {
                    null
                } else {
                    try {
                        json.decodeFromString(Question.serializer(), raw)
                    } catch (e: Exception) {
                        null
                    }
                }
            }
        }
        fromReview ?: findQuestionInSessions(db, questionId)
    }

    // ---------------------------------------------------------------------
    // Review
    // ---------------------------------------------------------------------

    override suspend fun listReviewItems(): List<ReviewItem> = withContext(Dispatchers.IO) {
        helper.readableDatabase.rawQuery(
            "SELECT question_json, added_at, wrong_count, last_wrong_at, source_mode " +
                "FROM $TABLE_REVIEW ORDER BY last_wrong_at DESC",
            null,
        ).use { c ->
            val out = ArrayList<ReviewItem>()
            val jsonIdx = c.getColumnIndexOrThrow("question_json")
            val addedIdx = c.getColumnIndexOrThrow("added_at")
            val wrongCountIdx = c.getColumnIndexOrThrow("wrong_count")
            val lastWrongIdx = c.getColumnIndexOrThrow("last_wrong_at")
            val sourceIdx = c.getColumnIndexOrThrow("source_mode")
            while (c.moveToNext()) {
                val raw = if (c.isNull(jsonIdx)) null else c.getString(jsonIdx)
                if (raw == null) continue
                val question = try {
                    json.decodeFromString(Question.serializer(), raw)
                } catch (e: Exception) {
                    continue
                }
                val sourceMode = if (c.isNull(sourceIdx)) "" else (c.getString(sourceIdx) ?: "")
                out.add(
                    ReviewItem(
                        question = question,
                        addedAt = c.getLong(addedIdx),
                        wrongCount = c.getInt(wrongCountIdx),
                        lastWrongAt = c.getLong(lastWrongIdx),
                        sourceMode = sourceMode,
                    )
                )
            }
            out
        }
    }

    override suspend fun syncReviewForAnswer(question: Question, selectedIndex: Int?, mode: String) {
        withContext(Dispatchers.IO) {
            writeMutex.withLock {
                val db = helper.writableDatabase
                db.beginTransaction()
                try {
                    val needs = Scoring.needsReview(question, selectedIndex)
                    syncReview(db, question, needs, mode, System.currentTimeMillis())
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
                refreshReviewCount()
            }
        }
    }

    override suspend fun removeReviewItem(questionId: String) {
        withContext(Dispatchers.IO) {
            writeMutex.withLock {
                helper.writableDatabase.delete(TABLE_REVIEW, "question_id = ?", arrayOf(questionId))
                refreshReviewCount()
            }
        }
    }

    override suspend fun clearReviewItems() {
        withContext(Dispatchers.IO) {
            writeMutex.withLock {
                helper.writableDatabase.delete(TABLE_REVIEW, null, null)
                refreshReviewCount()
            }
        }
    }

    /**
     * Sinkronisasi satu soal ke daftar review di dalam transaksi yang sedang berjalan.
     * Mengembalikan true bila item BARU ditambahkan.
     */
    private fun syncReview(
        db: SQLiteDatabase,
        question: Question,
        needsReview: Boolean,
        mode: String,
        now: Long,
    ): Boolean {
        if (!needsReview) {
            db.delete(TABLE_REVIEW, "question_id = ?", arrayOf(question.id))
            return false
        }

        val questionJson = json.encodeToString(Question.serializer(), question)
        val exists = db.rawQuery(
            "SELECT 1 FROM $TABLE_REVIEW WHERE question_id = ? LIMIT 1",
            arrayOf(question.id),
        ).use { c -> c.moveToFirst() }

        if (exists) {
            db.execSQL(
                "UPDATE $TABLE_REVIEW SET question_json = ?, section = ?, topic = ?, " +
                    "wrong_count = wrong_count + 1, last_wrong_at = ?, source_mode = ? " +
                    "WHERE question_id = ?",
                arrayOf<Any>(
                    questionJson,
                    question.section,
                    question.topic,
                    now,
                    mode,
                    question.id,
                ),
            )
            return false
        }

        val values = ContentValues().apply {
            put("question_id", question.id)
            put("question_json", questionJson)
            put("section", question.section)
            put("topic", question.topic)
            put("added_at", now)
            put("wrong_count", 1)
            put("last_wrong_at", now)
            put("source_mode", mode)
        }
        db.insertOrThrow(TABLE_REVIEW, null, values)
        return true
    }

    // ---------------------------------------------------------------------
    // Helper internal
    // ---------------------------------------------------------------------

    private fun countReview(): Int {
        helper.readableDatabase.rawQuery("SELECT COUNT(*) FROM $TABLE_REVIEW", null).use { c ->
            return if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    /** Dipanggil setelah transaksi/perubahan review selesai (di luar transaksi). */
    private fun refreshReviewCount() {
        val count = try {
            countReview()
        } catch (e: Exception) {
            return
        }
        _reviewCount.value = count
    }

    private fun findQuestionInSessions(db: SQLiteDatabase, questionId: String): Question? {
        db.rawQuery(
            "SELECT data_json FROM $TABLE_SESSIONS ORDER BY started_at DESC",
            null,
        ).use { c ->
            while (c.moveToNext()) {
                if (c.isNull(0)) continue
                val raw = c.getString(0)
                if (raw == null) continue
                val session = try {
                    json.decodeFromString(Session.serializer(), raw)
                } catch (e: Exception) {
                    continue
                }
                val found = session.questions.firstOrNull { it.q.id == questionId }
                if (found != null) return found.q
            }
        }
        return null
    }

    private fun sessionValues(session: Session): ContentValues {
        val summary = session.summary
        return ContentValues().apply {
            put("id", session.id)
            put("mode", session.config.mode)
            put("exam", session.config.exam)
            val fieldId = session.config.fieldId
            if (fieldId != null) put("field", fieldId) else putNull("field")
            put("title", session.title)
            put("started_at", session.startedAt)
            val finishedAt = session.finishedAt
            if (finishedAt != null) put("finished_at", finishedAt) else putNull("finished_at")
            put("total_score", summary?.totalScore ?: 0)
            put("max_score", summary?.maxScore ?: 0)
            val passed = summary?.passed
            if (passed != null) put("passed", if (passed) 1 else 0) else putNull("passed")
            if (summary != null) {
                put("summary_json", json.encodeToString(SessionSummary.serializer(), summary))
            } else {
                putNull("summary_json")
            }
            put("data_json", json.encodeToString(Session.serializer(), session))
        }
    }

    private fun insertSessionRow(db: SQLiteDatabase, session: Session) {
        db.insertOrThrow(TABLE_SESSIONS, null, sessionValues(session))
    }

    private fun updateSessionRow(db: SQLiteDatabase, session: Session, onlyUnfinished: Boolean = false) {
        val where = if (onlyUnfinished) "id = ? AND finished_at IS NULL" else "id = ?"
        db.update(TABLE_SESSIONS, sessionValues(session), where, arrayOf(session.id))
    }

    /** Membaca satu baris sesi; mengembalikan null bila data_json rusak. */
    private fun readSessionRow(c: Cursor): Session? {
        val dataIdx = c.getColumnIndexOrThrow("data_json")
        if (c.isNull(dataIdx)) return null
        val dataJson = c.getString(dataIdx) ?: return null
        val session = try {
            json.decodeFromString(Session.serializer(), dataJson)
        } catch (e: Exception) {
            return null
        }
        if (session.summary != null) return session

        val summaryIdx = c.getColumnIndexOrThrow("summary_json")
        if (c.isNull(summaryIdx)) return session
        val summaryJson = c.getString(summaryIdx) ?: return session
        if (summaryJson.isBlank()) return session
        val summary = try {
            json.decodeFromString(SessionSummary.serializer(), summaryJson)
        } catch (e: Exception) {
            null
        }
        return if (summary != null) session.copy(summary = summary) else session
    }

    private class DbHelper(context: Context) : SQLiteOpenHelper(
        context.applicationContext ?: context,
        DB_NAME,
        null,
        DB_VERSION,
    ) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE $TABLE_SESSIONS (
                    id TEXT PRIMARY KEY,
                    mode TEXT NOT NULL,
                    exam TEXT NOT NULL,
                    field TEXT,
                    title TEXT NOT NULL,
                    started_at INTEGER NOT NULL,
                    finished_at INTEGER,
                    total_score INTEGER NOT NULL DEFAULT 0,
                    max_score INTEGER NOT NULL DEFAULT 0,
                    passed INTEGER,
                    summary_json TEXT,
                    data_json TEXT NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX idx_sessions_finished_at ON $TABLE_SESSIONS(finished_at)")
            db.execSQL("CREATE INDEX idx_sessions_started_at ON $TABLE_SESSIONS(started_at)")
            db.execSQL(
                """
                CREATE TABLE $TABLE_REVIEW (
                    question_id TEXT PRIMARY KEY,
                    question_json TEXT NOT NULL,
                    section TEXT NOT NULL,
                    topic TEXT NOT NULL,
                    added_at INTEGER NOT NULL,
                    wrong_count INTEGER NOT NULL,
                    last_wrong_at INTEGER NOT NULL,
                    source_mode TEXT NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX idx_review_items_last_wrong_at ON $TABLE_REVIEW(last_wrong_at)")
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            // Versi database masih 1; belum ada migrasi.
        }
    }

    private companion object {
        const val DB_NAME = "lolos_cpns.db"
        const val DB_VERSION = 1
        const val TABLE_SESSIONS = "sessions"
        const val TABLE_REVIEW = "review_items"
        const val SESSION_COLUMNS =
            "id, mode, exam, field, title, started_at, finished_at, " +
                "total_score, max_score, passed, summary_json, data_json"
    }
}
