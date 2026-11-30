package com.joaoeoneves.fintrack.ui.settings.categories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.joaoeoneves.fintrack.R
import com.joaoeoneves.fintrack.domain.model.Category
import com.joaoeoneves.fintrack.domain.model.CategoryId
import com.joaoeoneves.fintrack.ui.common.asString
import com.joaoeoneves.fintrack.ui.designsystem.FinTrackSnackbarHost
import com.joaoeoneves.fintrack.ui.designsystem.GhostButton
import com.joaoeoneves.fintrack.ui.designsystem.LargeTitleScaffold
import com.joaoeoneves.fintrack.ui.designsystem.ListSkeleton
import com.joaoeoneves.fintrack.ui.designsystem.PrimaryPillButton
import com.joaoeoneves.fintrack.ui.designsystem.SectionAction
import com.joaoeoneves.fintrack.ui.designsystem.SectionTitle
import com.joaoeoneves.fintrack.ui.designsystem.StateCrossfade
import com.joaoeoneves.fintrack.ui.designsystem.showActionSnackbar
import com.joaoeoneves.fintrack.ui.theme.Dimens
import com.joaoeoneves.fintrack.ui.theme.FinTrackTheme
import com.joaoeoneves.fintrack.ui.theme.LocalReducedMotion
import com.joaoeoneves.fintrack.ui.theme.SectionLabel
import com.joaoeoneves.fintrack.ui.theme.motionAnimateItem

/** Callbacks of a single category row. */
internal data class CategoryRowActions(
    val onEdit: (CategoryId) -> Unit,
    val onMove: (CategoryId, MoveDirection) -> Unit,
    val onToggleArchived: (CategoryId) -> Unit,
    val onDelete: (CategoryId) -> Unit,
    val onMoveItems: (CategoryId) -> Unit,
)

/** A pending scroll to the header of the just-created group [groupId]; [onDone] clears it. */
internal data class GroupScroll(
    val groupId: String,
    val onDone: () -> Unit,
)

/** Callbacks of the "move items to…" dialogs. */
internal data class MoveActions(
    val onPickTarget: (Category) -> Unit,
    val onConfirm: () -> Unit,
    val onDismiss: () -> Unit,
)

/** Bundles [CategoriesContent]'s callbacks to keep its parameter list short. */
internal data class CategoriesActions(
    val rows: CategoryRowActions,
    val onAdd: () -> Unit,
    val onDismissEditor: () -> Unit,
    val onSave: (CategoryDraft) -> Unit,
    val onDismissDelete: () -> Unit,
    val move: MoveActions,
    /** Opens the group editor; a `null` id creates a group. */
    val onOpenGroup: (String?) -> Unit = {},
    /** Set while the list should scroll to a just-created group. */
    val groupScroll: GroupScroll? = null,
)

@Composable
fun CategoriesScreen(
    onBack: () -> Unit,
    onOpenGroup: (String?) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CategoriesViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    LaunchedEffect(Unit) {
        viewModel.errorEvent.collect { snackbarHostState.showSnackbar(it.asString(resources)) }
    }
    LaunchedEffect(Unit) {
        viewModel.deletedEvent.collect { category ->
            snackbarHostState.currentSnackbarData?.dismiss()
            val result =
                snackbarHostState.showActionSnackbar(
                    resources.getString(R.string.category_deleted),
                    resources.getString(R.string.action_undo),
                )
            if (result == SnackbarResult.ActionPerformed) viewModel.onUndoDelete(category)
        }
    }

    var scrollToGroupId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { viewModel.newGroupEvent.collect { scrollToGroupId = it } }

    CategoriesContent(
        state = uiState,
        actions =
            CategoriesActions(
                rows =
                    CategoryRowActions(
                        onEdit = viewModel::onEdit,
                        onMove = viewModel::onMove,
                        onToggleArchived = viewModel::onToggleArchived,
                        onDelete = viewModel::onDeleteRequested,
                        onMoveItems = viewModel::onMoveItemsRequested,
                    ),
                onAdd = viewModel::onAdd,
                onDismissEditor = viewModel::onDismissEditor,
                onSave = viewModel::onSaveEditor,
                onDismissDelete = viewModel::onDismissDelete,
                move =
                    MoveActions(
                        onPickTarget = viewModel::onMoveTargetPicked,
                        onConfirm = viewModel::onConfirmMove,
                        onDismiss = viewModel::onDismissMove,
                    ),
                onOpenGroup = onOpenGroup,
                groupScroll = scrollToGroupId?.let { GroupScroll(it) { scrollToGroupId = null } },
            ),
        onBack = onBack,
        snackbarHostState = snackbarHostState,
        modifier = modifier,
    )
}

