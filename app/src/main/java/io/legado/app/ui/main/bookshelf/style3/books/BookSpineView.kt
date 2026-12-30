package io.legado.app.ui.main.bookshelf.style3.books

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.util.AttributeSet
import android.view.View
import io.legado.app.utils.dpToPx
import io.legado.app.utils.spToPx
import kotlin.math.max
import kotlin.math.min

/**
 * 仿真实体书脊视图：
 * 书脊朝外竖立于层板上，底部齐平、顶部自然高低错落，支持立体弧面光影、精装装帧线与竖排书名。
 */
class BookSpineView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var rawTitle: String = ""
    private var verticalTitle: String = ""
    private var spec: BookSpineSpec = BookSpineStyle.resolveSpec("", isNightTheme = false, isEInkMode = false)
    private var isEInk: Boolean = false

    private val bodyRect = RectF()
    private val cornerRadiusPx = 2.5f.dpToPx()
    private val topEdgeHeightPx = 3f.dpToPx()
    private val bandPaddingTopPx = 14f.dpToPx()
    private val bandPaddingBottomPx = 14f.dpToPx()
    private val textAreaExtraPaddingPx = 8f.dpToPx()
    private val borderStrokePx = 1f.dpToPx()
    private val lineStrokePx = 1.2f.dpToPx()
    private val shadowHeightPx = 5f.dpToPx()

    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = borderStrokePx
    }
    private val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.SERIF
        isFakeBoldText = true
    }

    private var cachedBodyLeft = Float.NaN
    private var cachedBodyRight = Float.NaN
    private var cachedBaseColor = 0
    private var spineShadeShader: Shader? = null

    fun bind(
        title: String,
        author: String?,
        isNightTheme: Boolean,
        isEInkMode: Boolean
    ) {
        val key = "$title|${author.orEmpty()}"
        val newSpec = BookSpineStyle.resolveSpec(key, isNightTheme, isEInkMode)
        if (rawTitle == title && spec == newSpec && isEInk == isEInkMode) {
            return
        }
        rawTitle = title
        verticalTitle = BookSpineStyle.toVerticalTitle(title)
        spec = newSpec
        isEInk = isEInkMode
        cachedBaseColor = 0
        contentDescription = title
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val sideInset = (w * spec.horizontalInsetFraction).coerceIn(1f.dpToPx(), 4f.dpToPx())
        val topOffset = (h * spec.topTrimFraction).coerceIn(0f, h * 0.16f)
        bodyRect.set(sideInset, topOffset, w - sideInset, h)
        if (bodyRect.width() <= 4f || bodyRect.height() <= 16f) return

        // 1. 书脊主体底色
        bodyPaint.color = spec.baseColor
        canvas.drawRoundRect(bodyRect, cornerRadiusPx, cornerRadiusPx, bodyPaint)

        // 2. 书脊弧面立体光影（左暗 -> 偏左高光 -> 右暗）
        if (!isEInk) {
            ensureSpineShader(bodyRect.left, bodyRect.right, spec.baseColor)
            shadePaint.shader = spineShadeShader
            canvas.drawRoundRect(bodyRect, cornerRadiusPx, cornerRadiusPx, shadePaint)
            shadePaint.shader = null

            // 顶部微弱切口受光
            accentPaint.color = 0x26FFFFFF
            canvas.drawRoundRect(
                bodyRect.left + 1f.dpToPx(),
                bodyRect.top,
                bodyRect.right - 1f.dpToPx(),
                bodyRect.top + topEdgeHeightPx,
                cornerRadiusPx,
                cornerRadiusPx,
                accentPaint
            )

            // 底部接触木板的深色阴影
            shadePaint.shader = LinearGradient(
                0f, bodyRect.bottom - shadowHeightPx, 0f, bodyRect.bottom,
                Color.TRANSPARENT,
                0x55000000,
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(
                bodyRect.left,
                bodyRect.bottom - shadowHeightPx,
                bodyRect.right,
                bodyRect.bottom,
                shadePaint
            )
            shadePaint.shader = null
        }

        // 3. 精装装帧线 / 书腰
        drawDecorations(canvas)

        // 4. 外轮廓线，增强并排书脊间的分隔层次
        borderPaint.color = if (isEInk) 0xFF222222.toInt() else 0x44000000
        canvas.drawRoundRect(bodyRect, cornerRadiusPx, cornerRadiusPx, borderPaint)

        // 5. 竖排书名
        drawVerticalTitle(canvas)
    }

    private fun ensureSpineShader(left: Float, right: Float, baseColor: Int) {
        if (cachedBodyLeft == left && cachedBodyRight == right && cachedBaseColor == baseColor && spineShadeShader != null) {
            return
        }
        cachedBodyLeft = left
        cachedBodyRight = right
        cachedBaseColor = baseColor
        spineShadeShader = LinearGradient(
            left, 0f, right, 0f,
            intArrayOf(
                0x48000000,
                0x24FFFFFF,
                0x00FFFFFF,
                0x14000000,
                0x52000000
            ),
            floatArrayOf(0f, 0.16f, 0.44f, 0.80f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    private fun drawDecorations(canvas: Canvas) {
        val left = bodyRect.left + 1.5f.dpToPx()
        val right = bodyRect.right - 1.5f.dpToPx()
        val topY = bodyRect.top + bandPaddingTopPx
        val bottomY = bodyRect.bottom - bandPaddingBottomPx
        if (bottomY <= topY + 20f.dpToPx()) return

        accentPaint.color = spec.accentColor
        when (spec.decorationType) {
            SpineDecorationType.DOUBLE_BAND -> {
                val gap = 3.2f.dpToPx()
                accentPaint.strokeWidth = lineStrokePx
                canvas.drawLine(left, topY, right, topY, accentPaint)
                canvas.drawLine(left, topY + gap, right, topY + gap, accentPaint)
                canvas.drawLine(left, bottomY - gap, right, bottomY - gap, accentPaint)
                canvas.drawLine(left, bottomY, right, bottomY, accentPaint)
            }

            SpineDecorationType.TOP_BOTTOM_BAND -> {
                val bandHeight = 4.5f.dpToPx()
                if (isEInk) {
                    accentPaint.strokeWidth = lineStrokePx
                    canvas.drawLine(left, topY, right, topY, accentPaint)
                    canvas.drawLine(left, bottomY, right, bottomY, accentPaint)
                } else {
                    val alphaColor = (spec.accentColor and 0x00FFFFFF) or 0x55000000
                    accentPaint.color = alphaColor
                    canvas.drawRect(bodyRect.left, topY, bodyRect.right, topY + bandHeight, accentPaint)
                    canvas.drawRect(bodyRect.left, bottomY - bandHeight, bodyRect.right, bottomY, accentPaint)
                }
            }

            SpineDecorationType.MINIMAL_LINE -> {
                accentPaint.strokeWidth = lineStrokePx
                canvas.drawLine(left + 2f.dpToPx(), topY, right - 2f.dpToPx(), topY, accentPaint)
                canvas.drawLine(left + 2f.dpToPx(), bottomY, right - 2f.dpToPx(), bottomY, accentPaint)
            }
        }
    }

    private fun drawVerticalTitle(canvas: Canvas) {
        if (verticalTitle.isEmpty()) return

        val topLimit = bodyRect.top + bandPaddingTopPx + textAreaExtraPaddingPx
        val bottomLimit = bodyRect.bottom - bandPaddingBottomPx - textAreaExtraPaddingPx
        val availableHeight = bottomLimit - topLimit
        if (availableHeight <= 16f.dpToPx()) return

        val maxByWidth = (bodyRect.width() * 0.56f).coerceIn(10f.spToPx(), 15f.spToPx())
        val minTextSize = 10f.spToPx()
        val charCount = verticalTitle.length

        // 根据书脊宽度与书名长度动态选择清晰舒适的字号
        val idealStep = availableHeight / max(1, charCount)
        val chosenSize = min(maxByWidth, max(minTextSize, idealStep * 0.86f))
        titlePaint.textSize = chosenSize
        titlePaint.color = spec.textColor

        val fm = titlePaint.fontMetrics
        val glyphHeight = fm.descent - fm.ascent
        val charStep = max(glyphHeight * 1.04f, chosenSize * 1.12f)
        val maxChars = max(1, (availableHeight / charStep).toInt())

        val displayText = if (charCount > maxChars) {
            if (maxChars >= 2) {
                verticalTitle.substring(0, maxChars - 1) + "︙"
            } else {
                verticalTitle.substring(0, 1)
            }
        } else {
            verticalTitle
        }

        val totalHeight = displayText.length * charStep
        // 靠上略微居中排布，贴近真实中文精装书脊排版习惯
        val startY = topLimit + min((availableHeight - totalHeight) * 0.35f, 16f.dpToPx())
        val centerX = bodyRect.centerX()

        for (i in displayText.indices) {
            val ch = displayText[i].toString()
            val cellCenterY = startY + i * charStep + charStep * 0.5f
            val baseline = cellCenterY - (fm.ascent + fm.descent) * 0.5f
            canvas.drawText(ch, centerX, baseline, titlePaint)
        }
    }
}
