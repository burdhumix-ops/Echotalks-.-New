package co.znxdnd.echotalk

import co.znxdnd.echotalk.data.albums.AlbumRules
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlbumRulesTest {

    @Test
    fun eleventhAlbumIsRefused() {
        assertTrue(AlbumRules.canCreateAlbum(9))
        assertFalse(AlbumRules.canCreateAlbum(10))
    }

    @Test
    fun thirtyFirstPhotoIsRefused() {
        assertTrue(AlbumRules.canAddPhoto(29))
        assertFalse(AlbumRules.canAddPhoto(30))
    }

    @Test
    fun titleOver60CharactersIsRefused() {
        assertTrue(AlbumRules.isValidTitle("t".repeat(60)))
        assertFalse(AlbumRules.isValidTitle("t".repeat(61)))
    }
}
