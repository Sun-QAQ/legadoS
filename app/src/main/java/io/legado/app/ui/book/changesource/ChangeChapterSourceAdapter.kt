package io.legado.app.ui.book.changesource

import android.content.Context
import androidx.recyclerview.widget.DiffUtil
import io.legado.app.data.entities.SearchBook

class ChangeChapterSourceAdapter(
    context: Context,
    val viewModel: ChangeChapterSourceViewModel,
    val callBack: CallBack
) : BaseChangeSourceAdapter(context, callBack, confirmDelete = false) {

    override val diffItemCallback = object : DiffUtil.ItemCallback<SearchBook>() {
        override fun areItemsTheSame(oldItem: SearchBook, newItem: SearchBook): Boolean {
            return oldItem.bookUrl == newItem.bookUrl
        }

        override fun areContentsTheSame(oldItem: SearchBook, newItem: SearchBook): Boolean {
            return oldItem.originName == newItem.originName
                    && oldItem.getDisplayLastChapterTitle() == newItem.getDisplayLastChapterTitle()
        }
    }

    override fun onItemClick(item: SearchBook) {
        callBack.openToc(item)
    }

    interface CallBack : ActionCallBack {
        fun openToc(searchBook: SearchBook)
    }
}
