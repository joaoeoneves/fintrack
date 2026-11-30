package com.joaoeoneves.fintrack.ui.settings.categories

import androidx.lifecycle.SavedStateHandle
import com.joaoeoneves.fintrack.data.FakeBuiltInCategoryNames
import com.joaoeoneves.fintrack.data.FakeCategoryRepository
import com.joaoeoneves.fintrack.data.FakeEnvelopeRepository
import com.joaoeoneves.fintrack.data.FakeSalaryProfileRepository
import com.joaoeoneves.fintrack.domain.model.BuiltInCategories
import com.joaoeoneves.fintrack.domain.model.CategoryKind
import com.joaoeoneves.fintrack.domain.model.Envelope
import com.joaoeoneves.fintrack.domain.usecase.CheckCategoryUsage
import com.joaoeoneves.fintrack.domain.usecase.MoveCategoryItems
import com.joaoeoneves.fintrack.testutil.userCategory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Groups in the category editor and sections: the editor writes the group of a spending category. */
@OptIn(ExperimentalCoroutinesApi::class)
class CategoriesViewModelGroupTest : CategoriesViewModelTestBase() {
    private val food = Envelope("g-food", "Food", 0)
    private val home = Envelope("g-home", "Home", 1)

    private fun spending(
        name: String = "Gym 2",
        groupId: String? = null,
        kind: CategoryKind = CategoryKind.SPENDING,
    ) = CategoryDraft(name, "home", "teal", kind, groupId)

    @Test
    fun onSaveEditor_newCategoryWithoutGroup_isUnfiled() =
        runTest(testDispatcher) {
            val repo = FakeCategoryRepository()
            val viewModel = start(repo, envelopes = MutableStateFlow(listOf(food)))

            viewModel.onAdd()
            viewModel.onSaveEditor(spending("Gym"))
            advanceUntilIdle()

            assertNull(repo.docs.single().groupId)
        }

    @Test
    fun onSaveEditor_newCategoryWithGroup_createsItInThatGroup() =
        runTest(testDispatcher) {
            val repo = FakeCategoryRepository()
            val viewModel = start(repo, envelopes = MutableStateFlow(listOf(food)))

            viewModel.onAdd()
            viewModel.onSaveEditor(spending("Gym", groupId = "g-food"))
            advanceUntilIdle()

            assertEquals("g-food", repo.docs.single().groupId)
        }

    @Test
    fun onSaveEditor_editingUserCategory_persistsTheChosenGroup() =
        runTest(testDispatcher) {
            val gym = userCategory("custom-1", "Gym").copy(groupId = "g-food")
            val repo = FakeCategoryRepository(listOf(gym))
            val viewModel = start(repo, envelopes = MutableStateFlow(listOf(food, home)))

            viewModel.onEdit(gym.id)
            advanceUntilIdle()
            assertEquals(
                "g-food",
                viewModel
                    .content()
                    .editor!!
                    .initial.groupId,
            )
            viewModel.onSaveEditor(spending(groupId = "g-home"))
            advanceUntilIdle()

            val saved = repo.docs.single()
            assertEquals("Gym 2", saved.customName)
            assertEquals("g-home", saved.groupId)
        }

    @Test
    fun onSaveEditor_choosingNoGroup_unfilesTheCategory() =
        runTest(testDispatcher) {
            val gym = userCategory("custom-1", "Gym").copy(groupId = "g-food")
            val repo = FakeCategoryRepository(listOf(gym))
            val viewModel = start(repo, envelopes = MutableStateFlow(listOf(food)))

            viewModel.onEdit(gym.id)
            advanceUntilIdle()
            viewModel.onSaveEditor(spending(groupId = null))
            advanceUntilIdle()

            assertNull(repo.docs.single().groupId)
        }

    @Test
    fun onSaveEditor_editingBuiltIn_persistsTheChosenGroup() =
        runTest(testDispatcher) {
            val repo = FakeCategoryRepository()
            val viewModel = start(repo, envelopes = MutableStateFlow(listOf(food)))
            val builtIn = BuiltInCategories.FOOD

            viewModel.onEdit(builtIn.id)
            advanceUntilIdle()
            viewModel.onSaveEditor(CategoryDraft("", "restaurant", "violet", CategoryKind.SPENDING, "g-food"))
            advanceUntilIdle()

            assertEquals("g-food", repo.docs.single { it.id == builtIn.id }.groupId)
            assertTrue(errors.isEmpty())
        }

    @Test
    fun onSaveEditor_switchingToSaving_clearsTheGroup() =
        runTest(testDispatcher) {
            val gym = userCategory("custom-1", "Gym").copy(groupId = "g-food")
            val repo = FakeCategoryRepository(listOf(gym))
            val viewModel = start(repo, envelopes = MutableStateFlow(listOf(food)))

            viewModel.onEdit(gym.id)
            advanceUntilIdle()
            viewModel.onSaveEditor(spending(groupId = "g-food", kind = CategoryKind.SAVING))
            advanceUntilIdle()

            val saved = repo.docs.single()
            assertEquals(CategoryKind.SAVING, saved.kind)
            assertNull(saved.groupId)
        }

