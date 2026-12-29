package io.legado.app.ui.association

import android.annotation.SuppressLint
import android.view.MenuItem
import androidx.appcompat.widget.Toolbar
import androidx.fragment.app.viewModels
import io.legado.app.R
import io.legado.app.constant.PreferKey
import io.legado.app.data.appDb
import io.legado.app.data.entities.ReplaceRule
import io.legado.app.databinding.ItemSourceImportBinding
import io.legado.app.ui.widget.dialog.CodeDialog
import io.legado.app.utils.GSON
import io.legado.app.utils.fromJsonObject
import io.legado.app.utils.putPrefBoolean

class ImportReplaceRuleDialog() : BaseImportDialog<ReplaceRule>(),
    Toolbar.OnMenuItemClickListener,
    CodeDialog.Callback {

    constructor(source: String, finishOnDismiss: Boolean = false) : this() {
        arguments = buildImportArgs(source, finishOnDismiss)
    }

    private val viewModel by viewModels<ImportReplaceRuleViewModel>()

    override val titleRes: Int = R.string.import_replace_rule
    override val allItems: MutableList<ReplaceRule> get() = viewModel.allRules
    override val selectStatus: MutableList<Boolean> get() = viewModel.selectStatus
    override val isSelectAll: Boolean get() = viewModel.isSelectAll
    override val selectCount: Int get() = viewModel.selectCount
    override val errorLiveData get() = viewModel.errorLiveData
    override val successLiveData get() = viewModel.successLiveData

    override fun onSetupMenu() {
        binding.toolBar.setOnMenuItemClickListener(this)
        binding.toolBar.inflateMenu(R.menu.import_replace)
    }

    override fun startImport(source: String) = viewModel.import(source)

    override fun importSelect(finally: () -> Unit) = viewModel.importSelect(finally)

    @SuppressLint("SetTextI18n")
    override fun bindSourceItem(
        binding: ItemSourceImportBinding,
        item: ReplaceRule,
        position: Int
    ) {
        binding.cbSourceName.text = if (item.group.isNullOrBlank()) {
            item.name
        } else {
            "${item.name}(${item.group})"
        }
        val localRule = viewModel.checkRules[position]
        binding.tvSourceState.text = when {
            localRule == null -> "新增"
            item.pattern != localRule.pattern
                    || item.replacement != localRule.replacement
                    || item.isRegex != localRule.isRegex
                    || item.scope != localRule.scope -> "更新"

            else -> "已有"
        }
    }

    override fun onMenuItemClick(item: MenuItem?): Boolean {
        when (item?.itemId) {
            R.id.menu_new_group -> {
                showCustomGroupDialog(
                    item,
                    appDb.replaceRuleDao.allGroups().toList(),
                    useNoButton = true
                ) { isAdd, groupName ->
                    viewModel.isAddGroup = isAdd
                    viewModel.groupName = groupName
                }
            }

            R.id.menu_keep_original_name -> {
                item.isChecked = !item.isChecked
                putPrefBoolean(PreferKey.importKeepName, item.isChecked)
            }
        }
        return true
    }

    override fun onCodeSave(code: String, requestId: String?) {
        requestId?.toInt()?.let { position ->
            GSON.fromJsonObject<ReplaceRule>(code).getOrNull()?.let { rule ->
                updateItemAt(position, rule)
            }
        }
    }
}
