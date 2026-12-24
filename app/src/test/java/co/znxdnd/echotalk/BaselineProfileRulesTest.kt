package co.znxdnd.echotalk

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BaselineProfileRulesTest {

    @Test
    fun baselineProfileContainsStartupAndChatCriticalClasses() {
        val candidates = listOf(
            File("src/main/baseline-prof.txt"),
            File("app/src/main/baseline-prof.txt")
        )
        val profileFile = candidates.firstOrNull { it.exists() }
        assertTrue("baseline-prof.txt must exist", profileFile != null)

        val content = profileFile!!.readText()
        val requiredRules = listOf(
            "Lco/znxdnd/echotalk/EchoTalkApplication;",
            "Lco/znxdnd/echotalk/MainActivity;",
            "Lco/znxdnd/echotalk/startup/CacheFirst;",
            "Lco/znxdnd/echotalk/startup/LocalCache;",
            "Lco/znxdnd/echotalk/ui/motion/EchoMotion;",
            "Lco/znxdnd/echotalk/network/NetHttp;",
            "Lco/znxdnd/echotalk/reliability/RealtimeHub;",
            "Lco/znxdnd/echotalk/utils/EchoHaptics;"
        )
        requiredRules.forEach { rule ->
            assertTrue("Missing baseline profile rule: $rule", content.contains(rule))
        }
    }
}
