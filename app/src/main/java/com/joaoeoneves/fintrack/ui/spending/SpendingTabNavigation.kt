package com.joaoeoneves.fintrack.ui.spending

import com.joaoeoneves.fintrack.domain.model.Period

/** What the Spending tab can open. */
class SpendingTabNavigation(
    val onOpenCategory: (String, Period) -> Unit,
    val onOpenCategories: () -> Unit,
    val onOpenRecurring: () -> Unit,
)
