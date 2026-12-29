package io.legado.app.ui.rss.source.manage

import androidx.fragment.app.activityViewModels
import io.legado.app.data.appDb
import io.legado.app.ui.widget.dialog.BaseGroupManageDialog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate

class GroupManageDialog : BaseGroupManageDialog() {

    private val viewModel: RssSourceViewModel by activityViewModels()

    override val applyRoundedBackground: Boolean = false
    override val showOkButton: Boolean = true

    override fun groupFlow(): Flow<List<String>> = appDb.rssSourceDao.flowGroups().conflate()

    override fun onAddGroup(group: String) = viewModel.addGroup(group)

    override fun onUpGroup(oldGroup: String, newGroup: String?) = viewModel.upGroup(oldGroup, newGroup)

    override fun onDelGroup(group: String) = viewModel.delGroup(group)
}
