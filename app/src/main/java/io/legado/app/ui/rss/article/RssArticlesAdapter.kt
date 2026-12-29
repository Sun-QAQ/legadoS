package io.legado.app.ui.rss.article

import android.content.Context
import android.view.ViewGroup
import io.legado.app.base.adapter.ItemViewHolder
import io.legado.app.data.entities.RssArticle
import io.legado.app.databinding.ItemRssArticleBinding

class RssArticlesAdapter(context: Context, callBack: CallBack) :
    BaseRssArticlesAdapter<ItemRssArticleBinding>(context, callBack) {

    override fun getViewBinding(parent: ViewGroup): ItemRssArticleBinding {
        return ItemRssArticleBinding.inflate(inflater, parent, false)
    }

    override fun convert(
        holder: ItemViewHolder,
        binding: ItemRssArticleBinding,
        item: RssArticle,
        payloads: MutableList<Any>
    ) {
        bindArticle(binding.tvTitle, binding.tvPubDate, binding.imageView, item)
    }

    override fun registerListener(holder: ItemViewHolder, binding: ItemRssArticleBinding) {
        registerArticleClick(holder)
    }
}
