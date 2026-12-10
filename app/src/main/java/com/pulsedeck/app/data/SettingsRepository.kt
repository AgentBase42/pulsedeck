package com.pulsedeck.app.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pulsedeck.app.session.CoachStyle
import com.pulsedeck.core.timer.DistanceUnit
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Which look the running-workout screen uses. */
enum class WorkoutStyle {
    /** Dark screen with a glowing countdown ring (the default look). */
    RING,
    /** The whole screen turns the phase colour, with huge numbers. */
    FLOOD,
}

/** How fast the voice cues talk. */
enum class VoiceSpeed(val rate: Float) { SLOWER(0.85f), NORMAL(1.0f), FASTER(1.2f) }

/** How high the voice cues sound. Shifting pitch makes one installed voice sound like a different one. */
enum class VoicePitch(val pitch: Float) { LOWER(0.8f), NORMAL(1.0f), HIGHER(1.25f) }

data class UserSettings(
    val unit: DistanceUnit = DistanceUnit.KILOMETERS,
    val sound: Boolean = true,
    val vibration: Boolean = true,
    val voice: Boolean = true,
    /** Text-to-speech voice name; blank follows the phone's default voice. */
    val voiceName: String = "",
    val voiceSpeed: VoiceSpeed = VoiceSpeed.NORMAL,
    val voicePitch: VoicePitch = VoicePitch.NORMAL,
    /** What the voice says around phase names. */
    val coachStyle: CoachStyle = CoachStyle.PLAIN,
    /** Lower other apps' music while a voice cue plays. Off by default. */
    val duckMusic: Boolean = false,
    val workoutStyle: WorkoutStyle = WorkoutStyle.RING,
    /** Write finished workouts to Health Connect. */
    val healthConnect: Boolean = false,
    /** Bluetooth address and name of the user's heart rate strap; blank when none is set up. */
    val strapAddress: String = "",
    val strapName: String = "",
    /** Workouts per week to aim for; 0 turns the goal and streak off. */
    val weeklyGoal: Int = 3,
    /** Last treadmill speeds used, so a new treadmill workout starts with the user's numbers. */
    val lastRunSpeedKmh: Double = 9.5,
    val lastWalkSpeedKmh: Double = 5.0,
)

private val Context.dataStore by preferencesDataStore(name = "settings")

@Singleton
class SettingsRepository @Inject constructor(@ApplicationContext private val context: Context) {

    private object Keys {
        val unit = stringPreferencesKey("unit")
        val sound = booleanPreferencesKey("sound")
        val vibration = booleanPreferencesKey("vibration")
        val voice = booleanPreferencesKey("voice")
        val voiceName = stringPreferencesKey("voice_name")
        val voiceSpeed = stringPreferencesKey("voice_speed")
        val voicePitch = stringPreferencesKey("voice_pitch")
        val coachStyle = stringPreferencesKey("coach_style")
        val duckMusic = booleanPreferencesKey("duck_music")
        val workoutStyle = stringPreferencesKey("workout_style")
        val weeklyGoal = intPreferencesKey("weekly_goal")
        val healthConnect = booleanPreferencesKey("health_connect")
        val strapAddress = stringPreferencesKey("strap_address")
        val strapName = stringPreferencesKey("strap_name")
        val runSpeed = doublePreferencesKey("last_run_speed_kmh")
        val walkSpeed = doublePreferencesKey("last_walk_speed_kmh")
    }

    val settings: Flow<UserSettings> = context.dataStore.data.map { it.toSettings() }

    suspend fun setUnit(unit: DistanceUnit) = context.dataStore.edit { it[Keys.unit] = unit.name }
    suspend fun setSound(on: Boolean) = context.dataStore.edit { it[Keys.sound] = on }
    suspend fun setVibration(on: Boolean) = context.dataStore.edit { it[Keys.vibration] = on }
    suspend fun setVoice(on: Boolean) = context.dataStore.edit { it[Keys.voice] = on }
    suspend fun setVoiceName(name: String) = context.dataStore.edit { it[Keys.voiceName] = name }
    suspend fun setVoiceSpeed(speed: VoiceSpeed) = context.dataStore.edit { it[Keys.voiceSpeed] = speed.name }
    suspend fun setVoicePitch(pitch: VoicePitch) = context.dataStore.edit { it[Keys.voicePitch] = pitch.name }
    suspend fun setCoachStyle(style: CoachStyle) = context.dataStore.edit { it[Keys.coachStyle] = style.name }
    suspend fun setWorkoutStyle(style: WorkoutStyle) = context.dataStore.edit { it[Keys.workoutStyle] = style.name }
    suspend fun setDuckMusic(on: Boolean) = context.dataStore.edit { it[Keys.duckMusic] = on }
    suspend fun setHealthConnect(on: Boolean) = context.dataStore.edit { it[Keys.healthConnect] = on }
    suspend fun setStrap(address: String, name: String) = context.dataStore.edit {
        it[Keys.strapAddress] = address
        it[Keys.strapName] = name
    }
    suspend fun setWeeklyGoal(goal: Int) = context.dataStore.edit { it[Keys.weeklyGoal] = goal.coerceIn(0, 14) }
    suspend fun setTreadmillSpeeds(runKmh: Double, walkKmh: Double) = context.dataStore.edit {
        it[Keys.runSpeed] = runKmh
        it[Keys.walkSpeed] = walkKmh
    }

    private fun Preferences.toSettings() = UserSettings(
        unit = this[Keys.unit]?.let { runCatching { DistanceUnit.valueOf(it) }.getOrNull() } ?: DistanceUnit.KILOMETERS,
        sound = this[Keys.sound] ?: true,
        vibration = this[Keys.vibration] ?: true,
        voice = this[Keys.voice] ?: true,
        voiceName = this[Keys.voiceName] ?: "",
        voiceSpeed = this[Keys.voiceSpeed]?.let { runCatching { VoiceSpeed.valueOf(it) }.getOrNull() } ?: VoiceSpeed.NORMAL,
        voicePitch = this[Keys.voicePitch]?.let { runCatching { VoicePitch.valueOf(it) }.getOrNull() } ?: VoicePitch.NORMAL,
        coachStyle = this[Keys.coachStyle]?.let { runCatching { CoachStyle.valueOf(it) }.getOrNull() } ?: CoachStyle.PLAIN,
        duckMusic = this[Keys.duckMusic] ?: false,
        workoutStyle = this[Keys.workoutStyle]?.let { runCatching { WorkoutStyle.valueOf(it) }.getOrNull() } ?: WorkoutStyle.RING,
        weeklyGoal = this[Keys.weeklyGoal] ?: 3,
        healthConnect = this[Keys.healthConnect] ?: false,
        strapAddress = this[Keys.strapAddress] ?: "",
        strapName = this[Keys.strapName] ?: "",
        lastRunSpeedKmh = this[Keys.runSpeed] ?: 9.5,
        lastWalkSpeedKmh = this[Keys.walkSpeed] ?: 5.0,
    )
}
