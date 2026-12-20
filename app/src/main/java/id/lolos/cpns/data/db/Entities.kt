package id.lolos.cpns.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Baris sesi belajar. Data lengkap [Session] disimpan sebagai JSON di [dataJson]
 * (pertanyaan, jawaban, posisi, flag), sedangkan kolom ringkas dipakai untuk
 * kueri & statistik cepat. [summaryJson] menjaga kompatibilitas data lama.
 */
@Entity(tableName = "sessions", indices = [Index("finished_at"), Index("started_at")])
data class SessionEntity(
    @PrimaryKey val id: String,
    val mode: String,
    val exam: String,
    val field: String?,
    val title: String,
    @ColumnInfo(name = "started_at") val startedAt: Long,
    @ColumnInfo(name = "finished_at") val finishedAt: Long?,
    @ColumnInfo(name = "total_score") val totalScore: Int,
    @ColumnInfo(name = "max_score") val maxScore: Int,
    val passed: Boolean?,
    @ColumnInfo(name = "summary_json") val summaryJson: String?,
    @ColumnInfo(name = "data_json") val dataJson: String,
)

/** Baris daftar "Review Soal Salah"; soal disimpan utuh sebagai JSON. */
@Entity(tableName = "review_items", indices = [Index("last_wrong_at")])
data class ReviewItemEntity(
    @PrimaryKey @ColumnInfo(name = "question_id") val questionId: String,
    @ColumnInfo(name = "question_json") val questionJson: String,
    val section: String,
    val topic: String,
    @ColumnInfo(name = "added_at") val addedAt: Long,
    @ColumnInfo(name = "wrong_count") val wrongCount: Int,
    @ColumnInfo(name = "last_wrong_at") val lastWrongAt: Long,
    @ColumnInfo(name = "source_mode") val sourceMode: String,
)
