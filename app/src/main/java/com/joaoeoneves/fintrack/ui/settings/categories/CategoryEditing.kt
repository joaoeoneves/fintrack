package com.joaoeoneves.fintrack.ui.settings.categories

import com.joaoeoneves.fintrack.R
import com.joaoeoneves.fintrack.domain.model.Category
import com.joaoeoneves.fintrack.domain.model.CategoryId
import com.joaoeoneves.fintrack.domain.model.CategoryKind
import com.joaoeoneves.fintrack.domain.model.Envelope
import com.joaoeoneves.fintrack.domain.model.MAX_CATEGORY_NAME_LENGTH
import com.joaoeoneves.fintrack.domain.model.active
import com.joaoeoneves.fintrack.domain.model.builtInEnglishNames
import com.joaoeoneves.fintrack.domain.model.canonicalNameOf
import com.joaoeoneves.fintrack.domain.model.codePointLength
import com.joaoeoneves.fintrack.domain.model.effectiveName
import com.joaoeoneves.fintrack.ui.common.UiText
import com.joaoeoneves.fintrack.ui.common.categoryColorKeys

private const val DEFAULT_ICON_KEY = "label"

/**
 * Validates a category [name] typed in the editor. [editing] is the category being edited (`null`
 * when creating); [all] is the whole catalog, archived included. Blank is only allowed for a
 * built-in (it reverts to the localized default name). The built-ins' ids, English canonical names
 * and every localized default name in [localizedBuiltInNames] are reserved (except the edited
 * built-in's own), so switching the app language can't create a collision.
 */
fun validateCategoryName(
    name: String,
    editing: Category?,
    all: List<Category>,
    localizedBuiltInNames: Map<CategoryId, Set<String>> = emptyMap(),
): UiText? {
    val trimmed = name.trim()
    return when {
        trimmed.isEmpty() -> {
            if (editing?.builtIn == true) null else UiText.StringResource(R.string.error_category_name_required)
        }

        trimmed.codePointLength() > MAX_CATEGORY_NAME_LENGTH -> {
            UiText.StringResource(R.string.error_category_name_too_long)
        }

        isDuplicateName(trimmed, editing, all, localizedBuiltInNames) -> {
            UiText.StringResource(R.string.error_category_name_duplicate)
        }

        else -> null
    }
}

private fun isDuplicateName(
    trimmed: String,
    editing: Category?,
    all: List<Category>,
    localizedBuiltInNames: Map<CategoryId, Set<String>>,
): Boolean {
    val taken =
        all.filter { it.id != editing?.id }.map { it.effectiveName() } +
            builtInEnglishNames.filterKeys { it != editing?.id }.flatMap { (id, name) -> listOf(id.value, name) } +
            localizedBuiltInNames.filterKeys { it != editing?.id }.values.flatten()
    return taken.any { it.equals(trimmed, ignoreCase = true) }
}

/**
 * The `customName` to store for [name]: trimmed, or `null` when blank or (for a built-in) equal to
 * its own English default name or any of its own localized names, so it keeps following the app
 * language.
 */
fun resolveCustomName(
    name: String,
    editing: Category?,
    localizedBuiltInNames: Map<CategoryId, Set<String>> = emptyMap(),
): String? {
    val trimmed = name.trim()
    val isOwnDefault =
        editing?.builtIn == true &&
            (
                trimmed.equals(canonicalNameOf(editing.id), ignoreCase = true) ||
                    localizedBuiltInNames[editing.id].orEmpty().any { it.equals(trimmed, ignoreCase = true) }
            )
    return trimmed.takeUnless { it.isEmpty() || isOwnDefault }
}

/**
 * The new order of the active categories' ids after moving [id] one step in [direction]; unchanged
 * at the ends or for an unknown/archived id.
 */
fun List<Category>.moved(
    id: CategoryId,
    direction: MoveDirection,
): List<CategoryId> {
    val ids = active().map { it.id }
    val index = ids.indexOf(id)
    val target = if (direction == MoveDirection.UP) index - 1 else index + 1
    return if (index >= 0 && target in ids.indices) {
        ids.toMutableList().apply {
            this[index] = ids[target]
            this[target] = id
        }
    } else {
        ids
    }
}

