@file:OptIn(ExperimentalMaterial3Api::class)

package com.rafaelfelipeac.hermes.core.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.DialogProperties
import com.rafaelfelipeac.hermes.R
import com.rafaelfelipeac.hermes.core.AppConstants.EMPTY
import com.rafaelfelipeac.hermes.core.ui.currentLocale
import com.rafaelfelipeac.hermes.features.categories.domain.CategoryDefaults.UNCATEGORIZED_ID
import com.rafaelfelipeac.hermes.features.categories.presentation.model.CategoryUi
import com.rafaelfelipeac.hermes.features.settings.domain.model.WeekStartDay
import java.time.LocalDate

internal const val RACE_EVENT_DIALOG_TITLE_FIELD_TAG = "race_event_dialog_title_field"
internal const val RACE_EVENT_DIALOG_DESCRIPTION_FIELD_TAG = "race_event_dialog_description_field"

@Composable
fun AddRaceEventDialog(
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit,
    onSave: (title: String, description: String, categoryId: Long?, eventDate: LocalDate) -> Unit,
    onManageCategories: (title: String, description: String, categoryId: Long?, eventDate: LocalDate?) -> Unit,
    isEdit: Boolean,
    categories: List<CategoryUi>,
    selectedCategoryId: Long?,
    weekStartDay: WeekStartDay,
    selectedDate: LocalDate? = null,
    initialTitle: String = EMPTY,
    initialDescription: String = EMPTY,
    noteField: (@Composable () -> Unit)? = null,
) {
    val currentLocale = currentLocale()
    var title by rememberSaveable(initialTitle) { mutableStateOf(initialTitle.capitalizedFirstCharacter()) }
    var description by rememberSaveable(initialDescription) {
        mutableStateOf(initialDescription.capitalizedFirstCharacter())
    }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var currentCategoryId by rememberSaveable(selectedCategoryId) { mutableStateOf(selectedCategoryId) }
    var eventDate by remember(selectedDate) { mutableStateOf(selectedDate) }

    LaunchedEffect(categories, currentCategoryId) {
        if (currentCategoryId != null && categories.none { it.id == currentCategoryId }) {
            currentCategoryId = UNCATEGORIZED_ID
        }
    }

    AlertDialog(
        modifier = Modifier.imePadding(),
        properties = DialogProperties(decorFitsSystemWindows = false),
        onDismissRequest = onDismiss,
        title = {
            Text(
                text =
                    if (isEdit) {
                        stringResource(R.string.race_event_dialog_edit_race_event)
                    } else {
                        stringResource(R.string.race_event_dialog_add_race_event)
                    },
            )
        },
        text = {
            SessionDialogForm(
                modifier = modifier,
                pickers = {
                    SessionPickers(
                        date = eventDate,
                        categories = categories,
                        selectedCategoryId = currentCategoryId,
                        onDateClick = { showDatePicker = true },
                        onCategorySelected = { currentCategoryId = it },
                        onManageCategories = { onManageCategories(title, description, currentCategoryId, eventDate) },
                    )
                },
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.capitalizedFirstCharacter() },
                    label = { Text(text = stringResource(R.string.workout_dialog_add_workout_title)) },
                    keyboardOptions = DefaultTextFieldKeyboardOptions,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .testTag(RACE_EVENT_DIALOG_TITLE_FIELD_TAG),
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.capitalizedFirstCharacter() },
                    label = { Text(text = stringResource(R.string.workout_dialog_add_workout_description)) },
                    minLines = 1,
                    maxLines = SESSION_TEXT_MAX_LINES,
                    keyboardOptions = DefaultTextFieldKeyboardOptions,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .testTag(RACE_EVENT_DIALOG_DESCRIPTION_FIELD_TAG),
                )

                if (isEdit && noteField != null) {
                    noteField()
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    eventDate?.let {
                        onSave(title.trim(), description.trim(), currentCategoryId, it)
                    }
                },
                enabled = title.isNotBlank() && eventDate != null,
            ) {
                Text(
                    text =
                        if (isEdit) {
                            stringResource(R.string.save_changes)
                        } else {
                            stringResource(R.string.race_event_dialog_add_race_event_confirm)
                        },
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.add_workout_cancel))
            }
        },
    )

    if (showDatePicker) {
        val selectedDateMillis = eventDate?.toUtcEpochMillis()
        val minimumSelectableDateMillis = remember { LocalDate.now().toUtcEpochMillis() }
        val selectableDates =
            remember(minimumSelectableDateMillis) {
                object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                        return utcTimeMillis >= minimumSelectableDateMillis
                    }
                }
            }
        val datePickerLocale =
            remember(currentLocale, weekStartDay) {
                currentLocale.withWeekStartDay(weekStartDay)
            }
        val datePickerState =
            remember(datePickerLocale, selectedDateMillis, selectableDates) {
                DatePickerState(
                    locale = datePickerLocale,
                    initialSelectedDateMillis = selectedDateMillis,
                    selectableDates = selectableDates,
                )
            }
        datePickerState.applyWeekStartDayOverride(weekStartDay)

        HermesDatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            eventDate = millis.toUtcLocalDate()
                            showDatePicker = false
                        }
                    },
                ) {
                    Text(text = stringResource(R.string.save_changes))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(text = stringResource(R.string.add_workout_cancel))
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
