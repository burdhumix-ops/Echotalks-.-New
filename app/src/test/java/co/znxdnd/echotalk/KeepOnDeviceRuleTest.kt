package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.chat.KeepOnDeviceRule
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeepOnDeviceRuleTest {
    @Test
    fun explicitlyStatesKeepOnDeviceIsNotEndToEndEncrypted() {
        assertFalse(KeepOnDeviceRule.IS_END_TO_END_ENCRYPTED)
        assertTrue(KeepOnDeviceRule.DESCRIPTION.contains("not end-to-end encryption", ignoreCase = true))
    }
}