/** Stateless categories screen, hostable with plain state (e.g. from an instrumented test). */
@Composable
internal fun CategoriesContent(
    state: CategoriesUiState,
    actions: CategoriesActions,
    onBack: () -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    LargeTitleScaffold(
        title = stringResource(R.string.categories_title),
        onBack = onBack,
        modifier = modifier,
        snackbarHost = { FinTrackSnackbarHost(snackbarHostState) },
        bottomBar = {
            Column(
                modifier =
                    Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.Space12),
                verticalArrangement = Arrangement.spacedBy(Dimens.Space8),
            ) {
                PrimaryPillButton(text = stringResource(R.string.categories_add), onClick = actions.onAdd)
                GhostButton(
                    text = stringResource(R.string.categories_new_group),
                    onClick = { actions.onOpenGroup(null) },
                )
            }
        },
    ) { innerPadding ->
        StateCrossfade(state) { state ->
            when (state) {
                CategoriesUiState.Loading -> ListSkeleton(Modifier.padding(innerPadding))

                is CategoriesUiState.Content -> {
                    CategoryList(
                        state = state,
                        actions = actions.rows,
                        onOpenGroup = actions.onOpenGroup,
                        groupScroll = actions.groupScroll,
                        modifier = Modifier.padding(innerPadding),
                    )
                    state.editor?.let { editor ->
                        CategoryEditorDialog(
                            state = editor,
                            onSave = actions.onSave,
                            onDismiss = actions.onDismissEditor,
                        )
                    }
                    state.deleteDialog?.let { dialog ->
                        CategoryDeleteDialog(
                            state = dialog,
                            onArchive = { actions.rows.onToggleArchived(dialog.category.id) },
                            onDismiss = actions.onDismissDelete,
                        )
                    }
                    state.moveDialog?.let { dialog -> CategoryMoveDialog(dialog, actions.move) }
                }
            }
        }
    }
}

private fun LazyListScope.sectionItems(
    section: CategorySection,
    hasGroups: Boolean,
    actions: CategoryRowActions,
    onOpenGroup: (String?) -> Unit,
) {
    val sectionKey = "${section.kind}-${section.groupId}"
    when (section.kind) {
        SectionKind.GROUP -> {
            item(key = "header-$sectionKey") {
                val groupId = section.groupId
                SectionTitle(
                    title = section.title.orEmpty(),
                    onTitleClick = { onOpenGroup(groupId) },
                    trailing = {
                        SectionAction(
                            text = stringResource(R.string.categories_edit_group),
                            onClick = { onOpenGroup(groupId) },
                        )
                    },
                )
            }
        }

        SectionKind.UNGROUPED -> {
            if (hasGroups) {
                item(key = "header-$sectionKey") { SectionTitle(stringResource(R.string.categories_ungrouped)) }
            }
        }

        SectionKind.INVESTMENTS -> {
            item(key = "header-$sectionKey") { SectionTitle(stringResource(R.string.category_investments)) }
        }
    }
    itemsIndexed(section.categories, key = { _, category -> category.id.value }) { index, category ->
        ActiveCategoryRow(
            category = category,
            canMoveUp = index > 0,
            canMoveDown = index < section.categories.lastIndex,
            actions = actions,
            modifier = motionAnimateItem(),
        )
    }
}

@Composable
private fun CategoryList(
    state: CategoriesUiState.Content,
    actions: CategoryRowActions,
    onOpenGroup: (String?) -> Unit,
    groupScroll: GroupScroll?,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val reducedMotion = LocalReducedMotion.current
    // A new group's header (and the categories moved into it) can sit above the kept scroll anchor.
    LaunchedEffect(groupScroll?.groupId, state.sections) {
        val id = groupScroll?.groupId ?: return@LaunchedEffect
        val index = groupHeaderIndex(state.sections, state.groups.isNotEmpty(), id) ?: return@LaunchedEffect
        if (reducedMotion) listState.scrollToItem(index) else listState.animateScrollToItem(index)
        groupScroll.onDone()
    }
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = Dimens.ScreenPadding),
    ) {
        state.sections.forEach { section ->
            sectionItems(section, state.groups.isNotEmpty(), actions, onOpenGroup)
        }
        if (state.archived.isNotEmpty()) {
            item(key = "archived-header") {
                Text(
                    text = stringResource(R.string.categories_archived_header),
                    style = SectionLabel,
                    color = FinTrackTheme.colors.textSecondary,
                    modifier =
                        Modifier
                            .padding(top = Dimens.Space24, bottom = Dimens.Space8)
                            .semantics { heading() },
                )
            }
            itemsIndexed(state.archived, key = { _, category -> category.id.value }) { _, category ->
                ArchivedCategoryRow(category = category, actions = actions, modifier = motionAnimateItem())
            }
        }
    }
}
