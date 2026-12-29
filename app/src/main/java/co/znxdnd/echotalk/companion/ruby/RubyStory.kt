package co.znxdnd.echotalk.companion.ruby

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface

data class RubyScene(
    val id: String,
    val title: String,
    val lines: List<String>,
    val action: String,
    val earAction: String
)

data class RubyChapter(
    val number: Int,
    val title: String,
    val thresholdPoints: Int,
    val scenes: List<RubyScene>
)

/**
 * Echo Hill story data for Ruby (age 24, Companion).
 * 6 chapters unlocked at 0, 15, 35, 60, 80, and 100 points.
 * Every chapter has 3 short scenes (<= 5 lines + 1 action) replayable from the notebook.
 */
object RubyStory {
    const val SETTING_NAME: String = "Echo Hill"
    const val INTRO_LORE: String =
        "Ruby is a 24-year-old storyteller who keeps a quiet lamp-lit notebook on Echo Hill, " +
            "collecting small weather notes, favourite songs, and kind moments from each day."

    val chapters: List<RubyChapter> = listOf(
        RubyChapter(
            number = 1,
            title = "Lantern at Echo Hill",
            thresholdPoints = 0,
            scenes = listOf(
                RubyScene(
                    id = "c1_s1",
                    title = "First Hello",
                    lines = listOf(
                        "You found the small stone path up Echo Hill.",
                        "Ruby sets her brass lantern on the railing and waves.",
                        "I keep a notebook here for calm days and music.",
                        "No rush at all. Stay for a minute whenever you like."
                    ),
                    action = "Wave",
                    earAction = "EarPerk"
                ),
                RubyScene(
                    id = "c1_s2",
                    title = "The Brown-Spined Notebook",
                    lines = listOf(
                        "Ruby flips open the first thick page.",
                        "I'm 24 and still love writing down tiny details.",
                        "Like the sound of rain on a tin porch roof.",
                        "Whenever we finish a scene, I'll save it right here."
                    ),
                    action = "Read",
                    earAction = "EarTwitch"
                ),
                RubyScene(
                    id = "c1_s3",
                    title = "Warm Breeze",
                    lines = listOf(
                        "A soft breeze rolls across the clover field.",
                        "Ruby stretches her arms toward the clear evening sky.",
                        "Echo Hill feels nicest when someone drops by to say hi."
                    ),
                    action = "Stretch",
                    earAction = "EarFlutter"
                )
            )
        ),
        RubyChapter(
            number = 2,
            title = "Weather Notes",
            thresholdPoints = 15,
            scenes = listOf(
                RubyScene(
                    id = "c2_s1",
                    title = "Raindrop Tally",
                    lines = listOf(
                        "Ruby taps a tiny cloud doodle in the margin.",
                        "Cloudy mornings are great for slow tea and quiet playlists.",
                        "Send a weather emoji anytime and I'll sketch it in."
                    ),
                    action = "Read",
                    earAction = "EarPerk"
                ),
                RubyScene(
                    id = "c2_s2",
                    title = "Sunbeam Hop",
                    lines = listOf(
                        "Sunlight breaks straight over the cedar trees.",
                        "Ruby does a quick cheerful hop along the wooden step.",
                        "That bright patch warmed up the whole hilltop."
                    ),
                    action = "Hop",
                    earAction = "EarFlutter"
                ),
                RubyScene(
                    id = "c2_s3",
                    title = "Evening Scarf",
                    lines = listOf(
                        "The wind cools off as dusk paints the ridge.",
                        "Ruby tucks her pen behind her ear and smiles.",
                        "Quiet weather makes good listening weather."
                    ),
                    action = "Idle",
                    earAction = "EarDroop"
                )
            )
        ),
        RubyChapter(
            number = 3,
            title = "Hilltop Record Player",
            thresholdPoints = 35,
            scenes = listOf(
                RubyScene(
                    id = "c3_s1",
                    title = "Dusting the Vinyl",
                    lines = listOf(
                        "Ruby pulls an old cardboard sleeve from her shelf.",
                        "I saved a spot on the desk for songs that feel calm.",
                        "Pick a tune and I'll try a few small steps."
                    ),
                    action = "Wave",
                    earAction = "EarTwitch"
                ),
                RubyScene(
                    id = "c3_s2",
                    title = "Porch Two-Step",
                    lines = listOf(
                        "Warm chords drift out across the grass.",
                        "Ruby sways in time beside the lantern stand.",
                        "Music turns any ordinary afternoon into a keepsake."
                    ),
                    action = "Dance",
                    earAction = "EarFlutter"
                ),
                RubyScene(
                    id = "c3_s3",
                    title = "Side B Quiet",
                    lines = listOf(
                        "The needle clicks gently at the end of the record.",
                        "Ruby exhales and writes down the tempo in pencil.",
                        "We can always replay a favourite track later."
                    ),
                    action = "Read",
                    earAction = "EarPerk"
                )
            )
        ),
        RubyChapter(
            number = 4,
            title = "Paper Postcards",
            thresholdPoints = 60,
            scenes = listOf(
                RubyScene(
                    id = "c4_s1",
                    title = "Notes About Friends",
                    lines = listOf(
                        "Ruby lines up blank postcards beside her ink bottle.",
                        "Real friends in the world matter more than any hilltop story.",
                        "If you had a good chat with someone today, I'm glad."
                    ),
                    action = "Wave",
                    earAction = "EarPerk"
                ),
                RubyScene(
                    id = "c4_s2",
                    title = "Little Kindnesses",
                    lines = listOf(
                        "She folds a small corner on a cream postcard.",
                        "Kind messages do not need to be long to mean a lot.",
                        "Sometimes just checking in makes a whole week lighter."
                    ),
                    action = "Read",
                    earAction = "EarTwitch"
                ),
                RubyScene(
                    id = "c4_s3",
                    title = "Mail Box Stretch",
                    lines = listOf(
                        "Ruby leans against the wooden post and laughs softly.",
                        "Take your time out there. The hill will still be here."
                    ),
                    action = "Stretch",
                    earAction = "EarFlutter"
                )
            )
        ),
        RubyChapter(
            number = 5,
            title = "Starlight Overlook",
            thresholdPoints = 80,
            scenes = listOf(
                RubyScene(
                    id = "c5_s1",
                    title = "Paper Star Map",
                    lines = listOf(
                        "Ruby unrolls a sketched chart of autumn constellations.",
                        "I marked the quiet bench where the horizon opens wide.",
                        "It's nice pausing after a busy day to breathe."
                    ),
                    action = "Read",
                    earAction = "EarPerk"
                ),
                RubyScene(
                    id = "c5_s2",
                    title = "First Firefly",
                    lines = listOf(
                        "A single pale spark drifts past the clover.",
                        "Ruby hops lightly, trying not to startle it.",
                        "Echo Hill always keeps one surprise for late listeners."
                    ),
                    action = "Hop",
                    earAction = "EarFlutter"
                ),
                RubyScene(
                    id = "c5_s3",
                    title = "Quiet Lantern",
                    lines = listOf(
                        "She lowers the lantern wick to a gentle amber glow.",
                        "Rest well when the hour gets late. Tomorrow brings fresh pages."
                    ),
                    action = "Idle",
                    earAction = "EarDroop"
                )
            )
        ),
        RubyChapter(
            number = 6,
            title = "Echo Hill Memory Card",
            thresholdPoints = 100,
            scenes = listOf(
                RubyScene(
                    id = "c6_s1",
                    title = "Full Notebook",
                    lines = listOf(
                        "Ruby closes the brass clasp on her finished notebook.",
                        "Every weather note, song, and calm hello is saved here.",
                        "Thank you for keeping this quiet corner company."
                    ),
                    action = "Wave",
                    earAction = "EarFlutter"
                ),
                RubyScene(
                    id = "c6_s2",
                    title = "Celebration Step",
                    lines = listOf(
                        "She spins once under the warm hilltop lights.",
                        "You can replay any chapter from the notebook whenever you want."
                    ),
                    action = "Dance",
                    earAction = "EarPerk"
                ),
                RubyScene(
                    id = "c6_s3",
                    title = "Memory Card Kept",
                    lines = listOf(
                        "Ruby draws a tidy ribbon border around a keepsake card.",
                        "I made an on-device memory card you can keep or share.",
                        "Nothing ever leaves your phone unless you choose to save it."
                    ),
                    action = "Read",
                    earAction = "EarPerk"
                )
            )
        )
    )

