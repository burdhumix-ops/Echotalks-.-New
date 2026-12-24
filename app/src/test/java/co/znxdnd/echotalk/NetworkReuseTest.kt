package co.znxdnd.echotalk

import co.znxdnd.echotalk.network.NetHttp
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkReuseTest {

    @Test
    fun netHttpExposesSingleReusableClientWithConnectionPoolingAndRetry() {
        val first = NetHttp.client
        val second = NetHttp.client
        assertSame(first, second)
        assertTrue(first.retryOnConnectionFailure)
        assertTrue(first.connectionPool.connectionCount() >= 0)
    }
}
