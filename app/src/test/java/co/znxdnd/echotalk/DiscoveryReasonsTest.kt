package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.discovery.DiscoveryReasonInput
import co.znxdnd.echotalk.data.discovery.DiscoveryReasons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscoveryReasonsTest {

    @Test
    fun `never returns more than 3 reasons even when all signals match`() {
        val reasons = DiscoveryReasons.format(
            DiscoveryReasonInput(
                sharedInterests = listOf("photography", "music", "books"),
                sharedLanguages = listOf("en", "es"),
                sharedConversationStyles = listOf("deep_talks"),
                mutualFriendsCount = 4,
                isOnline = true
            )
        )
        assertEquals(3, reasons.size)
    }

    @Test
    fun `mutual friends shows count only and handles singular vs plural`() {
        val singular = DiscoveryReasons.format(
            DiscoveryReasonInput(mutualFriendsCount = 1)
        )
        assertEquals(listOf("1 mutual friend"), singular)

        val plural = DiscoveryReasons.format(
            DiscoveryReasonInput(mutualFriendsCount = 3)
        )
        assertEquals(listOf("3 mutual friends"), plural)
    }

    @Test
    fun `formats shared interest and active recently honestly`() {
        val now = 1_700_000_000_000L
        val reasons = DiscoveryReasons.format(
            DiscoveryReasonInput(
                sharedInterests = listOf("photography"),
                isOnline = false,
                lastSeenAtMillis = now - 3_600_000L,
                nowMillis = now
            )
        )
        assertEquals(listOf("Shared interest: Photography", "Active recently"), reasons)
    }

    @Test
    fun `returns empty list when no signals apply`() {
        val reasons = DiscoveryReasons.format(
            DiscoveryReasonInput(
                sharedInterests = emptyList(),
                sharedLanguages = emptyList(),
                sharedConversationStyles = emptyList(),
                mutualFriendsCount = 0,
                isOnline = false,
                lastSeenAtMillis = null
            )
        )
        assertTrue(reasons.isEmpty())
    }

    @Test
    fun `stale last seen does not claim active recently`() {
        val now = 1_700_000_000_000L
        val reasons = DiscoveryReasons.format(
            DiscoveryReasonInput(
                isOnline = false,
                lastSeenAtMillis = now - (48L * 3_600_000L),
                nowMillis = now
            )
        )
        assertFalse(reasons.contains("Active recently"))
        assertTrue(reasons.isEmpty())
    }
}
