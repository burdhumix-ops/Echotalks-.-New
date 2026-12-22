package co.znxdnd.echotalk

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class GifPlaybackTest {

    @Test
    fun applicationImageLoaderRegistersAnimatedGifDecoders() {
        val appSource = File("src/main/java/co/znxdnd/echotalk/EchoTalkApplication.kt").readText()
        val buildGradle = File("build.gradle.kts").readText()

        assertTrue("coil-gif dependency must be configured", buildGradle.contains("coil.gif") || buildGradle.contains("coil-gif"))
        assertTrue("ImageDecoderDecoder must be registered for API 28+", appSource.contains("ImageDecoderDecoder.Factory()"))
        assertTrue("GifDecoder must be registered for pre-API 28", appSource.contains("GifDecoder.Factory()"))
    }
}
