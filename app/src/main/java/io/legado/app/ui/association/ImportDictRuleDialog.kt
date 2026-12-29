package io.legado.app.ui.association

import androidx.fragment.app.viewModels
import io.legado.app.R
import io.legado.app.data.entities.DictRule
import io.legado.app.databinding.ItemSourceImportBinding
import io.legado.app.ui.widget.dialog.CodeDialog
import io.legado.app.utils.GSON
import io.legado.app.utils.fromJsonObject

class ImportDictRuleDialog() : BaseImportDialog<DictRule>(), CodeDialog.Callback {

    constructor(source: String, finishOnDismiss: Boolean = false) : this() {
        arguments = buildImportArgs(source, finishOnDismiss)
    }

    private val viewModel by viewModels<ImportDictRuleViewModel>()

    override val titleRes: Int = R.string.import_dict_rule
    override val allItems: MutableList<DictRule> get() = viewModel.allSources
    override val selectStatus: MutableList<Boolean> get() = viewModel.selectStatus
    override val isSelectAll: Boolean get() = viewModel.isSelectAll
    override val selectCount: Int get() = viewModel.selectCount
    override val errorLiveData get() = viewModel.errorLiveData
    override val successLiveData get() = viewModel.successLiveData

    override fun startImport(source: String) = viewModel.importSource(source)

    override fun importSelect(finally: () -> Unit) = viewModel.importSelect(finally)

    override fun bindSourceItem(binding: ItemSourceImportBinding, item: DictRule, position: Int) {
        binding.cbSourceName.text = item.name
        val localSource = viewModel.checkSources[position]
        binding.tvSourceState.text = if (localSource == null) "新增" else "已有"
    }

    override fun onCodeSave(code: String, requestId: String?) {
        requestId?.toInt()?.let { position ->
            GSON.fromJsonObject<DictRule>(code).getOrNull()?.let { source ->
                updateItemAt(position, source)
            }
        }
    }
}
