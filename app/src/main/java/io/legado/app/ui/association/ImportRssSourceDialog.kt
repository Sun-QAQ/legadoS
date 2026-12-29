package io.legado.app.ui.association

import android.view.MenuItem
import androidx.appcompat.widget.Toolbar
import androidx.fragment.app.viewModels
import io.legado.app.R
import io.legado.app.constant.PreferKey
import io.legado.app.data.appDb
import io.legado.app.data.entities.RssSource
import io.legado.app.databinding.ItemSourceImportBinding
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.widget.dialog.CodeDialog
import io.legado.app.utils.GSON
import io.legado.app.utils.fromJsonObject
import io.legado.app.utils.putPrefBoolean

/**
 * 导入rss源弹出窗口
 */
class ImportRssSourceDialog() : BaseImportDialog<RssSource>(),
    Toolbar.OnMenuItemClickListener,
    CodeDialog.Callback {

    constructor(source: String, finishOnDismiss: Boolean = false) : this() {
        arguments = buildImportArgs(source, finishOnDismiss)
    }

    private val viewModel by viewModels<ImportRssSourceViewModel>()

    override val titleRes: Int = R.string.import_rss_source
    override val allItems: MutableList<RssSource> get() = viewModel.allSources
    override val selectStatus: MutableList<Boolean> get() = viewModel.selectStatus
    override val isSelectAll: Boolean get() = viewModel.isSelectAll
    override val selectCount: Int get() = viewModel.selectCount
    override val errorLiveData get() = viewModel.errorLiveData
    override val successLiveData get() = viewModel.successLiveData

    override fun onSetupMenu() {
        binding.toolBar.setOnMenuItemClickListener(this)
        binding.toolBar.inflateMenu(R.menu.import_source)
        binding.toolBar.menu.findItem(R.id.menu_keep_original_name)?.isChecked =
            AppConfig.importKeepName
        binding.toolBar.menu.findItem(R.id.menu_keep_group)?.isChecked =
            AppConfig.importKeepGroup
        binding.toolBar.menu.findItem(R.id.menu_keep_enable)?.isChecked =
            AppConfig.importKeepEnable
        binding.toolBar.menu.findItem(R.id.menu_select_new_source)?.isVisible = false
        binding.toolBar.menu.findItem(R.id.menu_select_update_source)?.isVisible = false
    }

    override fun startImport(source: String) = viewModel.importSource(source)

    override fun importSelect(finally: () -> Unit) = viewModel.importSelect(finally)

    override fun bindSourceItem(binding: ItemSourceImportBinding, item: RssSource, position: Int) {
        binding.cbSourceName.text = item.sourceName
        val localSource = viewModel.checkSources[position]
        binding.tvSourceState.text = when {
            localSource == null -> "新增"
            item.lastUpdateTime > localSource.lastUpdateTime -> "更新"
            else -> "已有"
        }
    }

    override fun onMenuItemClick(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.menu_new_group -> {
                showCustomGroupDialog(item, appDb.rssSourceDao.allGroups().toList()) { isAdd, groupName ->
                    viewModel.isAddGroup = isAdd
                    viewModel.groupName = groupName
                }
            }

            R.id.menu_keep_original_name -> {
                item.isChecked = !item.isChecked
                putPrefBoolean(PreferKey.importKeepName, item.isChecked)
            }

            R.id.menu_keep_group -> {
                item.isChecked = !item.isChecked
                putPrefBoolean(PreferKey.importKeepGroup, item.isChecked)
            }

            R.id.menu_keep_enable -> {
                item.isChecked = !item.isChecked
                AppConfig.importKeepEnable = item.isChecked
            }
        }
        return false
    }

    override fun onCodeSave(code: String, requestId: String?) {
        requestId?.toInt()?.let { position ->
            GSON.fromJsonObject<RssSource>(code).getOrNull()?.let { source ->
                updateItemAt(position, source)
            }
        }
    }
}
