package com.joaoeoneves.fintrack.domain.usecase

import com.joaoeoneves.fintrack.data.FakeCategoryRepository
import com.joaoeoneves.fintrack.data.FakeRecurringRepository
import com.joaoeoneves.fintrack.domain.model.Expense
import com.joaoeoneves.fintrack.domain.model.Income
import com.joaoeoneves.fintrack.domain.model.RecurringType
import com.joaoeoneves.fintrack.testutil.day
import com.joaoeoneves.fintrack.testutil.recurringItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

/** [HandleRecurringOccurrence]: confirm creates + advances, re-reads, no-ops, refusals. */
class HandleRecurringOccurrenceTest {
    private val zone = ZoneId.of("UTC")
    private val today = day(2026, 3, 20)
    private val march15 = day(2026, 3, 15)
    private val item = recurringItem(id = "r1", handledThrough = day(2026, 2, 15))
    private val repo = FakeRecurringRepository(listOf(item))
    private val useCase = HandleRecurringOccurrence(repo, FakeCategoryRepository())

    private fun cursor() = repo.items.single().handledThrough

    @Test
    fun confirm_createsTheTransaction_andAdvancesTheCursor() =
        runBlocking {
            assertTrue(useCase.confirm("r1", march15, today, zone).isSuccess)

            val expense = repo.confirmedTransactions.single() as Expense
            assertEquals("rec_r1_20260315", expense.id)
            assertEquals(50_000L, expense.amountCents)
            assertEquals(march15, cursor())
        }

    @Test
    fun confirm_income_createsAnIncome() =
        runBlocking {
            val salary = recurringItem(id = "s", type = RecurringType.INCOME, name = "Salary")
            val incomeRepo = FakeRecurringRepository(listOf(salary))

            HandleRecurringOccurrence(incomeRepo, FakeCategoryRepository()).confirm("s", day(2026, 1, 15), today, zone)

            assertEquals("Salary", (incomeRepo.confirmedTransactions.single() as Income).source)
        }

    @Test
    fun confirm_forReview_flagsTheExpense_andTheDefaultDoesNot() =
        runBlocking {
            useCase.confirm("r1", march15, today, zone)
            val plain = repo.confirmedTransactions.single() as Expense
            assertEquals(false, plain.needsReview)

            val other = FakeRecurringRepository(listOf(item))
            HandleRecurringOccurrence(other, FakeCategoryRepository())
                .confirm("r1", march15, today, zone, forReview = true)

            assertEquals(true, (other.confirmedTransactions.single() as Expense).needsReview)
        }

    @Test
    fun confirm_forReview_flagsTheIncome_keepingAnAmountOverride() =
        runBlocking {
            val salary = recurringItem(id = "s", type = RecurringType.INCOME, name = "Salary")
            val incomeRepo = FakeRecurringRepository(listOf(salary))

            HandleRecurringOccurrence(incomeRepo, FakeCategoryRepository())
                .confirm("s", day(2026, 1, 15), today, zone, amountOverrideCents = 7_000L, forReview = true)

            val income = incomeRepo.confirmedTransactions.single() as Income
            assertEquals(true, income.needsReview)
            assertEquals(7_000L, income.amountCents)
        }

    @Test
    fun confirm_today_isAllowed() =
        runBlocking {
            assertTrue(useCase.confirm("r1", march15, march15, zone).isSuccess)
        }

    @Test
    fun confirm_twice_isANoOpSuccess() =
        runBlocking {
            useCase.confirm("r1", march15, today, zone)

            assertTrue(useCase.confirm("r1", march15, today, zone).isSuccess)

            assertEquals(1, repo.confirmedTransactions.size)
        }

    @Test
    fun confirm_alreadyHandled_isNoOpEvenForAFutureOccurrence() =
        runBlocking {
            repo.setItems(listOf(item.copy(handledThrough = day(2026, 6, 15))))

            assertTrue(useCase.confirm("r1", day(2026, 6, 15), today, zone).isSuccess)

            assertTrue(repo.confirmedTransactions.isEmpty())
        }

    @Test
    fun confirm_futureOccurrence_isRefused() =
        runBlocking {
            val result = useCase.confirm("r1", day(2026, 3, 21), today, zone)

            assertTrue(result.exceptionOrNull() is IllegalArgumentException)
            assertTrue(repo.confirmedTransactions.isEmpty())
            assertEquals(day(2026, 2, 15), cursor())
        }

    @Test
    fun payEarly_nextOccurrence_isRecordedToday_underItsOwnId_andAdvancesTheCursor() =
        runBlocking {
            repo.setItems(listOf(item.copy(handledThrough = march15)))

            assertTrue(useCase.payEarly("r1", day(2026, 4, 15), today, zone).isSuccess)

            val expense = repo.confirmedTransactions.single() as Expense
            assertEquals("rec_r1_20260415", expense.id)
            assertEquals(today, expense.date.atZone(zone).toLocalDate())
            assertEquals(false, expense.needsReview)
            assertEquals(day(2026, 4, 15), cursor())
        }

    @Test
    fun payEarly_twice_isANoOpSuccess() =
        runBlocking {
            repo.setItems(listOf(item.copy(handledThrough = march15)))
            useCase.payEarly("r1", day(2026, 4, 15), today, zone)

            assertTrue(useCase.payEarly("r1", day(2026, 4, 15), today, zone).isSuccess)

            assertEquals(1, repo.confirmedTransactions.size)
        }

    @Test
    fun payEarly_beyondTheNextOccurrence_isRefused() =
        runBlocking {
            repo.setItems(listOf(item.copy(handledThrough = march15)))

            val result = useCase.payEarly("r1", day(2026, 5, 15), today, zone)

            assertTrue(result.exceptionOrNull() is IllegalArgumentException)
            assertTrue(repo.confirmedTransactions.isEmpty())
        }

    @Test
    fun payEarly_pausedItem_isRefused() =
        runBlocking {
            repo.setItems(listOf(item.copy(handledThrough = march15, active = false)))

            assertTrue(useCase.payEarly("r1", day(2026, 4, 15), today, zone).isFailure)
            assertTrue(repo.confirmedTransactions.isEmpty())
        }

    @Test
    fun payEarly_dueOccurrence_isAPlainConfirm() =
        runBlocking {
            assertTrue(useCase.payEarly("r1", march15, today, zone).isSuccess)

            assertEquals(march15, (repo.confirmedTransactions.single() as Expense).date.atZone(zone).toLocalDate())
        }

    @Test
    fun confirm_missingItem_failsWithNoSuchElement() =
        runBlocking {
            assertTrue(useCase.confirm("nope", march15, today, zone).exceptionOrNull() is NoSuchElementException)
        }

    @Test
    fun repositoryFailures_surfaceAsFailure_andCancellationIsRethrown() =
        runBlocking {
            val boom = IllegalStateException("offline")
            repo.nextConfirmError = boom
            assertSame(boom, useCase.confirm("r1", march15, today, zone).exceptionOrNull())
            assertEquals(day(2026, 2, 15), cursor())

            repo.nextConfirmError = CancellationException("cancelled")
            assertThrows(CancellationException::class.java) {
                runBlocking { useCase.confirm("r1", march15, today, zone) }
            }
            Unit
        }
}
