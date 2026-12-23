package com.pulsedeck.app.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Energy
import androidx.health.connect.client.units.Length
import com.pulsedeck.app.data.LogKind
import com.pulsedeck.app.data.SettingsRepository
import com.pulsedeck.app.data.WorkoutLogEntity
import com.pulsedeck.app.data.logKind
import com.pulsedeck.app.pro.ProManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first

/**
 * Writes logged workouts to Health Connect (so other apps the user allows can see them) and reads
 * heart rate back from watches and straps. Every record carries a client id derived from the log entry,
 * so re-syncing an edited entry replaces its records instead of duplicating them.
 */
@Singleton
class HealthSync @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val pro: ProManager,
) {
    val permissions: Set<String> = setOf(
        HealthPermission.getWritePermission(ExerciseSessionRecord::class),
        HealthPermission.getWritePermission(DistanceRecord::class),
        HealthPermission.getWritePermission(ActiveCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class),
    )

    val isAvailable: Boolean
        get() = HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE

    private val client: HealthConnectClient? get() = if (isAvailable) HealthConnectClient.getOrCreate(context) else null

    suspend fun hasPermissions(): Boolean =
        client?.permissionController?.getGrantedPermissions()?.containsAll(permissions) == true

    private suspend fun enabled(): Boolean = pro.isPro.value && settings.settings.first().healthConnect && hasPermissions()

    /** Writes or replaces this entry's records. Returns the average heart rate Health Connect has for the session, if any. */
    suspend fun sync(entry: WorkoutLogEntity): Int? {
        if (entry.id == 0L || !enabled()) return null
        val hc = client ?: return null
        return runCatching {
            val end = Instant.ofEpochMilli(entry.finishedAt)
            val start = end.minusMillis(entry.durationMs.coerceAtLeast(60_000))
            val offset = ZoneId.systemDefault().rules.getOffset(end)
            val version = System.currentTimeMillis()
            fun meta(suffix: String) = if (entry.logKind == LogKind.MANUAL) {
                Metadata.manualEntry(clientRecordId = "pulsedeck-${entry.id}-$suffix", clientRecordVersion = version)
            } else {
                Metadata.activelyRecorded(
                    device = Device(type = Device.TYPE_PHONE),
                    clientRecordId = "pulsedeck-${entry.id}-$suffix",
                    clientRecordVersion = version,
                )
            }
            val records = buildList<Record> {
                add(
                    ExerciseSessionRecord(
                        startTime = start, startZoneOffset = offset, endTime = end, endZoneOffset = offset,
                        exerciseType = when (entry.logKind) {
                            LogKind.GPS -> ExerciseSessionRecord.EXERCISE_TYPE_RUNNING
                            LogKind.TREADMILL -> ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL
                            else -> ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING
                        },
                        title = entry.name,
                        notes = entry.notes.ifBlank { null },
                        metadata = meta("session"),
                    ),
                )
                entry.distanceMeters?.takeIf { it > 0 }?.let {
                    add(DistanceRecord(startTime = start, startZoneOffset = offset, endTime = end, endZoneOffset = offset, distance = Length.meters(it), metadata = meta("distance")))
                }
                entry.calories?.let {
                    add(ActiveCaloriesBurnedRecord(startTime = start, startZoneOffset = offset, endTime = end, endZoneOffset = offset, energy = Energy.kilocalories(it.toDouble()), metadata = meta("calories")))
                }
            }
            hc.insertRecords(records)
            averageHeartRate(hc, start, end)
        }.getOrNull()
    }

    /** Needs only the permission, not the sync switch: turning sync off must not strand records the user later deletes. */
    suspend fun delete(entryId: Long) {
        if (!hasPermissions()) return
        val hc = client ?: return
        runCatching {
            hc.deleteRecords(ExerciseSessionRecord::class, emptyList(), listOf("pulsedeck-$entryId-session"))
            hc.deleteRecords(DistanceRecord::class, emptyList(), listOf("pulsedeck-$entryId-distance"))
            hc.deleteRecords(ActiveCaloriesBurnedRecord::class, emptyList(), listOf("pulsedeck-$entryId-calories"))
        }
    }

    /** Removes everything PulseDeck ever wrote. Health Connect limits this to our own records. False when it couldn't. */
    suspend fun deleteAll(): Boolean {
        if (!hasPermissions()) return false
        val hc = client ?: return false
        return runCatching {
            // A day of slack covers entries logged with a clock that ran ahead.
            val everything = TimeRangeFilter.before(Instant.now().plusSeconds(86_400))
            hc.deleteRecords(ExerciseSessionRecord::class, everything)
            hc.deleteRecords(DistanceRecord::class, everything)
            hc.deleteRecords(ActiveCaloriesBurnedRecord::class, everything)
        }.isSuccess
    }

    private suspend fun averageHeartRate(hc: HealthConnectClient, start: Instant, end: Instant): Int? {
        val samples = hc.readRecords(ReadRecordsRequest(HeartRateRecord::class, TimeRangeFilter.between(start, end)))
            .records.flatMap { it.samples }
            // Records can start before the workout; keep only samples inside it.
            .filter { !it.time.isBefore(start) && !it.time.isAfter(end) }
        return if (samples.isEmpty()) null else samples.map { it.beatsPerMinute }.average().roundToInt()
    }
}
