package id.lolos.cpns.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Database lokal aplikasi (Room).
 *
 * Nama file sengaja berbeda dari database SQLite manual versi 1.0.0 agar
 * peningkatan versi tidak menabrak skema lama; data lama tetap ada di file
 * `lolos_cpns.db` dan tidak dihapus.
 */
@Database(
    entities = [SessionEntity::class, ReviewItemEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class LolosDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao
    abstract fun reviewDao(): ReviewDao

    companion object {
        const val NAME = "lolos_cpns_room.db"
    }
}
