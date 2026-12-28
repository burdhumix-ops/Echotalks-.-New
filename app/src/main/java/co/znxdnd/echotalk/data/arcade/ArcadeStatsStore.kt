package co.znxdnd.echotalk.data.arcade

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import co.znxdnd.echotalk.data.remote.SupabaseClientProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import java.util.UUID

private val Context.arcadeStatsDataStore: DataStore<Preferences> by preferencesDataStore(name = "echotalk_arcade_stats")

@Serializable
data class ArcadeMatchRecord(
    val id: String = UUID.randomUUID().toString(),
    val gameId: String,
    val gameTitle: String,
    val opponentName: String,
    val outcome: String, // "win", "loss", "draw"
    val eloDelta: Int,
    val timestampMillis: Long = System.currentTimeMillis()
)

@Serializable
data class ArcadePlayerStats(
    val gamesPlayed: Int = 0,
    val wins: Int = 0,
    val losses: Int = 0,
    val draws: Int = 0,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val eloRating: Int = 1200,
    val recentMatches: List<ArcadeMatchRecord> = emptyList()
) {
    val winRatePercent: Int
        get() = if (gamesPlayed == 0) 0 else ((wins.toDouble() / gamesPlayed) * 100).toInt()

    val rankTitle: String
        get() = when {
            eloRating >= 1800 -> "Grandmaster"
            eloRating >= 1600 -> "Master"
            eloRating >= 1450 -> "Tactician"
            eloRating >= 1300 -> "Challenger"
            else -> "Apprentice"
        }
}

class ArcadeStatsStore private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _stats = MutableStateFlow(ArcadePlayerStats())
    val stats: StateFlow<ArcadePlayerStats> = _stats.asStateFlow()

    init {
        scope.launch {
            val prefs = runCatching { appContext.arcadeStatsDataStore.data.first() }.getOrNull()
            _stats.value = decode(prefs?.get(KEY_STATS))
        }
    }

    fun recordOutcome(
        gameId: String,
        gameTitle: String,
        opponentName: String,
        outcome: String // "win", "loss", "draw"
    ) {
        val cur = _stats.value
        val eloDelta = when (outcome) {
            "win" -> 25
            "loss" -> -18
            else -> 4
        }
        val nextElo = (cur.eloRating + eloDelta).coerceAtLeast(600)
        val nextWins = if (outcome == "win") cur.wins + 1 else cur.wins
        val nextLosses = if (outcome == "loss") cur.losses + 1 else cur.losses
        val nextDraws = if (outcome == "draw") cur.draws + 1 else cur.draws
        val nextStreak = if (outcome == "win") cur.currentStreak + 1 else 0
        val nextBestStreak = maxOf(cur.bestStreak, nextStreak)

        val record = ArcadeMatchRecord(
            gameId = gameId,
            gameTitle = gameTitle,
            opponentName = opponentName,
            outcome = outcome,
            eloDelta = eloDelta
        )
        val nextRecent = (listOf(record) + cur.recentMatches).take(20)

        val updated = cur.copy(
            gamesPlayed = cur.gamesPlayed + 1,
            wins = nextWins,
            losses = nextLosses,
            draws = nextDraws,
            currentStreak = nextStreak,
            bestStreak = nextBestStreak,
            eloRating = nextElo,
            recentMatches = nextRecent
        )
        _stats.value = updated
        persist(updated)
    }

    fun resetStats() {
        val fresh = ArcadePlayerStats()
        _stats.value = fresh
        persist(fresh)
    }

    suspend fun syncFromFirestore(userId: String) {
        val remote = co.znxdnd.echotalk.data.remote.UserProgressFirestoreSync
            .loadArcadeStats(userId)
            .getOrNull() ?: return
        val merged = co.znxdnd.echotalk.data.remote.UserProgressFirestoreSync
            .mergeArcadeStats(_stats.value, remote)
        if (merged != _stats.value) {
            _stats.value = merged
            persistLocal(merged)
        }
    }

    private fun persist(stats: ArcadePlayerStats) {
        persistLocal(stats)
        val uid = runCatching {
            com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
        }.getOrNull()?.takeIf { it.isNotBlank() }
        if (uid != null) {
            scope.launch {
                co.znxdnd.echotalk.data.remote.UserProgressFirestoreSync.saveArcadeStats(uid, stats)
            }
        }
    }

    private fun persistLocal(stats: ArcadePlayerStats) {
        scope.launch {
            runCatching {
                appContext.arcadeStatsDataStore.edit { prefs ->
                    prefs[KEY_STATS] = SupabaseClientProvider.json.encodeToString(stats)
                }
            }
        }
    }

    private fun decode(raw: String?): ArcadePlayerStats {
        if (raw.isNullOrBlank()) return ArcadePlayerStats()
        return runCatching {
            SupabaseClientProvider.json.decodeFromString<ArcadePlayerStats>(raw)
        }.getOrDefault(ArcadePlayerStats())
    }

    companion object {
        private val KEY_STATS = stringPreferencesKey("arcade_player_stats_json")

        @Volatile
        private var instance: ArcadeStatsStore? = null

        fun getInstance(context: Context): ArcadeStatsStore =
            instance ?: synchronized(this) {
                instance ?: ArcadeStatsStore(context).also { instance = it }
            }
    }
}
