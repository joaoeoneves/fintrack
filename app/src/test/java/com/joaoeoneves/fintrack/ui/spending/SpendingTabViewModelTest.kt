package com.joaoeoneves.fintrack.ui.spending

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import com.joaoeoneves.fintrack.data.CombinedTransactionRepository
import com.joaoeoneves.fintrack.data.FakeCategoryRepository
import com.joaoeoneves.fintrack.data.FakeEnvelopeRepository
import com.joaoeoneves.fintrack.data.FakeMonthSettingsRepository
import com.joaoeoneves.fintrack.data.FakePlannedIncomeRepository
import com.joaoeoneves.fintrack.data.FakeRecurringRepository
import com.joaoeoneves.fintrack.domain.model.BuiltInCategories
import com.joaoeoneves.fintrack.domain.model.Envelope
import com.joaoeoneves.fintrack.domain.model.Expense
import com.joaoeoneves.fintrack.domain.model.Period
import com.joaoeoneves.fintrack.domain.model.RecurringFrequency
import com.joaoeoneves.fintrack.domain.model.RecurringType
import com.joaoeoneves.fintrack.domain.model.encode
import com.joaoeoneves.fintrack.domain.repository.ExpenseRepository
import com.joaoeoneves.fintrack.domain.usecase.ObserveMonthlyHistory
import com.joaoeoneves.fintrack.domain.usecase.ObservePeriodOverview
import com.joaoeoneves.fintrack.domain.usecase.PlanDataSources
import com.joaoeoneves.fintrack.testutil.CountingExpenseRepository
import com.joaoeoneves.fintrack.testutil.CountingIncomeRepository
import com.joaoeoneves.fintrack.testutil.recurringItem
import com.joaoeoneves.fintrack.testutil.testExpense
import com.joaoeoneves.fintrack.testutil.userCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class SpendingTabViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private val clock: Clock = Clock.fixed(Instant.parse("2026-10-20T12:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class Setup(
        val vm: SpendingTabViewModel,
        val expenseRepo: CountingExpenseRepository,
    )

    @Suppress("LongParameterList") // each test overrides only the source it cares about
    private fun setup(
        vararg args: Pair<String, Any?>,
        expenseRepo: ExpenseRepository? = null,
        vmClock: Clock = clock,
        categories: FakeCategoryRepository = FakeCategoryRepository(),
        groups: List<Envelope> = emptyList(),
        recurring: FakeRecurringRepository = FakeRecurringRepository(),
    ): Setup {
        val counting = CountingExpenseRepository(listOf<Expense>(testExpense("e", 100L, clock.instant())))
        val transactions = CombinedTransactionRepository(expenseRepo ?: counting, CountingIncomeRepository(emptyList()))
        val sources =
            PlanDataSources(
                plannedIncome = FakePlannedIncomeRepository(),
                monthSettings = FakeMonthSettingsRepository(),
                categories = categories,
                envelopes = FakeEnvelopeRepository(groups),
                recurring = FakeRecurringRepository(),
            )
        val vm =
            SpendingTabViewModel(
                ObservePeriodOverview(transactionRepository = transactions, sources = sources),
                ObserveMonthlyHistory(transactions, sources),
                categories,
                recurring,
                SavedStateHandle(mapOf(*args)),
                vmClock,
            )
        return Setup(vm, counting)
    }

    private fun TestScope.content(vm: SpendingTabViewModel): SpendingTabUiState.Content {
        backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()
        return vm.uiState.value as SpendingTabUiState.Content
    }

    @Test
    fun history_isGivenToday_soTheLeftoverCountsTheClosedMonthsUpToIt() =
        runTest(testDispatcher) {
            // Today is February 2027: November and December 2026 are closed months with data.
            val later = Clock.fixed(Instant.parse("2027-02-10T12:00:00Z"), ZoneOffset.UTC)
            val november = testExpense("nov", 100L, Instant.parse("2026-11-05T12:00:00Z"))
            val repo = CountingExpenseRepository(listOf<Expense>(november))
            val period = Period.Month(YearMonth.of(2026, 12)).encode()
            val c = content(setup("period" to period, expenseRepo = repo, vmClock = later).vm)

            val leftover = c.history!!.monthly.leftover
            assertEquals(2, leftover.months)
            assertEquals(YearMonth.of(2026, 12), leftover.until)
        }

    @Test
    fun onMonthSelected_fromTheYearScale_opensThatMonth() =
        runTest(testDispatcher) {
            val setup = setup("period" to Period.Year(2026).encode())
            content(setup.vm)

            setup.vm.onMonthSelected(YearMonth.of(2026, 3))
            advanceUntilIdle()

            val state = setup.vm.uiState.value as SpendingTabUiState.Content
            assertEquals(Period.Month(YearMonth.of(2026, 3)), state.period)
        }

    @Test
    fun seededFromRoute_period() =
        runTest(testDispatcher) {
            val period = Period.Month(YearMonth.of(2026, 7))
            val c = content(setup("period" to period.encode()).vm)

            assertEquals(period, c.period)
        }

    @Test
    fun seededFromRoute_yearToken() =
        runTest(testDispatcher) {
            val c = content(setup("period" to "year:2026").vm)

            assertEquals(Period.Year(2026), c.period)
        }

    @Test
    fun defaults_currentMonth() =
        runTest(testDispatcher) {
            assertEquals(Period.CurrentMonth, content(setup().vm).period)
        }

    @Test
    fun window_isTwelveMonthsEndingAtThePeriodsLastMonth() =
        runTest(testDispatcher) {
            val c = content(setup("period" to Period.Month(YearMonth.of(2026, 7)).encode()).vm)
            val months =
                c.history!!
                    .monthly.months
                    .map { it.month }

            assertEquals(12, months.size)
            assertEquals(YearMonth.of(2026, 7), months.last())
        }

    @Test
    fun window_longerPeriodWidensTheWindow() =
        runTest(testDispatcher) {
            val custom = Period.Custom(LocalDate.of(2025, 3, 1), LocalDate.of(2026, 10, 15))
            val c = content(setup("period" to custom.encode()).vm)

            assertEquals(
                20,
                c.history!!
                    .monthly.months.size,
            )
            assertEquals(
                YearMonth.of(2026, 10),
                c.history
                    .monthly.months
                    .last()
                    .month,
            )
        }

    @Test
    fun periodChange_resubscribes_andMovesTheWindow() =
        runTest(testDispatcher) {
            val s = setup()
            content(s.vm)
            val before = s.expenseRepo.listeners.observedRanges.size

            s.vm.periodActions.onPrevious()
            advanceUntilIdle()
            assertTrue(s.expenseRepo.listeners.observedRanges.size > before)
            val last =
                (s.vm.uiState.value as SpendingTabUiState.Content)
                    .history!!
                    .monthly.months
                    .last()
            assertEquals(YearMonth.of(2026, 9), last.month)
        }

    @Test
    fun overviewFailure_isAnError() =
        runTest(testDispatcher) {
            val failing =
                object : ExpenseRepository by CountingExpenseRepository(emptyList<Expense>()) {
                    override fun observeExpenses(
                        startInclusive: Instant,
                        endExclusive: Instant,
                    ): Flow<List<Expense>> = flow { throw IllegalStateException("boom") }
                }
            val vm = setup(expenseRepo = failing).vm
            backgroundScope.launch { vm.uiState.collect {} }
            advanceUntilIdle()

            assertTrue(vm.uiState.value is SpendingTabUiState.Error)
        }

    private fun aboveAverageRepo(octoberCents: Long): CountingExpenseRepository {
        fun shopping(
            id: String,
            month: Int,
            cents: Long,
        ) = testExpense(id, cents, Instant.parse("2026-%02d-10T12:00:00Z".format(month)))
        return CountingExpenseRepository(
            listOf(
                shopping("jul", 7, 1_000L),
                shopping("aug", 8, 1_000L),
                shopping("sep", 9, 1_000L),
                shopping("oct", 10, octoberCents),
                testExpense("food", 5_000L, Instant.parse("2026-10-11T12:00:00Z"), BuiltInCategories.FOOD),
            ),
        )
    }

    @Test
    fun aboveAverage_flagsOnlyCategoriesStrictlyAboveTheirRecentAverage() =
        runTest(testDispatcher) {
            val above = content(setup(expenseRepo = aboveAverageRepo(2_000L)).vm).aboveAverage
            // Food has no earlier months, so it is never flagged however large.
            assertEquals(setOf(BuiltInCategories.SHOPPING.id), above)

            val equal = content(setup(expenseRepo = aboveAverageRepo(1_000L)).vm).aboveAverage
            assertTrue(equal.isEmpty())
        }

    @Test
    fun aboveAverage_isEmptyForYearPeriods() =
        runTest(testDispatcher) {
            val c = content(setup("period" to Period.Year(2026).encode(), expenseRepo = aboveAverageRepo(9_000L)).vm)

            assertTrue(c.aboveAverage.isEmpty())
        }

    // ---- set-up summary ----

    @Test
    fun setup_categoryCountExcludesArchivedAndUnknown() =
        runTest(testDispatcher) {
            val allActive = content(setup().vm).setup.categoryCount
            val repo = FakeCategoryRepository(listOf(userCategory("c1"), userCategory("c2", archived = true)))

            val c = content(setup(categories = repo).vm)

            assertEquals(allActive + 1, c.setup.categoryCount)
        }

    @Test
    fun setup_groupCountIsTheNumberOfGroups() =
        runTest(testDispatcher) {
            assertEquals(0, content(setup().vm).setup.groupCount)

            val groups = listOf(Envelope("g1", "Home", 0), Envelope("g2", "Fun", 1))
            assertEquals(2, content(setup(groups = groups).vm).setup.groupCount)
        }

    @Test
    fun setup_recurring_monthlyAndYearlyItemsAreSummedAsMonthlyEquivalent() =
        runTest(testDispatcher) {
            val items =
                listOf(
                    recurringItem("m", amountCents = 12_000L),
                    recurringItem("y", amountCents = 12_000L, frequency = RecurringFrequency.YEARLY),
                )

            val c = content(setup(recurring = FakeRecurringRepository(items)).vm)

            // 120 per month plus 120 per year spread over twelve months.
            assertEquals(2, c.setup.recurringActiveCount)
            assertEquals(13_000L, c.setup.recurringMonthlyCents)
        }

    @Test
    fun setup_recurring_pausedEndedAndIncomeItemsAreNotCounted() =
        runTest(testDispatcher) {
            val items =
                listOf(
                    recurringItem("live", amountCents = 1_000L),
                    recurringItem("paused", amountCents = 5_000L, active = false),
                    recurringItem("ended", amountCents = 7_000L, endDate = LocalDate.of(2026, 9, 30)),
                    recurringItem("income", type = RecurringType.INCOME, amountCents = 9_000L),
                )

            val c = content(setup(recurring = FakeRecurringRepository(items)).vm)

            assertEquals(1, c.setup.recurringActiveCount)
            assertEquals(1_000L, c.setup.recurringMonthlyCents)
        }

    @Test
    fun setup_recurring_noItemsIsZero() =
        runTest(testDispatcher) {
            val c = content(setup().vm)

            assertEquals(0, c.setup.recurringActiveCount)
            assertEquals(0L, c.setup.recurringMonthlyCents)
        }

    @Test
    fun setup_recurring_failingFlowFallsBackToZeroAndStillShowsContent() =
        runTest(testDispatcher) {
            val failing = FakeRecurringRepository(nextObserveError = IllegalStateException("boom"))

            val c = content(setup(recurring = failing).vm)

            assertEquals(0, c.setup.recurringActiveCount)
            assertEquals(0L, c.setup.recurringMonthlyCents)
        }
}
