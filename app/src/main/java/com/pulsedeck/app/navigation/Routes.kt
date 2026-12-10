package com.pulsedeck.app.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object Home : NavKey

/** [workoutId] 0 means a new workout; [presetId] starts the new workout from a ready-made one. */
@Serializable
data class Builder(val workoutId: Long = 0L, val presetId: String? = null) : NavKey

@Serializable
data object Workout : NavKey

@Serializable
data object Settings : NavKey

@Serializable
data object Log : NavKey

@Serializable
data object Pro : NavKey
