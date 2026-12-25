package co.znxdnd.echotalk

import co.znxdnd.echotalk.premium.Entitlements
import co.znxdnd.echotalk.premium.LimitKey
import co.znxdnd.echotalk.premium.limit
import co.znxdnd.echotalk.premium.limitReachedMessage
import co.znxdnd.echotalk.premium.premiumTargetLimit
import org.junit.Assert.assertEquals
import org.junit.Test

class LimitMessageTest {
    @Test
    fun formatsExactLimitReachedCopyAndServerDrivenLimits() {
        val free = Entitlements.FREE
        assertEquals(5, free.limit(LimitKey.PINNED_CHATS))
        assertEquals(10, free.premiumTargetLimit(LimitKey.PINNED_CHATS))
        assertEquals(
            "You've reached the limit of 5. Premium raises it to 10.",
            limitReachedMessage(free.limit(LimitKey.PINNED_CHATS), free.premiumTargetLimit(LimitKey.PINNED_CHATS))
        )
        assertEquals(6, free.limit(LimitKey.REACTIONS))
        assertEquals(20, free.premiumTargetLimit(LimitKey.REACTIONS))
    }
}
