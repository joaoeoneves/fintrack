package com.joaoeoneves.fintrack.ui.settings.categories

import android.app.Application
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.joaoeoneves.fintrack.domain.model.CategoryKind
import com.joaoeoneves.fintrack.ui.common.SortDropdown
import com.joaoeoneves.fintrack.ui.designsystem.SectionTitle
import com.joaoeoneves.fintrack.ui.theme.FinTrackTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Accessibility semantics of shared components: headings, named controls and 48dp touch targets. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class AccessibilitySemanticsTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun sectionTitle_isAHeading() {
        rule.setContent { FinTrackTheme { SectionTitle(title = "By category") } }

        rule.onNodeWithText("By category").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    }

    @Test
    fun sortButton_saysWhatItDoesAndTheCurrentOrder() {
        rule.setContent {
            FinTrackTheme {
                SortDropdown(
                    options = listOf("Newest first", "Oldest first"),
                    selected = "Newest first",
                    onSelected = {},
                    optionLabel = { it },
                )
            }
        }

        rule
            .onNodeWithContentDescription("Sort: Newest first")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.DropdownList))
    }

    @Test
    fun categoryPickers_haveAtLeast48dpTouchTargets() {
        val draft = CategoryDraft(name = "Pets", iconKey = "pets", colorKey = "teal", kind = CategoryKind.SPENDING)
        rule.setContent {
            FinTrackTheme {
                CategoryEditorDialog(
                    state = CategoryEditorState(editingId = null, isBuiltIn = false, initial = draft),
                    onSave = {},
                    onDismiss = {},
                )
            }
        }

        for (description in listOf("Icon 1", "Color 1")) {
            rule
                .onNodeWithContentDescription(description)
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
        }
    }
}
