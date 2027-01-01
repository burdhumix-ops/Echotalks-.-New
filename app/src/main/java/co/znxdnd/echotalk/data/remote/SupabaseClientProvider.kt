package co.znxdnd.echotalk.data.remote

import android.content.Context
import android.util.Log
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.MemoryCodeVerifierCache
import io.github.jan.supabase.auth.MemorySessionManager
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.functions.Functions
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.serializer.KotlinXSerializer
import io.github.jan.supabase.storage.Storage
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.cio.CIO
import io.ktor.client.engine.cio.endpoint
import kotlinx.serialization.json.Json

/**
 * Provides a single shared SupabaseClient configured for Ktor CIO + Kotlinx Serialization.
 * Returns null safely when Supabase credentials are not yet configured in Secrets / .env.
 */
object SupabaseClientProvider {

    private const val TAG = "SupabaseClientProvider"

    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
        isLenient = true
    }

    @Volatile
    private var cachedClient: SupabaseClient? = null

    val isInitialized: Boolean
        get() = cachedClient != null

    @Volatile
    private var cachedUrl: String = ""

    @Volatile
    private var cachedKey: String = ""

    @Volatile
    var lastInitError: String? = null
        private set

    @Volatile
    var isUsingInMemorySessionFallback: Boolean = false
        private set

    @Volatile
    var httpEngineFactoryForTesting: (() -> HttpClientEngine)? = null

    @Volatile
    var appContext: Context? = null

    fun initContext(context: Context) {
        appContext = context.applicationContext
    }

    internal fun buildClient(
        url: String,
        key: String,
        useInMemoryAuthStorage: Boolean
    ): SupabaseClient {
        return createSupabaseClient(
            supabaseUrl = url,
            supabaseKey = key
        ) {
            defaultSerializer = KotlinXSerializer(json)
            httpEngine = httpEngineFactoryForTesting?.invoke() ?: CIO.create {
                requestTimeout = 20_000L
                endpoint {
                    connectTimeout = 10_000L
                    socketTimeout = 15_000L
                    keepAliveTime = 30_000L
                    connectAttempts = 2
                    maxConnectionsPerRoute = 16
                }
            }
            install(Auth) {
                if (useInMemoryAuthStorage) {
                    isUsingInMemorySessionFallback = true
                    Log.w(TAG, "Auth session fell back to in-memory storage; session will not persist across restarts.")
                    sessionManager = MemorySessionManager()
                    codeVerifierCache = MemoryCodeVerifierCache()
                } else {
                    isUsingInMemorySessionFallback = false
                }
            }
            install(Postgrest)
            install(Realtime)
            install(Storage)
            install(Functions)
        }
    }

    fun getClientOrNull(): SupabaseClient? {
        if (!SupabaseConfig.isConfigured && httpEngineFactoryForTesting == null) {
            val message = SupabaseConfig.missingConfigErrorMessage()
            if (lastInitError != message) {
                lastInitError = message
                Log.e(TAG, message)
            }
            return null
        }
        val url = SupabaseConfig.url
        val key = SupabaseConfig.publishableKey
        val existing = cachedClient
        if (existing != null && cachedUrl == url && cachedKey == key) {
            return existing
        }

        return synchronized(this) {
            val recheck = cachedClient
            if (recheck != null && cachedUrl == url && cachedKey == key) {
                return@synchronized recheck
            }
            try {
                val client = try {
                    buildClient(url, key, useInMemoryAuthStorage = false)
                } catch (settingsErr: IllegalStateException) {
                    if (settingsErr.message?.contains("SettingsSessionManager", ignoreCase = true) == true) {
                        buildClient(url, key, useInMemoryAuthStorage = true)
                    } else {
                        throw settingsErr
                    }
                }
                client.also {
                    cachedClient = it
                    cachedUrl = url
                    cachedKey = key
                    lastInitError = null
                    Log.i(TAG, "SupabaseClient initialized successfully.")
                }
            } catch (t: Throwable) {
                lastInitError = "${t::class.java.simpleName}: ${t.message}"
                Log.e(TAG, "Failed to initialize SupabaseClient: ${t.message}", t)
                null
            }
        }
    }

    fun requireClient(): SupabaseClient {
        return getClientOrNull()
            ?: throw IllegalStateException(lastInitError ?: SupabaseConfig.missingConfigErrorMessage())
    }

    fun resetForTesting(clearPersistedSession: Boolean = true) {
        synchronized(this) {
            cachedClient = null
            cachedUrl = ""
            cachedKey = ""
            lastInitError = null
            isUsingInMemorySessionFallback = false
            if (clearPersistedSession) {
                httpEngineFactoryForTesting = null
            }
        }
    }
}
