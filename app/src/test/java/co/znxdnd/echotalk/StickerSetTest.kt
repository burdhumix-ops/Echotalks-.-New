package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.chat.StickerSetsExtraJson
import org.junit.Assert.assertEquals
import org.junit.Test

class StickerSetTest {
    @Test
    fun addsReordersAndRemovesStickerSetsInExtraJson() {
        var json = StickerSetsExtraJson.add(null, "ducks")
        json = StickerSetsExtraJson.add(json, "cats")
        json = StickerSetsExtraJson.reorder(json, listOf("cats", "ducks"))
        assertEquals(listOf("cats", "ducks"), StickerSetsExtraJson.read(json))
        json = StickerSetsExtraJson.remove(json, "ducks")
        assertEquals(listOf("cats"), StickerSetsExtraJson.read(json))
    }
}
