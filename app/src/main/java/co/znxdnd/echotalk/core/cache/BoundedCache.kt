package co.znxdnd.echotalk.core.cache

import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ceil

/**
 * Contract for in-memory caches managed by EchoMemoryGuard during memory pressure events.
 */
interface Trimmable {
    fun trimToRatio(ratio: Float)
    fun clearAll()
    fun cacheSize(): Int
}

/**
 * Thread-safe bounded LRU cache that automatically evicts the least recently used entry
 * once capacity exceeds [maxEntries] and responds cleanly to memory pressure trims.
 */
class BoundedCache<K : Any, V : Any>(
    val maxEntries: Int
) : Trimmable {

    init {
        require(maxEntries > 0) { "maxEntries must be positive" }
    }

    private val lock = Any()
    private val map = object : LinkedHashMap<K, V>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean {
            return size > maxEntries
        }
    }

    fun get(key: K): V? = synchronized(lock) { map[key] }

    fun put(key: K, value: V): V? = synchronized(lock) { map.put(key, value) }

    fun remove(key: K): V? = synchronized(lock) { map.remove(key) }

    fun containsKey(key: K): Boolean = synchronized(lock) { map.containsKey(key) }

    fun keysSnapshot(): List<K> = synchronized(lock) { map.keys.toList() }

    override fun cacheSize(): Int = synchronized(lock) { map.size }

    override fun trimToRatio(ratio: Float) {
        val clamped = ratio.coerceIn(0f, 1f)
        synchronized(lock) {
            if (clamped <= 0f) {
                map.clear()
                return
            }
            val target = ceil(map.size * clamped).toInt().coerceAtLeast(0)
            val iterator = map.entries.iterator()
            while (map.size > target && iterator.hasNext()) {
                iterator.next()
                iterator.remove()
            }
        }
    }

    override fun clearAll() {
        synchronized(lock) {
            map.clear()
        }
    }
}

/**
 * Central registry tracking all trimmable in-memory caches for coordinated low-memory trimming
 * and zero-PII diagnostic metrics.
 */
object CacheRegistry {
    private val caches = ConcurrentHashMap<String, Trimmable>()

    fun register(name: String, cache: Trimmable) {
        caches[name] = cache
    }

    fun unregister(name: String) {
        caches.remove(name)
    }

    fun trimAll(ratio: Float) {
        caches.values.forEach { it.trimToRatio(ratio) }
    }

    fun clearAll() {
        caches.values.forEach { it.clearAll() }
    }

    fun snapshotStats(): Map<String, Int> =
        caches.mapValues { (_, cache) -> cache.cacheSize() }

    fun totalEntries(): Int = caches.values.sumOf { it.cacheSize() }
}
