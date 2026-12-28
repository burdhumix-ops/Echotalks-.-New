package co.znxdnd.echotalk.utils

import android.content.Context
import android.util.Log
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withTimeout
import java.util.concurrent.ConcurrentHashMap

data class OperationConfig(
    val operationKey: String,
    val requiresConfirmation: Boolean = false,
    val isConfirmed: Boolean = true,
    val maxRetries: Int = 3,
    val validator: (() -> ValidationResult)? = null,
    val postVerification: ((Any?) -> Boolean)? = null
)

/**
 * OperationManager: Reliability orchestrator that coordinates pre-validation, concurrency locks,
 * destructive operation guards, exponential backoff execution, and health monitoring.
 */
class OperationManager private constructor(private val context: Context) {

    companion object {
        private const val TAG = "OperationManager"

        @Volatile
        private var instance: OperationManager? = null

        fun getInstance(context: Context): OperationManager {
            return instance ?: synchronized(this) {
                instance ?: OperationManager(context.applicationContext).also { instance = it }
            }
        }
    }

    private val healthMonitor = AppHealthMonitor.getInstance(context)
    private val activeLocks = ConcurrentHashMap<String, Mutex>()

    suspend fun <T> executeSafely(
        config: OperationConfig,
        action: suspend () -> T
    ): Result<T> {
        val key = config.operationKey

        // 1. Destructive guard check
        if (config.requiresConfirmation && !config.isConfirmed) {
            val msg = "Operation [$key] blocked: destructive action requires explicit confirmation"
            Log.w(TAG, msg)
            return Result.failure(IllegalStateException(msg))
        }

        // 2. Pre-validation check
        config.validator?.let { validate ->
            val result = validate()
            if (result is ValidationResult.Invalid) {
                Log.w(TAG, "Pre-validation failed for [$key]: ${result.reason}")
                return Result.failure(IllegalArgumentException(result.reason))
            }
        }

        // 3. Atomic non-blocking lock acquisition (prevents TOCTOU race and permanent lock wedging)
        val mutex = activeLocks.computeIfAbsent(key) { Mutex() }
        if (!mutex.tryLock()) {
            Log.w(TAG, "Operation [$key] is already executing. Duplicate request suppressed.")
            return Result.failure(IllegalStateException("Operation is already in progress"))
        }

        return try {
            val recoveryResult = withTimeout(30_000L) {
                ErrorRecoveryManager.executeWithRetry(
                    maxAttempts = config.maxRetries,
                    operationName = key
                ) {
                    action()
                }
            }

            recoveryResult.fold(
                onSuccess = { value ->
                    // 4. Post-execution verification
                    val verified = config.postVerification?.invoke(value) ?: true
                    if (verified) {
                        healthMonitor.recordOperation(true, key)
                        Result.success(value)
                    } else {
                        val verificationError = IllegalStateException("Post-execution verification failed for [$key]")
                        healthMonitor.recordOperation(false, key)
                        Result.failure(verificationError)
                    }
                },
                onFailure = { exception ->
                    healthMonitor.recordException(key, exception)
                    Result.failure(exception)
                }
            )
        } catch (t: Throwable) {
            if (t is kotlinx.coroutines.TimeoutCancellationException) {
                val timeoutErr = IllegalStateException("Operation timed out. Please try again.", t)
                healthMonitor.recordException(key, timeoutErr)
                Result.failure(timeoutErr)
            } else if (t is kotlinx.coroutines.CancellationException) {
                throw t
            } else {
                healthMonitor.recordException(key, t)
                Result.failure(t)
            }
        } finally {
            mutex.unlock()
        }
    }
}
