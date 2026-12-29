package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.screens.profile.generateProfileQrBitmap
import co.znxdnd.echotalk.ui.screens.profile.renderProfileShareCardBitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ShareCardTest {
    @Test
    fun shareCardRendersLocallyWithExpectedDimensions() {
        val qr = generateProfileQrBitmap("echotalk://user/echo_user", 200)
        val card = renderProfileShareCardBitmap("Echo User", "echo_user", qr)
        assertNotNull(card)
        assertEquals(720, card.width)
        assertEquals(920, card.height)
    }
}
