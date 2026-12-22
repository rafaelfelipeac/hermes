package com.rafaelfelipeac.hermes.features.screenshotimport

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafaelfelipeac.hermes.core.ui.theme.HermesTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
internal class ScreenshotImportActivity : AppCompatActivity() {
    private val viewModel: ScreenshotImportViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        viewModel.read(intent.screenshotUri())

        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            HermesTheme(dynamicColor = false) {
                ScreenshotImportDialog(state = state, onClose = ::finish)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.read(intent.screenshotUri())
    }
}

private const val IMAGE_MIME_PREFIX = "image/"

private fun Intent.screenshotUri(): Uri? {
    if (action != Intent.ACTION_SEND || type?.startsWith(IMAGE_MIME_PREFIX) != true) return null
    return IntentCompat.getParcelableExtra(this, Intent.EXTRA_STREAM, Uri::class.java)
        ?.takeIf { it.scheme == ContentResolver.SCHEME_CONTENT }
}
