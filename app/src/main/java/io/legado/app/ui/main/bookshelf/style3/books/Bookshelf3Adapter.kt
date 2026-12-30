package io.legado.app.ui.main.bookshelf.style3.books

import android.content.Context
import android.os.Bundle
import android.view.ViewGroup
import androidx.core.view.isGone
import io.legado.app.base.adapter.ItemViewHolder
import io.legado.app.data.entities.Book
import io.legado.app.databinding.ItemBookshelfShelfBinding
import io.legado.app.help.book.isLocal
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.main.bookshelf.style1.books.BaseBooksAdapter
import io.legado.app.utils.dpToPx
import io.legado.app.utils.invisible
import splitties.views.onLongClick

/**
 * 仿真书架书籍适配器。
 */
class Bookshelf3Adapter(
    context: Context,
    private val callBack: CallBack,
    private var palette: ShelfThemePalette
) : BaseBooksAdapter<ItemBookshelfShelfBinding>(context) {

    fun updatePalette(newPalette: ShelfThemePalette) {
        if (palette != newPalette) {
            palette = newPalette
        }
    }

    override fun getViewBinding(parent: ViewGroup): ItemBookshelfShelfBinding {
        return ItemBookshelfShelfBinding.inflate(inflater, parent, false)
    }

    override fun convert(
        holder: ItemViewHolder,
        binding: ItemBookshelfShelfBinding,
        item: Book,
        payloads: MutableList<Any>
    ) = binding.run {
        applyTheme(binding)
        if (payloads.isEmpty()) {
            tvName.text = item.name
            ivCover.load(item.getDisplayCover(), item.name, item.author, false, item.origin)
            upRefresh(binding, item)
        } else {
            for (i in payloads.indices) {
                val bundle = payloads[i] as Bundle
                bundle.keySet().forEach {
                    when (it) {
                        "name" -> tvName.text = item.name
                        "cover" -> ivCover.load(
                            item.getDisplayCover(),
                            item.name,
                            item.author,
                            false,
                            item.origin
                        )

                        "refresh" -> upRefresh(binding, item)
                    }
                }
            }
        }
    }

    private fun applyTheme(binding: ItemBookshelfShelfBinding) = binding.run {
        tvName.setTextColor(palette.titleTextColor)
        vBookShadow.isGone = palette.isEInk
        vBookSpine.isGone = palette.isEInk
        flCoverFrame.elevation = if (palette.isEInk) 0f else 4f.dpToPx()
    }

    private fun upRefresh(binding: ItemBookshelfShelfBinding, item: Book) {
        if (!item.isLocal && callBack.isUpdate(item.bookUrl)) {
            binding.bvUnread.invisible()
            binding.rlLoading.visible()
        } else {
            binding.rlLoading.inVisible()
            if (AppConfig.showUnread) {
                binding.bvUnread.setBadgeCount(item.getUnreadChapterNum())
                binding.bvUnread.setHighlight(item.lastCheckCount > 0)
            } else {
                binding.bvUnread.invisible()
            }
        }
    }

    override fun registerListener(holder: ItemViewHolder, binding: ItemBookshelfShelfBinding) {
        holder.itemView.apply {
            setOnClickListener {
                getItem(holder.layoutPosition)?.let {
                    callBack.open(it)
                }
            }

            onLongClick {
                getItem(holder.layoutPosition)?.let {
                    callBack.openBookInfo(it)
                }
            }
        }
    }
}
