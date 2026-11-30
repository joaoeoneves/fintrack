package com.joaoeoneves.fintrack.ui.activity.analytics

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.joaoeoneves.fintrack.R
import com.joaoeoneves.fintrack.domain.model.SpendingSplit
import com.joaoeoneves.fintrack.ui.common.currentLocale
import com.joaoeoneves.fintrack.ui.common.formatAmountCents
import com.joaoeoneves.fintrack.ui.common.formatPercent
import com.joaoeoneves.fintrack.ui.dashboard.percentageOf
import com.joaoeoneves.fintrack.ui.designsystem.SectionTitle
import com.joaoeoneves.fintrack.ui.designsystem.ThinProgressBar
import com.joaoeoneves.fintrack.ui.theme.Amount
import com.joaoeoneves.fintrack.ui.theme.Dimens
import com.joaoeoneves.fintrack.ui.theme.FinTrackTheme

private val MarkerSize = 8.dp
private val PercentColumnWidth = 48.dp

/** Fixed vs variable spending: a two-segment bar (fixed in the text colour, variable muted) and amounts. */
@Composable
fun SpendingSplitCard(
    split: SpendingSplit,
    modifier: Modifier = Modifier,
) {
    val total = split.spendingCents
    val description =
        stringResource(
            R.string.cd_insights_split,
            formatAmountCents(split.fixedCents, typographic = false),
            formatAmountCents(split.variableCents, typographic = false),
        )
    Column(modifier = modifier.fillMaxWidth()) {
        SectionTitle(title = stringResource(R.string.insights_split_title))
        EnvelopeSpendBar(
            segments =
                listOf(
                    BarSegmentData(split.fixedCents, MaterialTheme.colorScheme.onSurface),
                    BarSegmentData(split.variableCents, FinTrackTheme.colors.textSecondary),
                ),
            description = description,
            modifier = Modifier.padding(top = Dimens.Space8),
        )
        AmountRow(
            label = stringResource(R.string.insights_split_fixed),
            cents = split.fixedCents,
            total = total,
            marker = MaterialTheme.colorScheme.onSurface,
        )
        AmountRow(
            label = stringResource(R.string.insights_split_variable),
            cents = split.variableCents,
            total = total,
            marker = FinTrackTheme.colors.textSecondary,
        )
    }
}

/** The group view of the breakdown: each group's share of the period's spending, "No group" for the rest. */
@Composable
fun GroupBreakdown(
    groups: List<GroupTotal>,
    modifier: Modifier = Modifier,
) {
    val total = groups.sumOf { it.totalCents }
    Column(modifier = modifier.fillMaxWidth()) {
        groups.forEach { group ->
            key(group.id) {
                AmountRow(label = group.name, cents = group.totalCents, total = total)
                ThinProgressBar(progress = if (total > 0L) group.totalCents.toFloat() / total.toFloat() else 0f)
            }
        }
    }
}

@Composable
private fun AmountRow(
    label: String,
    cents: Long,
    total: Long,
    modifier: Modifier = Modifier,
    marker: Color? = null,
) {
    val percent = percentageOf(cents, total)
    val spoken =
        stringResource(
            R.string.cd_pie_chart_category_item,
            label,
            percent,
            formatAmountCents(cents, typographic = false),
        )
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(vertical = Dimens.Space12)
                .clearAndSetSemantics { contentDescription = spoken },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (marker != null) {
            Box(Modifier.size(MarkerSize).background(marker, CircleShape))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = if (marker != null) Dimens.Space12 else 0.dp),
        )
        Text(
            text = formatPercent(percent, currentLocale()),
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = FinTrackTheme.colors.textSecondary,
            textAlign = TextAlign.End,
            maxLines = 1,
            // A minimum, not a fixed width: with a large font "50 %" would lose its percent sign.
            modifier = Modifier.widthIn(min = PercentColumnWidth),
        )
        Text(
            text = formatAmountCents(cents),
            style = Amount,
            maxLines = 1,
            textAlign = TextAlign.End,
            modifier = Modifier.padding(start = Dimens.Space8),
        )
    }
}
