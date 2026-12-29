package io.legado.app.model

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import io.legado.app.R
import io.legado.app.constant.AppLog
import io.legado.app.constant.EventBus
import io.legado.app.constant.IntentAction
import io.legado.app.constant.Status
import io.legado.app.data.appDb
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.BookSource
import io.legado.app.help.book.ContentProcessor
import io.legado.app.help.book.getBookSource
import io.legado.app.help.book.readSimulating
import io.legado.app.help.book.simulatedTotalChapterNum
import io.legado.app.help.book.update
import io.legado.app.help.coroutine.Coroutine
import io.legado.app.utils.postEvent
import io.legado.app.utils.toastOnUi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancelChildren
import splitties.init.appCtx

/**
 * 音频与视频播放状态及服务调度的公共基类。
 */
@SuppressLint("StaticFieldLeak")
@Suppress("unused")
abstract class BaseMediaPlay<S : Service>(
    private val serviceClass: Class<S>
) : CoroutineScope by MainScope() {

    var status = Status.STOP
    private var activityContext: Context? = null
    private var serviceContext: Context? = null
    protected val context: Context get() = activityContext ?: serviceContext ?: appCtx

    var book: Book? = null
    var chapterSize = 0
    var simulatedChapterSize = 0
    var durChapterIndex = 0
    var durChapterPos = 0
    var durChapter: BookChapter? = null
    var durPlayUrl = ""
    protected var mediaSize = 0
    var inBookshelf = false
    var bookSource: BookSource? = null
    val loadingChapters = arrayListOf<Int>()

    protected abstract val isServiceRunning: Boolean
    protected abstract val playModeOrdinal: Int
    protected abstract fun setServiceTimeMinute(minute: Int)
    protected abstract fun assignCallback(context: Context)
    protected abstract fun clearCallback()
    abstract fun upLoading(loading: Boolean)

    protected abstract fun loadMediaContent(
        bookSource: BookSource,
        book: Book,
        chapter: BookChapter,
        onSuccess: (String) -> Unit,
        onError: (Throwable) -> Unit,
        onFinally: () -> Unit
    )

    protected open fun transformPlayUrl(content: String): String = content

    protected fun startMediaService(
        targetContext: Context = context,
        action: String,
        config: (Intent.() -> Unit)? = null
    ) {
        val intent = Intent(targetContext, serviceClass)
        intent.action = action
        config?.invoke(intent)
        targetContext.startService(intent)
    }

    fun upData(book: Book) {
        this.book = book
        chapterSize = appDb.bookChapterDao.getChapterCount(book.bookUrl)
        simulatedChapterSize = if (book.readSimulating()) {
            book.simulatedTotalChapterNum()
        } else {
            chapterSize
        }
        if (durChapterIndex != book.durChapterIndex) {
            stopPlay()
            durChapterIndex = book.durChapterIndex
            durChapterPos = book.durChapterPos
            durPlayUrl = ""
            mediaSize = 0
        }
        upDurChapter()
    }

    fun resetData(book: Book) {
        stop()
        this.book = book
        chapterSize = appDb.bookChapterDao.getChapterCount(book.bookUrl)
        simulatedChapterSize = if (book.readSimulating()) {
            book.simulatedTotalChapterNum()
        } else {
            chapterSize
        }
        bookSource = book.getBookSource()
        durChapterIndex = book.durChapterIndex
        durChapterPos = book.durChapterPos
        durPlayUrl = ""
        mediaSize = 0
        upDurChapter()
        postEvent(EventBus.AUDIO_BUFFER_PROGRESS, 0)
    }

    private fun addLoading(index: Int): Boolean {
        synchronized(this) {
            if (loadingChapters.contains(index)) return false
            loadingChapters.add(index)
            return true
        }
    }

    private fun removeLoading(index: Int) {
        synchronized(this) {
            loadingChapters.remove(index)
        }
    }

    fun loadOrUpPlayUrl() {
        if (durPlayUrl.isEmpty()) {
            loadPlayUrl()
        } else {
            upPlayUrl()
        }
    }

    protected fun loadPlayUrl() {
        val index = durChapterIndex
        if (addLoading(index)) {
            val book = book
            val bookSource = bookSource
            if (book != null && bookSource != null) {
                upDurChapter()
                val chapter = durChapter
                if (chapter == null) {
                    removeLoading(index)
                    return
                }
                if (chapter.isVolume) {
                    skipTo(index + 1)
                    removeLoading(index)
                    return
                }
                upLoading(true)
                loadMediaContent(
                    bookSource = bookSource,
                    book = book,
                    chapter = chapter,
                    onSuccess = { playContent ->
                        if (playContent.isEmpty()) {
                            appCtx.toastOnUi("未获取到资源链接")
                        } else {
                            contentLoadFinish(chapter, playContent)
                        }
                    },
                    onError = {
                        AppLog.put("获取资源链接出错\n$it", it, true)
                        upLoading(false)
                    },
                    onFinally = {
                        removeLoading(index)
                    }
                )
            } else {
                removeLoading(index)
                appCtx.toastOnUi("book or source is null")
            }
        }
    }

    private fun contentLoadFinish(chapter: BookChapter, content: String) {
        if (chapter.index == book?.durChapterIndex) {
            durPlayUrl = transformPlayUrl(content)
            upPlayUrl()
        }
    }

    private fun upPlayUrl() {
        if (isPlayToEnd()) {
            playNew()
        } else {
            play()
        }
    }

    fun play() {
        startMediaService(action = IntentAction.play)
    }

    private fun playNew() {
        startMediaService(action = IntentAction.playNew)
    }

    fun upDurChapter() {
        val book = book ?: return
        durChapter = appDb.bookChapterDao.getChapter(book.bookUrl, durChapterIndex)
        mediaSize = durChapter?.end?.toInt() ?: 0
        val title = durChapter?.title ?: appCtx.getString(R.string.data_loading)
        postEvent(EventBus.AUDIO_SUB_TITLE, title)
        postEvent(EventBus.AUDIO_SIZE, mediaSize)
        postEvent(EventBus.AUDIO_PROGRESS, durChapterPos)
    }

    fun pause(context: Context) {
        if (isServiceRunning) {
            startMediaService(targetContext = context, action = IntentAction.pause)
        }
    }

    fun resume(context: Context) {
        if (isServiceRunning) {
            startMediaService(targetContext = context, action = IntentAction.resume)
        }
    }

    fun stop() {
        if (isServiceRunning) {
            startMediaService(action = IntentAction.stop)
        }
    }

    fun adjustSpeed(adjust: Float) {
        if (isServiceRunning) {
            startMediaService(action = IntentAction.adjustSpeed) {
                putExtra("adjust", adjust)
            }
        }
    }

    fun adjustProgress(position: Int) {
        durChapterPos = position
        saveRead()
        if (isServiceRunning) {
            startMediaService(action = IntentAction.adjustProgress) {
                putExtra("position", position)
            }
        }
    }

    fun skipTo(index: Int) {
        Coroutine.async {
            stopPlay()
            if (index in 0..<simulatedChapterSize) {
                durChapterIndex = index
                durChapterPos = 0
                durPlayUrl = ""
                saveRead()
                loadPlayUrl()
            }
        }
    }

    fun prev() {
        Coroutine.async {
            stopPlay()
            if (durChapterIndex > 0) {
                durChapterIndex -= 1
                durChapterPos = 0
                durPlayUrl = ""
                saveRead()
                loadPlayUrl()
            }
        }
    }

    fun next() {
        stopPlay()
        when (playModeOrdinal) {
            0 -> { // LIST_END_STOP
                if (durChapterIndex + 1 < simulatedChapterSize) {
                    durChapterIndex += 1
                    resetChapterAndLoad()
                }
            }

            1 -> { // SINGLE_LOOP
                resetChapterAndLoad()
            }

            2 -> { // RANDOM
                durChapterIndex = (0 until simulatedChapterSize).random()
                resetChapterAndLoad()
            }

            3 -> { // LIST_LOOP
                durChapterIndex = (durChapterIndex + 1) % simulatedChapterSize
                resetChapterAndLoad()
            }
        }
    }

    private fun resetChapterAndLoad() {
        durChapterPos = 0
        durPlayUrl = ""
        saveRead()
        loadPlayUrl()
    }

    fun setTimer(minute: Int) {
        if (isServiceRunning) {
            startMediaService(action = IntentAction.setTimer) {
                putExtra("minute", minute)
            }
        } else {
            setServiceTimeMinute(minute)
            postEvent(EventBus.AUDIO_DS, minute)
        }
    }

    fun addTimer() {
        startMediaService(action = IntentAction.addTimer)
    }

    fun stopPlay() {
        if (isServiceRunning) {
            startMediaService(action = IntentAction.stopPlay)
        }
    }

    fun saveRead() {
        val book = book ?: return
        Coroutine.async {
            book.lastCheckCount = 0
            book.durChapterTime = System.currentTimeMillis()
            val chapterChanged = book.durChapterIndex != durChapterIndex
            book.durChapterIndex = durChapterIndex
            book.durChapterPos = durChapterPos
            if (chapterChanged) {
                appDb.bookChapterDao.getChapter(book.bookUrl, book.durChapterIndex)?.let {
                    book.durChapterTitle = it.getDisplayTitle(
                        ContentProcessor.get(book.name, book.origin).getTitleReplaceRules(),
                        book.getUseReplaceRule()
                    )
                }
            }
            book.update()
        }
    }

    fun saveDurChapter(size: Long) {
        val chapter = durChapter ?: return
        Coroutine.async {
            mediaSize = size.toInt()
            chapter.end = size
            appDb.bookChapterDao.update(chapter)
        }
    }

    fun playPositionChanged(position: Int) {
        durChapterPos = position
        saveRead()
    }

    private fun isPlayToEnd(): Boolean {
        return durChapterIndex + 1 == simulatedChapterSize && durChapterPos == mediaSize
    }

    fun register(context: Context) {
        activityContext = context
        assignCallback(context)
    }

    fun unregister(context: Context) {
        if (activityContext === context) {
            activityContext = null
            clearCallback()
        }
        coroutineContext.cancelChildren()
    }

    fun registerService(context: Context) {
        serviceContext = context
    }

    fun unregisterService() {
        serviceContext = null
    }
}
