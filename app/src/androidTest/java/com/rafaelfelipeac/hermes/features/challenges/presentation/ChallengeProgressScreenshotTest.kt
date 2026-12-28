package com.rafaelfelipeac.hermes.features.challenges.presentation

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.rafaelfelipeac.hermes.R
import com.rafaelfelipeac.hermes.core.ui.captureDialogIfRequested
import com.rafaelfelipeac.hermes.core.ui.renderLight
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

private const val OUTPUT = "challenge-progress.png"
private const val QUANTITY = "12"

class ChallengeProgressScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun editProgressLight() {
        compose.renderLight {
            ChallengeProgressDialog(
                title = stringResource(R.string.challenges_edit_progress),
                date = LocalDate.of(2026, 12, 28),
                quantity = QUANTITY,
                validationMessage = null,
                onDateChange = {},
                onQuantityChange = {},
                onDismiss = {},
                onConfirm = {},
            )
        }
        compose.onNode(isDialog()).assertIsDisplayed()
        compose.onNodeWithText(QUANTITY).assertIsDisplayed()
        compose.captureDialogIfRequested(OUTPUT)
    }
}
