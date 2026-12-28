package co.znxdnd.echotalk

import co.znxdnd.echotalk.companion.behavior.CompanionBehaviorHub
import co.znxdnd.echotalk.companion.controller.LivingCompanionController
import org.junit.Assert.assertSame
import org.junit.Test

class SingleBehaviourSystemTest {

    @Test
    fun livingCompanionControllerDelegatesAllBehaviorSubsystemsToSingleHub() {
        val controller = LivingCompanionController.createForTesting()
        val hub = controller.behaviorHub

        assertSame(hub.behaviorSystem, controller.behaviorSystem)
        assertSame(hub.playController, controller.playBehaviourController)
        assertSame(hub.behaviourContext, controller.behaviourContext)
        assertSame(hub.personalityState, controller.personalityState)
        assertSame(hub.personalitySystem, controller.personalitySystem)
    }

    @Test
    fun companionBehaviorHubExposesUnifiedActiveDecision() {
        val hub = CompanionBehaviorHub(context = null)
        assertSame(hub.behaviorSystem.activeDecision, hub.activeDecision)
    }
}
