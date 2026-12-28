package co.znxdnd.echotalk.companion.story

import android.content.Context
import android.util.Log
import co.znxdnd.echotalk.data.local.SettingsDataStore
import co.znxdnd.echotalk.di.DatabaseModule
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await

/**
 * Persists Aiden story state in device DataStore and syncs account preferences offline-first
 * under /users/{uid}/preferences/aiden_story when signed in.
 */
class AidenStoryStore private constructor(private val context: Context) {

    private val dataStore = SettingsDataStore.getInstance(context)

    suspend fun evaluateCurrentStage(nowMillis: Long = System.currentTimeMillis()): AidenStage {
        val settings = dataStore.settingsFlow.first()
        return AidenStory.stageFor(
            startedAtMillis = settings.aidenStoryStartedAtMillis,
            nowMillis = nowMillis,
            grownAlready = settings.aidenGrownAlready,
            keepKid = settings.keepKidAiden
        )
    }

    suspend fun recordGrowthCompleted() {
        val settings = dataStore.settingsFlow.first()
        dataStore.markAidenGrownAlready()
        syncToAccount(
            startedAtMillis = settings.aidenStoryStartedAtMillis,
            grownAlready = true,
            keepKid = false
        )
    }

    suspend fun syncToAccount(
        startedAtMillis: Long,
        grownAlready: Boolean,
        keepKid: Boolean
    ): Result<Unit> {
        val uid = activeUid() ?: return Result.success(Unit)
        val db = DatabaseModule.getInstanceOrNull() ?: return Result.success(Unit)
        return try {
            val payload = mapOf(
                "userId" to uid,
                "startedAtMillis" to startedAtMillis.coerceAtLeast(0L),
                "grownAlready" to grownAlready,
                "keepKid" to (!grownAlready && keepKid),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users")
                .document(uid)
                .collection("preferences")
                .document(DOC_ID)
                .set(payload, SetOptions.merge())
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "sync_failed (${e.javaClass.simpleName})")
            Result.failure(e)
        }
    }

    suspend fun hydrateFromAccount(): Result<Unit> {
        val uid = activeUid() ?: return Result.success(Unit)
        val db = DatabaseModule.getInstanceOrNull() ?: return Result.success(Unit)
        return try {
            val snapshot = db.collection("users")
                .document(uid)
                .collection("preferences")
                .document(DOC_ID)
                .get()
                .await()
            if (snapshot.exists()) {
                val startedAt = (snapshot.getLong("startedAtMillis") ?: 0L).coerceAtLeast(0L)
                val grown = snapshot.getBoolean("grownAlready") ?: false
                val keepKid = snapshot.getBoolean("keepKid") ?: false
                dataStore.applyAidenStorySnapshot(startedAt, grown, keepKid)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "hydrate_failed (${e.javaClass.simpleName})")
            Result.failure(e)
        }
    }

    private fun activeUid(): String? = try {
        FirebaseAuth.getInstance().currentUser?.uid?.takeIf { it.isNotBlank() }
    } catch (_: Throwable) {
        null
    }

    companion object {
        private const val TAG = "AidenStoryStore"
        const val DOC_ID = "aiden_story"

        @Volatile
        private var instance: AidenStoryStore? = null

        fun getInstance(context: Context): AidenStoryStore {
            return instance ?: synchronized(this) {
                instance ?: AidenStoryStore(context.applicationContext).also { instance = it }
            }
        }
    }
}
