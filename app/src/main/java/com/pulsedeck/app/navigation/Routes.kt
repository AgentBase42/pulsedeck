package com.pulsedeck.app.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object Home : NavKey

/** [workoutId] 0 means a new workout. */
@Serializable
data class Builder(val workoutId: Long = 0L) : NavKey

@Serializable
data object Workout : NavKey

@Serializable
data object Settings : NavKey

@Serializable
data object Log : NavKey
