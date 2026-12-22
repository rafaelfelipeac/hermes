package com.rafaelfelipeac.hermes.features.screenshotimport

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject

private const val MAX_SCREENSHOT_SIDE_PX = 2048
private const val COLUMN_GAP_WORD_HEIGHTS = 2
private const val SAMPLE_SIZE_STEP = 2

internal class ScreenshotTextReader
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        suspend fun read(uri: Uri): ScreenshotActivityDraft {
            val bitmap = withContext(Dispatchers.IO) { context.contentResolver.decodeScreenshot(uri) }
            val text =
                TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).use { recognizer ->
                    recognizer.process(InputImage.fromBitmap(bitmap, 0)).await()
                }

            return parseActivityScreenshot(text.textBlocks.flatMap { block -> block.lines.flatMap(Text.Line::segments) })
        }
    }

private fun ContentResolver.decodeScreenshot(uri: Uri): Bitmap {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException()

    var sampleSize = 1
    val longestSide = maxOf(bounds.outWidth, bounds.outHeight)
    while (longestSide / sampleSize > MAX_SCREENSHOT_SIDE_PX) {
        sampleSize *= SAMPLE_SIZE_STEP
    }

    val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    return openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: throw IOException()
}

private fun Text.Line.segments(): List<RecognizedTextSegment> {
    val elements =
        elements.mapNotNull { element ->
            element.boundingBox?.let { bounds ->
                RecognizedTextSegment(element.text, bounds.left, bounds.top, bounds.right, bounds.bottom)
            }
        }.sortedBy(RecognizedTextSegment::left)
    var segment = elements.firstOrNull() ?: return emptyList()

    return buildList {
        for (word in elements.drop(1)) {
            val gap = word.left - segment.right
            if (gap > maxOf(word.height, segment.height) * COLUMN_GAP_WORD_HEIGHTS) {
                add(segment)
                segment = word
            } else {
                segment =
                    segment.copy(
                        text = "${segment.text} ${word.text}",
                        top = minOf(segment.top, word.top),
                        right = maxOf(segment.right, word.right),
                        bottom = maxOf(segment.bottom, word.bottom),
                    )
            }
        }
        add(segment)
    }
}
