package co.znxdnd.echotalk

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RequestBannerLayoutTest {
    @Test
    fun requestBannerHas48dpAcceptAndDeclineTargets() {
        val file = File("src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2ChatComponents.kt")
            .takeIf { it.exists() } ?: File("app/src/main/java/co/znxdnd/echotalk/ui/components/part2/Part2ChatComponents.kt")
        val src = file.readText()
        assertTrue(src.contains("fun RequestBanner"))
        assertTrue(src.contains("TouchTarget.min"))
        assertTrue(src.contains("EPrimaryButton(text = \"Accept\""))
        assertTrue(src.contains("Text(\"Decline\")"))
    }
}
