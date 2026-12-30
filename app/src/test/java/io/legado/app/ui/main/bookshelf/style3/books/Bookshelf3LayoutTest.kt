package io.legado.app.ui.main.bookshelf.style3.books

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Bookshelf3LayoutTest {

    @Test
    fun `resolveSpanCount maps list mode to default three columns`() {
        assertEquals(3, Bookshelf3LayoutHelper.resolveSpanCount(0))
        assertEquals(3, Bookshelf3LayoutHelper.resolveSpanCount(-1))
    }

    @Test
    fun `resolveSpanCount maps grid modes to three through six columns`() {
        assertEquals(3, Bookshelf3LayoutHelper.resolveSpanCount(1))
        assertEquals(4, Bookshelf3LayoutHelper.resolveSpanCount(2))
        assertEquals(5, Bookshelf3LayoutHelper.resolveSpanCount(3))
        assertEquals(6, Bookshelf3LayoutHelper.resolveSpanCount(4))
        assertEquals(6, Bookshelf3LayoutHelper.resolveSpanCount(10))
    }

    @Test
    fun `normalizeGroupStyle keeps valid styles and falls back to tab`() {
        assertEquals(0, Bookshelf3LayoutHelper.normalizeGroupStyle(0))
        assertEquals(1, Bookshelf3LayoutHelper.normalizeGroupStyle(1))
        assertEquals(2, Bookshelf3LayoutHelper.normalizeGroupStyle(2))
        assertEquals(0, Bookshelf3LayoutHelper.normalizeGroupStyle(3))
        assertEquals(0, Bookshelf3LayoutHelper.normalizeGroupStyle(-1))
    }

    @Test
    fun `palette resolves distinct day night and eink themes`() {
        val day = ShelfThemePalette.resolve(isNightTheme = false, isEInkMode = false)
        val night = ShelfThemePalette.resolve(isNightTheme = true, isEInkMode = false)
        val eink = ShelfThemePalette.resolve(isNightTheme = false, isEInkMode = true)
        val einkNight = ShelfThemePalette.resolve(isNightTheme = true, isEInkMode = true)

        assertFalse(day.isEInk)
        assertFalse(night.isEInk)
        assertTrue(eink.isEInk)
        assertEquals(eink, einkNight)
        assertNotEquals(day.backboardStart, night.backboardStart)
        assertNotEquals(day.titleTextColor, night.titleTextColor)
        assertEquals(0, eink.shelfDropShadow)
    }
}
