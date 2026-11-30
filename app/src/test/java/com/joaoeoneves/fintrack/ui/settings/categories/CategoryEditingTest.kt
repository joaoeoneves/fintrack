package com.joaoeoneves.fintrack.ui.settings.categories

import com.joaoeoneves.fintrack.domain.model.BuiltInCategories
import com.joaoeoneves.fintrack.domain.model.Category
import com.joaoeoneves.fintrack.domain.model.CategoryId
import com.joaoeoneves.fintrack.domain.model.CategoryKind
import com.joaoeoneves.fintrack.domain.model.Envelope
import com.joaoeoneves.fintrack.testutil.userCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryEditingTest {
    private fun ids(vararg raw: String) = raw.map { CategoryId(it) }

    private val abc: List<Category> =
        listOf(
            userCategory("a", order = 0),
            userCategory("b", order = 1),
            userCategory("c", order = 2),
        )

    // ---- resolveCustomName ----

    @Test
    fun resolveCustomName_trimsAndKeeps() {
        assertEquals("Gym", resolveCustomName("  Gym ", null))
        assertEquals("Gym", resolveCustomName("Gym", userCategory("x")))
    }

    @Test
    fun resolveCustomName_blankIsNull() {
        assertNull(resolveCustomName("   ", null))
        assertNull(resolveCustomName("", BuiltInCategories.FOOD))
    }

    @Test
    fun resolveCustomName_builtInOwnCanonicalNameIsNull() {
        assertNull(resolveCustomName("food", BuiltInCategories.FOOD))
        assertNull(resolveCustomName(" Food ", BuiltInCategories.FOOD))
    }

    @Test
    fun resolveCustomName_builtInOtherNameIsKept() {
        assertEquals("Meals", resolveCustomName("Meals", BuiltInCategories.FOOD))
    }

    // ---- moved ----

    @Test
    fun moved_upAndDownSwapWithNeighbour() {
        assertEquals(ids("b", "a", "c"), abc.moved(CategoryId("b"), MoveDirection.UP))
        assertEquals(ids("a", "c", "b"), abc.moved(CategoryId("b"), MoveDirection.DOWN))
    }

    @Test
    fun moved_atEndsIsNoOp() {
        assertEquals(ids("a", "b", "c"), abc.moved(CategoryId("a"), MoveDirection.UP))
        assertEquals(ids("a", "b", "c"), abc.moved(CategoryId("c"), MoveDirection.DOWN))
    }

    @Test
    fun moved_excludesArchived() {
        val list = abc + userCategory("z", order = 3, archived = true)
        assertEquals(ids("a", "b", "c"), list.moved(CategoryId("c"), MoveDirection.DOWN))
        assertEquals(ids("a", "b", "c"), list.moved(CategoryId("z"), MoveDirection.UP))
        val archivedMiddle = listOf(abc[0], userCategory("m", order = 1, archived = true), abc[2])
        assertEquals(ids("c", "a"), archivedMiddle.moved(CategoryId("a"), MoveDirection.DOWN))
    }

    @Test
    fun moved_unknownIdIsNoOp() {
        assertEquals(ids("a", "b", "c"), abc.moved(CategoryId("nope"), MoveDirection.UP))
        assertEquals(ids("a", "b", "c"), abc.moved(CategoryId("nope"), MoveDirection.DOWN))
    }

    // ---- sectionsOf / movedWithinSection ----

    private val food = Envelope("g-food", "Food", 0)
    private val home = Envelope("g-home", "Home", 1)

    private fun inGroup(
        id: String,
        groupId: String?,
        order: Int,
        kind: CategoryKind = CategoryKind.SPENDING,
        archived: Boolean = false,
    ) = userCategory(id, order = order, kind = kind, archived = archived).copy(groupId = groupId)

    private fun List<CategorySection>.idsOf(index: Int) = this[index].categories.map { it.id.value }

    @Test
    fun sectionsOf_oneSectionPerGroupInGroupOrder_emptyGroupKept() {
        val late = Envelope("g-a", "Late", 5)
        val sections =
            sectionsOf(listOf(inGroup("x", "g-home", 0), inGroup("y", "g-food", 1)), listOf(late, home, food))

        assertEquals(listOf("g-food", "g-home", "g-a"), sections.map { it.groupId })
        assertTrue(sections.all { it.kind == SectionKind.GROUP })
        assertEquals(listOf("Food", "Home", "Late"), sections.map { it.title })
        assertEquals(listOf("y"), sections.idsOf(0))
        assertEquals(listOf("x"), sections.idsOf(1))
        assertTrue(sections[2].categories.isEmpty())
    }

    @Test
    fun sectionsOf_sameOrderGroupsTieBreakById() {
        val sections = sectionsOf(emptyList(), listOf(Envelope("b", "B", 0), Envelope("a", "A", 0)))

        assertEquals(listOf("a", "b"), sections.map { it.groupId })
    }

    @Test
    fun sectionsOf_ungroupedAndDanglingGroupFollowGroups_thenInvestments() {
        val active =
            listOf(
                inGroup("filed", "g-food", 0),
                inGroup("none", null, 1),
                inGroup("dangling", "g-gone", 2),
                inGroup("fund", "g-food", 3, kind = CategoryKind.SAVING),
            )

        val sections = sectionsOf(active, listOf(food))

        assertEquals(
            listOf(SectionKind.GROUP, SectionKind.UNGROUPED, SectionKind.INVESTMENTS),
            sections.map { it.kind },
        )
        assertEquals(listOf("filed"), sections.idsOf(0))
        assertEquals(listOf("none", "dangling"), sections.idsOf(1))
        assertEquals(listOf("fund"), sections.idsOf(2))
        assertNull(sections[1].title)
        assertNull(sections[1].groupId)
    }

    @Test
    fun sectionsOf_emptyUngroupedAndInvestmentsAreOmitted() {
        val sections = sectionsOf(listOf(inGroup("a", "g-food", 0)), listOf(food))

        assertEquals(listOf(SectionKind.GROUP), sections.map { it.kind })
    }

    @Test
    fun sectionsOf_noGroups_oneUntitledSectionInGlobalOrder() {
        val active =
            listOf(
                inGroup("a", "g-food", 0),
                inGroup("fund", null, 1, kind = CategoryKind.SAVING),
                inGroup("c", null, 2),
            )

        val sections = sectionsOf(active, emptyList())

        assertEquals(1, sections.size)
        assertNull(sections.single().title)
        assertEquals(listOf("a", "fund", "c"), sections.idsOf(0))
    }

    @Test
    fun sectionsOf_noActiveCategoriesNoGroups_isOneEmptySection() {
        assertEquals(1, sectionsOf(emptyList(), emptyList()).size)
    }

    @Test
    fun sectionKeyOf_followsTheRules() {
        assertEquals("all", sectionKeyOf(inGroup("a", "g-food", 0), emptyList()))
        assertEquals("g-food", sectionKeyOf(inGroup("a", "g-food", 0), listOf(food)))
        assertEquals("ungrouped", sectionKeyOf(inGroup("a", "g-gone", 0), listOf(food)))
        assertEquals("investments", sectionKeyOf(inGroup("a", "g-food", 0, CategoryKind.SAVING), listOf(food)))
    }

    private val mixed =
        listOf(
            inGroup("a1", "g-food", 0),
            inGroup("h1", "g-home", 1),
            inGroup("a2", "g-food", 2),
            inGroup("h2", "g-home", 3),
        )

    private fun List<Category>.moveInSection(
        id: CategoryId,
        direction: MoveDirection,
    ) = movedWithinSection(id, direction) { it.groupId }

    @Test
    fun movedWithinSection_swapsWithTheNextOfTheSameSection_skippingOthers() {
        assertEquals(ids("a2", "h1", "a1", "h2"), mixed.moveInSection(CategoryId("a1"), MoveDirection.DOWN))
        assertEquals(ids("a1", "h2", "a2", "h1"), mixed.moveInSection(CategoryId("h2"), MoveDirection.UP))
    }

    @Test
    fun movedWithinSection_unchangedAtSectionEnds() {
        val original = ids("a1", "h1", "a2", "h2")

        assertEquals(original, mixed.moveInSection(CategoryId("a1"), MoveDirection.UP))
        assertEquals(original, mixed.moveInSection(CategoryId("a2"), MoveDirection.DOWN))
        assertEquals(original, mixed.moveInSection(CategoryId("h1"), MoveDirection.UP))
        assertEquals(original, mixed.moveInSection(CategoryId("h2"), MoveDirection.DOWN))
    }

    @Test
    fun movedWithinSection_ignoresArchivedAndUnknownIds() {
        val list = mixed + inGroup("old", "g-food", 4, archived = true)

        assertEquals(ids("a1", "h1", "a2", "h2"), list.moveInSection(CategoryId("a2"), MoveDirection.DOWN))
        assertEquals(ids("a1", "h1", "a2", "h2"), list.moveInSection(CategoryId("old"), MoveDirection.UP))
        assertEquals(ids("a1", "h1", "a2", "h2"), list.moveInSection(CategoryId("zzz"), MoveDirection.UP))
    }

    // ---- newCategoryDefaults ----

    @Test
    fun newCategoryDefaults_labelSpendingEmptyName() {
        val draft = newCategoryDefaults(emptyList())
        assertEquals("", draft.name)
        assertEquals("label", draft.iconKey)
        assertEquals(CategoryKind.SPENDING, draft.kind)
    }

    @Test
    fun newCategoryDefaults_firstUnusedColor() {
        val keys = listOf("red", "green", "blue")
        val used = listOf(userCategory("a").copy(colorKey = "red"))
        assertEquals("green", newCategoryDefaults(used, keys).colorKey)
        assertEquals("red", newCategoryDefaults(emptyList(), keys).colorKey)
    }

    @Test
    fun newCategoryDefaults_archivedColorsCountAsUsed() {
        val keys = listOf("red", "green")
        val used = listOf(userCategory("a", archived = true).copy(colorKey = "red"))
        assertEquals("green", newCategoryDefaults(used, keys).colorKey)
    }

    @Test
    fun newCategoryDefaults_allUsedFallsBackToFirst() {
        val keys = listOf("red", "green")
        val used = keys.mapIndexed { i, k -> userCategory("c$i").copy(colorKey = k) }
        assertEquals("red", newCategoryDefaults(used, keys).colorKey)
    }
}
