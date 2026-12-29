package co.znxdnd.echotalk

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ReportFlowTest {

    @Test
    fun profileReportAndBlockActionsStayReachableInsideMoreMenu() {
        val file = File("src/main/java/co/znxdnd/echotalk/ui/components/FullBleedProfileDialog.kt")
            .takeIf { it.exists() } ?: File("app/src/main/java/co/znxdnd/echotalk/ui/components/FullBleedProfileDialog.kt")
        val src = file.readText()
        assertTrue(src.contains("profile_more_actions_button"))
        assertTrue(src.contains("profile_report_button"))
        assertTrue(src.contains("showReportProfileDialog = true"))
        assertTrue(src.contains("profile_block_button"))
        assertTrue(src.contains("SafetyReportDialog("))
    }
}
