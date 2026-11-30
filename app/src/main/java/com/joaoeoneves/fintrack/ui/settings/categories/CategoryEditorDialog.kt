package com.joaoeoneves.fintrack.ui.settings.categories

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.joaoeoneves.fintrack.R
import com.joaoeoneves.fintrack.domain.model.BuiltInCategories
import com.joaoeoneves.fintrack.domain.model.CategoryKind
import com.joaoeoneves.fintrack.domain.model.Envelope
import com.joaoeoneves.fintrack.domain.model.MAX_CATEGORY_NAME_LENGTH
import com.joaoeoneves.fintrack.domain.model.codePointLength
import com.joaoeoneves.fintrack.domain.model.limitInput
import com.joaoeoneves.fintrack.ui.common.FieldSupportingText
import com.joaoeoneves.fintrack.ui.common.asString
import com.joaoeoneves.fintrack.ui.common.categoryColorFor
import com.joaoeoneves.fintrack.ui.common.categoryColorKeys
import com.joaoeoneves.fintrack.ui.common.categoryIconFor
import com.joaoeoneves.fintrack.ui.common.categoryIconKeys
import com.joaoeoneves.fintrack.ui.common.displayName
import com.joaoeoneves.fintrack.ui.designsystem.FinTrackBottomSheet
import com.joaoeoneves.fintrack.ui.designsystem.MinimalTextField
import com.joaoeoneves.fintrack.ui.designsystem.PrimaryPillButton
import com.joaoeoneves.fintrack.ui.designsystem.SegmentedTextTabs
import com.joaoeoneves.fintrack.ui.designsystem.SettingsChoiceRow
import com.joaoeoneves.fintrack.ui.designsystem.SettingsRow
import com.joaoeoneves.fintrack.ui.designsystem.SettingsSwitchRow
import com.joaoeoneves.fintrack.ui.theme.Dimens
import com.joaoeoneves.fintrack.ui.theme.FinTrackTheme
import com.joaoeoneves.fintrack.ui.theme.LocalDarkTheme

private val OptionSize = 44.dp
private val SwatchSize = 36.dp

// Each option is tapped in a 48dp box (the minimum touch target) around its smaller visible circle.
private val OptionTouchSize = 48.dp
private val OptionSpacing = 4.dp
private val SectionSpacing = 16.dp
private val SelectedBorderWidth = 2.dp

@Composable
internal fun CategoryEditorDialog(
    state: CategoryEditorState,
    onSave: (CategoryDraft) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember(state.editingId, state.initial) { mutableStateOf(state.initial) }
    var submittedName by remember(state.editingId) { mutableStateOf<String?>(null) }

    FinTrackBottomSheet(onDismissRequest = onDismiss) {
        val title = if (state.editingId == null) R.string.category_new_title else R.string.category_edit_title
        Text(
            text = stringResource(title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = Dimens.Space12),
        )
        Column(
            modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(SectionSpacing),
        ) {
            NameField(
                draft = draft,
                placeholder = state.takeIf { it.isBuiltIn }?.let { builtInDisplayName(state) },
                error = state.nameError?.takeIf { draft.name == submittedName }?.asString(),
                onNameChange = { draft = draft.copy(name = limitInput(draft.name, it, MAX_CATEGORY_NAME_LENGTH)) },
            )
            IconPicker(draft.iconKey, onSelected = { draft = draft.copy(iconKey = it) })
            ColorPicker(draft.colorKey, onSelected = { draft = draft.copy(colorKey = it) })
            KindPicker(draft.kind, onSelected = { draft = draft.copy(kind = it) })
            if (draft.kind == CategoryKind.SPENDING && state.groups.isNotEmpty()) {
                GroupPicker(state.groups, draft.groupId, onSelected = { draft = draft.copy(groupId = it) })
            }
            if (state.mealCardAvailable && draft.kind == CategoryKind.SPENDING) {
                SettingsSwitchRow(
                    title = stringResource(R.string.category_field_meal_card),
                    checked = draft.mealCardByDefault,
                    onCheckedChange = { draft = draft.copy(mealCardByDefault = it) },
                )
            }
        }
        PrimaryPillButton(
            text = stringResource(R.string.action_save),
            onClick = {
                submittedName = draft.name
                onSave(draft)
            },
            modifier = Modifier.padding(top = Dimens.Space16),
        )
    }
}

