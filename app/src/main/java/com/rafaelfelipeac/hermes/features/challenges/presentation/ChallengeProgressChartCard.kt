package com.rafaelfelipeac.hermes.features.challenges.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.MaterialTheme.shapes
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.Text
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelfelipeac.hermes.R
import com.rafaelfelipeac.hermes.core.ui.components.formatWorkoutDate
import com.rafaelfelipeac.hermes.core.ui.currentLocale
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.BorderHairline
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.ChallengeChartReadoutMinHeight
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SpacingMd
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SpacingXl
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SpacingXs
import com.rafaelfelipeac.hermes.features.challenges.domain.model.Challenge
import com.rafaelfelipeac.hermes.features.challenges.domain.model.ChallengeLifecycle
import com.rafaelfelipeac.hermes.features.challenges.domain.model.ChallengeProgressEntry
import com.rafaelfelipeac.hermes.features.challenges.domain.model.ChallengeQuantity
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

internal const val CHALLENGES_TAG_DETAIL_CHART = "challenges_detail_chart"
internal const val CHALLENGES_TAG_CHART_PLOT = "challenges_chart_plot"
internal const val CHALLENGES_TAG_CHART_SELECTION = "challenges_chart_selection"
internal const val CHALLENGES_TAG_CHART_FILTERS = "challenges_chart_filters"
internal const val CHALLENGES_TAG_CHART_TOTAL = "challenges_chart_total"

@Composable
internal fun ChallengeProgressChartCard(
    challenge: Challenge,
    entries: List<ChallengeProgressEntry>,
    today: LocalDate,
    modifier: Modifier = Modifier,
) {
    var range by rememberSaveable(challenge.id) { mutableStateOf(ChallengeChartRange.ALL) }
    var selectedEpochDay by rememberSaveable(challenge.id) { mutableStateOf<Long?>(null) }
    val data =
        remember(challenge, entries, today, range) {
            challengeProgressChartData(challenge, entries, today, range)
        }
    val selectedIndex =
        if (data.points.size == 1) 0 else data.points.indexOfFirst { it.startDate.toEpochDay() == selectedEpochDay }
    LaunchedEffect(data) {
        if (selectedIndex < 0) selectedEpochDay = null
    }
    val locale = currentLocale()

    Card(
        modifier = modifier.fillMaxWidth().testTag(CHALLENGES_TAG_DETAIL_CHART),
        shape = shapes.medium,
        colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceContainerLow),
        border = BorderStroke(BorderHairline, colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(SpacingXl),
            verticalArrangement = Arrangement.spacedBy(SpacingMd),
        ) {
            Text(stringResource(R.string.challenges_chart_title), style = typography.titleMedium)
            if (data.points.isEmpty()) {
                Text(
                    stringResource(R.string.challenges_chart_not_started),
                    style = typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                )
            } else {
                ChallengeChartSummary(data, locale)
                ChallengeChartReadout(data.points.getOrNull(selectedIndex), locale)
                ChallengeProgressChart(
                    data = data,
                    selectedIndex = selectedIndex,
                    selectionDescription =
                        data.points.getOrNull(selectedIndex)?.let { chartPointDescription(it, locale) },
                    onSelect = { selectedEpochDay = data.points[it].startDate.toEpochDay() },
                )
                if (data.points.size > 1) {
                    ChallengeChartFilters(range) {
                        range = it
                        selectedEpochDay = null
                    }
                }
                if (data.total == 0L) {
                    Text(
                        stringResource(R.string.challenges_chart_empty),
                        style = typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                    )
                    if (challenge.lifecycle == ChallengeLifecycle.ACTIVE) {
                        Text(
                            stringResource(R.string.challenges_history_empty_body),
                            style = typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChallengeChartSummary(
    data: ChallengeProgressChartData,
    locale: Locale,
) {
    Column(verticalArrangement = Arrangement.spacedBy(SpacingXs)) {
        Text(
            stringResource(R.string.challenges_chart_total),
            style = typography.labelMedium,
            color = colorScheme.onSurfaceVariant,
        )
        Text(
            ChallengeQuantity.format(data.total, locale),
            style = typography.headlineMedium,
            modifier = Modifier.testTag(CHALLENGES_TAG_CHART_TOTAL),
        )
        Text(
            chartDateRange(data.startDate, data.endDate, locale),
            style = typography.bodySmall,
            color = colorScheme.onSurfaceVariant,
        )
        Text(
            stringResource(
                when (data.grouping) {
                    ChallengeChartGrouping.DAILY -> R.string.challenges_chart_daily
                    ChallengeChartGrouping.WEEKLY -> R.string.challenges_chart_weekly
                    ChallengeChartGrouping.MONTHLY -> R.string.challenges_chart_monthly
                },
            ),
            style = typography.labelSmall,
            color = colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ChallengeChartReadout(
    point: ChallengeChartPoint?,
    locale: Locale,
) {
    Column(
        modifier =
            Modifier.fillMaxWidth().heightIn(min = ChallengeChartReadoutMinHeight)
                .testTag(CHALLENGES_TAG_CHART_SELECTION)
                .semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.Center,
    ) {
        if (point == null) {
            Text(
                stringResource(R.string.challenges_chart_touch_hint),
                style = typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
            )
        } else {
            Text(chartPointDescription(point, locale), style = typography.bodyMedium)
        }
    }
}

@Composable
private fun ChallengeChartFilters(
    selected: ChallengeChartRange,
    onSelect: (ChallengeChartRange) -> Unit,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(selected) { listState.animateScrollToItem(selected.ordinal) }
    LazyRow(
        state = listState,
        modifier = Modifier.fillMaxWidth().testTag(CHALLENGES_TAG_CHART_FILTERS),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        items(ChallengeChartRange.entries, key = { it.name }) { range ->
            FilterChip(
                selected = selected == range,
                onClick = { onSelect(range) },
                label = {
                    Text(
                        stringResource(chartRangeLabel(range)),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        }
    }
}

private fun chartRangeLabel(range: ChallengeChartRange): Int =
    when (range) {
        ChallengeChartRange.WEEK -> R.string.challenges_chart_range_week
        ChallengeChartRange.MONTH -> R.string.challenges_chart_range_month
        ChallengeChartRange.THREE_MONTHS -> R.string.challenges_chart_range_three_months
        ChallengeChartRange.SIX_MONTHS -> R.string.challenges_chart_range_six_months
        ChallengeChartRange.ALL -> R.string.challenges_chart_range_all
    }

@Composable
internal fun chartDateRange(
    start: LocalDate,
    end: LocalDate,
    locale: Locale,
): String =
    if (start == end) {
        formatWorkoutDate(start, locale)
    } else {
        stringResource(
            R.string.challenges_chart_date_range,
            formatWorkoutDate(start, locale),
            formatWorkoutDate(end, locale),
        )
    }

@Composable
private fun chartPointDescription(
    point: ChallengeChartPoint,
    locale: Locale,
): String =
    stringResource(
        R.string.challenges_chart_point,
        chartDateRange(point.startDate, point.endDate, locale),
        ChallengeQuantity.format(point.quantity, locale),
    )

internal fun chartAxisDate(
    date: LocalDate,
    locale: Locale,
): String = DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale).format(date)
