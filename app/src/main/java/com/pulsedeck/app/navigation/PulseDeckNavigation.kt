package com.pulsedeck.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.pulsedeck.app.ui.builder.BuilderScreen
import com.pulsedeck.app.ui.builder.BuilderViewModel
import com.pulsedeck.app.ui.home.HomeScreen
import com.pulsedeck.app.pro.ProScreen
import com.pulsedeck.app.ui.log.LogScreen
import com.pulsedeck.app.ui.settings.SettingsScreen
import com.pulsedeck.app.ui.workout.WorkoutScreen

/**
 * @param openWorkoutRequest changes each time something (the notification) asks to show the running
 * workout; the value itself is just a counter.
 */
@Composable
fun PulseDeckNavigation(openWorkoutRequest: Int, hasActiveWorkout: () -> Boolean) {
    val backStack = rememberNavBackStack(Home)

    fun showWorkout() {
        // Replace any builder underneath so Back from the workout returns home.
        if (backStack.lastOrNull() != Workout) {
            backStack.removeAll { it is Builder || it == Workout }
            backStack.add(Workout)
        }
    }

    LaunchedEffect(openWorkoutRequest) {
        if (openWorkoutRequest > 0 && hasActiveWorkout()) showWorkout()
    }

    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        // The ViewModel decorator scopes each screen's ViewModel to its entry, so two builders for
        // different workouts never share state.
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider {
            entry<Home> {
                HomeScreen(
                    onNewWorkout = { backStack.add(Builder()) },
                    onEditWorkout = { id -> backStack.add(Builder(id)) },
                    onOpenSettings = { backStack.add(Settings) },
                    onOpenLog = { backStack.add(Log) },
                    onOpenPreset = { id -> backStack.add(Builder(presetId = id)) },
                    onWorkoutStarted = ::showWorkout,
                )
            }
            entry<Builder> { key ->
                val viewModel = hiltViewModel<BuilderViewModel, BuilderViewModel.Factory>(
                    creationCallback = { factory -> factory.create(key) },
                )
                BuilderScreen(
                    viewModel = viewModel,
                    onBack = { backStack.removeLastOrNull() },
                    onWorkoutStarted = ::showWorkout,
                    onOpenPro = { backStack.add(Pro) },
                )
            }
            entry<Workout> {
                WorkoutScreen(onExit = { backStack.removeAll { it == Workout } })
            }
            entry<Log> {
                LogScreen(onBack = { backStack.removeLastOrNull() }, onOpenPro = { backStack.add(Pro) })
            }
            entry<Settings> {
                SettingsScreen(onBack = { backStack.removeLastOrNull() }, onOpenPro = { backStack.add(Pro) })
            }
            entry<Pro> {
                ProScreen(onBack = { backStack.removeLastOrNull() })
            }
        },
    )
}
