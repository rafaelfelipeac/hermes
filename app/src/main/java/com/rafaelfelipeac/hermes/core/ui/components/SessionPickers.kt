@file:OptIn(ExperimentalMaterial3Api::class)

package com.rafaelfelipeac.hermes.core.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.rafaelfelipeac.hermes.R
import com.rafaelfelipeac.hermes.core.AppConstants.EMPTY
import com.rafaelfelipeac.hermes.core.ui.currentLocale
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SpacingMd
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SpacingSm
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SpacingXl
import com.rafaelfelipeac.hermes.core.ui.theme.categoryAccentColor
import com.rafaelfelipeac.hermes.core.ui.theme.contentColorForBackground
import com.rafaelfelipeac.hermes.features.categories.presentation.model.CategoryUi
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
internal fun SessionPickers(
    date: LocalDate?,
    categories: List<CategoryUi>,
    selectedCategoryId: Long?,
    onDateClick: () -> Unit,
    onCategorySelected: (Long) -> Unit,
    onManageCategories: () -> Unit,
    colors: TextFieldColors = OutlinedTextFieldDefaults.colors(),
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val menuWidth = maxWidth
        Row(horizontalArrangement = Arrangement.spacedBy(SpacingMd)) {
            Box(modifier = Modifier.weight(1f)) {
                OutlinedTextField(
                    value = sessionDateLabel(date, (menuWidth - SpacingMd) / 2),
                    onValueChange = {},
                    readOnly = true,
                    textStyle = typography.bodyMedium,
                    label = { Text(text = stringResource(R.string.race_event_dialog_date)) },
                    colors = colors,
                    modifier = Modifier.fillMaxWidth(),
                )
                Box(modifier = Modifier.matchParentSize().clickable(onClick = onDateClick))
            }
            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { expanded = it },
                modifier = Modifier.weight(1f),
            ) {
                SelectedCategory(
                    category = categories.firstOrNull { it.id == selectedCategoryId },
                    expanded = expanded,
                    colors = colors,
                    modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                )
                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    matchAnchorWidth = false,
                    modifier = Modifier.width(menuWidth),
                ) {
                    CategoryOptions(
                        categories = categories,
                        onSelect = {
                            expanded = false
                            onCategorySelected(it)
                        },
                        onManage = {
                            expanded = false
                            onManageCategories()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun sessionDateLabel(
    date: LocalDate?,
    fieldWidth: Dp,
): String {
    if (date == null) return EMPTY
    val locale = currentLocale()
    val label = formatWorkoutDate(date, locale)
    val available = with(LocalDensity.current) { (fieldWidth - SpacingXl * 2).roundToPx() }
    val width = rememberTextMeasurer().measure(label, style = typography.bodyMedium).size.width
    return if (width <= available) {
        label
    } else {
        date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale))
    }
}

@Composable
private fun SelectedCategory(
    category: CategoryUi?,
    expanded: Boolean,
    colors: TextFieldColors,
    modifier: Modifier = Modifier,
) {
    val label = category?.name ?: stringResource(R.string.category_uncategorized)
    val accent = category?.colorId?.let(::categoryAccentColor)
    Box(modifier = modifier.fillMaxWidth().padding(top = SpacingMd)) {
        OutlinedTextFieldDefaults.DecorationBox(
            value = label,
            enabled = true,
            singleLine = true,
            visualTransformation = VisualTransformation.None,
            interactionSource = remember { MutableInteractionSource() },
            colors = colors,
            label = { Text(text = stringResource(R.string.workout_dialog_add_workout_category)) },
            contentPadding = OutlinedTextFieldDefaults.contentPadding(start = SpacingMd, end = SpacingMd),
            innerTextField = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    TitleChip(
                        label = label,
                        containerColor = accent ?: colorScheme.surfaceVariant,
                        contentColor = accent?.let { contentColorForBackground(it) } ?: colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f, fill = false),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                }
            },
        )
    }
}

@Composable
private fun CategoryOptions(
    categories: List<CategoryUi>,
    onSelect: (Long) -> Unit,
    onManage: () -> Unit,
) {
    categories.forEach { category ->
        val accent = categoryAccentColor(category.colorId)
        DropdownMenuItem(
            text = {
                TitleChip(
                    label = category.name,
                    containerColor = accent,
                    contentColor = contentColorForBackground(accent),
                )
            },
            onClick = { onSelect(category.id) },
        )
    }
    HorizontalDivider(modifier = Modifier.padding(vertical = SpacingSm))
    DropdownMenuItem(
        text = {
            Text(
                text = stringResource(R.string.workout_dialog_manage_categories),
                color = colorScheme.primary,
            )
        },
        onClick = onManage,
    )
}
