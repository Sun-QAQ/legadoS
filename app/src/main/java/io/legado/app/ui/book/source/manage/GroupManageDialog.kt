package io.legado.app.ui.book.source.manage

import androidx.fragment.app.activityViewModels
import io.legado.app.data.appDb
import io.legado.app.ui.widget.dialog.BaseGroupManageDialog
import kotlinx.coroutines.flow.Flow

class GroupManageDialog : BaseGroupManageDialog() {

    private val viewModel: BookSourceViewModel by activityViewModels()

    override fun groupFlow(): Flow<List<String>> = appDb.bookSourceDao.flowGroups()

    override fun onAddGroup(group: String) = viewModel.addGroup(group)

    override fun onUpGroup(oldGroup: String, newGroup: String?) = viewModel.upGroup(oldGroup, newGroup)

    override fun onDelGroup(group: String) = viewModel.delGroup(group)
}