/** The localized default name of the built-in being edited, shown as the name field's placeholder. */
@Composable
private fun builtInDisplayName(state: CategoryEditorState): String? =
    state.editingId?.let { id ->
        BuiltInCategories.byId(id)?.displayName
    }

@Composable
private fun NameField(
    draft: CategoryDraft,
    placeholder: String?,
    error: String?,
    onNameChange: (String) -> Unit,
) {
    MinimalTextField(
        value = draft.name,
        onValueChange = onNameChange,
        label = stringResource(R.string.category_field_name),
        placeholder = placeholder?.let { { Text(it) } },
        isError = error != null,
        supportingText = {
            FieldSupportingText(error = error, length = draft.name.codePointLength(), max = MAX_CATEGORY_NAME_LENGTH)
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun PickerSection(
    label: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(OptionSpacing)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = FinTrackTheme.colors.textSecondary)
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IconPicker(
    selectedKey: String,
    onSelected: (String) -> Unit,
) {
    PickerSection(stringResource(R.string.category_field_icon)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(OptionSpacing),
            verticalArrangement = Arrangement.spacedBy(OptionSpacing),
        ) {
            categoryIconKeys.forEachIndexed { index, key ->
                val selected = key == selectedKey
                val description = stringResource(R.string.cd_category_icon_option, index + 1)
                OptionTarget(selected, description, onClick = { onSelected(key) }) {
                    Box(
                        modifier =
                            Modifier
                                .size(OptionSize)
                                .clip(CircleShape)
                                .border(selectionBorder(selected), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            categoryIconFor(key),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorPicker(
    selectedKey: String,
    onSelected: (String) -> Unit,
) {
    val isDark = LocalDarkTheme.current
    PickerSection(stringResource(R.string.category_field_color)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(OptionSpacing),
            verticalArrangement = Arrangement.spacedBy(OptionSpacing),
        ) {
            categoryColorKeys.forEachIndexed { index, key ->
                val selected = key == selectedKey
                val description = stringResource(R.string.cd_category_color_option, index + 1)
                OptionTarget(selected, description, onClick = { onSelected(key) }) {
                    Box(
                        modifier =
                            Modifier
                                .size(SwatchSize)
                                .clip(CircleShape)
                                .background(categoryColorFor(key, isDark)),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White)
                    }
                }
            }
        }
    }
}

/** A picker option: a 48dp radio-button touch target named [description], centring its smaller [content]. */
@Composable
private fun OptionTarget(
    selected: Boolean,
    description: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .size(OptionTouchSize)
                .clip(CircleShape)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun selectionBorder(selected: Boolean): BorderStroke =
    BorderStroke(
        SelectedBorderWidth,
        if (selected) MaterialTheme.colorScheme.onSurface else FinTrackTheme.colors.hairline,
    )

@Composable
private fun KindPicker(
    selected: CategoryKind,
    onSelected: (CategoryKind) -> Unit,
) {
    PickerSection(stringResource(R.string.category_field_kind)) {
        SegmentedTextTabs(
            options = CategoryKind.entries,
            selected = selected,
            label = { it.label },
            onSelect = onSelected,
        )
    }
}

/** The "Group" row of a spending category: its value is the group's name, tapping opens a sheet to choose one. */
@Composable
private fun GroupPicker(
    groups: List<Envelope>,
    selectedId: String?,
    onSelected: (String?) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val none = stringResource(R.string.categories_ungrouped)
    SettingsRow(
        title = stringResource(R.string.category_field_group),
        value = groups.firstOrNull { it.id == selectedId }?.name ?: none,
        onClick = { open = true },
        showChevron = true,
    )
    if (open) {
        FinTrackBottomSheet(onDismissRequest = { open = false }) {
            Text(
                text = stringResource(R.string.category_field_group),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(bottom = Dimens.Space12),
            )
            Column(modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                val pick = { id: String? ->
                    onSelected(id)
                    open = false
                }
                SettingsChoiceRow(title = none, selected = selectedId == null, onClick = { pick(null) })
                groups.forEach { group ->
                    SettingsChoiceRow(
                        title = group.name,
                        selected = group.id == selectedId,
                        onClick = { pick(group.id) },
                    )
                }
            }
        }
    }
}
