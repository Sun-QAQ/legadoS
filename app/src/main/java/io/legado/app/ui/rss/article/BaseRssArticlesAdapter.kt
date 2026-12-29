package io.legado.app.ui.rss.article

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.drawable.Drawable
import android.widget.ImageView
import android.widget.TextView
import androidx.viewbinding.ViewBinding
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.RequestOptions
import com.bumptech.glide.request.target.Target
import io.legado.app.R
import io.legado.app.base.adapter.ItemViewHolder
import io.legado.app.base.adapter.RecyclerAdapter
import io.legado.app.data.entities.RssArticle
import io.legado.app.help.glide.ImageLoader
import io.legado.app.help.glide.OkHttpModelLoader
import io.legado.app.utils.getCompatColor
import io.legado.app.utils.gone
import io.legado.app.utils.visible

abstract class BaseRssArticlesAdapter<VB : ViewBinding>(context: Context, val callBack: CallBack) :
    RecyclerAdapter<RssArticle, VB>(context) {

    @SuppressLint("CheckResult")
    protected fun bindArticle(
        tvTitle: TextView,
        tvPubDate: TextView,
        imageView: ImageView,
        item: RssArticle
    ) {
        tvTitle.text = item.title
        tvPubDate.text = item.pubDate
        if (item.image.isNullOrBlank() && !callBack.isGridLayout) {
            imageView.gone()
        } else {
            val options = RequestOptions().set(OkHttpModelLoader.sourceOriginOption, item.origin)
            ImageLoader.load(context, item.image).apply(options).apply {
                if (callBack.isGridLayout) {
                    placeholder(R.drawable.image_rss_article)
                } else {
                    addListener(object : RequestListener<Drawable> {
                        override fun onLoadFailed(
                            e: GlideException?,
                            model: Any?,
                            target: Target<Drawable>,
                            isFirstResource: Boolean
                        ): Boolean {
                            imageView.gone()
                            return false
                        }

                        override fun onResourceReady(
                            resource: Drawable,
                            model: Any,
                            target: Target<Drawable>?,
                            dataSource: DataSource,
                            isFirstResource: Boolean
                        ): Boolean {
                            imageView.visible()
                            return false
                        }
                    })
                }
            }.into(imageView)
        }
        val titleColor = if (item.read) R.color.tv_text_summary else R.color.primaryText
        tvTitle.setTextColor(context.getCompatColor(titleColor))
    }

    protected fun registerArticleClick(holder: ItemViewHolder) {
        holder.itemView.setOnClickListener {
            getItem(holder.layoutPosition)?.let {
                callBack.readRss(it)
            }
        }
    }

    interface CallBack {
        val isGridLayout: Boolean
        fun readRss(rssArticle: RssArticle)
    }
}