    fun unlockedChapters(points: Int): List<RubyChapter> =
        chapters.filter { points >= it.thresholdPoints }

    fun currentChapter(points: Int): RubyChapter =
        unlockedChapters(points).lastOrNull() ?: chapters.first()

    fun findScene(sceneId: String): RubyScene? =
        chapters.flatMap { it.scenes }.firstOrNull { it.id == sceneId }

    fun nextUnreadScene(points: Int, completedSceneIds: Set<String>): RubyScene? =
        unlockedChapters(points).flatMap { it.scenes }.firstOrNull { it.id !in completedSceneIds }

    /** Creates an on-device Chapter 6 memory card bitmap (never uploaded anywhere). */
    fun createChapter6MemoryCardBitmap(points: Int, completedCount: Int): Bitmap {
        val width = 720
        val height = 420
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = RubySpec.Palette.SKIN_BASE.toInt()
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.color = RubySpec.Palette.HAIR_PRIMARY.toInt()
        canvas.drawRect(24f, 24f, width - 24f, 88f, paint)
        paint.color = 0xFFFFFFFF.toInt()
        paint.textSize = 30f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("Ruby · Echo Hill Memory Card", 48f, 66f, paint)
        paint.color = RubySpec.Palette.TOP_BASE.toInt()
        paint.textSize = 24f
        paint.typeface = Typeface.DEFAULT
        canvas.drawText("Companion (age ${RubySpec.AGE_YEARS})", 48f, 148f, paint)
        canvas.drawText("Chapter 6 Complete · $points / 100 pts", 48f, 198f, paint)
        canvas.drawText("Scenes replayed & saved: $completedCount", 48f, 244f, paint)
        paint.color = RubySpec.Palette.HAIR_SHADOW.toInt()
        paint.textSize = 20f
        canvas.drawText("Saved on-device only. Zero cloud uploads.", 48f, 356f, paint)
        return bmp
    }
}
