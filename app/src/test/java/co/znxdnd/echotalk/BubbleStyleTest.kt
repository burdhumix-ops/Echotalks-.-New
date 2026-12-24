package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.chat.BubbleStyle
import co.znxdnd.echotalk.data.chat.ChatAppearanceConfig
import co.znxdnd.echotalk.data.chat.ChatTextSizeOption
import org.junit.Assert.assertEquals
import org.junit.Test

class BubbleStyleTest {
    @Test
    fun resolvesBubbleCornerRadiusAndTextSize() {
        val cfg = ChatAppearanceConfig(
            bubbleStyle = BubbleStyle.SHARP.wire,
            textSize = ChatTextSizeOption.LARGE.wire
        )
        assertEquals(6, cfg.resolvedBubbleStyle.cornerDp)
        assertEquals(18f, cfg.resolvedTextSize.sp, 0.01f)
    }
}
