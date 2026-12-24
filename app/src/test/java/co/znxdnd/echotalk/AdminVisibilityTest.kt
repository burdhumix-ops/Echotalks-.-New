package co.znxdnd.echotalk

import co.znxdnd.echotalk.ui.screens.settings.AdminSectionRules
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminVisibilityTest {

    @Test
    fun `admin section is built only for role admin`() {
        assertTrue(AdminSectionRules.shouldBuildAdminSection("admin"))
        assertTrue(AdminSectionRules.shouldBuildAdminSection("ADMIN"))
        assertTrue(AdminSectionRules.shouldBuildAdminSection(" Admin "))
    }

    @Test
    fun `member role does not see admin section`() {
        assertFalse(AdminSectionRules.shouldBuildAdminSection("member"))
        assertFalse(AdminSectionRules.shouldBuildAdminSection("Member"))
    }

    @Test
    fun `missing role and empty role do not see admin section`() {
        assertFalse(AdminSectionRules.shouldBuildAdminSection(null))
        assertFalse(AdminSectionRules.shouldBuildAdminSection(""))
        assertFalse(AdminSectionRules.shouldBuildAdminSection("   "))
    }

    @Test
    fun `owner and other roles do not see administration section`() {
        assertFalse(AdminSectionRules.shouldBuildAdminSection("owner"))
        assertFalse(AdminSectionRules.shouldBuildAdminSection("guest"))
        assertFalse(AdminSectionRules.shouldBuildAdminSection("moderator"))
    }
}
