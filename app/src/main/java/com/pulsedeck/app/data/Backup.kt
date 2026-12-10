package com.pulsedeck.app.data

import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class BackupFile(
    val format: String = FORMAT,
    val version: Int = 1,
    val exportedAt: Long,
    val workouts: List<WorkoutEntity>,
    val log: List<WorkoutLogEntity>,
) {
    companion object {
        const val FORMAT = "pulsedeck-backup"
    }
}

data class RestoreResult(val workoutsAdded: Int, val logAdded: Int)

/**
 * Backup to a file the user picks (Drive, Downloads, email…) and restore from one. Restoring merges:
 * saved workouts come in as new copies unless one with the same name and settings already exists, and
 * log entries are skipped when an entry with the same name and finish time is already there.
 * Android Auto Backup covers the same data automatically for users signed in to Google.
 */
@Singleton
class BackupManager @Inject constructor(
    private val workoutDao: WorkoutDao,
    private val logDao: WorkoutLogDao,
) {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    suspend fun export(out: OutputStream) {
        val file = BackupFile(exportedAt = System.currentTimeMillis(), workouts = workoutDao.getAll(), log = logDao.getAll())
        out.write(json.encodeToString(BackupFile.serializer(), file).toByteArray())
    }

    suspend fun restore(input: InputStream): RestoreResult {
        val file = json.decodeFromString(BackupFile.serializer(), input.readBytes().decodeToString())
        require(file.format == BackupFile.FORMAT) { "Not a PulseDeck backup" }

        // Compare without id and timestamp so an identical workout isn't duplicated.
        fun WorkoutEntity.key() = copy(id = 0, updatedAt = 0)
        val existingWorkouts = workoutDao.getAll().map { it.key() }.toSet()
        val newWorkouts = file.workouts.filter { it.key() !in existingWorkouts }
        newWorkouts.forEach { workoutDao.upsert(it.copy(id = 0)) }

        val existingLog = logDao.getAll().map { it.name to it.finishedAt }.toSet()
        val newLog = file.log.filter { (it.name to it.finishedAt) !in existingLog }
        newLog.forEach { logDao.upsert(it.copy(id = 0)) }
        return RestoreResult(newWorkouts.size, newLog.size)
    }

    /** The log as CSV for spreadsheets. Distances in kilometers; times in minutes. */
    suspend fun exportLogCsv(out: OutputStream, zone: ZoneId = ZoneId.systemDefault()) {
        val writer = out.bufferedWriter()
        writer.appendLine("date,time,workout,type,minutes,distance_km,rounds,calories,avg_heart_rate,effort,notes")
        val date = DateTimeFormatter.ISO_LOCAL_DATE
        val time = DateTimeFormatter.ofPattern("HH:mm")
        logDao.getAll().forEach { e ->
            val at = Instant.ofEpochMilli(e.finishedAt).atZone(zone)
            writer.appendLine(
                listOf(
                    at.format(date),
                    at.format(time),
                    csv(e.name),
                    csv(e.logKind.label),
                    "%.1f".format(java.util.Locale.US, e.durationMs / 60_000.0),
                    e.distanceMeters?.let { "%.2f".format(java.util.Locale.US, it / 1_000) } ?: "",
                    e.rounds.toString(),
                    e.calories?.toString() ?: "",
                    e.avgHeartRate?.toString() ?: "",
                    e.effort?.toString() ?: "",
                    csv(e.notes),
                ).joinToString(","),
            )
        }
        writer.flush()
    }

    companion object {
        /** Quotes a CSV field when needed and neutralizes spreadsheet formulas. */
        fun csv(value: String): String {
            val safe = if (value.firstOrNull() in setOf('=', '+', '-', '@')) "'$value" else value
            return if (safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"${safe.replace("\"", "\"\"")}\"" else safe
        }
    }
}
