package co.znxdnd.echotalk.network

import android.content.Context
import coil.request.ImageRequest
import co.znxdnd.echotalk.ui.motion.EchoMotion
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

object NetHttp {
    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .connectionPool(ConnectionPool(5, 5, TimeUnit.MINUTES))
            .retryOnConnectionFailure(true)
            .build()
    }
}

fun buildSizedImageRequest(
    context: Context,
    url: String?,
    targetWidthPx: Int,
    targetHeightPx: Int,
    placeholderResId: Int? = null
): ImageRequest {
    val safeW = targetWidthPx.coerceAtLeast(1)
    val safeH = targetHeightPx.coerceAtLeast(1)
    val builder = ImageRequest.Builder(context)
        .data(url)
        .size(safeW, safeH)
        .crossfade(EchoMotion.BASE_MS)
    if (placeholderResId != null) {
        builder.placeholder(placeholderResId)
    }
    return builder.build()
}
