package com.rafaelfelipeac.hermes.features.screenshotimport

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rafaelfelipeac.hermes.core.flow.stateInWhileSubscribed
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

internal sealed interface ScreenshotImportState {
    data object Reading : ScreenshotImportState

    data class Ready(
        val draft: ScreenshotActivityDraft,
    ) : ScreenshotImportState
}

@HiltViewModel
internal class ScreenshotImportViewModel
    @Inject
    constructor(
        private val screenshotTextReader: ScreenshotTextReader,
    ) : ViewModel() {
        private val result = MutableStateFlow<ScreenshotImportState>(ScreenshotImportState.Reading)
        private var readJob: Job? = null
        private var currentUri: Uri? = null

        val state = result.stateInWhileSubscribed(viewModelScope, ScreenshotImportState.Reading)

        fun read(uri: Uri?) {
            if (readJob != null && currentUri == uri) return
            readJob?.cancel()
            currentUri = uri
            result.value = ScreenshotImportState.Reading
            readJob =
                viewModelScope.launch {
                    val draft =
                        runCatching { uri?.let { screenshotTextReader.read(it) } }
                            .getOrElse { error ->
                                if (error is CancellationException) throw error
                                null
                            }

                    result.value = ScreenshotImportState.Ready(draft ?: ScreenshotActivityDraft())
                }
        }
    }
