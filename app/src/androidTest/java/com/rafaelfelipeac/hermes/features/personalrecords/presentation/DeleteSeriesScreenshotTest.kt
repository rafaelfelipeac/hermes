package com.rafaelfelipeac.hermes.features.personalrecords.presentation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelfelipeac.hermes.R
import com.rafaelfelipeac.hermes.core.ui.captureDialogIfRequested
import com.rafaelfelipeac.hermes.core.ui.renderLight
import org.junit.Rule
import org.junit.Test

private const val OUTPUT = "delete-series.png"
private const val ENTRY_COUNT = 12

class DeleteSeriesScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun confirmDeletionLight() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val message = context.getString(R.string.personal_records_delete_family_message, ENTRY_COUNT)
        compose.renderLight {
            PersonalRecordDeleteFamilyDialog(
                entryCount = ENTRY_COUNT,
                onDismiss = {},
                onConfirm = {},
            )
        }
        compose.onNode(isDialog()).assertIsDisplayed()
        compose.onNodeWithText(message).assertIsDisplayed()
        compose.captureDialogIfRequested(OUTPUT)
    }
}
