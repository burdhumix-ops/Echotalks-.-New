package co.znxdnd.echotalk.data.chat

/**
 * Categorized Unicode emoji catalog with keyword tags, skin-tone variants,
 * and inline emoji suggestions for the EchoTalks emoji drawer and reaction picker.
 */
data class EmojiEntry(
    val emoji: String,
    val name: String,
    val keywords: List<String>,
    val category: String,
    val supportsSkinTone: Boolean = false
)

enum class EmojiCategory(val id: String, val label: String, val iconEmoji: String) {
    RECENT("recent", "Recent", "🕒"),
    SMILEYS("smileys", "Smileys", "😀"),
    GESTURES("gestures", "Gestures", "👋"),
    HEARTS("hearts", "Hearts", "❤️"),
    ANIMALS("animals", "Animals", "🐱"),
    FOOD("food", "Food", "🍕"),
    ACTIVITIES("activities", "Activities", "⚽"),
    OBJECTS("objects", "Objects", "💡"),
    SYMBOLS("symbols", "Symbols", "✨")
}

object EmojiCatalog {

    val skinToneModifiers: List<String> = listOf(
        "",       // Default yellow
        "\uD83C\uDFFB", // Light
        "\uD83C\uDFFC", // Medium-light
        "\uD83C\uDFFD", // Medium
        "\uD83C\uDFFE", // Medium-dark
        "\uD83C\uDFFF"  // Dark
    )

    val skinToneLabels: List<String> = listOf(
        "Default", "Light", "Medium-light", "Medium", "Medium-dark", "Dark"
    )

    val defaultQuickReactions: List<String> = listOf(
        "❤️", "👍", "😂", "😮", "😢", "🔥", "🎉", "🙏", "😍", "👏", "🥰", "🤩"
    )

