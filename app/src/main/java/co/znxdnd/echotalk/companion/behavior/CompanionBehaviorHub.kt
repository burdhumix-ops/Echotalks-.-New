package co.znxdnd.echotalk.companion.behavior

import android.content.Context
import co.znxdnd.echotalk.companion.awareness.EnvironmentSnapshot
import co.znxdnd.echotalk.companion.homeostasis.InternalState
import co.znxdnd.echotalk.companion.homeostasis.MotivationState
import co.znxdnd.echotalk.companion.interaction.InteractionPriorityManager
import co.znxdnd.echotalk.companion.interaction.UIInteractionController
import co.znxdnd.echotalk.companion.memory.MemorySystem
import co.znxdnd.echotalk.companion.neural.NeuralState
import co.znxdnd.echotalk.companion.perception.PerceptionSnapshot

/**
 * Single entry point uniting cognitive behavior selection (`BehaviorSystem`),
 * playful UI interaction directives (`PlayBehaviourController`),
 * continuity context (`BehaviourContext`), and trait adaptation (`PersonalitySystem`).
 */
class CompanionBehaviorHub(
    context: Context? = null,
    val behaviorSystem: BehaviorSystem = BehaviorSystem(),
    val personalityState: CharacterPersonalityState = CharacterPersonalityState.create(context),
    val playController: PlayBehaviourController = PlayBehaviourController(personalityState),
    val behaviourContext: BehaviourContext = BehaviourContext.create(context),
    val personalitySystem: PersonalitySystem = PersonalitySystem()
) {
    val activeDecision: BehaviorCandidate get() = behaviorSystem.activeDecision

    fun stepPlay(
        dtSec: Float,
        characterX: Float,
        characterY: Float,
        isGrounded: Boolean,
        snapshot: EnvironmentSnapshot,
        uiInteractionController: UIInteractionController,
        priorityManager: InteractionPriorityManager
    ): PlayDirective = playController.step(
        dtSec = dtSec,
        characterX = characterX,
        characterY = characterY,
        isGrounded = isGrounded,
        snapshot = snapshot,
        uiInteractionController = uiInteractionController,
        priorityManager = priorityManager
    )

    fun stepCognitive(
        dtSec: Float,
        internal: InternalState,
        motivation: MotivationState,
        neural: NeuralState,
        perception: PerceptionSnapshot,
        memorySystem: MemorySystem,
        isGrounded: Boolean,
        isSleepingNow: Boolean,
        urgentInterrupt: Boolean
    ): BehaviorCandidate = behaviorSystem.step(
        dtSec = dtSec,
        internal = internal,
        motivation = motivation,
        personality = personalitySystem.profile,
        neural = neural,
        perception = perception,
        memorySystem = memorySystem,
        isGrounded = isGrounded,
        isSleepingNow = isSleepingNow,
        urgentInterrupt = urgentInterrupt
    )

    fun recordOutcome(action: BehaviorActionType, targetId: String?, success: Boolean) {
        behaviorSystem.recordOutcome(action, targetId, success)
    }
}
