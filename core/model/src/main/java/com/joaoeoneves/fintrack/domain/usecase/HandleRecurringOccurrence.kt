package com.joaoeoneves.fintrack.domain.usecase

import com.joaoeoneves.fintrack.domain.model.Expense
import com.joaoeoneves.fintrack.domain.model.Income
import com.joaoeoneves.fintrack.domain.model.RecurringItem
import com.joaoeoneves.fintrack.domain.model.firstPendingOccurrence
import com.joaoeoneves.fintrack.domain.model.transactionFor
import com.joaoeoneves.fintrack.domain.repository.CategoryRepository
import com.joaoeoneves.fintrack.domain.repository.RecurringRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject

/**
 * Confirms one occurrence of a recurring item. It re-reads the latest item and is a
 * no-op success when the occurrence was already handled (a double tap or a second device).
 */
class HandleRecurringOccurrence
    @Inject
    constructor(
        private val recurringRepository: RecurringRepository,
        private val categoryRepository: CategoryRepository,
    ) {
        /**
         * Creates the expense/income for [occurrence] (with [amountOverrideCents] instead of the item's amount,
         * when set) and advances the item's cursor in one atomic
         * write. With [forReview] the transaction is flagged for the review inbox. Refused when [occurrence] is
         * after [today]; fails when the item no longer exists.
         */
        @Suppress("LongParameterList") // Optional override and review flag; callers pass them by name.
        suspend fun confirm(
            itemId: String,
            occurrence: LocalDate,
            today: LocalDate,
            zone: ZoneId,
            amountOverrideCents: Long? = null,
            forReview: Boolean = false,
        ): Result<Unit> =
            runNonCancelling {
                val item = latest(itemId)
                if (isHandled(item, occurrence)) return@runNonCancelling
                require(occurrence <= today) { "Occurrence $occurrence is in the future" }
                val catalog = categoryRepository.observeCategories().first()
                val transaction = item.transactionFor(occurrence, zone, catalog)
                val amounted =
                    when {
                        amountOverrideCents == null -> transaction
                        transaction is Expense -> transaction.copy(amountCents = amountOverrideCents)
                        transaction is Income -> transaction.copy(amountCents = amountOverrideCents)
                        else -> transaction
                    }
                val posted =
                    when {
                        !forReview -> amounted
                        amounted is Expense -> amounted.copy(needsReview = true)
                        amounted is Income -> amounted.copy(needsReview = true)
                        else -> amounted
                    }
                recurringRepository.confirmOccurrence(itemId, occurrence, posted).getOrThrow()
            }

        /**
         * Marks [occurrence], the item's next pending one, as paid now: the user paid a bill before its due day.
         * A due [occurrence] is confirmed as usual; a future one is recorded under the occurrence's id but dated
         * [today] (when the money actually left), and the cursor moves past it so automation never posts it
         * again. A no-op success when already handled; refused for any occurrence but the next pending one and for
         * a paused item.
         */
        suspend fun payEarly(
            itemId: String,
            occurrence: LocalDate,
            today: LocalDate,
            zone: ZoneId,
        ): Result<Unit> {
            if (occurrence <= today) return confirm(itemId, occurrence, today, zone)
            return runNonCancelling {
                val item = latest(itemId)
                if (isHandled(item, occurrence)) return@runNonCancelling
                require(item.active) { "Recurring item $itemId is paused" }
                require(item.firstPendingOccurrence() == occurrence) { "$occurrence is not the next occurrence" }
                val catalog = categoryRepository.observeCategories().first()
                val paidAt = today.atTime(LocalTime.NOON).atZone(zone).toInstant()
                val posted =
                    when (val transaction = item.transactionFor(occurrence, zone, catalog)) {
                        is Expense -> transaction.copy(date = paidAt)
                        is Income -> transaction.copy(date = paidAt)
                    }
                recurringRepository.confirmOccurrence(itemId, occurrence, posted).getOrThrow()
            }
        }

        private suspend fun latest(itemId: String): RecurringItem =
            recurringRepository.observeRecurring().first().firstOrNull { it.id == itemId }
                ?: throw NoSuchElementException("Recurring item $itemId not found")

        private fun isHandled(
            item: RecurringItem,
            occurrence: LocalDate,
        ): Boolean = item.handledThrough?.let { it >= occurrence } == true
    }

/** Like [runCatching] but rethrows coroutine cancellation instead of capturing it. */
private inline fun runNonCancelling(block: () -> Unit): Result<Unit> =
    runCatching(block).onFailure { if (it is CancellationException) throw it }
