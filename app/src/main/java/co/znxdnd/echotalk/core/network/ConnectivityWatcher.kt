package co.znxdnd.echotalk.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Observes OS connectivity via ConnectivityManager.NetworkCallback, exposing reactive [isOnline]
 * state and driving reconnect hooks cleanly on transition back online.
 */
class ConnectivityWatcher private constructor(context: Context) {

    companion object {
        @Volatile
        private var instance: ConnectivityWatcher? = null

        fun getInstance(context: Context): ConnectivityWatcher {
            return instance ?: synchronized(this) {
                instance ?: ConnectivityWatcher(context.applicationContext).also { instance = it }
            }
        }
    }

    private val appContext = context.applicationContext
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val started = AtomicBoolean(false)
    private var registeredCallback: ConnectivityManager.NetworkCallback? = null

    private val _isOnline = MutableStateFlow(readCurrentOnlineState())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    val reconnectPolicy = ReconnectPolicy()
    private val reconnectListeners = CopyOnWriteArrayList<() -> Unit>()

    fun start() {
        if (!started.compareAndSet(false, true)) return
        _isOnline.value = readCurrentOnlineState()
        val cm = connectivityManager ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                updateOnlineState(true)
            }

            override fun onLost(network: Network) {
                updateOnlineState(readCurrentOnlineState())
            }

            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                val hasNet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                updateOnlineState(hasNet)
            }
        }
        registeredCallback = callback
        runCatching {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(request, callback)
        }.onFailure {
            started.set(false)
            registeredCallback = null
        }
    }

    fun stop() {
        if (!started.compareAndSet(true, false)) return
        val cb = registeredCallback
        registeredCallback = null
        if (cb != null) {
            runCatching { connectivityManager?.unregisterNetworkCallback(cb) }
        }
    }

    fun addOnReconnectListener(listener: () -> Unit) {
        reconnectListeners.addIfAbsent(listener)
    }

    fun removeOnReconnectListener(listener: () -> Unit) {
        reconnectListeners.remove(listener)
    }

    fun refreshStatus(): Boolean {
        val online = readCurrentOnlineState()
        updateOnlineState(online)
        return online
    }

    fun updateOnlineState(online: Boolean) {
        val wasOnline = _isOnline.value
        _isOnline.value = online
        if (!wasOnline && online) {
            reconnectPolicy.reset()
            reconnectListeners.forEach { listener -> runCatching { listener.invoke() } }
        }
    }

    private fun readCurrentOnlineState(): Boolean {
        val cm = connectivityManager ?: return true
        return runCatching {
            val active = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(active) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(true)
    }
}
