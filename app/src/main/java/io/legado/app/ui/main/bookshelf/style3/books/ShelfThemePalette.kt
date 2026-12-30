package io.legado.app.ui.main.bookshelf.style3.books

/**
 * 仿真书架配色方案，适配日间、暗色与墨水屏模式。
 */
data class ShelfThemePalette(
    val isEInk: Boolean,
    val backboardStart: Int,
    val backboardEnd: Int,
    val sideFrameStart: Int,
    val sideFrameEnd: Int,
    val sideInnerShadow: Int,
    val shelfTopStart: Int,
    val shelfTopEnd: Int,
    val shelfFrontStart: Int,
    val shelfFrontEnd: Int,
    val shelfHighlight: Int,
    val shelfBottomBorder: Int,
    val shelfDropShadow: Int,
    val woodGrain: Int,
    val titleTextColor: Int,
    val emptyTextColor: Int
) {
    companion object {

        fun resolve(isNightTheme: Boolean, isEInkMode: Boolean): ShelfThemePalette {
            return when {
                isEInkMode -> ShelfThemePalette(
                    isEInk = true,
                    backboardStart = 0xFFFFFFFF.toInt(),
                    backboardEnd = 0xFFFFFFFF.toInt(),
                    sideFrameStart = 0xFFEFEFEF.toInt(),
                    sideFrameEnd = 0xFFEFEFEF.toInt(),
                    sideInnerShadow = 0xFF333333.toInt(),
                    shelfTopStart = 0xFFF5F5F5.toInt(),
                    shelfTopEnd = 0xFFE8E8E8.toInt(),
                    shelfFrontStart = 0xFFDADADA.toInt(),
                    shelfFrontEnd = 0xFFC8C8C8.toInt(),
                    shelfHighlight = 0xFF222222.toInt(),
                    shelfBottomBorder = 0xFF111111.toInt(),
                    shelfDropShadow = 0x00000000,
                    woodGrain = 0x00000000,
                    titleTextColor = 0xFF000000.toInt(),
                    emptyTextColor = 0xFF222222.toInt()
                )

                isNightTheme -> ShelfThemePalette(
                    isEInk = false,
                    backboardStart = 0xFF28201B.toInt(),
                    backboardEnd = 0xFF1D1713.toInt(),
                    sideFrameStart = 0xFF3C2D23.toInt(),
                    sideFrameEnd = 0xFF271D16.toInt(),
                    sideInnerShadow = 0x88000000.toInt(),
                    shelfTopStart = 0xFF3A2B21.toInt(),
                    shelfTopEnd = 0xFF4F3B2E.toInt(),
                    shelfFrontStart = 0xFF5D4636.toInt(),
                    shelfFrontEnd = 0xFF3E2D22.toInt(),
                    shelfHighlight = 0x55A68368,
                    shelfBottomBorder = 0xFF20150E.toInt(),
                    shelfDropShadow = 0xAA000000.toInt(),
                    woodGrain = 0x22140C07,
                    titleTextColor = 0xFFE8DCCE.toInt(),
                    emptyTextColor = 0xFFB8A694.toInt()
                )

                else -> ShelfThemePalette(
                    isEInk = false,
                    backboardStart = 0xFFDCC3A3.toInt(),
                    backboardEnd = 0xFFCBA982.toInt(),
                    sideFrameStart = 0xFFA5774B.toInt(),
                    sideFrameEnd = 0xFF8C5E35.toInt(),
                    sideInnerShadow = 0x553B200B,
                    shelfTopStart = 0xFFC4986B.toInt(),
                    shelfTopEnd = 0xFFE2C39C.toInt(),
                    shelfFrontStart = 0xFFBD8D5A.toInt(),
                    shelfFrontEnd = 0xFF966639.toInt(),
                    shelfHighlight = 0x88F7E3C6.toInt(),
                    shelfBottomBorder = 0xFF6B4423.toInt(),
                    shelfDropShadow = 0x663A1F0B,
                    woodGrain = 0x22683D18,
                    titleTextColor = 0xFF3B2415.toInt(),
                    emptyTextColor = 0xFF5A3B24.toInt()
                )
            }
        }
    }
}
