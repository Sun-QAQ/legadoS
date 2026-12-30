package io.legado.app.ui.main.bookshelf.style3.books

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Bookshelf3LayoutTest {

    @Test
    fun `resolveSpanCount maps list mode to default seven spines`() {
        assertEquals(7, Bookshelf3LayoutHelper.resolveSpanCount(0))
        assertEquals(7, Bookshelf3LayoutHelper.resolveSpanCount(-1))
    }

    @Test
    fun `resolveSpanCount maps grid modes to six through nine spines`() {
        assertEquals(6, Bookshelf3LayoutHelper.resolveSpanCount(1))
        assertEquals(7, Bookshelf3LayoutHelper.resolveSpanCount(2))
        assertEquals(8, Bookshelf3LayoutHelper.resolveSpanCount(3))
        assertEquals(9, Bookshelf3LayoutHelper.resolveSpanCount(4))
        assertEquals(9, Bookshelf3LayoutHelper.resolveSpanCount(10))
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

    @Test
    fun `spine spec is deterministic and respects theme modes`() {
        val spec1 = BookSpineStyle.resolveSpec("三体|刘慈欣", isNightTheme = false, isEInkMode = false)
        val spec2 = BookSpineStyle.resolveSpec("三体|刘慈欣", isNightTheme = false, isEInkMode = false)
        val nightSpec = BookSpineStyle.resolveSpec("三体|刘慈欣", isNightTheme = true, isEInkMode = false)
        val einkSpec = BookSpineStyle.resolveSpec("三体|刘慈欣", isNightTheme = false, isEInkMode = true)

        assertEquals(spec1, spec2)
        assertTrue(spec1.topTrimFraction in 0f..0.12f)
        assertTrue(spec1.horizontalInsetFraction in 0.02f..0.06f)
        assertNotEquals(spec1.baseColor, nightSpec.baseColor)
        assertEquals(0xFFFFFFFF.toInt(), einkSpec.baseColor)
        assertEquals(0xFF000000.toInt(), einkSpec.textColor)
    }

    @Test
    fun `toVerticalTitle converts brackets and strips line breaks`() {
        assertEquals("︽三体︾︵典藏版︶", BookSpineStyle.toVerticalTitle("《三体》（典藏版）"))
        assertEquals("﹁凡人修仙传﹂︱卷一", BookSpineStyle.toVerticalTitle("「凡人修仙传」—\n卷一"))
        assertEquals("", BookSpineStyle.toVerticalTitle("   "))
    }
}
