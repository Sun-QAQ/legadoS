package io.legado.app.ui.book.changesource

import android.content.Context
import androidx.recyclerview.widget.DiffUtil
import io.legado.app.data.entities.SearchBook

class ChangeBookSourceAdapter(
    context: Context,
    val viewModel: ChangeBookSourceViewModel,
    val callBack: CallBack
) : BaseChangeSourceAdapter(context, callBack, confirmDelete = true) {

    override val diffItemCallback = object : DiffUtil.ItemCallback<SearchBook>() {
        override fun areItemsTheSame(oldItem: SearchBook, newItem: SearchBook): Boolean {
            return oldItem.bookUrl == newItem.bookUrl
        }

        override fun areContentsTheSame(oldItem: SearchBook, newItem: SearchBook): Boolean {
            return oldItem.originName == newItem.originName
                    && oldItem.getDisplayLastChapterTitle() == newItem.getDisplayLastChapterTitle()
                    && oldItem.chapterWordCountText == newItem.chapterWordCountText
                    && oldItem.respondTime == newItem.respondTime
        }
    }

    override fun onItemClick(item: SearchBook) {
        if (item.bookUrl != callBack.oldBookUrl) {
            callBack.changeTo(item)
        }
    }

    interface CallBack : ActionCallBack {
        fun changeTo(searchBook: SearchBook)
    }
}
