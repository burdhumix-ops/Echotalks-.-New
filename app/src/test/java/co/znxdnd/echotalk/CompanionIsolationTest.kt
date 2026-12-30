package co.znxdnd.echotalk

import androidx.test.core.app.ApplicationProvider
import co.znxdnd.echotalk.companion.controller.LivingCompanionController
import co.znxdnd.echotalk.companion.interaction.ElasticInteractionController
import co.znxdnd.echotalk.companion.interaction.InteractionPriorityManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CompanionIsolationTest {
    @Test
    fun aidenAndRubyUseIsolatedControllersAndPriorityManagers() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val aiden = LivingCompanionController.getInstance(context)
        val ruby = LivingCompanionController.getRubyInstance(context)

        assertEquals("aiden", aiden.companionId)
        assertEquals("ruby", ruby.companionId)
        assertNotSame(aiden, ruby)
        assertNotSame(aiden.elasticController, ruby.elasticController)
        assertNotSame(aiden.priorityManager, ruby.priorityManager)
        assertSame(ElasticInteractionController.instance, ElasticInteractionController.forCompanion("aiden"))
        assertSame(InteractionPriorityManager.instance, InteractionPriorityManager.forCompanion("aiden"))
    }
}
