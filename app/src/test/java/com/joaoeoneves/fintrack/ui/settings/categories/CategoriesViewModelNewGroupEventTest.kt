package com.joaoeoneves.fintrack.ui.settings.categories

import com.joaoeoneves.fintrack.data.FakeCategoryRepository
import com.joaoeoneves.fintrack.domain.model.Envelope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** [CategoriesViewModel.newGroupEvent]: fires once for a group that appears after the first emission. */
@OptIn(ExperimentalCoroutinesApi::class)
class CategoriesViewModelNewGroupEventTest : CategoriesViewModelTestBase() {
    private val food = Envelope("g-food", "Food", 0)
    private val home = Envelope("g-home", "Home", 1)

    private fun kotlinx.coroutines.test.TestScope.collectEvents(viewModel: CategoriesViewModel): List<String> {
        val events = mutableListOf<String>()
        val unconfined = UnconfinedTestDispatcher(testScheduler)
        backgroundScope.launch(unconfined) { viewModel.newGroupEvent.collect { events += it } }
        return events
    }

    @Test
    fun firstEmission_sendsNoEvent() =
        runTest(testDispatcher) {
            val viewModel = start(FakeCategoryRepository(), envelopes = MutableStateFlow(listOf(food)))
            val events = collectEvents(viewModel)
            advanceUntilIdle()

            assertTrue(events.isEmpty())
        }

    @Test
    fun anExtraGroup_sendsItsId() =
        runTest(testDispatcher) {
            val groups = MutableStateFlow(listOf(food))
            val viewModel = start(FakeCategoryRepository(), envelopes = groups)
            val events = collectEvents(viewModel)

            groups.value = listOf(food, home)
            advanceUntilIdle()

            assertEquals(listOf("g-home"), events)
        }

    @Test
    fun renameAndDeletion_sendNoEvent() =
        runTest(testDispatcher) {
            val groups = MutableStateFlow(listOf(food, home))
            val viewModel = start(FakeCategoryRepository(), envelopes = groups)
            val events = collectEvents(viewModel)

            groups.value = listOf(food.copy(name = "Meals"), home)
            advanceUntilIdle()
            groups.value = listOf(food.copy(name = "Meals"))
            advanceUntilIdle()

            assertTrue(events.isEmpty())
        }
}
