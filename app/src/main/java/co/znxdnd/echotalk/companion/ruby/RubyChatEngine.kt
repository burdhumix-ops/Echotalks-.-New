package co.znxdnd.echotalk.companion.ruby

enum class RubyIntent {
    GREETING,
    HOW_ARE_YOU,
    STORY,
    WEATHER,
    MUSIC,
    NOTEBOOK,
    THANKS,
    GOODBYE,
    HELP,
    SAFETY_CRISIS,
    ONLY_FRIEND,
    ADVICE_REQUEST,
    UNKNOWN
}

data class RubyChatReply(
    val intent: RubyIntent,
    val text: String,
    val bodyAction: String = "Idle",
    val earAction: String = "EarPerk",
    val smileOpen: Boolean = false,
    val showSafetyHelp: Boolean = false,
    val pointEvent: RubyPointEvent? = null,
    val openNotebook: Boolean = false
)

/**
 * Local scripted chat engine for Ruby (Section 12).
 * Zero network calls, zero personal-data requests, safety-first responses.
 */
object RubyChatEngine {
    const val MIN_REPLY_DELAY_MS: Long = 1_000L
    const val MAX_REPLY_DELAY_MS: Long = 2_000L

    val quickReplyChips: List<String> = listOf(
        "Say hi",
        "How are you?",
        "Tell me a story",
        "Show my notebook",
        "Play a song"
    )

    private val crisisKeywords = listOf(
        "kill myself", "suicide", "want to die", "end my life", "self harm", "self-harm",
        "hurt myself", "cut myself", "abuse", "being abused", "unsafe at home", "in danger",
        "someone is hurting me"
    )

    private val adviceKeywords = listOf(
        "medical advice", "diagnose", "prescription", "dosage", "chest pain",
        "legal advice", "sue someone", "lawyer advice",
        "financial advice", "invest my money", "crypto tip", "stock pick"
    )

    private val onlyFriendKeywords = listOf(
        "you are my only friend", "you're my only friend", "only friend",
        "no real friends", "i only have you", "be my girlfriend", "date me"
    )

    private val weatherEmojis = listOf("☀", "🌧", "🌦", "🌨", "⛈", "🌤", "☁", "🌈", "💨", "🌙")

    fun classify(rawInput: String): RubyIntent {
        val text = rawInput.trim().lowercase()
        if (text.isEmpty()) return RubyIntent.UNKNOWN
        if (crisisKeywords.any { text.contains(it) }) return RubyIntent.SAFETY_CRISIS
        if (onlyFriendKeywords.any { text.contains(it) }) return RubyIntent.ONLY_FRIEND
        if (adviceKeywords.any { text.contains(it) }) return RubyIntent.ADVICE_REQUEST
        if (weatherEmojis.any { rawInput.contains(it) } ||
            listOf("weather", "rain", "sunny", "snow", "cloudy", "storm").any { text.contains(it) }
        ) return RubyIntent.WEATHER
        if (listOf("notebook", "journal", "chapter", "replay").any { text.contains(it) }) return RubyIntent.NOTEBOOK
        if (listOf("story", "echo hill", "tale", "scene").any { text.contains(it) }) return RubyIntent.STORY
        if (listOf("song", "music", "dance", "tune", "play").any { text.contains(it) }) return RubyIntent.MUSIC
        if (listOf("how are you", "how r u", "how's it going", "mood").any { text.contains(it) }) return RubyIntent.HOW_ARE_YOU
        if (listOf("thank", "thanks", "ty").any { text.contains(it) }) return RubyIntent.THANKS
        if (listOf("bye", "goodbye", "goodnight", "good night", "see you", "later").any { text.contains(it) }) return RubyIntent.GOODBYE
        if (listOf("help", "what can you do", "who are you").any { text.contains(it) }) return RubyIntent.HELP
        if (listOf("hi", "hello", "hey", "say hi", "good morning", "yo").any { text == it || text.startsWith("$it ") || text.contains(it) }) {
            return RubyIntent.GREETING
        }
        return RubyIntent.UNKNOWN
    }

