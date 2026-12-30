package io.legado.app.ui.main.bookshelf.style3.books

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.view.View
import androidx.recyclerview.widget.RecyclerView
import io.legado.app.R
import io.legado.app.utils.dpToPx

/**
 * 仿真木质书架装饰器：
 * 绘制书架背板、左右立体木框、每行书本下方贯通整行的 3D 木质层板，以及不足一屏时的空层板。
 */
class RealisticShelfItemDecoration(
    context: Context,
    private var palette: ShelfThemePalette,
    private val spanCount: Int
) : RecyclerView.ItemDecoration() {

    private val frameWidthPx = 8f.dpToPx()
    private val sideShadowWidthPx = 6f.dpToPx()
    private val topSurfaceOverlapPx = 8f.dpToPx()
    private val topSurfaceBelowSlotPx = 8f.dpToPx()
    private val defaultSlotHeightPx = 22f.dpToPx()
    private val dropShadowHeightPx = 10f.dpToPx()
    private val lineStrokePx = 1f.dpToPx()
    private val grainStrokePx = 0.8f.dpToPx()
    private val emptyShelfTopOffsetPx = 16f.dpToPx()
    private val emptyShelfNameAreaPx = 44f.dpToPx()

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = lineStrokePx
    }
    private val grainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = grainStrokePx
    }

    private var cachedWidth = -1
    private var cachedHeight = -1
    private var backboardShader: Shader? = null
    private var leftFrameShader: Shader? = null
    private var rightFrameShader: Shader? = null
    private var leftShadowShader: Shader? = null
    private var rightShadowShader: Shader? = null

    fun updatePalette(newPalette: ShelfThemePalette) {
        if (palette != newPalette) {
            palette = newPalette
            invalidateShaders()
        }
    }

    private fun invalidateShaders() {
        cachedWidth = -1
        cachedHeight = -1
        backboardShader = null
        leftFrameShader = null
        rightFrameShader = null
        leftShadowShader = null
        rightShadowShader = null
    }

    private fun ensureShaders(width: Int, height: Int) {
        if (cachedWidth == width && cachedHeight == height && backboardShader != null) {
            return
        }
        cachedWidth = width
        cachedHeight = height
        val w = width.toFloat()
        val h = height.toFloat()

        backboardShader = LinearGradient(
            0f, 0f, w, h,
            palette.backboardStart,
            palette.backboardEnd,
            Shader.TileMode.CLAMP
        )
        leftFrameShader = LinearGradient(
            0f, 0f, frameWidthPx, 0f,
            palette.sideFrameEnd,
            palette.sideFrameStart,
            Shader.TileMode.CLAMP
        )
        rightFrameShader = LinearGradient(
            w - frameWidthPx, 0f, w, 0f,
            palette.sideFrameStart,
            palette.sideFrameEnd,
            Shader.TileMode.CLAMP
        )
        leftShadowShader = LinearGradient(
            frameWidthPx, 0f, frameWidthPx + sideShadowWidthPx, 0f,
            palette.sideInnerShadow,
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        rightShadowShader = LinearGradient(
            w - frameWidthPx, 0f, w - frameWidthPx - sideShadowWidthPx, 0f,
            palette.sideInnerShadow,
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(c: Canvas, parent: RecyclerView, state: RecyclerView.State) {
        val width = parent.width
        val height = parent.height
        if (width <= 0 || height <= 0) return

        ensureShaders(width, height)
        drawBackboard(c, width.toFloat(), height.toFloat())

        val innerLeft = frameWidthPx
        val innerRight = (width - frameWidthPx).coerceAtLeast(innerLeft)

        val rowAnchors = collectRowAnchors(parent)
        var lastSlotTop = Float.NaN
        var lastSlotBottom = Float.NaN
        var estimatedRowHeight = estimateRowHeight(parent)

        if (rowAnchors.isNotEmpty()) {
            for (i in rowAnchors.indices) {
                val anchor = rowAnchors[i]
                drawShelfPlank(c, innerLeft, innerRight, anchor.slotTop, anchor.slotBottom)
                lastSlotTop = anchor.slotTop
                lastSlotBottom = anchor.slotBottom
                if (anchor.rowHeight > 0f) {
                    estimatedRowHeight = anchor.rowHeight
                }
            }
        }

        // 不足一屏或空书架时，向下补齐空层板，保持完整书柜观感
        if (estimatedRowHeight > 0f) {
            var nextSlotTop = if (lastSlotTop.isNaN()) {
                val coverAreaHeight = (estimatedRowHeight - defaultSlotHeightPx - emptyShelfNameAreaPx)
                    .coerceAtLeast(80f.dpToPx())
                parent.paddingTop + emptyShelfTopOffsetPx + coverAreaHeight
            } else {
                lastSlotTop + estimatedRowHeight
            }
            val slotHeight = if (lastSlotTop.isNaN()) {
                defaultSlotHeightPx
            } else {
                (lastSlotBottom - lastSlotTop).coerceAtLeast(defaultSlotHeightPx)
            }
            while (nextSlotTop - topSurfaceOverlapPx < height) {
                drawShelfPlank(c, innerLeft, innerRight, nextSlotTop, nextSlotTop + slotHeight)
                nextSlotTop += estimatedRowHeight
            }
        }

        drawSideFrames(c, width.toFloat(), height.toFloat())
    }

    private fun drawBackboard(c: Canvas, width: Float, height: Float) {
        fillPaint.shader = backboardShader
        c.drawRect(0f, 0f, width, height, fillPaint)
        fillPaint.shader = null

        if (!palette.isEInk && palette.woodGrain != 0) {
            grainPaint.color = palette.woodGrain
            val step = 36f.dpToPx()
            var x = frameWidthPx + step * 0.5f
            while (x < width - frameWidthPx) {
                c.drawLine(x, 0f, x, height, grainPaint)
                x += step
            }
        }
    }

    private fun drawSideFrames(c: Canvas, width: Float, height: Float) {
        // 左侧立柱
        fillPaint.shader = leftFrameShader
        c.drawRect(0f, 0f, frameWidthPx, height, fillPaint)
        // 右侧立柱
        fillPaint.shader = rightFrameShader
        c.drawRect(width - frameWidthPx, 0f, width, height, fillPaint)
        fillPaint.shader = null

        if (palette.isEInk) {
            strokePaint.color = palette.sideInnerShadow
            c.drawLine(frameWidthPx, 0f, frameWidthPx, height, strokePaint)
            c.drawLine(width - frameWidthPx, 0f, width - frameWidthPx, height, strokePaint)
        } else {
            // 立柱内侧景深阴影
            fillPaint.shader = leftShadowShader
            c.drawRect(frameWidthPx, 0f, frameWidthPx + sideShadowWidthPx, height, fillPaint)
            fillPaint.shader = rightShadowShader
            c.drawRect(
                width - frameWidthPx - sideShadowWidthPx,
                0f,
                width - frameWidthPx,
                height,
                fillPaint
            )
            fillPaint.shader = null
        }
    }

    private fun drawShelfPlank(
        c: Canvas,
        left: Float,
        right: Float,
        slotTop: Float,
        slotBottom: Float
    ) {
        val topSurfaceTop = slotTop - topSurfaceOverlapPx
        val frontTop = (slotTop + topSurfaceBelowSlotPx).coerceAtMost(slotBottom - 4f.dpToPx())
        val frontBottom = slotBottom

        // 1. 层板下方投影（投射到背板上）
        if (!palette.isEInk && palette.shelfDropShadow != 0) {
            fillPaint.shader = LinearGradient(
                0f, frontBottom, 0f, frontBottom + dropShadowHeightPx,
                palette.shelfDropShadow,
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
            c.drawRect(left, frontBottom, right, frontBottom + dropShadowHeightPx, fillPaint)
            fillPaint.shader = null
        }

        // 2. 层板顶面（书本站立的透视台面）
        fillPaint.shader = LinearGradient(
            0f, topSurfaceTop, 0f, frontTop,
            palette.shelfTopStart,
            palette.shelfTopEnd,
            Shader.TileMode.CLAMP
        )
        c.drawRect(left, topSurfaceTop, right, frontTop, fillPaint)
        fillPaint.shader = null

        // 3. 层板前缘（实木厚度正面）
        fillPaint.shader = LinearGradient(
            0f, frontTop, 0f, frontBottom,
            palette.shelfFrontStart,
            palette.shelfFrontEnd,
            Shader.TileMode.CLAMP
        )
        c.drawRect(left, frontTop, right, frontBottom, fillPaint)
        fillPaint.shader = null

        // 4. 木板纹理细节
        if (!palette.isEInk && palette.woodGrain != 0) {
            grainPaint.color = palette.woodGrain
            val frontHeight = frontBottom - frontTop
            if (frontHeight > 4f) {
                c.drawLine(left, frontTop + frontHeight * 0.35f, right, frontTop + frontHeight * 0.35f, grainPaint)
                c.drawLine(left, frontTop + frontHeight * 0.72f, right, frontTop + frontHeight * 0.72f, grainPaint)
            }
        }

        // 5. 前缘顶部受光高光边线 & 底部暗边线
        strokePaint.color = palette.shelfHighlight
        c.drawLine(left, frontTop, right, frontTop, strokePaint)

        strokePaint.color = palette.shelfBottomBorder
        c.drawLine(left, frontBottom, right, frontBottom, strokePaint)

        if (palette.isEInk) {
            strokePaint.color = palette.shelfHighlight
            c.drawLine(left, topSurfaceTop, right, topSurfaceTop, strokePaint)
        }
    }

    private fun collectRowAnchors(parent: RecyclerView): List<RowAnchor> {
        val childCount = parent.childCount
        if (childCount == 0) return emptyList()

        val rows = LinkedHashMap<Int, RowAnchor>()
        for (i in 0 until childCount) {
            val child = parent.getChildAt(i)
            val adapterPos = parent.getChildAdapterPosition(child)
            if (adapterPos == RecyclerView.NO_POSITION) continue
            val rowIndex = adapterPos / spanCount
            if (rows.containsKey(rowIndex)) continue

            val slotView: View? = child.findViewById(R.id.v_shelf_slot)
            val slotTop = if (slotView != null && slotView.height > 0) {
                child.top + offsetTopRelativeTo(slotView, child).toFloat()
            } else {
                child.bottom - emptyShelfNameAreaPx - defaultSlotHeightPx
            }
            val slotBottom = if (slotView != null && slotView.height > 0) {
                slotTop + slotView.height.toFloat()
            } else {
                slotTop + defaultSlotHeightPx
            }
            rows[rowIndex] = RowAnchor(
                slotTop = slotTop,
                slotBottom = slotBottom,
                rowHeight = child.height.toFloat()
            )
        }
        return rows.values.toList()
    }

    private fun offsetTopRelativeTo(view: View, ancestor: View): Int {
        var offset = view.top
        var parent = view.parent
        while (parent is View && parent !== ancestor) {
            offset += parent.top
            parent = parent.parent
        }
        return offset
    }

    private fun estimateRowHeight(parent: RecyclerView): Float {
        val usableWidth = (parent.width - parent.paddingLeft - parent.paddingRight).coerceAtLeast(1)
        val cellWidth = usableWidth.toFloat() / spanCount
        val coverWidth = (cellWidth - 20f.dpToPx()).coerceAtLeast(40f.dpToPx())
        val coverHeight = coverWidth * 7f / 5f
        return emptyShelfTopOffsetPx + coverHeight + defaultSlotHeightPx + emptyShelfNameAreaPx
    }

    private data class RowAnchor(
        val slotTop: Float,
        val slotBottom: Float,
        val rowHeight: Float
    )
}
