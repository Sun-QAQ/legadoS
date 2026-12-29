package io.legado.app.ui.replace

import androidx.fragment.app.activityViewModels
import io.legado.app.data.appDb
import io.legado.app.ui.widget.dialog.BaseGroupManageDialog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate

class GroupManageDialog : BaseGroupManageDialog() {

    private val viewModel: ReplaceRuleViewModel by activityViewModels()

    override fun groupFlow(): Flow<List<String>> = appDb.replaceRuleDao.flowGroups().conflate()

    override fun onAddGroup(group: String) = viewModel.addGroup(group)

    override fun onUpGroup(oldGroup: String, newGroup: String?) = viewModel.upGroup(oldGroup, newGroup)

    override fun onDelGroup(group: String) = viewModel.delGroup(group)
}
