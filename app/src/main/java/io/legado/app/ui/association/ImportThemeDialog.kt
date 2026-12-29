package io.legado.app.ui.association

import androidx.fragment.app.viewModels
import io.legado.app.R
import io.legado.app.databinding.ItemSourceImportBinding
import io.legado.app.help.config.ThemeConfig

class ImportThemeDialog() : BaseImportDialog<ThemeConfig.Config>() {

    constructor(source: String, finishOnDismiss: Boolean = false) : this() {
        arguments = buildImportArgs(source, finishOnDismiss)
    }

    private val viewModel by viewModels<ImportThemeViewModel>()

    override val titleRes: Int = R.string.import_theme
    override val allItems: MutableList<ThemeConfig.Config> get() = viewModel.allSources
    override val selectStatus: MutableList<Boolean> get() = viewModel.selectStatus
    override val isSelectAll: Boolean get() = viewModel.isSelectAll
    override val selectCount: Int get() = viewModel.selectCount
    override val errorLiveData get() = viewModel.errorLiveData
    override val successLiveData get() = viewModel.successLiveData

    override fun startImport(source: String) = viewModel.importSource(source)

    override fun importSelect(finally: () -> Unit) = viewModel.importSelect(finally)

    override fun bindSourceItem(
        binding: ItemSourceImportBinding,
        item: ThemeConfig.Config,
        position: Int
    ) {
        binding.cbSourceName.text = item.themeName
        val localSource = viewModel.checkSources[position]
        binding.tvSourceState.text = when {
            localSource == null -> "新增"
            localSource != item -> "更新"
            else -> "已有"
        }
    }
}
