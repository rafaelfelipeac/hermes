@file:OptIn(ExperimentalMaterial3Api::class)

package com.rafaelfelipeac.hermes.core.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.window.DialogProperties
import com.rafaelfelipeac.hermes.R
import com.rafaelfelipeac.hermes.core.AppConstants.EMPTY
import com.rafaelfelipeac.hermes.core.ui.currentLocale
import com.rafaelfelipeac.hermes.core.ui.preview.AddWorkoutDialogPreviewData
import com.rafaelfelipeac.hermes.core.ui.preview.AddWorkoutDialogPreviewProvider
import com.rafaelfelipeac.hermes.features.categories.domain.CategoryDefaults.UNCATEGORIZED_ID
import com.rafaelfelipeac.hermes.features.categories.presentation.model.CategoryUi
import com.rafaelfelipeac.hermes.features.settings.domain.model.WeekStartDay
import java.time.LocalDate

internal const val ADD_WORKOUT_DIALOG_TITLE_FIELD_TAG = "add_workout_dialog_title_field"
internal const val ADD_WORKOUT_DIALOG_DESCRIPTION_FIELD_TAG = "add_workout_dialog_description_field"

@Composable
fun AddWorkoutDialog(
    modifier: Modifier = Modifier,
    onDismiss: () -> Unit,
    onSave: (type: String, description: String, categoryId: Long?, workoutDate: LocalDate?) -> Unit,
    onManageCategories: (type: String, description: String, categoryId: Long?, workoutDate: LocalDate?) -> Unit,
    isEdit: Boolean,
    categories: List<CategoryUi>,
    selectedCategoryId: Long?,
    weekStartDay: WeekStartDay,
    selectedDate: LocalDate? = null,
    initialType: String = EMPTY,
    initialDescription: String = EMPTY,
    noteField: (@Composable () -> Unit)? = null,
) {
    val currentLocale = currentLocale()
    var type by rememberSaveable(initialType) { mutableStateOf(initialType.capitalizedFirstCharacter()) }
    var description by rememberSaveable(initialDescription) {
        mutableStateOf(initialDescription.capitalizedFirstCharacter())
    }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var currentCategoryId by rememberSaveable(selectedCategoryId) { mutableStateOf(selectedCategoryId) }
    var workoutDate by remember(selectedDate) { mutableStateOf(selectedDate) }
    val textFieldColors = hermesDialogTextFieldColors()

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
                        stringResource(R.string.workout_dialog_edit_workout)
                    } else {
                        stringResource(R.string.add_workout)
                    },
            )
        },
        text = {
            SessionDialogForm(
                modifier = modifier,
                pickers = {
                    SessionPickers(
                        date = workoutDate,
                        categories = categories,
                        selectedCategoryId = currentCategoryId,
                        onDateClick = { showDatePicker = true },
                        onCategorySelected = { currentCategoryId = it },
                        onManageCategories = { onManageCategories(type, description, currentCategoryId, workoutDate) },
                        colors = textFieldColors,
                    )
                },
            ) {
                OutlinedTextField(
                    value = type,
                    onValueChange = { type = it.capitalizedFirstCharacter() },
                    label = { Text(text = stringResource(R.string.workout_dialog_add_workout_title)) },
                    keyboardOptions = DefaultTextFieldKeyboardOptions,
                    colors = textFieldColors,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .testTag(ADD_WORKOUT_DIALOG_TITLE_FIELD_TAG),
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.capitalizedFirstCharacter() },
                    label = { Text(text = stringResource(R.string.workout_dialog_add_workout_description)) },
                    minLines = 1,
                    maxLines = SESSION_TEXT_MAX_LINES,
                    keyboardOptions = DefaultTextFieldKeyboardOptions,
                    colors = textFieldColors,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .testTag(ADD_WORKOUT_DIALOG_DESCRIPTION_FIELD_TAG),
                )

                if (isEdit && noteField != null) {
                    noteField()
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(type.trim(), description.trim(), currentCategoryId, workoutDate) },
                enabled = type.isNotBlank(),
            ) {
                Text(
                    text =
                        if (isEdit) {
                            stringResource(R.string.save_changes)
                        } else {
                            stringResource(R.string.workout_dialog_add_workout_confirm)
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
        val selectedDateMillis = workoutDate?.toUtcEpochMillis()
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
                            workoutDate = millis.toUtcLocalDate()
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

@Composable
private fun hermesDialogTextFieldColors(): TextFieldColors =
    OutlinedTextFieldDefaults.colors(
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        disabledContainerColor = Color.Transparent,
        focusedBorderColor = colorScheme.primary,
        unfocusedBorderColor = colorScheme.outlineVariant,
    )

@Preview(showBackground = true)
@Composable
private fun AddWorkoutDialogPreview(
    @PreviewParameter(AddWorkoutDialogPreviewProvider::class)
    preview: AddWorkoutDialogPreviewData,
) {
    AddWorkoutDialog(
        onDismiss = {},
        onSave = { _, _, _, _ -> },
        onManageCategories = { _, _, _, _ -> },
        isEdit = preview.isEdit,
        categories = emptyList(),
        selectedCategoryId = null,
        weekStartDay = WeekStartDay.MONDAY,
        selectedDate = null,
        initialType = preview.initialType,
        initialDescription = preview.initialDescription,
    )
}
