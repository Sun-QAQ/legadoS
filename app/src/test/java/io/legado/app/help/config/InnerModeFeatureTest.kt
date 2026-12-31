package io.legado.app.help.config

import io.legado.app.constant.BookType
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.BookSourcePart
import io.legado.app.data.entities.RssSource
import io.legado.app.data.entities.RssStar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class InnerModeFeatureTest {

    @Before
    fun setUp() {
        InnerModeConfig.setInnerMode(false, notify = false)
    }

    @After
    fun tearDown() {
        InnerModeConfig.setInnerMode(false, notify = false)
    }

    @Test
    fun `默认处于表模式且可来回切换`() {
        assertFalse(InnerModeConfig.isInnerMode)
        assertTrue(InnerModeConfig.toggle(notify = false))
        assertTrue(InnerModeConfig.isInnerMode)
        assertFalse(InnerModeConfig.toggle(notify = false))
        assertFalse(InnerModeConfig.isInnerMode)
    }

    @Test
    fun `启动默认模式初始化可设置为里模式或表模式`() {
        InnerModeConfig.initDefaultMode(true)
        assertTrue(InnerModeConfig.isInnerMode)

        InnerModeConfig.initDefaultMode(false)
        assertFalse(InnerModeConfig.isInnerMode)
    }

    @Test
    fun `实体默认字段值为0且equal能区分innerMode变化`() {
        val bookSource = BookSource(bookSourceUrl = "https://a.test", bookSourceName = "A")
        val bookSourcePart = BookSourcePart(bookSourceUrl = "https://a.test", bookSourceName = "A")
        val rssSource = RssSource(sourceUrl = "https://rss.test", sourceName = "RSS")
        val localBook = Book(bookUrl = "/local/a.txt", origin = BookType.localTag, type = BookType.local or BookType.text)

        assertEquals(0, bookSource.innerMode)
        assertEquals(0, bookSourcePart.innerMode)
        assertEquals(0, rssSource.innerMode)
        assertEquals(0, localBook.innerMode)

        assertFalse(bookSource.equal(bookSource.copy(innerMode = 1)))
        assertFalse(rssSource.equal(rssSource.copy(innerMode = 1)))
    }

    @Test
    fun `表模式隐藏innerMode为1的书源和订阅源，里模式全部显示`() {
        val surfaceSource = BookSourcePart(bookSourceUrl = "https://s1.test", bookSourceName = "表源", innerMode = 0)
        val innerSource = BookSourcePart(bookSourceUrl = "https://s2.test", bookSourceName = "里源", innerMode = 1)
        val surfaceRss = RssSource(sourceUrl = "https://r1.test", sourceName = "表订阅", innerMode = 0)
        val innerRss = RssSource(sourceUrl = "https://r2.test", sourceName = "里订阅", innerMode = 1)

        assertEquals(listOf(surfaceSource), InnerModeConfig.filterBookSourceParts(listOf(surfaceSource, innerSource), false))
        assertEquals(listOf(surfaceSource, innerSource), InnerModeConfig.filterBookSourceParts(listOf(surfaceSource, innerSource), true))

        assertEquals(listOf(surfaceRss), InnerModeConfig.filterRssSources(listOf(surfaceRss, innerRss), false))
        assertEquals(listOf(surfaceRss, innerRss), InnerModeConfig.filterRssSources(listOf(surfaceRss, innerRss), true))
    }

    @Test
    fun `表模式隐藏里书源对应网络书与标记为1的本地书，里模式全部显示`() {
        val netSurfaceBook = Book(
            bookUrl = "https://s1.test/book1",
            origin = "https://s1.test",
            name = "表网络书",
            type = BookType.text
        )
        val netInnerBook = Book(
            bookUrl = "https://s2.test/book2",
            origin = "https://s2.test",
            name = "里网络书",
            type = BookType.text
        )
        val localSurfaceBook = Book(
            bookUrl = "/local/surface.txt",
            origin = BookType.localTag,
            name = "表本地书",
            type = BookType.local or BookType.text,
            innerMode = 0
        )
        val localInnerBook = Book(
            bookUrl = "/local/inner.txt",
            origin = BookType.localTag,
            name = "里本地书",
            type = BookType.local or BookType.text,
            innerMode = 1
        )
        val allBooks = listOf(netSurfaceBook, netInnerBook, localSurfaceBook, localInnerBook)
        val innerSourceUrls = setOf("https://s2.test")

        val surfaceVisible = InnerModeConfig.filterBooks(allBooks, innerSourceUrls, isInnerModeActive = false)
        assertEquals(listOf(netSurfaceBook, localSurfaceBook), surfaceVisible)

        val innerVisible = InnerModeConfig.filterBooks(allBooks, innerSourceUrls, isInnerModeActive = true)
        assertEquals(allBooks, innerVisible)
    }

    @Test
    fun `filterBooksFlow随模式切换实时更新结果`() = runBlocking {
        val netInnerBook = Book(
            bookUrl = "https://s2.test/book2",
            origin = "https://s2.test",
            name = "里网络书",
            type = BookType.text
        )
        val localSurfaceBook = Book(
            bookUrl = "/local/surface.txt",
            origin = BookType.localTag,
            name = "表本地书",
            type = BookType.local or BookType.text,
            innerMode = 0
        )
        val booksFlow = MutableStateFlow(listOf(netInnerBook, localSurfaceBook))
        val innerUrlsFlow = MutableStateFlow(listOf("https://s2.test"))

        val filteredFlow = InnerModeConfig.filterBooksFlow(booksFlow, innerUrlsFlow)
        assertEquals(listOf(localSurfaceBook), filteredFlow.first())

        InnerModeConfig.setInnerMode(true, notify = false)
        assertEquals(listOf(netInnerBook, localSurfaceBook), filteredFlow.first())

        InnerModeConfig.setInnerMode(false, notify = false)
        assertEquals(listOf(localSurfaceBook), filteredFlow.first())
    }

    @Test
    fun `表模式隐藏里订阅源对应的收藏文章，里模式全部显示`() = runBlocking {
        val surfaceStar = RssStar(origin = "https://r1.test", link = "https://r1.test/1", title = "表收藏")
        val innerStar = RssStar(origin = "https://r2.test", link = "https://r2.test/1", title = "里收藏")
        val starsFlow = MutableStateFlow(listOf(surfaceStar, innerStar))
        val innerUrlsFlow = MutableStateFlow(listOf("https://r2.test"))

        val filteredFlow = InnerModeConfig.filterRssStarsFlow(starsFlow, innerUrlsFlow)
        assertEquals(listOf(surfaceStar), filteredFlow.first())

        InnerModeConfig.setInnerMode(true, notify = false)
        assertEquals(listOf(surfaceStar, innerStar), filteredFlow.first())

        InnerModeConfig.setInnerMode(false, notify = false)
        assertEquals(listOf(surfaceStar), filteredFlow.first())
    }
}
