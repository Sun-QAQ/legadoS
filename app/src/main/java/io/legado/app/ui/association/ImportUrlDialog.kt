package io.legado.app.ui.association

import android.annotation.SuppressLint
import android.content.Context
import android.view.LayoutInflater
import androidx.fragment.app.Fragment
import io.legado.app.R
import io.legado.app.databinding.DialogEditTextBinding
import io.legado.app.lib.dialogs.alert
import io.legado.app.utils.ACache
import io.legado.app.utils.isAbsUrl
import io.legado.app.utils.splitNotBlank

/**
 * 书源、订阅源、规则等管理页通用的网络导入 URL 历史输入弹窗。
 */
@SuppressLint("InflateParams")
fun Context.showImportUrlDialog(
    cacheKey: String,
    defaultUrl: String? = null,
    showCancel: Boolean = true,
    onConfirm: (String) -> Unit
) {
    val aCache = ACache.get(cacheDir = false)
    val cacheUrls: MutableList<String> = aCache
        .getAsString(cacheKey)
        ?.splitNotBlank(",")
        ?.toMutableList() ?: mutableListOf()
    if (!defaultUrl.isNullOrBlank() && !cacheUrls.contains(defaultUrl)) {
        cacheUrls.add(0, defaultUrl)
    }
    alert(titleResource = R.string.import_on_line) {
        val alertBinding = DialogEditTextBinding.inflate(LayoutInflater.from(this@showImportUrlDialog)).apply {
            editView.hint = "url"
            editView.setFilterValues(cacheUrls)
            editView.delCallBack = {
                cacheUrls.remove(it)
                aCache.put(cacheKey, cacheUrls.joinToString(","))
            }
        }
        customView { alertBinding.root }
        okButton {
            val text = alertBinding.editView.text?.toString()
            text?.let {
                if (it.isAbsUrl() && !cacheUrls.contains(it)) {
                    cacheUrls.add(0, it)
                    aCache.put(cacheKey, cacheUrls.joinToString(","))
                }
                onConfirm(it)
            }
        }
        if (showCancel) {
            cancelButton()
        }
    }
}

fun Fragment.showImportUrlDialog(
    cacheKey: String,
    defaultUrl: String? = null,
    showCancel: Boolean = true,
    onConfirm: (String) -> Unit
) {
    requireContext().showImportUrlDialog(
        cacheKey = cacheKey,
        defaultUrl = defaultUrl,
        showCancel = showCancel,
        onConfirm = onConfirm
    )
}
