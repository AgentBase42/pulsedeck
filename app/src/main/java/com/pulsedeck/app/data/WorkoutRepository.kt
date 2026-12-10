package com.pulsedeck.app.data

import com.pulsedeck.core.timer.IntervalConfig
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class WorkoutRepository @Inject constructor(private val dao: WorkoutDao) {

    val workouts: Flow<List<SavedWorkout>> = dao.observeAll().map { rows -> rows.map { it.toSaved() } }

    suspend fun get(id: Long): SavedWorkout? = dao.get(id)?.toSaved()

    /** Inserts when [id] is 0, otherwise replaces. Returns the row id. */
    suspend fun save(config: IntervalConfig, id: Long = 0): Long {
        val rowId = dao.upsert(config.toEntity(id))
        // Upsert returns -1 when it updated an existing row.
        return if (rowId == -1L) id else rowId
    }

    suspend fun delete(id: Long) = dao.delete(id)
}
