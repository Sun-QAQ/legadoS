package io.legado.app.ui.main.bookshelf.style3.books

/**
 * 仿真书架（书脊朝外）布局辅助计算。
 */
object Bookshelf3LayoutHelper {

    const val DEFAULT_SPAN_COUNT = 7
    const val MIN_SPAN_COUNT = 6
    const val MAX_SPAN_COUNT = 9

    /**
     * 将 AppConfig.bookshelfLayout 映射为仿真书架的每层书脊数量。
     * 0(列表) -> 默认 7 本；1..4(网格3..6列) -> 6..9 本。
     */
    fun resolveSpanCount(bookshelfLayout: Int): Int {
        if (bookshelfLayout <= 0) {
            return DEFAULT_SPAN_COUNT
        }
        return (bookshelfLayout + 5).coerceIn(MIN_SPAN_COUNT, MAX_SPAN_COUNT)
    }

    /**
     * 根据书架样式配置值解析对应的书架类型索引。
     * 0: 标签, 1: 文件夹, 2: 仿真书架
     */
    fun normalizeGroupStyle(bookGroupStyle: Int): Int {
        return when (bookGroupStyle) {
            1, 2 -> bookGroupStyle
            else -> 0
        }
    }
}