    val allEntries: List<EmojiEntry> = listOf(
        // Smileys
        EmojiEntry("😀", "grinning face", listOf("smile", "happy", "grin", "joy"), "smileys"),
        EmojiEntry("😃", "smiling face", listOf("smile", "happy", "cheerful"), "smileys"),
        EmojiEntry("😄", "grinning smiling eyes", listOf("smile", "laugh", "happy"), "smileys"),
        EmojiEntry("😁", "beaming face", listOf("smile", "grin", "teeth", "happy"), "smileys"),
        EmojiEntry("😆", "squinting laugh", listOf("laugh", "lol", "haha", "funny"), "smileys"),
        EmojiEntry("😂", "tears of joy", listOf("laugh", "lol", "cry", "funny", "haha"), "smileys"),
        EmojiEntry("🤣", "rolling laugh", listOf("rofl", "lol", "laugh", "funny"), "smileys"),
        EmojiEntry("😊", "blushing smile", listOf("smile", "warm", "happy", "shy"), "smileys"),
        EmojiEntry("😇", "halo smile", listOf("angel", "innocent", "good", "smile"), "smileys"),
        EmojiEntry("🙂", "slight smile", listOf("smile", "ok", "fine"), "smileys"),
        EmojiEntry("🙃", "upside down", listOf("sarcasm", "silly", "smile"), "smileys"),
        EmojiEntry("😉", "winking face", listOf("wink", "flirt", "joke"), "smileys"),
        EmojiEntry("😍", "heart eyes", listOf("love", "heart", "crush", "adore"), "smileys"),
        EmojiEntry("🥰", "smiling with hearts", listOf("love", "heart", "cute", "adore"), "smileys"),
        EmojiEntry("😘", "blowing kiss", listOf("kiss", "love", "heart", "muah"), "smileys"),
        EmojiEntry("😋", "yummy face", listOf("food", "delicious", "yum", "tasty"), "smileys"),
        EmojiEntry("😛", "tongue out", listOf("playful", "silly", "joke"), "smileys"),
        EmojiEntry("😜", "winking tongue", listOf("crazy", "silly", "joke", "wink"), "smileys"),
        EmojiEntry("🤪", "zany face", listOf("goofy", "crazy", "wild"), "smileys"),
        EmojiEntry("🤩", "star struck", listOf("wow", "amazing", "star", "excited"), "smileys"),
        EmojiEntry("🥳", "partying face", listOf("party", "birthday", "celebrate", "congrats"), "smileys"),
        EmojiEntry("😏", "smirking face", listOf("smirk", "sly", "cool"), "smileys"),
        EmojiEntry("😎", "sunglasses cool", listOf("cool", "chill", "sun", "swag"), "smileys"),
        EmojiEntry("🤓", "nerd face", listOf("smart", "study", "geek", "glasses"), "smileys"),
        EmojiEntry("🧐", "monocle face", listOf("inspect", "curious", "hmm"), "smileys"),
        EmojiEntry("🤔", "thinking face", listOf("think", "hmm", "wonder", "question"), "smileys"),
        EmojiEntry("🤭", "hand over mouth", listOf("oops", "giggle", "secret"), "smileys"),
        EmojiEntry("🤫", "shushing face", listOf("quiet", "secret", "shh"), "smileys"),
        EmojiEntry("😴", "sleeping face", listOf("sleep", "tired", "zzz", "goodnight"), "smileys"),
        EmojiEntry("😪", "sleepy face", listOf("tired", "sleepy", "nap"), "smileys"),
        EmojiEntry("😌", "relieved face", listOf("calm", "peace", "relief"), "smileys"),
        EmojiEntry("😔", "pensive face", listOf("sad", "sorry", "down"), "smileys"),
        EmojiEntry("😕", "confused face", listOf("confused", "unsure", "meh"), "smileys"),
        EmojiEntry("🙁", "slightly frowning", listOf("sad", "frown", "unhappy"), "smileys"),
        EmojiEntry("😮", "open mouth", listOf("wow", "surprise", "shock", "oh"), "smileys"),
        EmojiEntry("😲", "astonished face", listOf("shock", "wow", "amazed"), "smileys"),
        EmojiEntry("😳", "flushed face", listOf("blush", "embarrassed", "shock"), "smileys"),
        EmojiEntry("🥺", "pleading face", listOf("please", "cute", "puppy", "sad"), "smileys"),
        EmojiEntry("😢", "crying face", listOf("cry", "sad", "tear"), "smileys"),
        EmojiEntry("😭", "loudly crying", listOf("cry", "sob", "sad", "tears"), "smileys"),
        EmojiEntry("😤", "steam from nose", listOf("angry", "proud", "hmph"), "smileys"),
        EmojiEntry("😠", "angry face", listOf("angry", "mad", "upset"), "smileys"),
        EmojiEntry("😡", "pouting face", listOf("mad", "rage", "angry"), "smileys"),
        EmojiEntry("🤯", "exploding head", listOf("mindblown", "shock", "wow"), "smileys"),
        EmojiEntry("😱", "screaming face", listOf("scared", "shock", "omg"), "smileys"),
        EmojiEntry("🤗", "hugging face", listOf("hug", "care", "warm", "love"), "smileys"),
        EmojiEntry("🫡", "saluting face", listOf("salute", "respect", "yes", "ok"), "smileys"),
        EmojiEntry("🫠", "melting face", listOf("melt", "awkward", "hot", "embarrassed"), "smileys"),
        EmojiEntry("🥹", "holding back tears", listOf("touched", "proud", "grateful", "cute"), "smileys"),
        EmojiEntry("😬", "grimacing face", listOf("awkward", "yikes", "oops"), "smileys"),
        EmojiEntry("🙄", "rolling eyes", listOf("eyeroll", "annoyed", "whatever"), "smileys"),
        EmojiEntry("😴", "sleep zzz", listOf("bed", "night", "nap"), "smileys"),

        // Gestures (skin-tone supported)
        EmojiEntry("👍", "thumbs up", listOf("like", "yes", "ok", "good", "approve"), "gestures", true),
        EmojiEntry("👎", "thumbs down", listOf("dislike", "no", "bad"), "gestures", true),
        EmojiEntry("👋", "waving hand", listOf("hi", "hello", "bye", "wave"), "gestures", true),
        EmojiEntry("🙏", "folded hands", listOf("please", "thanks", "thank you", "pray", "grateful"), "gestures", true),
        EmojiEntry("👏", "clapping hands", listOf("clap", "bravo", "congrats", "applause"), "gestures", true),
        EmojiEntry("🙌", "raising hands", listOf("hooray", "praise", "celebrate", "yay"), "gestures", true),
        EmojiEntry("🤝", "handshake", listOf("deal", "agree", "meet", "thanks"), "gestures", false),
        EmojiEntry("🫶", "heart hands", listOf("love", "heart", "care", "support"), "gestures", true),
        EmojiEntry("✌️", "victory hand", listOf("peace", "two", "cool", "hi"), "gestures", true),
        EmojiEntry("🤞", "crossed fingers", listOf("luck", "hope", "wish"), "gestures", true),
        EmojiEntry("👌", "ok hand", listOf("ok", "perfect", "nice", "good"), "gestures", true),
        EmojiEntry("🤌", "pinched fingers", listOf("italian", "chef", "perfect"), "gestures", true),
        EmojiEntry("🤙", "call me hand", listOf("call", "chill", "shaka"), "gestures", true),
        EmojiEntry("💪", "flexed biceps", listOf("strong", "gym", "workout", "power"), "gestures", true),
        EmojiEntry("🫡", "respect", listOf("yes", "sir", "roger"), "gestures", false),
        EmojiEntry("☝️", "index up", listOf("point", "one", "wait"), "gestures", true),
        EmojiEntry("👉", "pointing right", listOf("right", "next", "look"), "gestures", true),
        EmojiEntry("👈", "pointing left", listOf("left", "back", "this"), "gestures", true),
        EmojiEntry("🤚", "raised back hand", listOf("stop", "wait", "hi"), "gestures", true),
        EmojiEntry("✋", "raised hand", listOf("hi", "stop", "five"), "gestures", true),
        EmojiEntry("✊", "raised fist", listOf("power", "fight", "solidarity"), "gestures", true),
        EmojiEntry("👊", "fist bump", listOf("bump", "bro", "punch"), "gestures", true),
        EmojiEntry("🫶", "love hands", listOf("cute", "appreciate"), "gestures", true),
        EmojiEntry("✍️", "writing hand", listOf("write", "note", "sign"), "gestures", true),
        EmojiEntry("🤦", "facepalm", listOf("oops", "smh", "fail"), "gestures", true),
        EmojiEntry("🤷", "shrug", listOf("idk", "maybe", "dunno"), "gestures", true),

        // Hearts
        EmojiEntry("❤️", "red heart", listOf("love", "heart", "like", "romance"), "hearts"),
        EmojiEntry("🧡", "orange heart", listOf("love", "heart", "orange", "warm"), "hearts"),
        EmojiEntry("💛", "yellow heart", listOf("love", "heart", "yellow", "friend"), "hearts"),
        EmojiEntry("💚", "green heart", listOf("love", "heart", "green", "nature"), "hearts"),
        EmojiEntry("💙", "blue heart", listOf("love", "heart", "blue", "trust"), "hearts"),
        EmojiEntry("💜", "purple heart", listOf("love", "heart", "purple"), "hearts"),
        EmojiEntry("🖤", "black heart", listOf("love", "heart", "black", "dark"), "hearts"),
        EmojiEntry("🤍", "white heart", listOf("love", "heart", "white", "pure"), "hearts"),
        EmojiEntry("🤎", "brown heart", listOf("love", "heart", "brown"), "hearts"),
        EmojiEntry("💗", "growing heart", listOf("love", "heart", "pink", "cute"), "hearts"),
        EmojiEntry("💖", "sparkling heart", listOf("love", "heart", "sparkle"), "hearts"),
        EmojiEntry("💘", "heart with arrow", listOf("love", "heart", "cupid", "crush"), "hearts"),
        EmojiEntry("💝", "heart ribbon", listOf("love", "heart", "gift"), "hearts"),
        EmojiEntry("💕", "two hearts", listOf("love", "heart", "couple"), "hearts"),
        EmojiEntry("💓", "beating heart", listOf("love", "heart", "pulse"), "hearts"),
        EmojiEntry("💔", "broken heart", listOf("sad", "heart", "breakup", "hurt"), "hearts"),
        EmojiEntry("❤️‍🔥", "heart on fire", listOf("love", "fire", "passion", "heart"), "hearts"),
        EmojiEntry("💯", "hundred points", listOf("100", "perfect", "real", "facts"), "hearts"),
        EmojiEntry("💋", "kiss mark", listOf("kiss", "lips", "love"), "hearts"),
        EmojiEntry("🫂", "people hugging", listOf("hug", "comfort", "love"), "hearts"),

        // Animals & Nature
        EmojiEntry("🐱", "cat face", listOf("cat", "kitty", "pet", "meow"), "animals"),
        EmojiEntry("🐶", "dog face", listOf("dog", "puppy", "pet", "woof"), "animals"),
        EmojiEntry("🐻", "bear face", listOf("bear", "cute", "hug"), "animals"),
        EmojiEntry("🦊", "fox face", listOf("fox", "clever", "cute"), "animals"),
        EmojiEntry("🐼", "panda face", listOf("panda", "cute", "bear"), "animals"),
        EmojiEntry("🦁", "lion face", listOf("lion", "king", "strong"), "animals"),
        EmojiEntry("🐸", "frog face", listOf("frog", "meme", "green"), "animals"),
        EmojiEntry("🦋", "butterfly", listOf("butterfly", "pretty", "nature"), "animals"),
        EmojiEntry("🌹", "rose", listOf("flower", "love", "romance", "rose"), "animals"),
        EmojiEntry("🌸", "cherry blossom", listOf("flower", "spring", "pink"), "animals"),
        EmojiEntry("🌻", "sunflower", listOf("flower", "sun", "happy"), "animals"),
        EmojiEntry("🌈", "rainbow", listOf("rainbow", "color", "pride", "hope"), "animals"),
        EmojiEntry("🌙", "crescent moon", listOf("moon", "night", "sleep", "goodnight"), "animals"),
        EmojiEntry("☀️", "sun", listOf("sun", "morning", "warm", "bright"), "animals"),
        EmojiEntry("🔥", "fire", listOf("fire", "lit", "hot", "amazing"), "animals"),
        EmojiEntry("❄️", "snowflake", listOf("snow", "cold", "winter"), "animals"),

        // Food & Drink
        EmojiEntry("☕", "hot coffee", listOf("coffee", "morning", "tea", "cafe"), "food"),
        EmojiEntry("🍵", "matcha tea", listOf("tea", "drink", "calm"), "food"),
        EmojiEntry("🍕", "pizza", listOf("pizza", "food", "dinner", "hungry"), "food"),
        EmojiEntry("🍔", "burger", listOf("burger", "food", "lunch"), "food"),
        EmojiEntry("🍟", "fries", listOf("fries", "food", "snack"), "food"),
        EmojiEntry("🍣", "sushi", listOf("sushi", "food", "japanese"), "food"),
        EmojiEntry("🍜", "ramen", listOf("ramen", "noodles", "food"), "food"),
        EmojiEntry("🌮", "taco", listOf("taco", "food", "mexican"), "food"),
        EmojiEntry("🍰", "shortcake", listOf("cake", "birthday", "dessert", "sweet"), "food"),
        EmojiEntry("🎂", "birthday cake", listOf("birthday", "cake", "party", "celebrate"), "food"),
        EmojiEntry("🍦", "ice cream", listOf("ice cream", "sweet", "summer"), "food"),
        EmojiEntry("🍩", "donut", listOf("donut", "sweet", "snack"), "food"),
        EmojiEntry("🍓", "strawberry", listOf("fruit", "berry", "sweet"), "food"),
        EmojiEntry("🥑", "avocado", listOf("avocado", "healthy", "food"), "food"),
        EmojiEntry("🍿", "popcorn", listOf("movie", "popcorn", "drama", "snack"), "food"),
        EmojiEntry("🥤", "cup straw", listOf("drink", "soda", "juice"), "food"),

        // Activities
        EmojiEntry("⚽", "soccer ball", listOf("soccer", "football", "sport", "goal"), "activities"),
        EmojiEntry("🏀", "basketball", listOf("basketball", "sport", "ball"), "activities"),
        EmojiEntry("🎾", "tennis", listOf("tennis", "sport", "ball"), "activities"),
        EmojiEntry("♟️", "chess pawn", listOf("chess", "game", "strategy"), "activities"),
        EmojiEntry("🎮", "video game", listOf("game", "gaming", "play", "controller"), "activities"),
        EmojiEntry("🎲", "game die", listOf("dice", "game", "luck"), "activities"),
        EmojiEntry("🎵", "musical note", listOf("music", "song", "listen", "audio"), "activities"),
        EmojiEntry("🎧", "headphones", listOf("music", "song", "podcast", "listen"), "activities"),
        EmojiEntry("🎤", "microphone", listOf("sing", "voice", "mic", "karaoke"), "activities"),
        EmojiEntry("🎬", "clapper board", listOf("movie", "film", "cinema", "video"), "activities"),
        EmojiEntry("🎨", "artist palette", listOf("art", "draw", "paint", "doodle"), "activities"),
        EmojiEntry("🎉", "party popper", listOf("party", "congrats", "celebrate", "yay"), "activities"),
        EmojiEntry("🎊", "confetti ball", listOf("party", "celebrate", "congrats"), "activities"),
        EmojiEntry("🏆", "trophy", listOf("win", "winner", "champion", "prize"), "activities"),
        EmojiEntry("✈️", "airplane", listOf("travel", "flight", "trip", "vacation"), "activities"),
        EmojiEntry("🚀", "rocket", listOf("rocket", "launch", "fast", "space", "go"), "activities"),

        // Objects
        EmojiEntry("💡", "light bulb", listOf("idea", "bright", "tip", "think"), "objects"),
        EmojiEntry("📱", "mobile phone", listOf("phone", "call", "text", "app"), "objects"),
        EmojiEntry("💻", "laptop", listOf("work", "code", "computer", "laptop"), "objects"),
        EmojiEntry("📷", "camera", listOf("photo", "pic", "camera", "shoot"), "objects"),
        EmojiEntry("🎁", "wrapped gift", listOf("gift", "present", "birthday", "surprise"), "objects"),
        EmojiEntry("📚", "books", listOf("book", "study", "read", "school"), "objects"),
        EmojiEntry("⏰", "alarm clock", listOf("time", "alarm", "late", "morning"), "objects"),
        EmojiEntry("🔑", "key", listOf("key", "secret", "important", "unlock"), "objects"),
        EmojiEntry("🔒", "locked", listOf("lock", "private", "secure", "safe"), "objects"),
        EmojiEntry("💎", "gem stone", listOf("diamond", "gem", "rare", "nice"), "objects"),
        EmojiEntry("💰", "money bag", listOf("money", "cash", "rich", "pay"), "objects"),
        EmojiEntry("📌", "pushpin", listOf("pin", "save", "important", "note"), "objects"),

        // Symbols
        EmojiEntry("✨", "sparkles", listOf("sparkle", "magic", "new", "pretty", "shine"), "symbols"),
        EmojiEntry("⭐", "star", listOf("star", "favorite", "great", "best"), "symbols"),
        EmojiEntry("🌟", "glowing star", listOf("star", "shine", "awesome"), "symbols"),
        EmojiEntry("⚡", "high voltage", listOf("lightning", "fast", "energy", "zap"), "symbols"),
        EmojiEntry("💥", "collision", listOf("boom", "bang", "epic"), "symbols"),
        EmojiEntry("💫", "dizzy", listOf("star", "wow", "magic"), "symbols"),
        EmojiEntry("✅", "check mark", listOf("yes", "done", "ok", "check", "agree"), "symbols"),
        EmojiEntry("❌", "cross mark", listOf("no", "wrong", "cancel", "stop"), "symbols"),
        EmojiEntry("❓", "question mark", listOf("question", "what", "why", "help"), "symbols"),
        EmojiEntry("❗", "exclamation", listOf("important", "alert", "wow", "urgent"), "symbols"),
        EmojiEntry("👀", "eyes", listOf("look", "see", "watch", "curious"), "symbols"),
        EmojiEntry("💤", "zzz", listOf("sleep", "tired", "night", "bored"), "symbols"),
        EmojiEntry("💬", "speech balloon", listOf("chat", "talk", "message", "reply"), "symbols"),
        EmojiEntry("🔔", "bell", listOf("notify", "ring", "alert", "bell"), "symbols"),
        EmojiEntry("🎶", "musical notes", listOf("music", "vibe", "song"), "symbols"),
        EmojiEntry("♾️", "infinity", listOf("forever", "always", "endless"), "symbols")
    ).distinctBy { it.emoji }

