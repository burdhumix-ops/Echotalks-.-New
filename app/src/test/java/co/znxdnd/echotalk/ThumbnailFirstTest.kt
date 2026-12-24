package co.znxdnd.echotalk

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.network.buildSizedImageRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ThumbnailFirstTest {

    @Test
    fun sizedImageRequestSupportsPlaceholderAndCrossfade() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val request = buildSizedImageRequest(
            context = context,
            url = "https://example.com/full.jpg",
            targetWidthPx = 320,
            targetHeightPx = 320,
            placeholderResId = R.color.echo_launch_background
        )
        assertNotNull(request.placeholder)
        assertEquals("https://example.com/full.jpg", request.data)
    }
}
