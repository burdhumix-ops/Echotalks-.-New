package co.znxdnd.echotalk

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import coil.size.Dimension
import coil.size.Size
import co.znxdnd.echotalk.network.buildSizedImageRequest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlinx.coroutines.test.runTest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ImageSizeTest {

    @Test
    fun buildSizedImageRequestAppliesTargetDimensionsAndClampsNonPositiveSizes() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val request = buildSizedImageRequest(
            context = context,
            url = "https://example.com/photo.jpg",
            targetWidthPx = 240,
            targetHeightPx = 180
        )
        assertEquals(Size(Dimension(240), Dimension(180)), request.sizeResolver.size())

        val clamped = buildSizedImageRequest(
            context = context,
            url = "https://example.com/photo.jpg",
            targetWidthPx = 0,
            targetHeightPx = -10
        )
        assertEquals(Size(Dimension(1), Dimension(1)), clamped.sizeResolver.size())
    }
}
