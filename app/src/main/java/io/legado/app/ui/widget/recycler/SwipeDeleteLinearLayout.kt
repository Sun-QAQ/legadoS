package io.legado.app.ui.widget.recycler

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.view.MotionEvent
import android.widget.LinearLayout

/** [LinearLayout] 版本的左滑删除容器，供横向列表项使用。 */
class SwipeDeleteLinearLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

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
