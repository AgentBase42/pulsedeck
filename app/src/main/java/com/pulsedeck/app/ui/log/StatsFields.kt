package com.pulsedeck.app.ui.log

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.pulsedeck.app.data.WorkoutLogEntity
import com.pulsedeck.app.ui.theme.PulseColors

/** The user-entered part of a log entry, kept as text while editing so fields can be blank. */
@Immutable
data class StatsInput(
    val calories: String = "",
    val avgHeartRate: String = "",
    val effort: Int? = null,
    val notes: String = "",
) {
    val isEmpty: Boolean get() = calories.isBlank() && avgHeartRate.isBlank() && effort == null && notes.isBlank()

    fun applyTo(entry: WorkoutLogEntity) = entry.copy(
        calories = calories.toIntOrNull()?.takeIf { it in 1..20_000 },
        avgHeartRate = avgHeartRate.toIntOrNull()?.takeIf { it in 30..250 },
        effort = effort,
        notes = notes.trim(),
    )

    companion object {
        fun from(entry: WorkoutLogEntity) = StatsInput(
            calories = entry.calories?.toString() ?: "",
            avgHeartRate = entry.avgHeartRate?.toString() ?: "",
            effort = entry.effort,
            notes = entry.notes,
        )
    }
}

private val EFFORT_WORDS = mapOf(1 to "Easy", 4 to "Steady", 7 to "Hard", 10 to "All out")

private fun effortWord(effort: Int): String = EFFORT_WORDS.entries.last { it.key <= effort }.value

/** Calories, average heart rate, effort 1–10 and notes. Used on the finish screen and the Log page. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatsFields(input: StatsInput, onChange: (StatsInput) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "All optional. These are saved in your log on this phone to show your progress. Notes and calories also go to Health Connect if you turned syncing on.",
            style = MaterialTheme.typography.bodySmall,
            color = PulseColors.InkSoft,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NumberField("Calories", "kcal", input.calories, { onChange(input.copy(calories = it)) }, Modifier.weight(1f))
            NumberField("Avg heart rate", "bpm", input.avgHeartRate, { onChange(input.copy(avgHeartRate = it)) }, Modifier.weight(1f))
        }
        Text(
            "How hard was it?" + (input.effort?.let { " ${effortWord(it)}" } ?: ""),
            style = MaterialTheme.typography.titleSmall,
            color = PulseColors.Ink,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..10).forEach { n ->
                FilterChip(
                    selected = input.effort == n,
                    // Tapping the selected value again clears it.
                    onClick = { onChange(input.copy(effort = if (input.effort == n) null else n)) },
                    label = { Text(n.toString(), Modifier.semantics { contentDescription = "Effort $n of 10, ${effortWord(n)}" }) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = PulseColors.Lime,
                        selectedLabelColor = PulseColors.Canvas,
                    ),
                )
            }
        }
        OutlinedTextField(
            value = input.notes,
            onValueChange = { onChange(input.copy(notes = it.take(500))) },
            label = { Text("Notes") },
            placeholder = { Text("Weights used, how you felt, anything to remember") },
            minLines = 2,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
internal fun NumberField(label: String, suffix: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = { text -> onChange(text.filter(Char::isDigit).take(5)) },
        label = { Text(label) },
        suffix = { Text(suffix) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
        modifier = modifier,
    )
}

/** Saves [StatsInput] across rotation and process death. */
val StatsInputSaver = listSaver<StatsInput, Any?>(
    save = { listOf(it.calories, it.avgHeartRate, it.effort, it.notes) },
    restore = { StatsInput(it[0] as String, it[1] as String, it[2] as Int?, it[3] as String) },
)
