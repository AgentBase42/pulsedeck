package com.pulsedeck.app.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/** Where a logged workout came from. Stored by name. */
enum class LogKind(val label: String) {
    WORKOUT("Workout"),
    GPS("Outdoor run"),
    TREADMILL("Treadmill"),
    MANUAL("Added by hand"),
}

/**
 * One finished workout. Timer fields are filled in automatically when a workout ends; the stats
 * (calories, heart rate, effort, notes) are optional and entered by the user afterwards.
 */
@kotlinx.serialization.Serializable
@Entity(tableName = "workout_log", indices = [Index("finishedAt")])
data class WorkoutLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: String,
    /** Epoch millis when the workout ended. */
    val finishedAt: Long,
    val durationMs: Long,
    val distanceMeters: Double? = null,
    val rounds: Int = 0,
    val calories: Int? = null,
    val avgHeartRate: Int? = null,
    /** Perceived effort, 1 (easy) to 10 (all out). */
    val effort: Int? = null,
    val notes: String = "",
)

val WorkoutLogEntity.logKind: LogKind get() = runCatching { LogKind.valueOf(kind) }.getOrDefault(LogKind.MANUAL)

@Dao
interface WorkoutLogDao {
    /** Entries with [fromMillis] <= finishedAt < [toMillis], newest first. */
    @Query("SELECT * FROM workout_log WHERE finishedAt >= :fromMillis AND finishedAt < :toMillis ORDER BY finishedAt DESC")
    fun observeBetween(fromMillis: Long, toMillis: Long): Flow<List<WorkoutLogEntity>>

    /** Just the finish times, for streaks and the weekly goal. */
    @Query("SELECT finishedAt FROM workout_log WHERE finishedAt >= :fromMillis")
    fun observeFinishTimesSince(fromMillis: Long): Flow<List<Long>>

    @Query("SELECT * FROM workout_log WHERE id = :id")
    suspend fun get(id: Long): WorkoutLogEntity?

    @Query("SELECT * FROM workout_log WHERE id = :id")
    fun observe(id: Long): Flow<WorkoutLogEntity?>

    @Upsert
    suspend fun upsert(entry: WorkoutLogEntity): Long

    @Query("SELECT * FROM workout_log ORDER BY finishedAt DESC")
    suspend fun getAll(): List<WorkoutLogEntity>

    @Query("DELETE FROM workout_log WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM workout_log")
    suspend fun deleteAll()
}

@Singleton
class WorkoutLogRepository @Inject constructor(private val dao: WorkoutLogDao) {
    fun observeBetween(fromMillis: Long, toMillis: Long): Flow<List<WorkoutLogEntity>> = dao.observeBetween(fromMillis, toMillis)
    fun observe(id: Long): Flow<WorkoutLogEntity?> = dao.observe(id)
    fun observeFinishTimesSince(fromMillis: Long): Flow<List<Long>> = dao.observeFinishTimesSince(fromMillis)
    suspend fun get(id: Long): WorkoutLogEntity? = dao.get(id)
    suspend fun getAll(): List<WorkoutLogEntity> = dao.getAll()

    /** Inserts when the id is 0, otherwise replaces. Returns the row id. */
    suspend fun save(entry: WorkoutLogEntity): Long {
        val rowId = dao.upsert(entry)
        return if (rowId == -1L) entry.id else rowId
    }

    suspend fun delete(id: Long) = dao.delete(id)
    suspend fun deleteAll() = dao.deleteAll()
}

/** v1 -> v2 adds the workout log. Hand-written because v1's schema JSON was never committed. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `workout_log` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `kind` TEXT NOT NULL,
                `finishedAt` INTEGER NOT NULL,
                `durationMs` INTEGER NOT NULL,
                `distanceMeters` REAL,
                `rounds` INTEGER NOT NULL,
                `calories` INTEGER,
                `avgHeartRate` INTEGER,
                `effort` INTEGER,
                `notes` TEXT NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_workout_log_finishedAt` ON `workout_log` (`finishedAt`)")
    }
}

/** v2 -> v3 adds custom rest names and moves (exercise lists) to saved workouts. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `workouts` ADD COLUMN `restLabel` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `workouts` ADD COLUMN `exercises` TEXT NOT NULL DEFAULT '[]'")
    }
}