private const val SECTION_ALL = "all"
private const val SECTION_UNGROUPED = "ungrouped"
private const val SECTION_INVESTMENTS = "investments"

/**
 * The section a category belongs to: one per group, then "ungrouped" (spending without a group or with a dangling
 * one) and "investments"; with no [groups] there is a single section, so the list stays flat.
 */
fun sectionKeyOf(
    category: Category,
    groups: List<Envelope>,
): String =
    when {
        groups.isEmpty() -> SECTION_ALL
        category.kind == CategoryKind.SAVING -> SECTION_INVESTMENTS
        groups.any { it.id == category.groupId } -> category.groupId.orEmpty()
        else -> SECTION_UNGROUPED
    }

/**
 * Splits the [active] categories into the screen's sections: one per group in group order (empty ones included), then
 * the ungrouped spending categories, then the investments. Without [groups] it is one untitled section holding
 * everything. Empty ungrouped/investments sections are left out.
 */
fun sectionsOf(
    active: List<Category>,
    groups: List<Envelope>,
): List<CategorySection> =
    if (groups.isEmpty()) {
        listOf(CategorySection(SectionKind.UNGROUPED, null, null, active))
    } else {
        val ordered = groups.sortedWith(compareBy({ it.order }, { it.id }))
        val byKey = active.groupBy { sectionKeyOf(it, groups) }
        ordered.map { group ->
            CategorySection(SectionKind.GROUP, group.id, group.name, byKey[group.id].orEmpty())
        } +
            listOfNotNull(
                byKey[SECTION_UNGROUPED]?.let { CategorySection(SectionKind.UNGROUPED, null, null, it) },
                byKey[SECTION_INVESTMENTS]?.let { CategorySection(SectionKind.INVESTMENTS, null, null, it) },
            )
    }

/**
 * Like [moved], but only swaps [id] with the previous/next active category of its own section ([sectionOf] names a
 * category's section); returns the full active id list, unchanged at a section's ends.
 */
fun List<Category>.movedWithinSection(
    id: CategoryId,
    direction: MoveDirection,
    sectionOf: (Category) -> String?,
): List<CategoryId> {
    val active = active()
    val index = active.indexOfFirst { it.id == id }
    if (index < 0) return active.map { it.id }
    val section = sectionOf(active[index])
    val step = if (direction == MoveDirection.UP) -1 else 1
    val target =
        generateSequence(index + step) { it + step }
            .takeWhile { it in active.indices }
            .firstOrNull { sectionOf(active[it]) == section }
    val ids = active.map { it.id }
    return if (target == null) {
        ids
    } else {
        ids.toMutableList().apply {
            this[index] = ids[target]
            this[target] = id
        }
    }
}

/** Initial draft for a new category: first color no category uses yet (else the first color). */
fun newCategoryDefaults(
    all: List<Category>,
    colorKeys: List<String> = categoryColorKeys,
): CategoryDraft {
    val used = all.mapTo(mutableSetOf()) { it.colorKey }
    return CategoryDraft(
        name = "",
        iconKey = DEFAULT_ICON_KEY,
        colorKey = colorKeys.firstOrNull { it !in used } ?: colorKeys.first(),
        kind = CategoryKind.SPENDING,
    )
}

/**
 * The id of the group in [current] that is not in [previousIds], or `null` when nothing new appeared or
 * [previousIds] is `null` (the first emission, which must not scroll). With several new ids the last one wins.
 */
internal fun newGroupId(
    previousIds: Set<String>?,
    current: List<Envelope>,
): String? = if (previousIds == null) null else current.lastOrNull { it.id !in previousIds }?.id

/**
 * Index of the list item holding the header of group [groupId] in the lazy list built from [sections]
 * (one item per header, one per category), or `null` when that group has no header.
 */
internal fun groupHeaderIndex(
    sections: List<CategorySection>,
    hasGroups: Boolean,
    groupId: String,
): Int? {
    var index = 0
    for (section in sections) {
        if (section.kind == SectionKind.GROUP && section.groupId == groupId) return index
        val hasHeader = section.kind != SectionKind.UNGROUPED || hasGroups
        index += (if (hasHeader) 1 else 0) + section.categories.size
    }
    return null
}
