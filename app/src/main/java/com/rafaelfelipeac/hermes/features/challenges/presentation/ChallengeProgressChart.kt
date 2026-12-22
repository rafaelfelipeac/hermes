package com.rafaelfelipeac.hermes.features.challenges.presentation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.MaterialTheme.typography
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelfelipeac.hermes.R
import com.rafaelfelipeac.hermes.core.AppConstants.EMPTY
import com.rafaelfelipeac.hermes.core.ui.currentLocale
import com.rafaelfelipeac.hermes.core.ui.theme.CHALLENGE_CHART_FILL_ALPHA
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.BorderHairline
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.ChallengeChartAxisMaxWidth
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.ChallengeChartHeight
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.ChallengeChartLineWidth
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.ChallengeChartPointRadius
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.ChallengeChartSelectedPointRadius
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.ChallengeChartSinglePointHeight
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SpacingSm
import com.rafaelfelipeac.hermes.core.ui.theme.Dimens.SpacingXs
import com.rafaelfelipeac.hermes.features.challenges.domain.model.ChallengeQuantity

@Composable
internal fun ChallengeProgressChart(
    data: ChallengeProgressChartData,
    selectedIndex: Int,
    selectionDescription: String?,
    onSelect: (Int) -> Unit,
) {
    val primary = colorScheme.primary
    val grid = colorScheme.outlineVariant
    val surface = colorScheme.surfaceContainerLow
    val locale = currentLocale()
    val description = stringResource(R.string.challenges_chart_title)
    val hint = stringResource(R.string.challenges_chart_touch_hint)
    val previous = stringResource(R.string.challenges_chart_previous)
    val next = stringResource(R.string.challenges_chart_next)
    val select by rememberUpdatedState(onSelect)
    val plotHeight = if (data.points.size == 1) ChallengeChartSinglePointHeight else ChallengeChartHeight

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(SpacingSm)) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(SpacingXs)) {
            Canvas(
                modifier =
                    Modifier.fillMaxWidth().height(plotHeight)
                        .testTag(CHALLENGES_TAG_CHART_PLOT)
                        .semantics {
                            contentDescription = description
                            stateDescription = selectionDescription ?: hint
                            customActions =
                                buildList {
                                    if (selectedIndex > 0) {
                                        add(
                                            CustomAccessibilityAction(previous) {
                                                select(selectedIndex - 1)
                                                true
                                            },
                                        )
                                    }
                                    if (selectedIndex < data.points.lastIndex) {
                                        add(
                                            CustomAccessibilityAction(next) {
                                                select(selectedIndex + 1)
                                                true
                                            },
                                        )
                                    }
                                }
                        }
                        .pointerInput(data.points) {
                            val inset = ChallengeChartSelectedPointRadius.toPx()
                            detectTapGestures { position ->
                                val fraction = (position.x - inset) / (size.width - inset * 2).coerceAtLeast(1f)
                                select(challengeChartPointIndex(fraction, data.points.size))
                            }
                        }
                        .pointerInput(data.points) {
                            val inset = ChallengeChartSelectedPointRadius.toPx()
                            detectHorizontalDragGestures(
                                onDragStart = { position ->
                                    val fraction = (position.x - inset) / (size.width - inset * 2).coerceAtLeast(1f)
                                    select(challengeChartPointIndex(fraction, data.points.size))
                                },
                                onHorizontalDrag = { change, _ ->
                                    change.consume()
                                    val fraction =
                                        (change.position.x - inset) / (size.width - inset * 2).coerceAtLeast(1f)
                                    select(challengeChartPointIndex(fraction, data.points.size))
                                },
                            )
                        },
            ) {
                drawChallengeChart(data, selectedIndex, primary, grid, surface)
            }
            ChallengeChartDates(data)
        }
        Column(
            modifier = Modifier.widthIn(max = ChallengeChartAxisMaxWidth).height(plotHeight),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            ChartAxisLabel(ChallengeQuantity.format(data.axisMaximum, locale))
            ChartAxisLabel(
                if (data.axisMaximum > 1L && data.points.size > 1) {
                    ChallengeQuantity.format(data.axisMaximum / 2L, locale)
                } else {
                    EMPTY
                },
            )
            ChartAxisLabel(ChallengeQuantity.format(0L, locale))
        }
    }
}

@Composable
private fun ChallengeChartDates(data: ChallengeProgressChartData) {
    val locale = currentLocale()
    val singleDate = data.startDate == data.endDate
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        ChartDateLabel(
            value = chartAxisDate(data.startDate, locale),
            textAlign = if (singleDate) TextAlign.Center else TextAlign.Start,
            modifier = Modifier.weight(1f),
        )
        if (!singleDate) {
            ChartDateLabel(chartAxisDate(data.endDate, locale), TextAlign.End, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ChartDateLabel(
    value: String,
    textAlign: TextAlign,
    modifier: Modifier = Modifier,
) {
    Text(
        text = value,
        modifier = modifier,
        textAlign = textAlign,
        style = typography.labelSmall,
        color = colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun ChartAxisLabel(value: String) {
    Text(
        value,
        style = typography.labelSmall,
        color = colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

private fun DrawScope.drawChallengeChart(
    data: ChallengeProgressChartData,
    selectedIndex: Int,
    primary: Color,
    grid: Color,
    surface: Color,
) {
    val inset = ChallengeChartSelectedPointRadius.toPx()
    val width = (size.width - inset * 2f).coerceAtLeast(0f)
    val height = (size.height - inset * 2f).coerceAtLeast(0f)
    val bottom = inset + height
    val gridFractions = if (data.points.size == 1) listOf(0f, 1f) else listOf(0f, 0.5f, 1f)
    gridFractions.forEach { fraction ->
        val y = inset + height * fraction
        drawLine(grid, Offset(inset, y), Offset(inset + width, y), BorderHairline.toPx())
    }
    val positions =
        data.points.mapIndexed { index, point ->
            val fraction = if (data.points.size == 1) 0.5f else index.toFloat() / data.points.lastIndex
            Offset(
                x = inset + width * fraction,
                y = bottom - height * (point.quantity.toDouble() / data.axisMaximum).toFloat(),
            )
        }
    val singlePoint = positions.singleOrNull()
    if (singlePoint != null) {
        drawCircle(primary, ChallengeChartSelectedPointRadius.toPx(), singlePoint)
        return
    }
    if (positions.isEmpty()) return
    val line =
        Path().apply {
            positions.forEachIndexed { index, position ->
                if (index == 0) moveTo(position.x, position.y) else lineTo(position.x, position.y)
            }
        }
    val fill =
        Path().apply {
            addPath(line)
            lineTo(positions.last().x, bottom)
            lineTo(positions.first().x, bottom)
            close()
        }
    drawPath(fill, Brush.verticalGradient(listOf(primary.copy(alpha = CHALLENGE_CHART_FILL_ALPHA), Color.Transparent)))
    drawPath(line, primary, style = Stroke(ChallengeChartLineWidth.toPx(), cap = StrokeCap.Round))
    positions.forEach { position ->
        drawCircle(primary, ChallengeChartPointRadius.toPx(), position)
        drawCircle(surface, BorderHairline.toPx(), position)
    }
    positions.getOrNull(selectedIndex)?.let { position ->
        drawLine(primary, Offset(position.x, inset), Offset(position.x, bottom), BorderHairline.toPx())
        drawCircle(primary, ChallengeChartSelectedPointRadius.toPx(), position)
    }
}
