package com.joaoeoneves.fintrack.ui.spending

import com.joaoeoneves.fintrack.domain.model.CategoryId
import com.joaoeoneves.fintrack.domain.model.Period
import com.joaoeoneves.fintrack.ui.activity.analytics.ActivityAnalytics
import com.joaoeoneves.fintrack.ui.activity.analytics.ActivityHistory
import com.joaoeoneves.fintrack.ui.common.UiText

sealed interface SpendingTabUiState {
    data object Loading : SpendingTabUiState

    /**
     * [analytics] covers the whole period; [history] is the 13-month window ending at the period's last month (`null`
     * until it has loaded).
     */
    data class Content(
        val period: Period,
        val canGoToNextMonth: Boolean,
        val analytics: ActivityAnalytics,
        val setup: SpendingSetupSummary,
        val history: ActivityHistory?,
        /** Categories spending clearly more than their recent monthly average; month periods only. */
        val aboveAverage: Set<CategoryId> = emptySet(),
    ) : SpendingTabUiState

    data class Error(
        val message: UiText,
    ) : SpendingTabUiState
}

/** What the Spending tab's two set-up rows summarise. */
data class SpendingSetupSummary(
    val categoryCount: Int,
    val groupCount: Int,
    val recurringActiveCount: Int,
    val recurringMonthlyCents: Long,
)
