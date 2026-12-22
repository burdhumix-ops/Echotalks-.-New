package co.znxdnd.echotalk.media

import java.util.concurrent.CopyOnWriteArraySet

/**
 * Lightweight single-audio coordinator ensuring ambient soundscapes, voice notes,
 * editor previews, and music playback never play simultaneously on top of each other.
 */
object SingleAudioCoordinator {
    enum class AudioOwner {
        MUSIC,
        AMBIENT,
        VOICE_NOTE,
        EDITOR_PREVIEW
    }

    fun interface PauseCallback {
        fun onPauseForOtherAudio(newOwner: AudioOwner)
    }

    private val callbacks = CopyOnWriteArraySet<Pair<AudioOwner, PauseCallback>>()

    fun register(owner: AudioOwner, callback: PauseCallback): Pair<AudioOwner, PauseCallback> {
        val token = owner to callback
        callbacks.add(token)
        return token
    }

    fun unregister(token: Pair<AudioOwner, PauseCallback>) {
        callbacks.remove(token)
    }

    fun claim(owner: AudioOwner) {
        for ((registeredOwner, callback) in callbacks) {
            if (registeredOwner != owner) {
                runCatching { callback.onPauseForOtherAudio(owner) }
            }
        }
    }

    fun resetForTests() {
        callbacks.clear()
    }
}
