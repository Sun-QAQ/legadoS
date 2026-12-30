package io.legado.app.service

import android.app.PendingIntent
import io.legado.app.R
import io.legado.app.constant.NotificationId
import io.legado.app.help.glide.ImageLoader
import io.legado.app.model.AudioPlay
import io.legado.app.model.BaseMediaPlay
import io.legado.app.ui.book.audio.AudioPlayActivity
import io.legado.app.utils.activityPendingIntent
import io.legado.app.utils.servicePendingIntent

/**
 * 音频播放服务
 */
class AudioPlayService : BaseMediaPlayService() {

    companion object {
        @JvmStatic
        var isRun = false
            private set

        @JvmStatic
        var pause = true
            private set

        @JvmStatic
        var timeMinute: Int = 0

        var url: String = ""
            private set
    }

    override val mediaPlay: BaseMediaPlay<*> get() = AudioPlay
    override val wakeLockTag: String = "legado:AudioPlayService"
    override val mediaSessionTag: String = "readAloud"
    override val notificationId: Int = NotificationId.AudioPlayService
    override val notificationSubTextRes: Int = R.string.audio
    override val notificationTitleRes: Int = R.string.audio_play_t
    override val notificationSubtitleRes: Int = R.string.audio_play_s
    override val mediaTypeName: String = "音频"
    override val audioFocusIgnoreLabel: String = "有声"

    override var serviceRunning: Boolean
        get() = isRun
        set(value) {
            isRun = value
        }

    override var servicePaused: Boolean
        get() = pause
        set(value) {
            pause = value
        }

    override var serviceTimeMinute: Int
        get() = timeMinute
        set(value) {
            timeMinute = value
        }

    override var serviceUrl: String
        get() = url
        set(value) {
            url = value
        }

    override fun contentPendingIntent(): PendingIntent? =
        activityPendingIntent<AudioPlayActivity>("activity")

    override fun serviceActionPendingIntent(action: String): PendingIntent? =
        servicePendingIntent<AudioPlayService>(action)

    override fun loadCover() {
        execute {
            ImageLoader
                .loadBitmap(this@AudioPlayService, AudioPlay.book?.getDisplayCover())
                .submit()
                .get()
        }.onSuccess {
            if (it.width > 16 && it.height > 16) {
                cover = it
                upMediaMetadata()
                upMediaNotification()
            }
        }
    }
}
