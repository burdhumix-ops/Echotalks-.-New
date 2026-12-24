package co.znxdnd.echotalk

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PredictiveBackTest {

    @Test
    fun manifestEnablesPredictiveBackCallback() {
        val file = listOf(
            File("src/main/AndroidManifest.xml"),
            File("app/src/main/AndroidManifest.xml")
        ).first { it.exists() }
        assertTrue(file.readText().contains("""android:enableOnBackInvokedCallback="true""""))
    }
}
