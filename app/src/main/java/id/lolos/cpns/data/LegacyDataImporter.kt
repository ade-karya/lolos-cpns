package id.lolos.cpns.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.withTransaction
import dagger.hilt.android.qualifiers.ApplicationContext
import id.lolos.cpns.data.db.LolosDatabase
import id.lolos.cpns.data.db.ReviewItemEntity
import id.lolos.cpns.data.db.SessionEntity
import id.lolos.cpns.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Impor sekali jalan dari database SQLite manual versi 1.0.0 (`lolos_cpns.db`)
 * ke Room (`lolos_cpns_room.db`), agar riwayat sesi, statistik, dan daftar review
 * pengguna lama tidak hilang setelah pembaruan.
 *
 * File lama hanya diganti nama setelah impor berhasil; bila Room sudah berisi
 * data atau impor gagal, file lama dibiarkan apa adanya.
 */
@Singleton
class LegacyDataImporter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: LolosDatabase,
    @ApplicationScope private val scope: CoroutineScope,
) {

    fun importIfNeeded() {
        scope.launch {
            try {
                importNow()
            } catch (_: Throwable) {
                // Impor bersifat best-effort; kegagalan tidak boleh mengganggu start aplikasi.
            }
        }
    }

    private suspend fun importNow() {
        val legacyFile = context.getDatabasePath(LEGACY_DB)
        if (!legacyFile.exists()) return
        if (db.sessionDao().count() > 0) return

        val sessions = mutableListOf<SessionEntity>()
        val reviews = mutableListOf<ReviewItemEntity>()

        val legacy = SQLiteDatabase.openDatabase(
            legacyFile.path,
            null,
            SQLiteDatabase.OPEN_READONLY,
        )
        try {
            legacy.rawQuery("SELECT $SESSION_COLUMNS FROM sessions", null)?.use { c ->
                val id = c.getColumnIndexOrThrow("id")
                val mode = c.getColumnIndexOrThrow("mode")
                val exam = c.getColumnIndexOrThrow("exam")
                val field = c.getColumnIndexOrThrow("field")
                val title = c.getColumnIndexOrThrow("title")
                val startedAt = c.getColumnIndexOrThrow("started_at")
                val finishedAt = c.getColumnIndexOrThrow("finished_at")
                val totalScore = c.getColumnIndexOrThrow("total_score")
                val maxScore = c.getColumnIndexOrThrow("max_score")
                val passed = c.getColumnIndexOrThrow("passed")
                val summaryJson = c.getColumnIndexOrThrow("summary_json")
                val dataJson = c.getColumnIndexOrThrow("data_json")
                while (c.moveToNext()) {
                    sessions += SessionEntity(
                        id = c.getString(id),
                        mode = c.getString(mode),
                        exam = c.getString(exam),
                        field = if (c.isNull(field)) null else c.getString(field),
                        title = c.getString(title),
                        startedAt = c.getLong(startedAt),
                        finishedAt = if (c.isNull(finishedAt)) null else c.getLong(finishedAt),
                        totalScore = c.getInt(totalScore),
                        maxScore = c.getInt(maxScore),
                        passed = if (c.isNull(passed)) null else c.getInt(passed) != 0,
                        summaryJson = if (c.isNull(summaryJson)) null else c.getString(summaryJson),
                        dataJson = c.getString(dataJson),
                    )
                }
            }
            legacy.rawQuery("SELECT $REVIEW_COLUMNS FROM review_items", null)?.use { c ->
                val questionId = c.getColumnIndexOrThrow("question_id")
                val questionJson = c.getColumnIndexOrThrow("question_json")
                val section = c.getColumnIndexOrThrow("section")
                val topic = c.getColumnIndexOrThrow("topic")
                val addedAt = c.getColumnIndexOrThrow("added_at")
                val wrongCount = c.getColumnIndexOrThrow("wrong_count")
                val lastWrongAt = c.getColumnIndexOrThrow("last_wrong_at")
                val sourceMode = c.getColumnIndexOrThrow("source_mode")
                while (c.moveToNext()) {
                    reviews += ReviewItemEntity(
                        questionId = c.getString(questionId),
                        questionJson = c.getString(questionJson),
                        section = c.getString(section),
                        topic = c.getString(topic),
                        addedAt = c.getLong(addedAt),
                        wrongCount = c.getInt(wrongCount),
                        lastWrongAt = c.getLong(lastWrongAt),
                        sourceMode = c.getString(sourceMode),
                    )
                }
            }
        } finally {
            legacy.close()
        }

        if (sessions.isEmpty() && reviews.isEmpty()) return

        db.withTransaction {
            sessions.forEach { db.sessionDao().upsert(it) }
            reviews.forEach { db.reviewDao().upsert(it) }
        }

        legacyFile.renameTo(File(legacyFile.parentFile, "$LEGACY_DB.imported"))
    }

    private companion object {
        const val LEGACY_DB = "lolos_cpns.db"
        const val SESSION_COLUMNS =
            "id, mode, exam, field, title, started_at, finished_at, " +
                "total_score, max_score, passed, summary_json, data_json"
        const val REVIEW_COLUMNS =
            "question_id, question_json, section, topic, added_at, wrong_count, last_wrong_at, source_mode"
    }
}
