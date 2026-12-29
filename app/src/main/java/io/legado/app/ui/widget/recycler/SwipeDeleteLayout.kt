package io.legado.app.ui.widget.recycler

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.view.MotionEvent
import androidx.constraintlayout.widget.ConstraintLayout

/**
 * 支持左滑露出删除按钮的列表项容器。
 *
 * 删除动作必须由用户点击露出的按钮触发，不会因滑动直接删除。
 */
class SwipeDeleteLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ConstraintLayout(context, attrs, defStyleAttr) {

    private val helper = SwipeDeleteHelper(this)

    var onDeleteClick: (() -> Unit)?
        get() = helper.onDeleteClick
        set(value) {
            helper.onDeleteClick = value
        }

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        return helper.onInterceptTouchEvent(event) ?: super.onInterceptTouchEvent(event)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        return helper.onTouchEvent(event) || super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        helper.drawDeleteArea(canvas)
    }

    override fun dispatchDraw(canvas: Canvas) {
        helper.dispatchDrawWithOffset(canvas) {
            super.dispatchDraw(it)
        }
    }

    fun close() = helper.close()
}
