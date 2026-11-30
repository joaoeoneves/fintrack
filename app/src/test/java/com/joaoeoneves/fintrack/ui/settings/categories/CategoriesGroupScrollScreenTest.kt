package com.joaoeoneves.fintrack.ui.settings.categories

import android.app.Application
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.joaoeoneves.fintrack.domain.model.Envelope
import com.joaoeoneves.fintrack.testutil.userCategory
import com.joaoeoneves.fintrack.ui.theme.FinTrackTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The categories list scrolls to the header of a just-created group (below a long group above it). */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class CategoriesGroupScrollScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val first = Envelope("g-first", "First group", 0)
    private val target = Envelope("g-target", "Target group", 1)
    private val groups = listOf(first, target)

    private val state =
        run {
            val active =
                List(25) { userCategory("a$it", "Row a$it", order = it).copy(groupId = first.id) } +
                    List(3) { userCategory("u$it", "Loose u$it", order = 30 + it) }
            CategoriesUiState.Content(
                sections = sectionsOf(active, groups),
                groups = groups,
                archived = listOf(userCategory("old", "Old one", archived = true)),
                editor = null,
                deleteDialog = null,
            )
        }

    private fun show(groupScroll: GroupScroll?) {
        val actions =
            CategoriesActions(
                rows = CategoryRowActions({}, { _, _ -> }, {}, {}, {}),
                onAdd = {},
                onDismissEditor = {},
                onSave = {},
                onDismissDelete = {},
                move = MoveActions({}, {}, {}),
                groupScroll = groupScroll,
            )
        rule.setContent {
            FinTrackTheme {
                CategoriesContent(state, actions, onBack = {}, snackbarHostState = SnackbarHostState())
            }
        }
    }

    @Test
    fun withoutAScrollRequest_theTargetHeaderStartsOffScreen() {
        show(groupScroll = null)

        assertFalse(rule.onNodeWithText("Target group").isDisplayed())
    }

    @Test
    fun withAScrollRequest_theTargetHeaderIsBroughtIntoView_andDoneIsCalledOnce() {
        var done = 0
        show(GroupScroll("g-target") { done++ })

        rule.waitUntil(timeoutMillis = 5_000) { rule.onNodeWithText("Target group").isDisplayed() }
        rule.onNodeWithText("Target group").assertIsDisplayed()
        assertEquals(1, done)
    }
}
