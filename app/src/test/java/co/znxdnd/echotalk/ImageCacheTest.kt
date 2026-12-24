package co.znxdnd.echotalk

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ImageCacheTest {

    @Test
    fun applicationImageLoaderConfiguresMemoryDiskCacheRgb565AndSharedHttpClient() {
        val file = listOf(
            File("src/main/java/co/znxdnd/echotalk/EchoTalkApplication.kt"),
            File("app/src/main/java/co/znxdnd/echotalk/EchoTalkApplication.kt")
        ).first { it.exists() }.readText()

        assertTrue(file.contains(".memoryCache {"))
        assertTrue(file.contains(".diskCache {"))
        assertTrue(file.contains(".okHttpClient { co.znxdnd.echotalk.network.NetHttp.client }"))
        assertTrue(file.contains(".allowRgb565(true)"))
    }
}
