package io.legado.app.service

import android.app.PendingIntent
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.os.Binder
import android.os.IBinder
import androidx.media3.common.PlaybackException
import com.bumptech.glide.Glide
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.transition.Transition
import io.legado.app.R
import io.legado.app.constant.NotificationId
import io.legado.app.help.glide.ImageLoader
import io.legado.app.model.BaseMediaPlay
import io.legado.app.model.VideoPlay
import io.legado.app.ui.book.video.VideoPlayActivity
import io.legado.app.utils.activityPendingIntent
import io.legado.app.utils.servicePendingIntent

/**
 * 视频播放服务
 * 持有 ExoPlayer 实例并通过 LocalBinder 暴露给 VideoPlayActivity 的 PlayerView,
 * 同时负责前台通知、媒体会话、定时关闭与耳机断开监听。
 */
class VideoPlayService : BaseMediaPlayService() {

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

    inner class LocalBinder : Binder() {
        fun getService(): VideoPlayService = this@VideoPlayService
    }

    private val binder = LocalBinder()
    private var coverTarget: CustomTarget<Bitmap>? = null

    override val mediaPlay: BaseMediaPlay<*> get() = VideoPlay
    override val wakeLockTag: String = "legado:VideoPlayService"
    override val mediaSessionTag: String = "videoPlay"
    override val notificationId: Int = NotificationId.VideoPlayService
    override val notificationSubTextRes: Int = R.string.video
    override val notificationTitleRes: Int = R.string.video_play_t
    override val notificationSubtitleRes: Int = R.string.video_play_s
    override val mediaTypeName: String = "视频"
    override val audioFocusIgnoreLabel: String = "视频"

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

    override fun onBind(intent: Intent): IBinder {
        super.onBind(intent)
        return binder
    }

    override fun onDestroy() {
        coverTarget?.let { Glide.with(this).clear(it) }
        coverTarget = null
        super.onDestroy()
    }

    override fun resolveAnalyzeBaseUrl(): String {
        return VideoPlay.durChapter?.url
            ?: VideoPlay.bookSource?.bookSourceUrl
            ?: ""
    }

    override fun formatPlaybackError(error: PlaybackException): String {
        return "视频播放出错\nurl=$url\n${error.errorCodeName} ${error.errorCode}"
    }

    override fun contentPendingIntent(): PendingIntent? =
        activityPendingIntent<VideoPlayActivity>("activity")

    override fun serviceActionPendingIntent(action: String): PendingIntent? =
        servicePendingIntent<VideoPlayService>(action)

    /**
     * 异步加载封面, 用于媒体会话和前台通知
     */
    override fun loadCover() {
        val coverPath = VideoPlay.book?.getDisplayCover()
        if (coverPath.isNullOrEmpty()) return
        coverTarget?.let { Glide.with(this).clear(it) }
        val target = object : CustomTarget<Bitmap>() {
            override fun onResourceReady(resource: Bitmap, transition: Transition<in Bitmap>?) {
                if (resource.width > 16 && resource.height > 16) {
                    cover = resource
                    upMediaMetadata()
                    upMediaNotification()
                }
            }

            override fun onLoadCleared(placeholder: Drawable?) = Unit

            override fun onLoadFailed(errorDrawable: Drawable?) = Unit
        }
        coverTarget = target
        ImageLoader.loadBitmap(this, coverPath).into(target)
    }
}
