package com.rafaelfelipeac.hermes.features.challenges.presentation

import androidx.activity.ComponentActivity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.rafaelfelipeac.hermes.R
import com.rafaelfelipeac.hermes.core.ui.ScreenshotVariant
import com.rafaelfelipeac.hermes.core.ui.captureDialogIfRequested
import com.rafaelfelipeac.hermes.core.ui.renderFixture
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

private const val SCREEN = "challenge-progress"
private const val QUANTITY = "12"

class ChallengeProgressScreenshotTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun editProgressLight() = show(ScreenshotVariant.LIGHT)

    @Test
    fun dark() = show(ScreenshotVariant.DARK)

    @Test
    fun portugueseBrazil() = show(ScreenshotVariant.BRAZIL)

    @Test
    fun arabicRtl() = show(ScreenshotVariant.RTL)

    @Test
    fun largeText() = show(ScreenshotVariant.LARGE)

    private fun show(variant: ScreenshotVariant) {
        compose.renderFixture(variant) {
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
        compose.captureDialogIfRequested(variant.file(SCREEN))
    }
}
