package co.znxdnd.echotalk.data.remote

import android.util.Log
import androidx.annotation.Keep
import co.znxdnd.echotalk.data.arcade.ArcadePlayerStats
import co.znxdnd.echotalk.di.DatabaseModule
import co.znxdnd.echotalk.navigation.custom.NavBarStyle
import co.znxdnd.echotalk.navigation.custom.NavItemPref
import co.znxdnd.echotalk.navigation.custom.NavLabelMode
import co.znxdnd.echotalk.navigation.custom.NavLayoutPref
import co.znxdnd.echotalk.navigation.custom.NavSize
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class SyncedNavLayoutDoc(
    val userId: String = "",
    val size: String = "MEDIUM",
    val style: String = "DOCKED",
    val labelMode: String = "AUTO",
    val itemIds: List<String> = emptyList(),
    val visibleIds: List<String> = emptyList(),
    val iconKeys: Map<String, String> = emptyMap(),
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SyncedArcadeStatsDoc(
    val userId: String = "",
    val gamesPlayed: Int = 0,
    val wins: Int = 0,
    val losses: Int = 0,
    val draws: Int = 0,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val eloRating: Int = 1200,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SyncedPersonalizationDoc(
    val userId: String = "",
    val activeCustomThemeId: String = "",
    val activeCuratedFontId: String = "system_default",
    val densityId: String = "standard",
    val cornerRadiusId: String = "rounded",
    val animationLevelId: String = "normal",
    val updatedAt: Timestamp? = null
)

/**
 * Offline-first Firestore sync for user-scoped preferences and Arcade progress.
 * Uses the named database initialized with PersistentCacheSettings in [DatabaseModule],
 * scoping every document under `/users/{userId}/preferences/{prefId}`.
 * Private DMs and room chat logs are never written here.
 */
object UserProgressFirestoreSync {

    private const val TAG = "UserProgressSync"
    const val PREF_NAV_LAYOUT = "nav_layout"
    const val PREF_ARCADE_STATS = "arcade_stats"
    const val PREF_PERSONALIZATION = "personalization"

    private fun currentUid(): String? = try {
        FirebaseAuth.getInstance().currentUser?.uid?.takeIf { it.isNotBlank() }
    } catch (_: Throwable) {
        null
    }

    private fun requireAuthorizedDb(expectedUserId: String, firestoreOverride: FirebaseFirestore?): Result<FirebaseFirestore> {
        if (expectedUserId.isBlank()) {
            return Result.failure(IllegalArgumentException("user_id_required"))
        }
        val activeUid = currentUid()
        if (firestoreOverride == null && activeUid != expectedUserId) {
            return Result.failure(SecurityException("auth_owner_mismatch"))
        }
        val db = firestoreOverride ?: DatabaseModule.getInstanceOrNull()
            ?: return Result.failure(IllegalStateException("firestore_unavailable"))
        return Result.success(db)
    }

    private fun prefDocRef(db: FirebaseFirestore, userId: String, prefId: String) =
        db.collection("users").document(userId).collection("preferences").document(prefId)

    suspend fun saveNavLayout(
        userId: String,
        layout: NavLayoutPref,
        firestoreOverride: FirebaseFirestore? = null
    ): Result<Unit> {
        val db = requireAuthorizedDb(userId, firestoreOverride).getOrElse { return Result.failure(it) }
        val payload = buildNavLayoutPayload(userId, layout)
        return runSafeWrite(PREF_NAV_LAYOUT) {
            prefDocRef(db, userId, PREF_NAV_LAYOUT).set(payload, SetOptions.merge()).await()
        }
    }

    suspend fun loadNavLayout(
        userId: String,
        firestoreOverride: FirebaseFirestore? = null
    ): Result<NavLayoutPref?> {
        val db = requireAuthorizedDb(userId, firestoreOverride).getOrElse { return Result.failure(it) }
        return try {
            val snapshot = prefDocRef(db, userId, PREF_NAV_LAYOUT).get().await()
            Result.success(parseNavLayout(snapshot))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logSyncError("load_nav_layout_failed", e)
            Result.failure(e)
        }
    }

    suspend fun saveArcadeStats(
        userId: String,
        stats: ArcadePlayerStats,
        firestoreOverride: FirebaseFirestore? = null
    ): Result<Unit> {
        val db = requireAuthorizedDb(userId, firestoreOverride).getOrElse { return Result.failure(it) }
        val payload = buildArcadeStatsPayload(userId, stats)
        return runSafeWrite(PREF_ARCADE_STATS) {
            prefDocRef(db, userId, PREF_ARCADE_STATS).set(payload, SetOptions.merge()).await()
        }
    }

    suspend fun loadArcadeStats(
        userId: String,
        firestoreOverride: FirebaseFirestore? = null
    ): Result<ArcadePlayerStats?> {
        val db = requireAuthorizedDb(userId, firestoreOverride).getOrElse { return Result.failure(it) }
        return try {
            val snapshot = prefDocRef(db, userId, PREF_ARCADE_STATS).get().await()
            Result.success(parseArcadeStats(snapshot))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logSyncError("load_arcade_stats_failed", e)
            Result.failure(e)
        }
    }

    suspend fun savePersonalization(
        userId: String,
        doc: SyncedPersonalizationDoc,
        firestoreOverride: FirebaseFirestore? = null
    ): Result<Unit> {
        val db = requireAuthorizedDb(userId, firestoreOverride).getOrElse { return Result.failure(it) }
        val payload = buildPersonalizationPayload(userId, doc)
        return runSafeWrite(PREF_PERSONALIZATION) {
            prefDocRef(db, userId, PREF_PERSONALIZATION).set(payload, SetOptions.merge()).await()
        }
    }

    suspend fun loadPersonalization(
        userId: String,
        firestoreOverride: FirebaseFirestore? = null
    ): Result<SyncedPersonalizationDoc?> {
        val db = requireAuthorizedDb(userId, firestoreOverride).getOrElse { return Result.failure(it) }
        return try {
            val snapshot = prefDocRef(db, userId, PREF_PERSONALIZATION).get().await()
            Result.success(parsePersonalization(snapshot))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logSyncError("load_personalization_failed", e)
            Result.failure(e)
        }
    }

    internal fun buildNavLayoutPayload(userId: String, layout: NavLayoutPref): Map<String, Any> {
        val safeItems = layout.items.take(20)
        return mapOf(
            "userId" to userId,
            "size" to layout.navSize().name,
            "style" to layout.navBarStyle().name,
            "labelMode" to layout.navLabelMode().name,
            "itemIds" to safeItems.map { it.id.take(40) },
            "visibleIds" to safeItems.filter { it.visible }.map { it.id.take(40) },
            "iconKeys" to safeItems.associate { it.id.take(40) to it.iconKey.take(40) },
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    internal fun parseNavLayout(snapshot: DocumentSnapshot): NavLayoutPref? {
        if (!snapshot.exists()) return null
        val data = snapshot.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
        val size = (data["size"] as? String)?.takeIf { s -> NavSize.entries.any { it.name == s } } ?: NavSize.MEDIUM.name
        val style = (data["style"] as? String)?.takeIf { s -> NavBarStyle.entries.any { it.name == s } } ?: NavBarStyle.DOCKED.name
        val labelMode = (data["labelMode"] as? String)?.takeIf { s -> NavLabelMode.entries.any { it.name == s } } ?: NavLabelMode.AUTO.name
        val itemIds = (data["itemIds"] as? List<*>)?.mapNotNull { it as? String }?.distinct().orEmpty()
        val visibleIds = (data["visibleIds"] as? List<*>)?.mapNotNull { it as? String }?.toSet().orEmpty()
        val iconKeys = (data["iconKeys"] as? Map<*, *>)?.entries
            ?.mapNotNull { (k, v) -> if (k is String && v is String) k to v else null }
            ?.toMap()
            .orEmpty()
        val items = itemIds.map { id ->
            NavItemPref(
                id = id,
                visible = id == "settings" || id in visibleIds,
                iconKey = iconKeys[id] ?: "filled"
            )
        }
        return NavLayoutPref(size = size, items = items, style = style, labelMode = labelMode)
    }

    internal fun buildArcadeStatsPayload(userId: String, stats: ArcadePlayerStats): Map<String, Any> {
        return mapOf(
            "userId" to userId,
            "gamesPlayed" to stats.gamesPlayed.coerceIn(0, 1_000_000),
            "wins" to stats.wins.coerceIn(0, 1_000_000),
            "losses" to stats.losses.coerceIn(0, 1_000_000),
            "draws" to stats.draws.coerceIn(0, 1_000_000),
            "currentStreak" to stats.currentStreak.coerceIn(0, 100_000),
            "bestStreak" to stats.bestStreak.coerceIn(0, 100_000),
            "eloRating" to stats.eloRating.coerceIn(600, 5_000),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    internal fun parseArcadeStats(snapshot: DocumentSnapshot): ArcadePlayerStats? {
        if (!snapshot.exists()) return null
        val data = snapshot.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
        return ArcadePlayerStats(
            gamesPlayed = (data["gamesPlayed"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0,
            wins = (data["wins"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0,
            losses = (data["losses"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0,
            draws = (data["draws"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0,
            currentStreak = (data["currentStreak"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0,
            bestStreak = (data["bestStreak"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0,
            eloRating = (data["eloRating"] as? Number)?.toInt()?.coerceIn(600, 5_000) ?: 1200
        )
    }

    internal fun buildPersonalizationPayload(userId: String, doc: SyncedPersonalizationDoc): Map<String, Any> {
        return mapOf<String, Any?>(
            "userId" to userId,
            "activeCustomThemeId" to doc.activeCustomThemeId.take(80),
            "activeCuratedFontId" to doc.activeCuratedFontId.take(40),
            "densityId" to doc.densityId.take(30),
            "cornerRadiusId" to doc.cornerRadiusId.take(30),
            "animationLevelId" to doc.animationLevelId.take(30),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }.mapValues { it.value!! }
    }

    internal fun parsePersonalization(snapshot: DocumentSnapshot): SyncedPersonalizationDoc? {
        if (!snapshot.exists()) return null
        val data = snapshot.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
        return SyncedPersonalizationDoc(
            userId = data["userId"] as? String ?: "",
            activeCustomThemeId = data["activeCustomThemeId"] as? String ?: "",
            activeCuratedFontId = data["activeCuratedFontId"] as? String ?: "system_default",
            densityId = data["densityId"] as? String ?: "standard",
            cornerRadiusId = data["cornerRadiusId"] as? String ?: "rounded",
            animationLevelId = data["animationLevelId"] as? String ?: "normal",
            updatedAt = data["updatedAt"] as? Timestamp
        )
    }

    internal fun mergeArcadeStats(local: ArcadePlayerStats, remote: ArcadePlayerStats): ArcadePlayerStats {
        return if (remote.gamesPlayed > local.gamesPlayed) {
            remote.copy(recentMatches = local.recentMatches)
        } else if (remote.gamesPlayed == local.gamesPlayed && remote.bestStreak > local.bestStreak) {
            local.copy(bestStreak = remote.bestStreak)
        } else {
            local
        }
    }

    private suspend fun runSafeWrite(prefId: String, block: suspend () -> Unit): Result<Unit> {
        return try {
            block()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logSyncError("write_${prefId}_failed", e)
            Result.failure(e)
        }
    }

    private fun logSyncError(code: String, error: Exception) {
        Log.w(TAG, "$code (${error.javaClass.simpleName})")
    }
}
