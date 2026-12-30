package io.legado.app.ui.main.bookshelf.style3.books

import android.content.Context
import android.os.Bundle
import android.view.ViewGroup
import io.legado.app.base.adapter.ItemViewHolder
import io.legado.app.data.entities.Book
import io.legado.app.databinding.ItemBookshelfShelfBinding
import io.legado.app.help.book.isLocal
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.main.bookshelf.style1.books.BaseBooksAdapter
import io.legado.app.utils.invisible
import splitties.views.onLongClick

/**
 * 仿真书架（书脊朝外）书籍适配器。
 */
class Bookshelf3Adapter(
    context: Context,
    private val callBack: CallBack
) : BaseBooksAdapter<ItemBookshelfShelfBinding>(context) {

    override fun getViewBinding(parent: ViewGroup): ItemBookshelfShelfBinding {
        return ItemBookshelfShelfBinding.inflate(inflater, parent, false)
    }

    override fun convert(
        holder: ItemViewHolder,
        binding: ItemBookshelfShelfBinding,
        item: Book,
        payloads: MutableList<Any>
    ) = binding.run {
        if (payloads.isEmpty()) {
            vBookSpine.bind(item.name, item.author, AppConfig.isNightTheme, AppConfig.isEInkMode)
            upRefresh(binding, item)
        } else {
            for (i in payloads.indices) {
                val bundle = payloads[i] as Bundle
                bundle.keySet().forEach {
                    when (it) {
                        "name", "author" -> vBookSpine.bind(
                            item.name,
                            item.author,
                            AppConfig.isNightTheme,
                            AppConfig.isEInkMode
                        )

                        "refresh" -> upRefresh(binding, item)
                    }
                }
            }
        }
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
