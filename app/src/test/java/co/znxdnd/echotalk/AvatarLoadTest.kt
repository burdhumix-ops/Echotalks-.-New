package co.znxdnd.echotalk

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import coil.size.Dimension
import coil.size.Size
import co.znxdnd.echotalk.network.buildSizedImageRequest
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AvatarLoadTest {

    @Test
    fun avatarSizedRequestHandlesNullUrlGracefullyWithSmallTargetSize() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val request = buildSizedImageRequest(
            context = context,
            url = null,
            targetWidthPx = 96,
            targetHeightPx = 96
        )
        assertEquals(Size(Dimension(96), Dimension(96)), request.sizeResolver.size())
    }
}
