package com.joaoeoneves.fintrack.ui.common.history

import android.app.Application
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.joaoeoneves.fintrack.ui.common.formatAmountCents
import com.joaoeoneves.fintrack.ui.theme.FinTrackTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The Income tab's headline before anything arrives: Expected with the month's planned total, or nothing. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class IncomeHeadlineTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun nothingReceivedYet_showsExpectedWithThePlannedTotal() {
        var amount = ""
        rule.setContent {
            amount = formatAmountCents(193_507L)
            FinTrackTheme { IncomeHeadline(history = null, plannedCents = 193_507L) }
        }

        rule.onNodeWithText("Expected").assertExists()
        rule.onNodeWithText(amount).assertExists()
        rule.onNodeWithText("Received").assertDoesNotExist()
    }

    @Test
    fun nothingReceivedOrExpected_showsNoHeadline() {
        rule.setContent { FinTrackTheme { IncomeHeadline(history = null, plannedCents = 0L) } }

        rule.onNodeWithText("Expected").assertDoesNotExist()
        rule.onNodeWithText("Received").assertDoesNotExist()
    }
}
