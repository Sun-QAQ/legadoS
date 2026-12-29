package io.legado.app.ui.association

import androidx.fragment.app.viewModels
import io.legado.app.R
import io.legado.app.data.entities.TxtTocRule
import io.legado.app.databinding.ItemSourceImportBinding

class ImportTxtTocRuleDialog() : BaseImportDialog<TxtTocRule>() {

    constructor(source: String, finishOnDismiss: Boolean = false) : this() {
        arguments = buildImportArgs(source, finishOnDismiss)
    }

    private val viewModel by viewModels<ImportTxtTocRuleViewModel>()

    override val titleRes: Int = R.string.import_txt_toc_rule
    override val allItems: MutableList<TxtTocRule> get() = viewModel.allSources
    override val selectStatus: MutableList<Boolean> get() = viewModel.selectStatus
    override val isSelectAll: Boolean get() = viewModel.isSelectAll
    override val selectCount: Int get() = viewModel.selectCount
    override val errorLiveData get() = viewModel.errorLiveData
    override val successLiveData get() = viewModel.successLiveData

    override fun startImport(source: String) = viewModel.importSource(source)

    override fun importSelect(finally: () -> Unit) = viewModel.importSelect(finally)

    override fun bindSourceItem(binding: ItemSourceImportBinding, item: TxtTocRule, position: Int) {
        binding.cbSourceName.text = item.name
        val localSource = viewModel.checkSources[position]
        binding.tvSourceState.text = when {
            localSource == null -> "新增"
            item != localSource -> "更新"
            else -> "已有"
        }
    }
}
