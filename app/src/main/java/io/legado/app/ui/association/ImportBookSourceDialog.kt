package io.legado.app.ui.association

import android.annotation.SuppressLint
import android.view.MenuItem
import androidx.appcompat.widget.Toolbar
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import io.legado.app.R
import io.legado.app.constant.PreferKey
import io.legado.app.data.appDb
import io.legado.app.data.entities.BookSource
import io.legado.app.databinding.ItemSourceImportBinding
import io.legado.app.help.config.AppConfig
import io.legado.app.ui.widget.dialog.CodeDialog
import io.legado.app.utils.GSON
import io.legado.app.utils.fromJsonObject
import io.legado.app.utils.putPrefBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 导入书源弹出窗口
 */
class ImportBookSourceDialog() : BaseImportDialog<BookSource>(),
    Toolbar.OnMenuItemClickListener,
    CodeDialog.Callback {

    constructor(source: String, finishOnDismiss: Boolean = false) : this() {
        arguments = buildImportArgs(source, finishOnDismiss)
    }

    private val viewModel by viewModels<ImportBookSourceViewModel>()

    override val titleRes: Int = R.string.import_book_source
    override val allItems: MutableList<BookSource> get() = viewModel.allSources
    override val selectStatus: MutableList<Boolean> get() = viewModel.selectStatus
    override val isSelectAll: Boolean get() = viewModel.isSelectAll
    override val selectCount: Int get() = viewModel.selectCount
    override val errorLiveData get() = viewModel.errorLiveData
    override val successLiveData get() = viewModel.successLiveData

    override fun onSetupMenu() {
        binding.toolBar.setOnMenuItemClickListener(this)
        binding.toolBar.inflateMenu(R.menu.import_source)
        binding.toolBar.menu.findItem(R.id.menu_keep_original_name)
            ?.isChecked = AppConfig.importKeepName
        binding.toolBar.menu.findItem(R.id.menu_keep_group)
            ?.isChecked = AppConfig.importKeepGroup
        binding.toolBar.menu.findItem(R.id.menu_keep_enable)
            ?.isChecked = AppConfig.importKeepEnable
    }

    override fun startImport(source: String) = viewModel.importSource(source)

    override fun importSelect(finally: () -> Unit) = viewModel.importSelect(finally)

    override fun bindSourceItem(binding: ItemSourceImportBinding, item: BookSource, position: Int) {
        binding.cbSourceName.text = item.bookSourceName
        val localSource = viewModel.checkSources[position]
        binding.tvSourceState.text = when {
            localSource == null -> "新增"
            item.lastUpdateTime > localSource.lastUpdateTime -> "更新"
            else -> "已有"
        }
    }

    @SuppressLint("NotifyDataSetChanged")
    override fun onMenuItemClick(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.menu_new_group -> {
                lifecycleScope.launch {
                    val groups = withContext(Dispatchers.IO) {
                        appDb.bookSourceDao.allGroups().toList()
                    }
                    showCustomGroupDialog(item, groups) { isAdd, groupName ->
                        viewModel.isAddGroup = isAdd
                        viewModel.groupName = groupName
                    }
                }
            }

            R.id.menu_select_new_source -> {
                val selectAllNew = viewModel.isSelectAllNew
                viewModel.newSourceStatus.forEachIndexed { index, b ->
                    if (b) {
                        viewModel.selectStatus[index] = !selectAllNew
                    }
                }
                adapter.notifyDataSetChanged()
                upSelectText()
            }

            R.id.menu_select_update_source -> {
                val selectAllUpdate = viewModel.isSelectAllUpdate
                viewModel.updateSourceStatus.forEachIndexed { index, b ->
                    if (b) {
                        viewModel.selectStatus[index] = !selectAllUpdate
                    }
                }
                adapter.notifyDataSetChanged()
                upSelectText()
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
            GSON.fromJsonObject<BookSource>(code).getOrNull()?.let { source ->
                updateItemAt(position, source)
            }
        }
    }
}
