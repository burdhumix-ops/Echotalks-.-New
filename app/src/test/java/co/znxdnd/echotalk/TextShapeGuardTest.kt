package co.znxdnd.echotalk

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class TextShapeGuardTest {
    @Test
    fun discoverAndProfileHeaderEnforceSingleLineNonWrappingLabels() {
        val discoverFile = File("src/main/java/co/znxdnd/echotalk/ui/components/discover/DiscoverProfileCard.kt")
        val headerFile = File("src/main/java/co/znxdnd/echotalk/ui/components/profile/FriendProfileHeaderCarousel.kt")

        assertTrue("DiscoverProfileCard.kt must exist", discoverFile.exists())
        assertTrue("FriendProfileHeaderCarousel.kt must exist", headerFile.exists())

        val discoverSrc = discoverFile.readText()
        val headerSrc = headerFile.readText()

        assertTrue("DiscoverProfileCard must use EchoPill for friend status label", discoverSrc.contains("EchoPill("))
        assertTrue("DiscoverProfileCard must disable softWrap on compact chips/hints", discoverSrc.contains("softWrap = false"))
        assertTrue("DiscoverProfileCard must enforce maxLines = 1", discoverSrc.contains("maxLines = 1"))
        assertTrue("FriendProfileHeaderCarousel must disable softWrap on initials", headerSrc.contains("softWrap = false"))
        assertTrue("FriendProfileHeaderCarousel must enforce maxLines = 1", headerSrc.contains("maxLines = 1"))
    }
}
