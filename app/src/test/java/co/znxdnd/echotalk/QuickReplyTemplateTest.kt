package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.quickreplies.QuickRepliesStore
import org.junit.Assert.assertEquals
import org.junit.Test

class QuickReplyTemplateTest {
    @Test
    fun capsQuickReplyTemplatesAtTen() {
        assertEquals(10, QuickRepliesStore.MAX_QUICK_REPLIES)
    }
}
