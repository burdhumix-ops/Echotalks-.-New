package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.chat.ReactionMotionTokens
import org.junit.Assert.assertTrue
import org.junit.Test

class ReactionAnimationTest {
    @Test
    fun definesShortScaleMotionTokensForReactions() {
        assertTrue(ReactionMotionTokens.TAP_SCALE > ReactionMotionTokens.SETTLE_SCALE)
        assertTrue(ReactionMotionTokens.DURATION_MS in 80..300)
    }
}
