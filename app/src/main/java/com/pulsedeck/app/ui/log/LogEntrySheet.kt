package com.pulsedeck.app.ui.log

import androidx.compose.foundation.layout.Arrangement
import com.pulsedeck.app.ui.theme.PulseShapes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import com.pulsedeck.app.share.ShareCard
import com.pulsedeck.app.share.ShareCardData
import com.pulsedeck.core.timer.Format
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.pulsedeck.app.data.LogKind
import com.pulsedeck.app.data.WorkoutLogEntity
import com.pulsedeck.app.ui.theme.PulseColors
import com.pulsedeck.core.timer.DistanceUnit
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Add a workout by hand ([entry] null) or edit a logged one. Distance is typed in the user's unit;
 * duration in whole minutes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogEntrySheet(
    entry: WorkoutLogEntity?,
    unit: DistanceUnit,
    zone: ZoneId,
    onSave: (WorkoutLogEntity) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val existing = entry?.let { Instant.ofEpochMilli(it.finishedAt).atZone(zone) }
    var name by rememberSaveable { mutableStateOf(entry?.name ?: "") }
    var dateEpochDay by rememberSaveable { mutableStateOf((existing?.toLocalDate() ?: LocalDate.now(zone)).toEpochDay()) }
    var minutes by rememberSaveable { mutableStateOf(entry?.let { (it.durationMs / 60_000).toString() } ?: "") }
    var distance by rememberSaveable {
        mutableStateOf(entry?.distanceMeters?.takeIf { it > 0 }?.let { "%.2f".format(Locale.US, it / unit.meters) } ?: "")
    }
    var stats by rememberSaveable(stateSaver = StatsInputSaver) { mutableStateOf(entry?.let(StatsInput::from) ?: StatsInput()) }
    var pickDate by rememberSaveable { mutableStateOf(false) }

    val minutesValue = minutes.toLongOrNull()?.takeIf { it in 1..1_440 }
    val canSave = name.isNotBlank() && minutesValue != null

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(if (entry == null) "Add a workout" else "Edit workout", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(60) },
                label = { Text("Workout") },
                placeholder = { Text("Leg day, 5K run, yoga…") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
            )
            val dateText = LocalDate.ofEpochDay(dateEpochDay).format(DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy", Locale.getDefault()))
            OutlinedButton(onClick = { pickDate = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.CalendarMonth, contentDescription = null)
                Text("  $dateText", Modifier.semantics { contentDescription = "Workout date, $dateText" })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NumberField("Duration", "min", minutes, { minutes = it }, Modifier.weight(1f))
                OutlinedTextField(
                    value = distance,
                    onValueChange = { text -> distance = text.replace(',', '.').filter { it.isDigit() || it == '.' }.take(6) },
                    label = { Text("Distance") },
                    suffix = { Text(unit.label) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    modifier = Modifier.weight(1f),
                )
            }
            StatsFields(stats, { stats = it })
            Button(
                onClick = {
                    val date = LocalDate.ofEpochDay(dateEpochDay)
                    // Keep the original time of day; a new entry for today uses now, other days noon.
                    val time = existing?.toLocalTime() ?: if (date == LocalDate.now(zone)) LocalTime.now(zone) else LocalTime.NOON
                    val base = entry ?: WorkoutLogEntity(name = "", kind = LogKind.MANUAL.name, finishedAt = 0, durationMs = 0)
                    onSave(
                        stats.applyTo(base).copy(
                            name = name.trim(),
                            finishedAt = date.atTime(time).atZone(zone).toInstant().toEpochMilli(),
                            durationMs = (minutesValue ?: 0) * 60_000,
                            distanceMeters = distance.toDoubleOrNull()?.takeIf { it > 0 }?.let { it * unit.meters },
                        ),
                    )
                },
                enabled = canSave,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = PulseShapes.Pill,
                colors = ButtonDefaults.buttonColors(containerColor = PulseColors.Lime, contentColor = PulseColors.Canvas),
            ) { Text("Save", fontWeight = FontWeight.ExtraBold) }
            if (entry != null) {
                val context = LocalContext.current
                OutlinedButton(
                    onClick = {
                        ShareCard.share(
                            context,
                            ShareCardData(
                                workoutName = entry.name,
                                dateLine = Instant.ofEpochMilli(entry.finishedAt).atZone(zone)
                                    .format(DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.getDefault())),
                                stats = buildList {
                                    add("Time" to Format.duration(entry.durationMs))
                                    entry.distanceMeters?.takeIf { it > 0 }?.let { add("Distance" to Format.distance(it, unit)) }
                                    entry.calories?.let { add("Calories" to it.toString()) }
                                    if (size < 3 && entry.rounds > 0) add("Rounds" to entry.rounds.toString())
                                },
                            ),
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Share") }
                TextButton(onClick = onDelete, modifier = Modifier.fillMaxWidth()) { Text("Delete from log", color = MaterialTheme.colorScheme.error) }
            }
        }
    }

    if (pickDate) {
        // The date picker works in UTC midnights, so convert through UTC rather than the local zone.
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = LocalDate.ofEpochDay(dateEpochDay).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    !Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate().isAfter(LocalDate.now(zone))
            },
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        dateEpochDay = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                    }
                    pickDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Cancel") } },
        ) { DatePicker(pickerState) }
    }
}
