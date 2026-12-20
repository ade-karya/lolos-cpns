package id.lolos.cpns.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {

    @Query("SELECT * FROM sessions WHERE id = :id LIMIT 1")
    suspend fun get(id: String): SessionEntity?

    @Query("SELECT * FROM sessions WHERE finished_at IS NULL ORDER BY started_at DESC")
    suspend fun activeAll(): List<SessionEntity>

    @Query("SELECT COUNT(*) FROM sessions")
    suspend fun count(): Int

    @Query("SELECT * FROM sessions WHERE finished_at IS NOT NULL ORDER BY finished_at DESC LIMIT :limit")
    suspend fun finished(limit: Int): List<SessionEntity>

    @Query("SELECT * FROM sessions ORDER BY started_at DESC")
    suspend fun all(): List<SessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SessionEntity)

    @Query("DELETE FROM sessions WHERE finished_at IS NULL")
    suspend fun deleteUnfinished()

    @Query("DELETE FROM sessions WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM sessions")
    suspend fun clear()
}

@Dao
interface ReviewDao {

    @Query("SELECT * FROM review_items")
    fun allFlow(): Flow<List<ReviewItemEntity>>

    @Query("SELECT * FROM review_items ORDER BY last_wrong_at DESC")
    suspend fun all(): List<ReviewItemEntity>

    @Query("SELECT * FROM review_items WHERE question_id = :id LIMIT 1")
    suspend fun get(id: String): ReviewItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ReviewItemEntity)

    @Query(
        "UPDATE review_items SET question_json = :questionJson, section = :section, topic = :topic, " +
            "wrong_count = wrong_count + 1, last_wrong_at = :now, source_mode = :mode " +
            "WHERE question_id = :id",
    )
    suspend fun increment(
        questionJson: String,
        section: String,
        topic: String,
        now: Long,
        mode: String,
        id: String,
    )

    @Query("DELETE FROM review_items WHERE question_id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM review_items")
    suspend fun clear()
}
