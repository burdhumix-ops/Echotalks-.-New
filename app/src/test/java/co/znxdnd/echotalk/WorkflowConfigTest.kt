package co.znxdnd.echotalk

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WorkflowConfigTest {

    @Test
    fun workflowUsesUpdatedActionsAndUnitTestTimeoutWithContinue() {
        val workflow = locateRepoFile(".github/workflows/android-build.yml").readText()

        assertTrue(workflow.contains("timeout-minutes: 60"))
        assertTrue(workflow.contains("testDebugUnitTest --continue"))

        val expectedActions = listOf(
            "actions/checkout@v6",
            "actions/setup-java@v5",
            "android-actions/setup-android@v4",
            "gradle/actions/setup-gradle@v6",
            "actions/cache@v5",
            "actions/upload-artifact@v7"
        )
        expectedActions.forEach { action ->
            assertTrue("Missing updated action $action", workflow.contains(action))
        }

        val outdatedActions = listOf(
            "actions/checkout@v4",
            "actions/setup-java@v4",
            "android-actions/setup-android@v3",
            "gradle/actions/setup-gradle@v4",
            "actions/cache@v4",
            "actions/upload-artifact@v4"
        )
        outdatedActions.forEach { action ->
            assertFalse("Found outdated action $action", workflow.contains(action))
        }
    }

    @Test
    fun appBuildGradlePreservesFortyFiveMinuteTestTimeout() {
        val gradle = locateRepoFile("app/build.gradle.kts").readText()
        assertTrue(gradle.contains("timeout.set(Duration.ofMinutes(45))"))
    }

    private fun locateRepoFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("../$relativePath"),
            File("../../$relativePath")
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Could not locate $relativePath from cwd=${File(".").absolutePath}")
    }
}
