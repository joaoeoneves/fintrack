package com.joaoeoneves.fintrack.ui.settings.categories

import android.app.Application
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.joaoeoneves.fintrack.domain.model.CategoryKind
import com.joaoeoneves.fintrack.domain.model.Envelope
import com.joaoeoneves.fintrack.testutil.userCategory
import com.joaoeoneves.fintrack.ui.theme.FinTrackTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The categories screen with groups: section headers, their "Edit" action, "New group" and the editor's Group row. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class CategoriesGroupsScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val food = Envelope("g-food", "Eating out", 0)
    private val home = Envelope("g-home", "Household", 1)
    private val opened = mutableListOf<String?>()

    private fun actions() =
        CategoriesActions(
            rows = CategoryRowActions({}, { _, _ -> }, {}, {}, {}),
            onAdd = {},
            onDismissEditor = {},
            onSave = {},
            onDismissDelete = {},
            move = MoveActions({}, {}, {}),
            onOpenGroup = { opened += it },
        )

    private fun content(
        groups: List<Envelope>,
        editor: CategoryEditorState? = null,
    ): CategoriesUiState.Content {
        val active =
            listOf(
                userCategory("c1", "Lunch", order = 0).copy(groupId = food.id),
                userCategory("c2", "Pets", order = 1),
            )
        return CategoriesUiState.Content(
            sections = sectionsOf(active, groups),
            groups = groups,
            archived = emptyList(),
            editor = editor,
            deleteDialog = null,
        )
    }

    private fun show(state: CategoriesUiState) {
        rule.setContent {
            FinTrackTheme {
                CategoriesContent(state, actions(), onBack = {}, snackbarHostState = SnackbarHostState())
            }
        }
    }

    private val heading = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    @Test
    fun withGroups_showsGroupHeadersAsHeadings_andTheNoGroupSection() {
        show(content(listOf(food)))

        rule.onNodeWithText("Eating out").assert(heading)
        rule.onNodeWithText("No group").assert(heading)
        rule.onNodeWithText("Lunch").assertIsDisplayed()
    }

    @Test
    fun clickingAHeadersEdit_opensThatGroup() {
        show(content(listOf(food, home)))

        rule.onAllNodesWithText("Edit")[1].performClick()

        assertEquals(listOf<String?>("g-home"), opened)
    }

    @Test
    fun newGroup_opensTheGroupEditorWithoutAnId() {
        show(content(listOf(food, home)))

        rule.onNodeWithText("New group").performClick()

        assertEquals(listOf<String?>(null), opened)
    }

    @Test
    fun withoutGroups_thereAreNoHeaders_butNewGroupIsStillOffered() {
        show(content(emptyList()))

        rule.onNodeWithText("No group").assertDoesNotExist()
        rule.onAllNodesWithText("Edit").assertCountEquals(0)
        rule.onNodeWithText("Lunch").assertIsDisplayed()
        rule.onNodeWithText("New group").assertIsDisplayed()
    }

    private fun editorFor(
        kind: CategoryKind,
        groups: List<Envelope>,
    ) = CategoryEditorState(
        editingId = null,
        isBuiltIn = false,
        initial = CategoryDraft("Pets", "pets", "teal", kind),
        groups = groups,
    )

    private fun showEditor(state: CategoryEditorState) {
        rule.setContent {
            FinTrackTheme { CategoryEditorDialog(state = state, onSave = {}, onDismiss = {}) }
        }
    }

    @Test
    fun editor_showsTheGroupRow_forSpendingWhenGroupsExist() {
        showEditor(editorFor(CategoryKind.SPENDING, listOf(food)))

        rule.onNodeWithText("Group").assertExists()
        rule.onNodeWithText("No group").assertExists()
    }

    @Test
    fun editor_hidesTheGroupRow_forInvestmentsAndWithoutGroups() {
        showEditor(editorFor(CategoryKind.SAVING, listOf(food)))
        rule.onNodeWithText("Group").assertDoesNotExist()
    }

    @Test
    fun editor_hidesTheGroupRow_whenThereAreNoGroups() {
        showEditor(editorFor(CategoryKind.SPENDING, emptyList()))
        rule.onNodeWithText("Group").assertDoesNotExist()
    }
}
