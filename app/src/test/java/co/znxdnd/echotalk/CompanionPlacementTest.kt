package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.components.part2.CompanionAction
import co.znxdnd.echotalk.ui.components.part2.RestSurface
import co.znxdnd.echotalk.ui.components.part2.isAllowedForCompanion
import co.znxdnd.echotalk.ui.components.part2.isAllowedRestSurface
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanionPlacementTest {
    @Test
    fun companionRestsOnlyOnEmptySpaceOrBottomBarEdge() {
        assertTrue(isAllowedRestSurface(RestSurface.EMPTY_SPACE))
        assertTrue(isAllowedRestSurface(RestSurface.BOTTOM_BAR_EDGE))
        assertFalse(isAllowedRestSurface(RestSurface.TEXT))
        assertFalse(isAllowedRestSurface(RestSurface.INPUT))
        assertFalse(isAllowedRestSurface(RestSurface.BUTTON))
        assertFalse(isAllowedRestSurface(RestSurface.CARD))
    }

    @Test
    fun companionCannotTriggerAccountOrRequestActions() {
        assertTrue(isAllowedForCompanion(CompanionAction.MOVE))
        assertTrue(isAllowedForCompanion(CompanionAction.LOOK))
        assertTrue(isAllowedForCompanion(CompanionAction.DANCE))
        assertTrue(isAllowedForCompanion(CompanionAction.CLIMB))
        assertFalse(isAllowedForCompanion(CompanionAction.SEND_REQUEST))
        assertFalse(isAllowedForCompanion(CompanionAction.ACCEPT_REQUEST))
        assertFalse(isAllowedForCompanion(CompanionAction.SEND_MESSAGE))
        assertFalse(isAllowedForCompanion(CompanionAction.CHANGE_ACCOUNT))
    }
}
