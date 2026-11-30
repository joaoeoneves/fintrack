package com.joaoeoneves.fintrack.ui.settings.categories

import com.joaoeoneves.fintrack.domain.model.Envelope
import com.joaoeoneves.fintrack.testutil.userCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** [newGroupId] and [groupHeaderIndex]: which group to scroll to and where its header sits in the list. */
class CategoryGroupScrollTest {
    private val food = Envelope("g-food", "Food", 0)
    private val home = Envelope("g-home", "Home", 1)
    private val fun1 = Envelope("g-fun", "Fun", 2)

    @Test
    fun newGroupId_firstEmission_isNull() {
        assertNull(newGroupId(null, listOf(food, home)))
    }

    @Test
    fun newGroupId_unchangedRenamedOrDeleted_isNull() {
        val known = setOf("g-food", "g-home")
        assertNull(newGroupId(known, listOf(food, home)))
        assertNull(newGroupId(known, listOf(food.copy(name = "Renamed"), home)))
        assertNull(newGroupId(known, listOf(food)))
        assertNull(newGroupId(known, emptyList()))
    }

    @Test
    fun newGroupId_oneNewGroup_isItsId() {
        assertEquals("g-home", newGroupId(setOf("g-food"), listOf(food, home)))
        assertEquals("g-food", newGroupId(emptySet(), listOf(food)))
    }

    @Test
    fun newGroupId_severalNew_isTheLast() {
        assertEquals("g-fun", newGroupId(setOf("g-food"), listOf(food, home, fun1)))
    }

    private fun cats(
        prefix: String,
        count: Int,
    ) = List(count) { userCategory("$prefix$it") }

    @Test
    fun groupHeaderIndex_countsHeadersAndRowsOfEarlierSections() {
        val sections =
            listOf(
                CategorySection(SectionKind.GROUP, "g-food", "Food", cats("a", 2)),
                CategorySection(SectionKind.GROUP, "g-home", "Home", emptyList()),
                CategorySection(SectionKind.GROUP, "g-fun", "Fun", cats("b", 3)),
                CategorySection(SectionKind.UNGROUPED, null, null, cats("c", 1)),
            )
        assertEquals(0, groupHeaderIndex(sections, true, "g-food"))
        assertEquals(3, groupHeaderIndex(sections, true, "g-home"))
        assertEquals(4, groupHeaderIndex(sections, true, "g-fun"))
    }

    @Test
    fun groupHeaderIndex_ungroupedHeaderCountsOnlyWithGroups() {
        val sections =
            listOf(
                CategorySection(SectionKind.UNGROUPED, null, null, cats("a", 2)),
                CategorySection(SectionKind.GROUP, "g-food", "Food", emptyList()),
            )
        assertEquals(3, groupHeaderIndex(sections, true, "g-food"))
        assertEquals(2, groupHeaderIndex(sections, false, "g-food"))
    }

    @Test
    fun groupHeaderIndex_investmentsHeaderAlwaysCounts() {
        val sections =
            listOf(
                CategorySection(SectionKind.INVESTMENTS, null, null, cats("i", 2)),
                CategorySection(SectionKind.GROUP, "g-food", "Food", emptyList()),
            )
        assertEquals(3, groupHeaderIndex(sections, false, "g-food"))
    }

    @Test
    fun groupHeaderIndex_unknownGroup_isNull() {
        val sections = listOf(CategorySection(SectionKind.GROUP, "g-food", "Food", cats("a", 1)))
        assertNull(groupHeaderIndex(sections, true, "g-missing"))
        assertNull(groupHeaderIndex(emptyList(), true, "g-food"))
    }
}
