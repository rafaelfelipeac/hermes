package com.rafaelfelipeac.hermes.features.screenshotimport

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.core.os.ConfigurationCompat
import com.rafaelfelipeac.hermes.R
import com.rafaelfelipeac.hermes.core.AppConstants.EMPTY
import com.rafaelfelipeac.hermes.core.strings.formatElapsedTime
import com.rafaelfelipeac.hermes.core.ui.components.HermesDatePickerDialog
import com.rafaelfelipeac.hermes.core.ui.components.KeyboardAwareDialogForm
import com.rafaelfelipeac.hermes.core.ui.components.formatWorkoutDate
import com.rafaelfelipeac.hermes.core.ui.components.toUtcEpochMillis
import com.rafaelfelipeac.hermes.core.ui.components.toUtcLocalDate
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SpacingMd
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale

@Composable
internal fun ScreenshotImportDialog(
    state: ScreenshotImportState,
    onClose: () -> Unit,
) {
    when (state) {
        ScreenshotImportState.Reading ->
            AlertDialog(
                onDismissRequest = onClose,
                title = { Text(stringResource(R.string.screenshot_import_title)) },
                text = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(SpacingMd),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator()
                        Text(stringResource(R.string.screenshot_import_reading))
                    }
                },
                confirmButton = { CancelButton(onClose) },
            )

        is ScreenshotImportState.Ready -> ScreenshotImportForm(state.draft, onClose)
    }
}

@Composable
private fun ScreenshotImportForm(
    draft: ScreenshotActivityDraft,
    onClose: () -> Unit,
) {
    val locale = ConfigurationCompat.getLocales(LocalConfiguration.current)[0] ?: Locale.getDefault()
    var type by rememberSaveable(draft) { mutableStateOf(draft.type) }
    var dateEpochDay by rememberSaveable(draft) { mutableStateOf(draft.date?.toEpochDay()) }
    var distance by rememberSaveable(draft) { mutableStateOf(draft.distanceKm?.let { formatDistance(it, locale) }.orEmpty()) }
    var duration by rememberSaveable(draft) { mutableStateOf(draft.movingTimeSeconds?.let(::formatElapsedTime).orEmpty()) }
    var showDatePicker by rememberSaveable(draft) { mutableStateOf(false) }
    var confirmed by rememberSaveable(draft) { mutableStateOf(false) }

    val date = dateEpochDay?.let(LocalDate::ofEpochDay)
    val validDistance = parseDistanceKm(distance) != null
    val validDuration = parseMovingTime(duration) != null

    if (confirmed) {
        AlertDialog(
            onDismissRequest = onClose,
            title = { Text(stringResource(R.string.screenshot_import_confirmed_title)) },
            text = { Text(stringResource(R.string.screenshot_import_confirmed_message)) },
            confirmButton = {
                TextButton(onClick = onClose) { Text(stringResource(R.string.trophies_detail_close)) }
            },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.screenshot_import_title)) },
        text = {
            KeyboardAwareDialogForm(verticalArrangement = Arrangement.spacedBy(SpacingMd)) {
                Text(stringResource(R.string.screenshot_import_review_hint))
                ScreenshotActivityTypeField(type, onTypeChange = { type = it })
                OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(date?.let { formatWorkoutDate(it, locale) } ?: stringResource(R.string.screenshot_import_select_date))
                }
                OutlinedTextField(
                    value = distance,
                    onValueChange = { distance = it },
                    label = { Text(stringResource(R.string.settings_units_distance_title)) },
                    suffix = { Text(stringResource(R.string.settings_unit_kilometers)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = distance.isNotBlank() && !validDistance,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = duration,
                    onValueChange = { duration = it },
                    label = { Text(stringResource(R.string.screenshot_import_moving_time)) },
                    placeholder = { Text(formatElapsedTime(0)) },
                    isError = duration.isNotBlank() && !validDuration,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { confirmed = true },
                enabled = type != null && date != null && validDistance && validDuration,
            ) {
                Text(stringResource(R.string.personal_records_confirm))
            }
        },
        dismissButton = { CancelButton(onClose) },
    )

    if (showDatePicker) {
        ScreenshotActivityDatePicker(
            initialDate = date,
            onDismiss = { showDatePicker = false },
            onSelect = {
                dateEpochDay = it.toEpochDay()
                showDatePicker = false
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScreenshotActivityTypeField(
    selected: ScreenshotActivityType?,
    onTypeChange: (ScreenshotActivityType) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }

    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = selected?.let { stringResource(it.labelResId) } ?: EMPTY,
            onValueChange = {},
            label = { Text(stringResource(R.string.screenshot_import_modality)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            readOnly = true,
            singleLine = true,
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            ScreenshotActivityType.entries.forEach { type ->
                DropdownMenuItem(
                    text = { Text(stringResource(type.labelResId)) },
                    onClick = {
                        onTypeChange(type)
                        expanded = false
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScreenshotActivityDatePicker(
    initialDate: LocalDate?,
    onSelect: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialDate?.toUtcEpochMillis())
    HermesDatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = pickerState.selectedDateMillis != null,
                onClick = { pickerState.selectedDateMillis?.let { onSelect(it.toUtcLocalDate()) } },
            ) {
                Text(stringResource(R.string.personal_records_confirm))
            }
        },
        dismissButton = { CancelButton(onDismiss) },
    ) {
        DatePicker(state = pickerState)
    }
}

@Composable
private fun CancelButton(onClick: () -> Unit) {
    TextButton(onClick = onClick) { Text(stringResource(R.string.add_workout_cancel)) }
}

private val ScreenshotActivityType.labelResId: Int
    get() =
        when (this) {
            ScreenshotActivityType.RUN -> R.string.categories_category_run
            ScreenshotActivityType.RIDE -> R.string.categories_category_cycling
            ScreenshotActivityType.VIRTUAL_RIDE -> R.string.screenshot_import_virtual_ride
        }

private fun formatDistance(
    distanceKm: Double,
    locale: Locale,
): String =
    NumberFormat.getNumberInstance(locale).apply {
        isGroupingUsed = false
        maximumFractionDigits = 3
    }.format(distanceKm)