    @Test
    fun onSaveEditor_newSavingCategory_ignoresTheGroup() =
        runTest(testDispatcher) {
            val repo = FakeCategoryRepository()
            val viewModel = start(repo, envelopes = MutableStateFlow(listOf(food)))

            viewModel.onAdd()
            viewModel.onSaveEditor(spending("Fund", groupId = "g-food", kind = CategoryKind.SAVING))
            advanceUntilIdle()

            assertNull(repo.docs.single().groupId)
        }

    @Test
    fun onEdit_danglingGroupId_seedsNone() =
        runTest(testDispatcher) {
            val gym = userCategory("custom-1", "Gym").copy(groupId = "g-deleted")
            val viewModel = start(FakeCategoryRepository(listOf(gym)), envelopes = MutableStateFlow(listOf(food)))

            viewModel.onEdit(gym.id)
            advanceUntilIdle()

            assertNull(
                viewModel
                    .content()
                    .editor!!
                    .initial.groupId,
            )
        }

    @Test
    fun editor_offersTheCurrentGroups() =
        runTest(testDispatcher) {
            val viewModel = start(FakeCategoryRepository(), envelopes = MutableStateFlow(listOf(food, home)))

            viewModel.onAdd()
            advanceUntilIdle()

            assertEquals(listOf(food, home), viewModel.content().editor!!.groups)
        }

    @Test
    fun sections_followTheEnvelopesFlow() =
        runTest(testDispatcher) {
            val gym = userCategory("custom-1", "Gym", order = 10).copy(groupId = "g-food")
            val envelopes = MutableStateFlow(listOf(food, home))
            val viewModel = start(FakeCategoryRepository(listOf(gym)), envelopes = envelopes)

            val grouped = viewModel.content().sections
            assertEquals(listOf(food.id, home.id), grouped.filter { it.kind == SectionKind.GROUP }.map { it.groupId })
            assertEquals(listOf(gym.id), grouped.first { it.groupId == food.id }.categories.map { it.id })

            envelopes.value = listOf(home)
            advanceUntilIdle()

            val after = viewModel.content()
            assertEquals(listOf(home), after.groups)
            assertEquals(listOf(home.id), after.sections.filter { it.kind == SectionKind.GROUP }.map { it.groupId })
            assertTrue(
                gym.id in
                    after.sections
                        .first { it.kind == SectionKind.UNGROUPED }
                        .categories
                        .map { it.id },
            )
        }

    @Test
    fun onMove_staysWithinItsGroupSection() =
        runTest(testDispatcher) {
            val a = userCategory("a", order = 10).copy(groupId = "g-food")
            val b = userCategory("b", order = 11).copy(groupId = "g-home")
            val c = userCategory("c", order = 12).copy(groupId = "g-food")
            val repo = FakeCategoryRepository(listOf(a, b, c))
            val viewModel = start(repo, envelopes = MutableStateFlow(listOf(food, home)))

            viewModel.onMove(a.id, MoveDirection.DOWN)
            advanceUntilIdle()

            val order = viewModel.activeCategories().map { it.id }
            assertTrue(order.indexOf(c.id) < order.indexOf(a.id))
            assertEquals(
                listOf(c.id, a.id),
                viewModel
                    .content()
                    .sections
                    .first { it.groupId == food.id }
                    .categories
                    .map { it.id },
            )
        }

    @Test
    fun failingEnvelopesFlow_stillYieldsContentWithoutGroups() =
        runTest(testDispatcher) {
            val viewModel =
                CategoriesViewModel(
                    FakeCategoryRepository(),
                    CheckCategoryUsage(expenses, recurring),
                    FakeBuiltInCategoryNames(),
                    MoveCategoryItems(expenses, recurring, testDispatcher),
                    SavedStateHandle(),
                    FakeSalaryProfileRepository(),
                    FakeEnvelopeRepository(nextObserveEnvelopesError = IllegalStateException("boom")),
                )
            backgroundScope.launch(testDispatcher) { viewModel.uiState.collect {} }
            advanceUntilIdle()

            val content = viewModel.content()
            assertTrue(content.groups.isEmpty())
            assertEquals(1, content.sections.size)
        }

    @Test
    fun onSaveEditor_writeFailure_reportsError() =
        runTest(testDispatcher) {
            val repo = FakeCategoryRepository(nextWriteError = IllegalStateException("nope"))
            val viewModel = start(repo)

            viewModel.onAdd()
            viewModel.onSaveEditor(spending("Gym"))
            advanceUntilIdle()

            assertTrue(repo.docs.isEmpty())
            assertEquals(listOf(saveFailed), errors)
        }
}
