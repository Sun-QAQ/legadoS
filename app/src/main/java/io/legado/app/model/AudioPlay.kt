package io.legado.app.model

import android.annotation.SuppressLint
import android.content.Context
import io.legado.app.R
import io.legado.app.constant.EventBus
import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookChapter
import io.legado.app.data.entities.BookSource
import io.legado.app.model.webBook.WebBook
import io.legado.app.service.AudioPlayService
import io.legado.app.utils.postEvent

@SuppressLint("StaticFieldLeak")
@Suppress("unused")
object AudioPlay : BaseMediaPlay<AudioPlayService>(AudioPlayService::class.java) {

    enum class PlayMode(val iconRes: Int) {
        LIST_END_STOP(R.drawable.ic_play_mode_list_end_stop),
        SINGLE_LOOP(R.drawable.ic_play_mode_single_loop),
        RANDOM(R.drawable.ic_play_mode_random),
        LIST_LOOP(R.drawable.ic_play_mode_list_loop);

        fun next(): PlayMode {
            return when (this) {
                LIST_END_STOP -> SINGLE_LOOP
                SINGLE_LOOP -> RANDOM
                RANDOM -> LIST_LOOP
                LIST_LOOP -> LIST_END_STOP
            }
        }
    }

    var playMode = PlayMode.LIST_END_STOP
    var callback: CallBack? = null

    var durAudioSize: Int
        get() = mediaSize
        set(value) {
            mediaSize = value
        }

    override val isServiceRunning: Boolean
        get() = AudioPlayService.isRun

    override val playModeOrdinal: Int
        get() = playMode.ordinal

    fun changePlayMode() {
        playMode = playMode.next()
        postEvent(EventBus.PLAY_MODE_CHANGED, playMode)
    }

    override fun setServiceTimeMinute(minute: Int) {
        AudioPlayService.timeMinute = minute
    }

    override fun assignCallback(context: Context) {
        callback = context as CallBack
    }

    override fun clearCallback() {
        callback = null
    }

    override fun upLoading(loading: Boolean) {
        callback?.upLoading(loading)
    }

    override fun loadMediaContent(
        bookSource: BookSource,
        book: Book,
        chapter: BookChapter,
        onSuccess: (String) -> Unit,
        onError: (Throwable) -> Unit,
        onFinally: () -> Unit
    ) {
        WebBook.getContent(this, bookSource, book, chapter)
            .onSuccess { onSuccess(it) }
            .onError { onError(it) }
            .onCancel { onFinally() }
            .onFinally { onFinally() }
    }

    interface CallBack {
        fun upLoading(loading: Boolean)
    }
}
