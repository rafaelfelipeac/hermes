package com.rafaelfelipeac.hermes.features.screenshotimport

import com.rafaelfelipeac.hermes.core.time.durationPartsToSeconds
import java.time.LocalDate
import java.time.format.DateTimeFormatterBuilder
import java.time.format.ResolverStyle
import java.util.Locale
import kotlin.math.abs

internal enum class ScreenshotActivityType {
    RUN,
    RIDE,
    VIRTUAL_RIDE,
}

internal data class ScreenshotActivityDraft(
    val type: ScreenshotActivityType? = null,
    val date: LocalDate? = null,
    val distanceKm: Double? = null,
    val movingTimeSeconds: Long? = null,
)

internal data class RecognizedTextSegment(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
) {
    val height: Int get() = bottom - top
    val centerX: Int get() = left + (right - left) / 2
}

private val distanceLabels = setOf("distance", "distância")
private val movingTimeLabels = setOf("moving time", "tempo em movimento")
private val distanceWithUnit = Regex("(\\d+(?:[.,]\\d+)?)\\s*(km|mi)", RegexOption.IGNORE_CASE)
private val decimalDistance = Regex("\\d+(?:[.,]\\d+)?")
private val movingTime = Regex("(?:(\\d{1,3}):)?(\\d{1,3}):(\\d{2})")
private val englishDate = Regex("\\b\\p{L}+ \\d{1,2}, \\d{4}\\b")
private val portugueseDate = Regex("\\b\\d{1,2} de \\p{L}+ de \\d{4}\\b", RegexOption.IGNORE_CASE)
private val englishDateFormat =
    DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("MMMM d, uuuu")
        .toFormatter(Locale.US).withResolverStyle(ResolverStyle.STRICT)
private val portugueseDateFormat =
    DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("d 'de' MMMM 'de' uuuu")
        .toFormatter(Locale.forLanguageTag("pt-BR")).withResolverStyle(ResolverStyle.STRICT)

private const val METRIC_SEARCH_LABEL_HEIGHTS = 4
private const val MILE_IN_KILOMETERS = 1.609344
private const val MAX_MINUTE_OR_SECOND = 59L

internal fun parseActivityScreenshot(segments: List<RecognizedTextSegment>): ScreenshotActivityDraft {
    val topToBottom = segments.sortedBy(RecognizedTextSegment::top)
    val metricsTop = topToBottom.firstOrNull { it.text.lowercase(Locale.ROOT) in distanceLabels }?.top
    val header = if (metricsTop == null) topToBottom else topToBottom.takeWhile { it.top < metricsTop }

    return ScreenshotActivityDraft(
        type = header.firstNotNullOfOrNull { recognizeActivityType(it.text) },
        date = header.firstNotNullOfOrNull { recognizeDate(it.text) },
        distanceKm = topToBottom.metricBelow(distanceLabels, ::recognizeDistance),
        movingTimeSeconds = topToBottom.metricBelow(movingTimeLabels, ::parseMovingTime),
    )
}

internal fun parseDistanceKm(input: String): Double? {
    val text = input.trim().withAsciiDigits().replace('٫', '.')
    if (!decimalDistance.matches(text)) return null
    return text.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }
}

internal fun parseMovingTime(input: String): Long? {
    val match = movingTime.matchEntire(input.trim().withAsciiDigits()) ?: return null
    val hours = match.groups[1]?.value?.toLong()
    val minutes = match.groupValues[2].toLong()
    val seconds = match.groupValues[3].toLong()
    if (seconds > MAX_MINUTE_OR_SECOND || (hours != null && minutes > MAX_MINUTE_OR_SECOND)) return null
    return durationPartsToSeconds(hours = hours ?: 0, minutes = minutes, seconds = seconds).takeIf { it > 0 }
}

private fun recognizeActivityType(text: String): ScreenshotActivityType? =
    when (text.lowercase(Locale.ROOT)) {
        "run", "corrida" -> ScreenshotActivityType.RUN
        "ride", "cycling", "pedalada", "ciclismo" -> ScreenshotActivityType.RIDE
        "virtual ride", "pedalada virtual", "ciclismo virtual" -> ScreenshotActivityType.VIRTUAL_RIDE
        else -> null
    }

private fun recognizeDate(text: String): LocalDate? {
    englishDate.find(text)?.value?.let { date ->
        runCatching { LocalDate.parse(date, englishDateFormat) }.getOrNull()?.let { return it }
    }
    return portugueseDate.find(text)?.value?.let { date ->
        runCatching { LocalDate.parse(date, portugueseDateFormat) }.getOrNull()
    }
}

private fun recognizeDistance(text: String): Double? {
    val match = distanceWithUnit.matchEntire(text) ?: return null
    val distance = parseDistanceKm(match.groupValues[1]) ?: return null
    return if (match.groupValues[2].equals("mi", ignoreCase = true)) distance * MILE_IN_KILOMETERS else distance
}

private fun <T : Any> List<RecognizedTextSegment>.metricBelow(
    labels: Set<String>,
    parse: (String) -> T?,
): T? {
    val label = firstOrNull { it.text.lowercase(Locale.ROOT) in labels } ?: return null

    return asSequence()
        .filter { candidate ->
            candidate.top in label.bottom..(label.bottom + label.height * METRIC_SEARCH_LABEL_HEIGHTS) &&
                candidate.right >= label.left && candidate.left <= label.right
        }
        .sortedWith(compareBy<RecognizedTextSegment> { it.top }.thenBy { abs(it.centerX - label.centerX) })
        .firstNotNullOfOrNull { parse(it.text) }
}

private fun String.withAsciiDigits(): String =
    buildString {
        for (character in this@withAsciiDigits) {
            append(character.digitToIntOrNull()?.digitToChar() ?: character)
        }
    }
