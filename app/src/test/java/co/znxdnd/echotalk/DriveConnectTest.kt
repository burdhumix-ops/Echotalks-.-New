package co.znxdnd.echotalk

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.data.storage.DriveAuthorizationRequiredException
import co.znxdnd.echotalk.data.storage.DriveManager
import co.znxdnd.echotalk.data.storage.StoriesDriveClient
import co.znxdnd.echotalk.data.stories.DriveService
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DriveConnectTest {

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    @After
    fun tearDown() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        DriveService.setConnected(ctx, false)
        DriveManager.getInstance(ctx).clearSessionToken()
    }

    @Test
    fun `drive service persists connection and clears connected email on disconnect`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        DriveService.setConnected(ctx, true)
        DriveService.setConnectedEmail(ctx, "user@gmail.com")
        assertTrue(DriveService.isConnected(ctx))
        assertEquals("user@gmail.com", DriveService.getConnectedEmail(ctx))

        DriveService.setConnected(ctx, false)
        assertFalse(DriveService.isConnected(ctx))
        assertNull(DriveService.getConnectedEmail(ctx))
    }

    @Test
    fun `drive manager clears connected account email with session token`() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val manager = DriveManager.getInstance(ctx)
        manager.setAccessToken("token-123")
        manager.setConnectedAccountEmail("member@gmail.com")
        assertTrue(manager.isConfigured())
        assertEquals("member@gmail.com", manager.connectedAccountEmail.value)

        manager.clearSessionToken()
        assertFalse(manager.isConfigured())
        assertNull(manager.connectedAccountEmail.value)
    }

    @Test
    fun `stories drive client handles 401 inside chunked upload by clearing token`() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val client = StoriesDriveClient(ctx)
        val okHttp = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val req = chain.request()
                val url = req.url.toString()
                when {
                    req.method == "GET" && url.contains("folder") -> Response.Builder()
                        .request(req).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                        .body("""{"files":[{"id":"folder-1","name":"EchoTalks Stories"}]}""".toResponseBody(jsonMedia))
                        .build()
                    req.method == "POST" && url.contains("uploadType=resumable") -> Response.Builder()
                        .request(req).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                        .header("Location", "https://www.googleapis.com/upload/drive/v3/files?upload_id=chunk-401")
                        .body("".toResponseBody(jsonMedia))
                        .build()
                    req.method == "PUT" && url.contains("chunk-401") -> Response.Builder()
                        .request(req).protocol(Protocol.HTTP_1_1).code(401).message("Unauthorized")
                        .body("""{"error":{"code":401}}""".toResponseBody(jsonMedia))
                        .build()
                    else -> Response.Builder()
                        .request(req).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                        .body("{}".toResponseBody(jsonMedia))
                        .build()
                }
            }
            .build()

        client.setHttpClientForTesting(okHttp)
        client.cacheAuthorizedToken("expired-token")
        val tmp = File.createTempFile("chunk401_", ".jpg").apply { writeBytes(ByteArray(512) { 1 }) }
        try {
            val res = client.uploadStoryFile(tmp, "image/jpeg", "test.jpg") {}
            assertTrue(res.isFailure)
            assertTrue(res.exceptionOrNull() is DriveAuthorizationRequiredException)
            assertNull(client.getAccessTokenSilently())
        } finally {
            tmp.delete()
        }
    }
}
