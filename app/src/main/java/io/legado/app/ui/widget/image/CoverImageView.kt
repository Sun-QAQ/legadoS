package io.legado.app.ui.widget.image

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.text.TextPaint
import android.text.TextUtils
import android.util.AttributeSet
import android.view.ViewGroup
import androidx.appcompat.widget.AppCompatImageView
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.RequestOptions
import com.bumptech.glide.request.target.Target
import io.legado.app.R
import io.legado.app.constant.AppPattern
import io.legado.app.help.config.AppConfig
import io.legado.app.help.glide.ImageLoader
import io.legado.app.help.glide.OkHttpModelLoader
import io.legado.app.model.BookCover
import io.legado.app.utils.dpToPx

/**
 * 封面
 */
@Suppress("unused")
class CoverImageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    private val filletRadius: Float = 10f.dpToPx()
) : AppCompatImageView(context, attrs) {
    private var filletPath = Path()
    private val borderRect = RectF()
    private var viewWidth: Float = 0f
    private var viewHeight: Float = 0f
    private var defaultCover = true

    /**
     * 当前是否显示默认封面（无真实封面/加载失败）
     */
    val isDefaultCover: Boolean
        get() = defaultCover

    var bitmapPath: String? = null
        private set
    private var name: String? = null
    private var author: String? = null
    private val namePaint by lazy {
        TextPaint().apply {
            typeface = Typeface.DEFAULT_BOLD
            isAntiAlias = true
            textAlign = Paint.Align.LEFT
        }
    }
    private val authorPaint by lazy {
        TextPaint().apply {
            typeface = Typeface.DEFAULT
            isAntiAlias = true
            textAlign = Paint.Align.LEFT
        }
    }
    private val accentLinePaint by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
    }
    private val borderPaint by lazy {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }
    }

    override fun setLayoutParams(params: ViewGroup.LayoutParams?) {
        if (params != null) {
            val width = params.width
            if (width >= 0) {
                params.height = width * 7 / 5
            } else {
                params.height = ViewGroup.LayoutParams.WRAP_CONTENT
            }
        }
        super.setLayoutParams(params)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val measuredWidth = MeasureSpec.getSize(widthMeasureSpec)
        val measuredHeight = measuredWidth * 7 / 5
        super.onMeasure(
            widthMeasureSpec,
            MeasureSpec.makeMeasureSpec(measuredHeight, MeasureSpec.EXACTLY)
        )
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        viewWidth = width.toFloat()
        viewHeight = height.toFloat()
        filletPath.reset()
        if (width > filletRadius && viewHeight > filletRadius) {
            filletPath.apply {
                moveTo(filletRadius, 0f)
                lineTo(viewWidth - filletRadius, 0f)
                quadTo(viewWidth, 0f, viewWidth, filletRadius)
                lineTo(viewWidth, viewHeight - filletRadius)
                quadTo(viewWidth, viewHeight, viewWidth - filletRadius, viewHeight)
                lineTo(filletRadius, viewHeight)
                quadTo(0f, viewHeight, 0f, viewHeight - filletRadius)
                lineTo(0f, filletRadius)
                quadTo(0f, 0f, filletRadius, 0f)
                close()
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        if (!filletPath.isEmpty) {
            canvas.clipPath(filletPath)
        }
        super.onDraw(canvas)
        if (defaultCover && !isInEditMode) {
            drawNameAuthor(canvas)
        }
    }

    private fun drawNameAuthor(canvas: Canvas) {
        if (viewWidth <= 0f || viewHeight <= 0f) return

        val explicitTint = imageTintList?.getColorForState(drawableState, Color.TRANSPARENT)
        val hasExplicitTint = imageTintList != null
        val titleColor: Int
        val authorColor: Int
        val lineColor: Int
        if (hasExplicitTint && explicitTint != null) {
            val coverColor = ColorUtils.setAlphaComponent(explicitTint, 255)
            val blackContrast = ColorUtils.calculateContrast(Color.BLACK, coverColor)
            val whiteContrast = ColorUtils.calculateContrast(Color.WHITE, coverColor)
            val contrastColor = if (blackContrast >= whiteContrast) Color.BLACK else Color.WHITE
            titleColor = contrastColor
            authorColor = contrastColor
            lineColor = ColorUtils.setAlphaComponent(contrastColor, 128)
        } else {
            titleColor = ContextCompat.getColor(context, R.color.default_cover_title)
            authorColor = ContextCompat.getColor(context, R.color.default_cover_author)
            lineColor = ContextCompat.getColor(context, R.color.default_cover_accent_line)
        }

        // 内置默认封面绘制细圆角边框，强化卡片纸面质感
        if (!hasExplicitTint && BookCover.isUsingBuiltInDefaultCover) {
            val borderWidth = 1f.dpToPx()
            val halfBorder = borderWidth / 2f
            borderPaint.color = ContextCompat.getColor(context, R.color.default_cover_border)
            borderPaint.strokeWidth = borderWidth
            borderRect.set(halfBorder, halfBorder, viewWidth - halfBorder, viewHeight - halfBorder)
            val radius = (filletRadius - halfBorder).coerceAtLeast(0f)
            canvas.drawRoundRect(borderRect, radius, radius, borderPaint)
        }

        val paddingH = viewWidth * 0.11f
        val contentWidth = (viewWidth - paddingH * 2f).coerceAtLeast(1f)

        // 左上角极简短横线
        val lineY = viewHeight * 0.105f
        val lineWidth = viewWidth * 0.16f
        accentLinePaint.color = lineColor
        accentLinePaint.strokeWidth = maxOf(1.5f.dpToPx(), viewWidth * 0.022f)
        canvas.drawLine(paddingH, lineY, paddingH + lineWidth, lineY, accentLinePaint)

        // 左下角作者（横排、左对齐、单行省略）
        val authorBaselineY = viewHeight * 0.895f
        var authorTopY = viewHeight * 0.82f
        if (BookCover.drawBookAuthor && !author.isNullOrBlank()) {
            authorPaint.textSize = viewWidth * 0.095f
            authorPaint.color = authorColor
            authorPaint.style = Paint.Style.FILL
            val authorFm = authorPaint.fontMetrics
            authorTopY = authorBaselineY + authorFm.ascent
            val displayAuthor = TextUtils.ellipsize(
                author,
                authorPaint,
                contentWidth,
                TextUtils.TruncateAt.END
            ).toString()
            canvas.drawText(displayAuthor, paddingH, authorBaselineY, authorPaint)
        }

        // 左上书名（横排、左对齐、粗体、最多3行并自动省略）
        if (!BookCover.drawBookName || name.isNullOrBlank()) return
        namePaint.textSize = viewWidth * 0.145f
        namePaint.color = titleColor
        namePaint.style = Paint.Style.FILL
        val fm = namePaint.fontMetrics
        val lineHeight = (fm.descent - fm.ascent) * 1.18f
        val maxBottom = authorTopY - viewHeight * 0.05f
        var currentBaseline = lineY + viewHeight * 0.075f - fm.ascent
        val lines = wrapTitleLines(name.orEmpty(), namePaint, contentWidth, maxLines = 3)
        for (line in lines) {
            if (currentBaseline + fm.descent > maxBottom) break
            canvas.drawText(line, paddingH, currentBaseline, namePaint)
            currentBaseline += lineHeight
        }
    }

    private fun wrapTitleLines(
        text: String,
        paint: TextPaint,
        maxWidth: Float,
        maxLines: Int
    ): List<String> {
        if (text.isEmpty() || maxLines <= 0) return emptyList()
        val result = ArrayList<String>(maxLines)
        var start = 0
        val length = text.length
        while (start < length && result.size < maxLines) {
            val isLastLine = result.size == maxLines - 1
            if (isLastLine) {
                val remaining = text.substring(start).trimStart()
                result.add(
                    TextUtils.ellipsize(
                        remaining,
                        paint,
                        maxWidth,
                        TextUtils.TruncateAt.END
                    ).toString()
                )
                break
            }
            val count = paint.breakText(text, start, length, true, maxWidth, null)
            if (count <= 0) break
            val end = (start + count).coerceAtMost(length)
            result.add(text.substring(start, end).trimEnd())
            start = end
            while (start < length && text[start] == ' ') {
                start++
            }
        }
        return result
    }

    fun setHeight(height: Int) {
        val width = height * 5 / 7
        minimumWidth = width
    }

    private val glideListener by lazy {
        object : RequestListener<Drawable> {

            override fun onLoadFailed(
                e: GlideException?,
                model: Any?,
                target: Target<Drawable>,
                isFirstResource: Boolean
            ): Boolean {
                defaultCover = true
                return false
            }

            override fun onResourceReady(
                resource: Drawable,
                model: Any,
                target: Target<Drawable>?,
                dataSource: DataSource,
                isFirstResource: Boolean
            ): Boolean {
                defaultCover = false
                imageTintList = null
                return false
            }

        }
    }

    fun load(
        path: String? = null,
        name: String? = null,
        author: String? = null,
        loadOnlyWifi: Boolean = false,
        sourceOrigin: String? = null,
        fragment: Fragment? = null,
        lifecycle: Lifecycle? = null,
        onLoadFinish: (() -> Unit)? = null
    ) {
        this.bitmapPath = path
        this.name = name?.replace(AppPattern.bdRegex, "")?.trim()
        this.author = author?.replace(AppPattern.bdRegex, "")?.trim()
        defaultCover = true
        imageTintList = null
        invalidate()
        //每次加载使用独立实例, 避免imageTintList(尤其onResourceReady置空)修改共享的defaultDrawable导致颜色串扰
        val defaultCoverDrawable = BookCover.defaultDrawable.constantState?.newDrawable()
            ?: BookCover.defaultDrawable
        if (AppConfig.useDefaultCover) {
            ImageLoader.load(context, defaultCoverDrawable)
                .centerCrop()
                .into(this)
        } else {
            var options = RequestOptions().set(OkHttpModelLoader.loadOnlyWifiOption, loadOnlyWifi)
            if (sourceOrigin != null) {
                options = options.set(OkHttpModelLoader.sourceOriginOption, sourceOrigin)
            }
            var builder = if (fragment != null && lifecycle != null) {
                ImageLoader.load(fragment, lifecycle, path)
            } else {
                ImageLoader.load(context, path)//Glide自动识别http://,content://和file://
            }
            builder = builder.apply(options)
                .placeholder(defaultCoverDrawable)
                .error(defaultCoverDrawable)
                .listener(glideListener)
            if (onLoadFinish != null) {
                builder = builder.addListener(object : RequestListener<Drawable> {
                    override fun onLoadFailed(
                        e: GlideException?,
                        model: Any?,
                        target: Target<Drawable?>,
                        isFirstResource: Boolean
                    ): Boolean {
                        onLoadFinish.invoke()
                        return false
                    }

                    override fun onResourceReady(
                        resource: Drawable,
                        model: Any,
                        target: Target<Drawable?>?,
                        dataSource: DataSource,
                        isFirstResource: Boolean
                    ): Boolean {
                        onLoadFinish.invoke()
                        return false
                    }
                })
            }
            builder
                .centerCrop()
                .into(this)
        }
    }

}
