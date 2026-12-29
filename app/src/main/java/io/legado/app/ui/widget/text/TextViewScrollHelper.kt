package io.legado.app.ui.widget.text

import android.view.GestureDetector
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.ViewConfiguration
import android.view.animation.Interpolator
import android.widget.OverScroller
import android.widget.TextView
import androidx.core.view.ViewCompat
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * TextView 嵌套惯性滚动与边界事件拦截公共委托。
 */
internal class TextViewScrollHelper(private val view: TextView) {

    private var disallowIntercept = true

    private val scrollStateIdle = 0
    private val scrollStateDragging = 1
    private val scrollStateSettling = 2

    private val viewFling: ViewFling by lazy { ViewFling() }
    private val velocityTracker: VelocityTracker by lazy { VelocityTracker.obtain() }
    private var scrollState = scrollStateIdle
    private var lastTouchY = 0
    private val touchSlop: Int
    private val minFlingVelocity: Int
    private val maxFlingVelocity: Int

    var offsetHeight: Int = 0
        private set

    private val quinticInterpolator = Interpolator {
        val t = it - 1.0f
        t * t * t * t * t + 1.0f
    }

    private val gestureDetector = GestureDetector(
        view.context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean {
                disallowIntercept = true
                return super.onDown(e)
            }

            override fun onScroll(
                e1: MotionEvent?,
                e2: MotionEvent,
                distanceX: Float,
                distanceY: Float
            ): Boolean {
                val y = view.scrollY + distanceY
                if (y < 0 || y > offsetHeight) {
                    disallowIntercept = false
                    view.parent?.requestDisallowInterceptTouchEvent(false)
                } else {
                    disallowIntercept = true
                }
                return true
            }
        }
    )

    init {
        val vc = ViewConfiguration.get(view.context)
        touchSlop = vc.scaledTouchSlop
        minFlingVelocity = vc.scaledMinimumFlingVelocity
        maxFlingVelocity = vc.scaledMaximumFlingVelocity
    }

    fun initOffsetHeight() {
        val textLayout = view.layout ?: return
        offsetHeight = textLayout.height + view.totalPaddingTop + view.totalPaddingBottom - view.measuredHeight
        if (offsetHeight <= 0) {
            view.scrollTo(0, 0)
        }
    }

    fun onDispatchTouchEvent(event: MotionEvent) {
        if (view.lineCount > view.maxLines) {
            gestureDetector.onTouchEvent(event)
        }
        velocityTracker.addMovement(event)
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                setScrollState(scrollStateIdle)
                lastTouchY = (event.y + 0.5f).toInt()
            }

            MotionEvent.ACTION_MOVE -> {
                val y = (event.y + 0.5f).toInt()
                val dy = lastTouchY - y
                if (scrollState != scrollStateDragging && abs(dy) > touchSlop) {
                    setScrollState(scrollStateDragging)
                }
                if (scrollState == scrollStateDragging) {
                    lastTouchY = y
                }
            }

            MotionEvent.ACTION_UP -> {
                velocityTracker.computeCurrentVelocity(1000, maxFlingVelocity.toFloat())
                val yVelocity = velocityTracker.yVelocity
                if (abs(yVelocity) > minFlingVelocity) {
                    viewFling.fling(-yVelocity.toInt())
                } else {
                    setScrollState(scrollStateIdle)
                }
                velocityTracker.clear()
            }

            MotionEvent.ACTION_CANCEL -> {
                velocityTracker.clear()
            }
        }
    }

    fun afterTouchEvent() {
        if (disallowIntercept && view.lineCount > view.maxLines) {
            view.parent?.requestDisallowInterceptTouchEvent(true)
        }
    }

    fun clampScrollY(y: Int): Int = min(y, offsetHeight)

    private fun setScrollState(state: Int) {
        if (state == scrollState) return
        scrollState = state
        if (state != scrollStateSettling) {
            viewFling.stop()
        }
    }

    private inner class ViewFling : Runnable {
        private var lastFlingY = 0
        private val scroller = OverScroller(view.context, quinticInterpolator)
        private var eatRunOnAnimationRequest = false
        private var reSchedulePostAnimationCallback = false

        override fun run() {
            reSchedulePostAnimationCallback = false
            eatRunOnAnimationRequest = true
            if (scroller.computeScrollOffset()) {
                val y = scroller.currY
                val dy = y - lastFlingY
                lastFlingY = y
                if (dy < 0 && view.scrollY > 0) {
                    view.scrollBy(0, max(dy, -view.scrollY))
                } else if (dy > 0 && view.scrollY < offsetHeight) {
                    view.scrollBy(0, min(dy, offsetHeight - view.scrollY))
                }
                postOnAnimation()
            }
            eatRunOnAnimationRequest = false
            if (reSchedulePostAnimationCallback) {
                postOnAnimation()
            }
        }

        fun fling(velocityY: Int) {
            lastFlingY = 0
            setScrollState(scrollStateSettling)
            scroller.fling(
                0,
                0,
                0,
                velocityY,
                Integer.MIN_VALUE,
                Integer.MAX_VALUE,
                Integer.MIN_VALUE,
                Integer.MAX_VALUE
            )
            postOnAnimation()
        }

        fun stop() {
            view.removeCallbacks(this)
            scroller.abortAnimation()
        }

        @Suppress("DEPRECATION")
        fun postOnAnimation() {
            if (eatRunOnAnimationRequest) {
                reSchedulePostAnimationCallback = true
            } else {
                view.removeCallbacks(this)
                ViewCompat.postOnAnimation(view, this)
            }
        }
    }
}
