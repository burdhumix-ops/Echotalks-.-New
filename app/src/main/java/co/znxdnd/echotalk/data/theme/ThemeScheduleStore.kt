package co.znxdnd.echotalk.data.theme

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import co.znxdnd.echotalk.utils.AppDispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.LocalTime

private val Context.themeScheduleDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "echotalk_theme_schedule",
    scope = CoroutineScope(SupervisorJob() + AppDispatchers.io)
)

data class ThemeScheduleState(
    val enabled: Boolean = false,
    val darkStartMinutes: Int = ThemeScheduleRules.toMinutes(21, 0),
    val lightStartMinutes: Int = ThemeScheduleRules.toMinutes(7, 0),
    val suppressedOnDate: String? = null
) {
    fun shouldBeDarkNow(
        todayIso: String = LocalDate.now().toString(),
        nowTime: LocalTime = LocalTime.now()
    ): Boolean? {
        if (!enabled) return null
        if (suppressedOnDate == todayIso) return null
        val nowMinutes = ThemeScheduleRules.toMinutes(nowTime.hour, nowTime.minute)
        return ThemeScheduleRules.isDarkAt(nowMinutes, darkStartMinutes, lightStartMinutes)
    }
}

class ThemeScheduleStore private constructor(private val context: Context) {

    private val appContext = context.applicationContext

    companion object {
        private val KEY_ENABLED = booleanPreferencesKey("schedule_enabled")
        private val KEY_DARK_START = intPreferencesKey("dark_start_minutes")
        private val KEY_LIGHT_START = intPreferencesKey("light_start_minutes")
        private val KEY_SUPPRESSED_DATE = stringPreferencesKey("suppressed_date")

        @Volatile
        private var instance: ThemeScheduleStore? = null

        fun getInstance(context: Context): ThemeScheduleStore =
            instance ?: synchronized(this) {
                instance ?: ThemeScheduleStore(context).also { instance = it }
            }
    }

    val stateFlow: Flow<ThemeScheduleState> =
        appContext.themeScheduleDataStore.data.map { prefs ->
            ThemeScheduleState(
                enabled = prefs[KEY_ENABLED] ?: false,
                darkStartMinutes = prefs[KEY_DARK_START] ?: ThemeScheduleRules.toMinutes(21, 0),
                lightStartMinutes = prefs[KEY_LIGHT_START] ?: ThemeScheduleRules.toMinutes(7, 0),
                suppressedOnDate = prefs[KEY_SUPPRESSED_DATE]
            )
        }

    suspend fun getState(): ThemeScheduleState = stateFlow.first()

    suspend fun setSchedule(
        enabled: Boolean,
        darkStartMinutes: Int,
        lightStartMinutes: Int
    ) {
        appContext.themeScheduleDataStore.edit { prefs ->
            prefs[KEY_ENABLED] = enabled
            prefs[KEY_DARK_START] = darkStartMinutes
            prefs[KEY_LIGHT_START] = lightStartMinutes
            prefs.remove(KEY_SUPPRESSED_DATE)
        }
    }

    /** Called when the person manually switches theme so the schedule pauses for the rest of today. */
    suspend fun suppressForToday(todayIso: String = LocalDate.now().toString()) {
        val current = getState()
        if (!current.enabled) return
        appContext.themeScheduleDataStore.edit { prefs ->
            prefs[KEY_SUPPRESSED_DATE] = todayIso
        }
    }

    suspend fun clearForSessionEnd() {
        appContext.themeScheduleDataStore.edit { it.clear() }
    }
}
