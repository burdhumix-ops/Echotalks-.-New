package co.znxdnd.echotalk.data.local

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import co.znxdnd.echotalk.BuildConfig
import co.znxdnd.echotalk.utils.AppDispatchers
import co.znxdnd.echotalk.utils.ResilienceGuardian
import co.znxdnd.echotalk.worker.SyncWorker
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

enum class SyncState {
    IDLE,
    SYNCING,
    SUCCESS,
    ERROR
}

enum class ConflictStrategy {
    SERVER_WINS,
    CLIENT_WINS,
    LATEST_TIMESTAMP_WINS
}

data class QueuedOperation(
    val id: String,
    val operationType: String,
    val payload: String,
    val timestamp: Long,
    val status: String = "PENDING",
    val retryCount: Int = 0
)

/**
 * SyncManager: Coordinates offline synchronization, WorkManager job dispatch,
 * server timestamp conflict resolution, and sync status observation.
 */
class SyncManager private constructor(private val context: Context) {

    companion object {
        private const val TAG = "SyncManager"
        private const val PREFS_NAME = "echotalk_sync_prefs"
        private const val KEY_LAST_SYNC_TIME = "last_sync_timestamp"

        @Volatile
        private var instance: SyncManager? = null

        fun getInstance(context: Context): SyncManager {
            return instance ?: synchronized(this) {
                instance ?: SyncManager(context.applicationContext).also { instance = it }
            }
        }
    }

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(
        SupervisorJob() + AppDispatchers.io + ResilienceGuardian.safeScopeExceptionHandler(TAG)
    )
    private val queueManager = OfflineQueueManager.getInstance(context)

    private val _syncState = MutableStateFlow(SyncState.IDLE)
    val syncState: StateFlow<SyncState> = _syncState.asStateFlow()

    private val _lastSyncTimestamp = MutableStateFlow(prefs.getLong(KEY_LAST_SYNC_TIME, 0L))
    val lastSyncTimestamp: StateFlow<Long> = _lastSyncTimestamp.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val syncInProgress = AtomicBoolean(false)
    private val sessionGeneration = AtomicInteger(0)
    @Volatile
    private var activeSyncJob: Job? = null

    val pendingCount: Flow<Int> = queueManager.pendingTasks.map { it.size }.distinctUntilChanged()

    init {
        // Schedule WorkManager periodic sync and quiet experience refresh in background (deduplicated)
        try {
            co.znxdnd.echotalk.worker.BackgroundTaskCoordinator.initializeBackgroundSchedules(context)
        } catch (t: Throwable) {
            Log.w(TAG, "WorkManager periodic sync setup fallback: ${t.message}")
        }
    }

    fun triggerSyncNow() {
        if (!syncInProgress.compareAndSet(false, true)) return
        val generation = sessionGeneration.get()
        _syncState.value = SyncState.SYNCING
        _lastError.value = null

        activeSyncJob = scope.launch {
            try {
                try {
                    SyncWorker.enqueueImmediateSync(context)
                } catch (t: Throwable) {
                    Log.w(TAG, "SyncWorker immediate queue fallback: ${t.message}")
                }

                if (sessionGeneration.get() != generation) return@launch

                if (!co.znxdnd.echotalk.data.remote.SupabaseConfig.isConfigured) {
                    if (sessionGeneration.get() == generation) {
                        _lastError.value = "Supabase backend not configured yet"
                        _syncState.value = SyncState.IDLE
                    }
                    return@launch
                }

                if (!queueManager.isConnected.value) {
                    if (sessionGeneration.get() == generation) {
                        _lastError.value = "Offline — pending messages remain queued"
                        _syncState.value = SyncState.ERROR
                    }
                    return@launch
                }

                val count = queueManager.flushQueue()
                val remaining = queueManager.getRetryableCount()
                if (sessionGeneration.get() != generation) return@launch
                if (remaining == 0) {
                    val now = System.currentTimeMillis()
                    _lastSyncTimestamp.value = now
                    prefs.edit().putLong(KEY_LAST_SYNC_TIME, now).apply()
                    _syncState.value = SyncState.SUCCESS
                    if (BuildConfig.DEBUG) {
                        Log.d(TAG, "Sync finished: $count operations processed at $now")
                    }
                } else {
                    _lastError.value = "$remaining queued item(s) still waiting to sync"
                    _syncState.value = SyncState.ERROR
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                ResilienceGuardian.reportNonFatal(TAG, e)
                if (sessionGeneration.get() == generation) {
                    _lastError.value = e.message ?: "Unknown sync error"
                    _syncState.value = SyncState.ERROR
                }
            } finally {
                if (sessionGeneration.get() == generation) {
                    syncInProgress.set(false)
                    activeSyncJob = null
                }
            }
        }
    }

    /**
     * Resolves potential data conflict based on server and client timestamps.
     */
    fun resolveConflict(
        clientTimestamp: Long,
        serverTimestamp: Long,
        strategy: ConflictStrategy = ConflictStrategy.LATEST_TIMESTAMP_WINS
    ): Boolean {
        return when (strategy) {
            ConflictStrategy.SERVER_WINS -> false // Server wins, ignore client
            ConflictStrategy.CLIENT_WINS -> true  // Client overrides
            ConflictStrategy.LATEST_TIMESTAMP_WINS -> clientTimestamp >= serverTimestamp
        }
    }

    fun clearForSessionEnd() {
        sessionGeneration.incrementAndGet()
        activeSyncJob?.cancel()
        activeSyncJob = null
        syncInProgress.set(false)
        prefs.edit().remove(KEY_LAST_SYNC_TIME).apply()
        _lastSyncTimestamp.value = 0L
        _syncState.value = SyncState.IDLE
        _lastError.value = null
    }
}
