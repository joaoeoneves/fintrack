package com.joaoeoneves.fintrack.ui.spending

import android.content.Context
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.joaoeoneves.fintrack.MainActivity
import com.joaoeoneves.fintrack.domain.model.RecurringFrequency
import com.joaoeoneves.fintrack.domain.repository.EnvelopeEdit
import com.joaoeoneves.fintrack.domain.repository.EnvelopeRepository
import com.joaoeoneves.fintrack.domain.repository.RecurringRepository
import com.joaoeoneves.fintrack.testutil.FirebaseTestApp
import com.joaoeoneves.fintrack.testutil.recurringItem
import com.joaoeoneves.fintrack.ui.common.TestTags
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import javax.inject.Inject

/**
 * The Spending tab's two set-up rows through the real app (guest mode): their summaries, and that no row per
 * group is listed.
 */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, sdk = [35], qualifiers = "en-rUS-w411dp-h891dp")
class SpendingTabScreenTest {
    private val hiltRule = HiltAndroidRule(this)
    private val composeRule = createEmptyComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(hiltRule).around(composeRule)

    @Inject lateinit var envelopes: EnvelopeRepository

    @Inject lateinit var recurring: RecurringRepository

    private val context: Context = ApplicationProvider.getApplicationContext()
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun setUp() {
        FirebaseTestApp.ensureInitialized(context)
        hiltRule.inject()
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun tearDown() {
        scenario?.close()
    }

    private fun awaitNode(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        composeRule.waitUntil(WAIT_MS) { composeRule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
        return composeRule.onAllNodes(matcher)[0]
    }

    private fun awaitText(text: String) = awaitNode(hasText(text, substring = true)).performScrollTo()

    private fun isShown(text: String) = composeRule.onAllNodesWithText(text, true).fetchSemanticsNodes().isNotEmpty()

    private fun enterGuest() {
        awaitNode(hasTestTag(TestTags.CONTINUE_AS_GUEST)).performClick()
        awaitNode(hasTestTag(TestTags.NAV_HOME))
    }

    private fun openSpending() = awaitNode(hasTestTag(TestTags.NAV_SPENDING)).performClick()

    @Test
    fun setUpRows_withNothingConfigured_showTheCategoryCountOnlyAndNoRecurring() {
        enterGuest()
        openSpending()

        awaitText("Categories and groups")
        awaitText("None active")
        // No groups: the summary is just the category count.
        assertTrue(!isShown("categories ·"))
    }

    @Test
    fun setUpRows_summariseGroupsAndRecurring_withoutListingEachGroup() {
        enterGuest()
        runBlocking {
            envelopes.saveEnvelope(EnvelopeEdit(null, "Household", emptySet())).getOrThrow()
            envelopes.saveEnvelope(EnvelopeEdit(null, "Leisure", emptySet())).getOrThrow()
            recurring.saveRecurring(recurringItem("", amountCents = 12_000L)).getOrThrow()
            recurring
                .saveRecurring(recurringItem("", amountCents = 12_000L, frequency = RecurringFrequency.YEARLY))
                .getOrThrow()
        }
        openSpending()

        awaitText("2 groups")
        awaitText("2 active")
        awaitText("/month")
        assertTrue(!isShown("Household"))
        assertTrue(!isShown("Leisure"))
    }

    private companion object {
        const val WAIT_MS = 5_000L
    }
}