    fun entriesForCategory(category: EmojiCategory): List<EmojiEntry> =
        if (category == EmojiCategory.RECENT) emptyList()
        else allEntries.filter { it.category == category.id }

    fun search(query: String): List<EmojiEntry> {
        val clean = query.trim().lowercase()
        if (clean.isEmpty()) return allEntries
        return allEntries.filter { entry ->
            entry.name.lowercase().contains(clean) ||
                entry.keywords.any { it.contains(clean) } ||
                entry.emoji == clean
        }
    }

    /**
     * Returns up to [maxResults] matching emojis for the last word currently being typed.
     */
    fun suggestForTyping(draft: String, maxResults: Int = 8): List<String> {
        val token = draft.trimEnd().substringAfterLast(' ').trim().lowercase()
            .removePrefix(":")
            .removeSuffix(":")
        if (token.length < 2) return emptyList()
        return allEntries.asSequence()
            .filter { entry ->
                entry.keywords.any { it == token || (token.length >= 3 && it.startsWith(token)) } ||
                    (token.length >= 3 && entry.name.startsWith(token))
            }
            .map { it.emoji }
            .distinct()
            .take(maxResults)
            .toList()
    }

    fun applySkinTone(baseEmoji: String, toneModifier: String): String {
        val cleanBase = stripSkinTone(baseEmoji)
        val entry = allEntries.firstOrNull { it.emoji == cleanBase }
        if (entry == null || !entry.supportsSkinTone || toneModifier.isEmpty()) return cleanBase
        // Handle variation selector U+FE0F (e.g. ✌️, ☝️, ✍️) before inserting skin tone modifier
        val withoutVs = cleanBase.replace("\uFE0F", "")
        return "$withoutVs$toneModifier"
    }

    fun stripSkinTone(emoji: String): String {
        var result = emoji
        skinToneModifiers.filter { it.isNotEmpty() }.forEach { mod ->
            result = result.replace(mod, "")
        }
        return if (result == "✌" || result == "☝" || result == "✍") "$result\uFE0F" else result
    }

    fun supportsSkinTone(emoji: String): Boolean {
        val base = stripSkinTone(emoji)
        return allEntries.firstOrNull { it.emoji == base }?.supportsSkinTone == true
    }

    fun skinToneVariants(baseEmoji: String): List<String> {
        val base = stripSkinTone(baseEmoji)
        if (!supportsSkinTone(base)) return listOf(base)
        return skinToneModifiers.map { applySkinTone(base, it) }
    }
}
