package co.znxdnd.echotalk

import co.znxdnd.echotalk.navigation.custom.NavItemPref
import co.znxdnd.echotalk.navigation.custom.NavLayoutPref
import co.znxdnd.echotalk.ui.components.part6.CustomizationKeys
import co.znxdnd.echotalk.ui.components.part6.CustomizationStore
import co.znxdnd.echotalk.ui.components.part6.InMemoryLocalKeyValue
import co.znxdnd.echotalk.ui.components.part6.PreferenceSync
import co.znxdnd.echotalk.ui.components.part6.mergeExtra
import co.znxdnd.echotalk.utils.AppDispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PersistenceTest {
    @Test
    fun mergeExtraPreservesUnrelatedKeys() {
        val existing = buildJsonObject {
            put("existing_flag", true)
            put("theme_note", "obsidian")
        }
        val merged = mergeExtra(existing, mapOf(CustomizationKeys.NAV_LAYOUT to JsonPrimitive("v2")))
        assertEquals(JsonPrimitive(true), merged["existing_flag"])
        assertEquals(JsonPrimitive("obsidian"), merged["theme_note"])
        assertEquals(JsonPrimitive("v2"), merged[CustomizationKeys.NAV_LAYOUT])
    }

    @Test
    fun writesLocalImmediatelyDebouncesRemoteAndKeepsLocalOnFailure() = runTest {
        val testDispatcher = StandardTestDispatcher(testScheduler)
        AppDispatchers.setForTesting(testDispatcher)
        try {
            val local = InMemoryLocalKeyValue()
            val calls = mutableListOf<Map<String, JsonElement>>()
            var shouldFail = true
            val fakeRemote = object : PreferenceSync {
                override suspend fun merge(updates: Map<String, JsonElement>): Result<Unit> {
                    calls.add(updates)
                    return if (shouldFail) Result.failure(RuntimeException("offline")) else Result.success(Unit)
                }

                override suspend fun pull(): Result<JsonObject?> = Result.success(null)
            }

            val store = CustomizationStore(
                scope = backgroundScope,
                local = local,
                remote = fakeRemote
            )
            val layout = NavLayoutPref(
                size = "LARGE",
                items = listOf(NavItemPref("profile"), NavItemPref("dms"), NavItemPref("settings"))
            )

            store.saveNavLayout(layout)
            assertNotNull(local.get(CustomizationKeys.NAV_LAYOUT))
            assertEquals(layout, store.loadNavLayout())

            // Before 600ms debounce, no remote call is sent.
            advanceTimeBy(300L)
            runCurrent()
            assertTrue(calls.isEmpty())

            // Past 600ms debounce, first remote call fails but local value stays intact.
            advanceTimeBy(400L)
            runCurrent()
            assertEquals(1, calls.size)
            assertEquals(layout, store.loadNavLayout())

            // Next save triggers a retry with pending keys once remote recovers.
            shouldFail = false
            store.save(CustomizationKeys.WEATHER_EFFECTS, JsonPrimitive("{}"))
            advanceTimeBy(700L)
            runCurrent()
            assertEquals(2, calls.size)
            assertTrue(calls.last().containsKey(CustomizationKeys.NAV_LAYOUT))
            assertTrue(calls.last().containsKey(CustomizationKeys.WEATHER_EFFECTS))
        } finally {
            AppDispatchers.resetForTesting()
        }
    }
}
