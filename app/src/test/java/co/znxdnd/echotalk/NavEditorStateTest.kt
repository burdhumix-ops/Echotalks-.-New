package co.znxdnd.echotalk

import co.znxdnd.echotalk.navigation.custom.NavEditorState
import co.znxdnd.echotalk.navigation.custom.NavItemPref
import co.znxdnd.echotalk.navigation.custom.NavLayoutPref
import co.znxdnd.echotalk.navigation.custom.NavRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavEditorStateTest {
    private val initial = NavLayoutPref(
        size = "MEDIUM",
        items = listOf(
            NavItemPref("profile", visible = true),
            NavItemPref("dms", visible = true),
            NavItemPref("discover", visible = true),
            NavItemPref("settings", visible = true)
        )
    )

    @Test
    fun tracksDirtyStateResetDraftAndAppliedWithoutMutatingSaved() {
        val state = NavEditorState(saved = initial, draft = initial)
        assertFalse(state.isDirty)

        val edited = state.withDraft(initial.copy(size = "LARGE"))
        assertTrue(edited.isDirty)
        assertEquals("MEDIUM", edited.saved.size)
        assertEquals("LARGE", edited.draft.size)

        val reset = edited.withDraft(edited.saved)
        assertFalse(reset.isDirty)
        assertEquals("MEDIUM", reset.draft.size)

        val applied = edited.applied()
        assertFalse(applied.isDirty)
        assertEquals("LARGE", applied.saved.size)
        assertEquals("Keep at least three items visible.", NavRules.MIN_VISIBLE_MESSAGE)
    }
}
