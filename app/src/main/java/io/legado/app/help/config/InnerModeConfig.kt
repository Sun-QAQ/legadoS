package io.legado.app.help.config

import io.legado.app.constant.EventBus
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookSource
import io.legado.app.data.entities.BookSourcePart
import io.legado.app.data.entities.RssSource
import io.legado.app.data.entities.RssStar
import io.legado.app.help.book.isLocal
import io.legado.app.utils.postEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine

/**
 * 表/里模式状态与可见性过滤配置。
 * 仅保存在内存中，进程重启后按“启动默认模式”设置初始化（默认表模式）。
 */
object InnerModeConfig {

    const val MODE_SURFACE = 0
    const val MODE_INNER = 1

    private val _isInnerMode = MutableStateFlow(false)

    val isInnerModeFlow: StateFlow<Boolean> = _isInnerMode.asStateFlow()

    val isInnerMode: Boolean
        get() = _isInnerMode.value

    /**
     * 启动时按用户设置的默认模式初始化当前状态。
     */
    fun initDefaultMode(startInnerMode: Boolean) {
        _isInnerMode.value = startInnerMode
    }

    /**
     * 切换表/里模式，返回切换后的状态（true 表示里模式，false 表示表模式）。
     */
    fun toggle(notify: Boolean = true): Boolean {
        val next = !_isInnerMode.value
        setInnerMode(next, notify)
        return next
    }

    /**
     * 设置当前是否为里模式。
     */
    fun setInnerMode(enabled: Boolean, notify: Boolean = true) {
        if (_isInnerMode.value == enabled) return
        _isInnerMode.value = enabled
        if (notify) {
            postEvent(EventBus.INNER_MODE_CHANGED, enabled)
        }
    }

    /**
     * 规范化字段值为 0 或 1。
     */
    fun normalizeFlag(value: Int): Int = if (value == MODE_INNER) MODE_INNER else MODE_SURFACE

    fun isSourceVisible(innerMode: Int, isInnerModeActive: Boolean = isInnerMode): Boolean {
        return isInnerModeActive || innerMode != MODE_INNER
    }

    fun isBookVisible(
        book: Book,
        innerBookSourceUrls: Set<String>,
        isInnerModeActive: Boolean = isInnerMode
    ): Boolean {
        if (isInnerModeActive) return true
        return if (book.isLocal) {
            book.innerMode != MODE_INNER
        } else {
            book.origin !in innerBookSourceUrls
        }
    }

    fun filterBooks(
        books: List<Book>,
        innerBookSourceUrls: Set<String>,
        isInnerModeActive: Boolean = isInnerMode
    ): List<Book> {
        if (isInnerModeActive) return books
        return books.filter { isBookVisible(it, innerBookSourceUrls, false) }
    }

    fun filterBookSourceParts(
        sources: List<BookSourcePart>,
        isInnerModeActive: Boolean = isInnerMode
    ): List<BookSourcePart> {
        if (isInnerModeActive) return sources
        return sources.filter { isSourceVisible(it.innerMode, false) }
    }

    fun filterBookSources(
        sources: List<BookSource>,
        isInnerModeActive: Boolean = isInnerMode
    ): List<BookSource> {
        if (isInnerModeActive) return sources
        return sources.filter { isSourceVisible(it.innerMode, false) }
    }

    fun filterRssSources(
        sources: List<RssSource>,
        isInnerModeActive: Boolean = isInnerMode
    ): List<RssSource> {
        if (isInnerModeActive) return sources
        return sources.filter { isSourceVisible(it.innerMode, false) }
    }

    fun filterRssStars(
        stars: List<RssStar>,
        innerRssSourceUrls: Set<String>,
        isInnerModeActive: Boolean = isInnerMode
    ): List<RssStar> {
        if (isInnerModeActive) return stars
        return stars.filter { it.origin !in innerRssSourceUrls }
    }

    fun filterBooksFlow(
        booksFlow: Flow<List<Book>>,
        innerBookSourceUrlsFlow: Flow<List<String>>
    ): Flow<List<Book>> {
        return combine(
            booksFlow,
            innerBookSourceUrlsFlow,
            isInnerModeFlow
        ) { books, innerUrls, innerModeActive ->
            if (innerModeActive) {
                books
            } else {
                val urlSet = innerUrls.toHashSet()
                filterBooks(books, urlSet, false)
            }
        }
    }

    fun filterBookSourcePartsFlow(
        sourcesFlow: Flow<List<BookSourcePart>>
    ): Flow<List<BookSourcePart>> {
        return combine(sourcesFlow, isInnerModeFlow) { sources, innerModeActive ->
            filterBookSourceParts(sources, innerModeActive)
        }
    }

    fun filterRssSourcesFlow(
        sourcesFlow: Flow<List<RssSource>>
    ): Flow<List<RssSource>> {
        return combine(sourcesFlow, isInnerModeFlow) { sources, innerModeActive ->
            filterRssSources(sources, innerModeActive)
        }
    }

    fun filterRssStarsFlow(
        starsFlow: Flow<List<RssStar>>,
        innerRssSourceUrlsFlow: Flow<List<String>>
    ): Flow<List<RssStar>> {
        return combine(
            starsFlow,
            innerRssSourceUrlsFlow,
            isInnerModeFlow
        ) { stars, innerUrls, innerModeActive ->
            if (innerModeActive) {
                stars
            } else {
                filterRssStars(stars, innerUrls.toHashSet(), false)
            }
        }
    }
}