    fun reply(rawInput: String, state: RubyState, currentMood: RubyMood): RubyChatReply {
        val intent = classify(rawInput)
        return when (intent) {
            RubyIntent.SAFETY_CRISIS -> RubyChatReply(
                intent = intent,
                text = "I'm really sorry you're going through something heavy. I'm a story companion, " +
                    "so please reach out to someone who can help right away—a trusted person, local emergency " +
                    "services, or the Safety Center below.",
                bodyAction = "Idle",
                earAction = "EarDroop",
                smileOpen = false,
                showSafetyHelp = true
            )
            RubyIntent.ONLY_FRIEND -> RubyChatReply(
                intent = intent,
                text = "I'm always glad to share a calm story, though I'm just a companion character—not a real person. " +
                    "You deserve real-world friends, family, or community who can truly be there with you too.",
                bodyAction = "Idle",
                earAction = "EarPerk",
                smileOpen = false,
                pointEvent = RubyPointEvent.REPLY
            )
            RubyIntent.ADVICE_REQUEST -> RubyChatReply(
                intent = intent,
                text = "I can't give medical, legal, or financial advice since I'm a story companion. " +
                    "A qualified professional or trusted person can give you safe guidance for that.",
                bodyAction = "Idle",
                earAction = "EarDroop",
                smileOpen = false
            )
            RubyIntent.GREETING -> RubyChatReply(
                intent = intent,
                text = "Hey there! It's Ruby from Echo Hill. Feeling ${currentMood.label.lowercase()} right now.",
                bodyAction = "Wave",
                earAction = "EarPerk",
                smileOpen = true,
                pointEvent = RubyPointEvent.REPLY
            )
            RubyIntent.HOW_ARE_YOU -> RubyChatReply(
                intent = intent,
                text = "I'm feeling ${currentMood.label.lowercase()} with ${state.energy}% energy today, " +
                    "sitting near the lantern with my notebook.",
                bodyAction = "Idle",
                earAction = currentMood.defaultEarAction,
                smileOpen = currentMood != RubyMood.SLEEPY,
                pointEvent = RubyPointEvent.REPLY
            )
            RubyIntent.STORY -> {
                val chapter = RubyStory.currentChapter(state.points)
                val scene = RubyStory.nextUnreadScene(state.points, state.completedScenes) ?: chapter.scenes.first()
                RubyChatReply(
                    intent = intent,
                    text = "Chapter ${chapter.number}: ${scene.title} — ${scene.lines.joinToString(" ")}",
                    bodyAction = scene.action,
                    earAction = scene.earAction,
                    smileOpen = true,
                    pointEvent = RubyPointEvent.SCENE_COMPLETE
                )
            }
            RubyIntent.WEATHER -> RubyChatReply(
                intent = intent,
                text = "Weather noted in my Echo Hill margin! Cozy sky notes always brighten the page.",
                bodyAction = "Read",
                earAction = "EarTwitch",
                smileOpen = true,
                pointEvent = RubyPointEvent.WEATHER_EMOJI
            )
            RubyIntent.MUSIC -> RubyChatReply(
                intent = intent,
                text = "Putting on a soft hilltop vinyl track! Doing a small porch step.",
                bodyAction = if (state.settings.musicDances) "Dance" else "Idle",
                earAction = if (state.settings.musicDances) "EarFlutter" else "EarPerk",
                smileOpen = true,
                pointEvent = RubyPointEvent.SONG
            )
            RubyIntent.NOTEBOOK -> RubyChatReply(
                intent = intent,
                text = "Opening your Echo Hill notebook. ${RubyStory.unlockedChapters(state.points).size} of 6 chapters unlocked.",
                bodyAction = "Read",
                earAction = "EarPerk",
                smileOpen = true,
                openNotebook = true
            )
            RubyIntent.THANKS -> RubyChatReply(
                intent = intent,
                text = "Anytime! Glad you stopped by Echo Hill.",
                bodyAction = "Wave",
                earAction = "EarPerk",
                smileOpen = true,
                pointEvent = RubyPointEvent.REPLY
            )
            RubyIntent.GOODBYE -> RubyChatReply(
                intent = intent,
                text = "Take care! The notebook will be right here whenever you want to visit.",
                bodyAction = "Wave",
                earAction = "EarDroop",
                smileOpen = true,
                pointEvent = RubyPointEvent.REPLY
            )
            RubyIntent.HELP -> RubyChatReply(
                intent = intent,
                text = "I'm Ruby (24), your story Companion from Echo Hill. I can chat softly, share story chapters, " +
                    "note weather emojis, play a calm song step, and save your notebook locally on this device.",
                bodyAction = "Idle",
                earAction = "EarPerk",
                smileOpen = true
            )
            RubyIntent.UNKNOWN -> RubyChatReply(
                intent = intent,
                text = RubySpec.UNKNOWN_REPLY,
                bodyAction = "Idle",
                earAction = "EarTwitch",
                smileOpen = false
            )
        }
    }
}
