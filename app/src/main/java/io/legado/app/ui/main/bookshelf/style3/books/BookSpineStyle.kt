package io.legado.app.ui.main.bookshelf.style3.books

import kotlin.math.abs

/**
 * 仿真书脊装帧类型。
 */
enum class SpineDecorationType {
    /** 上下双细线精装 */
    DOUBLE_BAND,
    /** 上下色带书腰 */
    TOP_BOTTOM_BAND,
    /** 简约单线平装 */
    MINIMAL_LINE
}

/**
 * 单本书的确定性书脊外观参数（同一本书在滚动复用时保持稳定）。
 */
data class BookSpineSpec(
    val baseColor: Int,
    val accentColor: Int,
    val textColor: Int,
    val topTrimFraction: Float,
    val horizontalInsetFraction: Float,
    val decorationType: SpineDecorationType
)

/**
 * 仿真书脊样式生成与竖排文字预处理。
 */
object BookSpineStyle {

    private data class SpineColorSet(
        val base: Int,
        val accent: Int,
        val text: Int
    )

    // 日间经典实体书精装/布面书脊色板
    private val dayColors = listOf(
        SpineColorSet(0xFF2C4257.toInt(), 0xFFD9B878.toInt(), 0xFFF4E9D2.toInt()), // 藏青烫金
        SpineColorSet(0xFF7B2D26.toInt(), 0xFFE3C288.toInt(), 0xFFF7ECD8.toInt()), // 酒红烫金
        SpineColorSet(0xFF2F5241.toInt(), 0xFFD8BE86.toInt(), 0xFFF2ECE0.toInt()), // 墨绿米金
        SpineColorSet(0xFF8C5332.toInt(), 0xFFE8CFA0.toInt(), 0xFFFAF0DF.toInt()), // 赭石暖白
        SpineColorSet(0xFF4A3B59.toInt(), 0xFFD7BF92.toInt(), 0xFFF3ECF7.toInt()), // 黛紫浅金
        SpineColorSet(0xFF3E4E50.toInt(), 0xFFCDB994.toInt(), 0xFFF0F2EE.toInt()), // 青灰雅白
        SpineColorSet(0xFF5D4037.toInt(), 0xFFDAB980.toInt(), 0xFFF6EBDC.toInt()), // 胡桃棕金
        SpineColorSet(0xFF9E6B43.toInt(), 0xFF4A2E1B.toInt(), 0xFFFFF6E8.toInt()), // 焦糖驼色
        SpineColorSet(0xFF375A7F.toInt(), 0xFFD9C398.toInt(), 0xFFF1F5F9.toInt()), // 靛蓝象牙
        SpineColorSet(0xFF6B4C3B.toInt(), 0xFFE0C699.toInt(), 0xFFF8EFE2.toInt()), // 古铜羊皮
        SpineColorSet(0xFF465C4B.toInt(), 0xFFD2C19A.toInt(), 0xFFF2F4EE.toInt()), // 松绿米白
        SpineColorSet(0xFFD8C7AE.toInt(), 0xFF7D5A3C.toInt(), 0xFF2F2117.toInt())  // 宣纸米白
    )

    // 暗色模式低眩光精装书脊色板
    private val nightColors = listOf(
        SpineColorSet(0xFF243445.toInt(), 0xFFB89B64.toInt(), 0xFFE6DCC8.toInt()),
        SpineColorSet(0xFF5E2520.toInt(), 0xFFC4A56E.toInt(), 0xFFECE0CE.toInt()),
        SpineColorSet(0xFF253F33.toInt(), 0xFFB69F6F.toInt(), 0xFFE3DDD1.toInt()),
        SpineColorSet(0xFF6B4027.toInt(), 0xFFC8AE82.toInt(), 0xFFEDE3D2.toInt()),
        SpineColorSet(0xFF3B2F47.toInt(), 0xFFB9A37B.toInt(), 0xFFE6DFEB.toInt()),
        SpineColorSet(0xFF323E40.toInt(), 0xFFB09E7D.toInt(), 0xFFE2E5E1.toInt()),
        SpineColorSet(0xFF49332C.toInt(), 0xFFBC9E6B.toInt(), 0xFFEADFD0.toInt()),
        SpineColorSet(0xFF755033.toInt(), 0xFF382214.toInt(), 0xFFF0E6D7.toInt()),
        SpineColorSet(0xFF2B4663.toInt(), 0xFFBAA67F.toInt(), 0xFFE3E9F0.toInt()),
        SpineColorSet(0xFF543C2F.toInt(), 0xFFC2AA82.toInt(), 0xFFEBE2D5.toInt()),
        SpineColorSet(0xFF37483B.toInt(), 0xFFB2A382.toInt(), 0xFFE3E6E0.toInt()),
        SpineColorSet(0xFF5B5146.toInt(), 0xFFC7B28E.toInt(), 0xFFEDE5D8.toInt())
    )

    private val einkColor = SpineColorSet(
        base = 0xFFFFFFFF.toInt(),
        accent = 0xFF222222.toInt(),
        text = 0xFF000000.toInt()
    )

    fun resolveSpec(
        bookKey: String,
        isNightTheme: Boolean,
        isEInkMode: Boolean
    ): BookSpineSpec {
        val hash = stableHash(bookKey)
        val colorSet = when {
            isEInkMode -> einkColor
            isNightTheme -> nightColors[abs(hash) % nightColors.size]
            else -> dayColors[abs(hash) % dayColors.size]
        }
        // 顶部留白比例：0% ~ 12%，模拟现实书本高低错落且底部齐平
        val topTrimBucket = abs(hash ushr 8) % 7
        val topTrimFraction = topTrimBucket * 0.018f
        // 左右微差比例：2% ~ 6%，模拟书本厚薄微差
        val insetBucket = abs(hash ushr 12) % 3
        val horizontalInsetFraction = 0.02f + insetBucket * 0.02f
        val types = SpineDecorationType.entries
        val decorationType = types[abs(hash ushr 16) % types.size]

        return BookSpineSpec(
            baseColor = colorSet.base,
            accentColor = colorSet.accent,
            textColor = colorSet.text,
            topTrimFraction = topTrimFraction,
            horizontalInsetFraction = horizontalInsetFraction,
            decorationType = decorationType
        )
    }

    /**
     * 将横排标点转换为竖排适用字符，提升竖排书脊阅读体验。
     */
    fun toVerticalTitle(rawTitle: String): String {
        val trimmed = rawTitle.trim()
        if (trimmed.isEmpty()) return ""
        val sb = StringBuilder(trimmed.length)
        for (ch in trimmed) {
            if (ch == '\n' || ch == '\r') continue
            sb.append(
                when (ch) {
                    '《' -> '︽'
                    '》' -> '︾'
                    '〈' -> '︿'
                    '〉' -> '﹀'
                    '（', '(' -> '︵'
                    '）', ')' -> '︶'
                    '「' -> '﹁'
                    '」' -> '﹂'
                    '『' -> '﹃'
                    '』' -> '﹄'
                    '【', '[' -> '︻'
                    '】', ']' -> '︼'
                    '—', '-', '－' -> '︱'
                    '…' -> '︙'
                    else -> ch
                }
            )
        }
        return sb.toString()
    }

    private fun stableHash(key: String): Int {
        var h = 1125899907
        for (i in key.indices) {
            h = 31 * h + key[i].code
        }
        return h
    }
}
