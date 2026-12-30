package co.znxdnd.echotalk

import androidx.compose.ui.geometry.Offset
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.companion.controller.LivingCompanionController
import co.znxdnd.echotalk.companion.interaction.ScreenSpotRegistry
import co.znxdnd.echotalk.companion.model.CharacterState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AidenSendToSpotTest {
    @Test
    fun nearestSpotsReturnsThreeClosestAndSendToSpotRoutesCompanion() {
        val spots = ScreenSpotRegistry.spotsForScreen("discover", viewportW = 420f, viewportH = 860f)
        val origin = Offset(75f, 480f)
        val nearest = ScreenSpotRegistry.nearestSpots(origin, spots, limit = 3)
        assertEquals(3, nearest.size)

        val controller = LivingCompanionController.getInstance(ApplicationProvider.getApplicationContext())
        val target = nearest.first()
        controller.sendToSpot(target)

        assertEquals(CharacterState.WALKING, controller.uiState.value.currentState)
        assertTrue(controller.uiState.value.statusCaption?.contains(target.label) == true)
    }
}
