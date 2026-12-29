package io.legado.app.ui.association

import android.annotation.SuppressLint
import android.content.Context
import android.content.DialogInterface
import android.os.Bundle
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import androidx.lifecycle.LiveData
import androidx.recyclerview.widget.LinearLayoutManager
import io.legado.app.R
import io.legado.app.base.BaseDialogFragment
import io.legado.app.base.adapter.ItemViewHolder
import io.legado.app.base.adapter.RecyclerAdapter
import io.legado.app.databinding.DialogCustomGroupBinding
import io.legado.app.databinding.DialogRecyclerViewBinding
import io.legado.app.databinding.ItemSourceImportBinding
import io.legado.app.lib.dialogs.alert
import io.legado.app.lib.theme.backgroundColor
import io.legado.app.ui.widget.dialog.CodeDialog
import io.legado.app.ui.widget.dialog.WaitDialog
import io.legado.app.utils.GSON
import io.legado.app.utils.dpToPx
import io.legado.app.utils.setLayout
import io.legado.app.utils.showDialogFragment
import io.legado.app.utils.viewbindingdelegate.viewBinding
import io.legado.app.utils.visible
import splitties.views.onClick

/**
 * 外部源与规则导入列表弹窗公共基类。
 */
abstract class BaseImportDialog<T : Any> : BaseDialogFragment(R.layout.dialog_recycler_view) {

    protected val binding by viewBinding(DialogRecyclerViewBinding::bind)
    protected val adapter by lazy { SourcesAdapter(requireContext()) }

    protected abstract val titleRes: Int
    protected abstract val allItems: MutableList<T>
    protected abstract val selectStatus: MutableList<Boolean>
    protected abstract val isSelectAll: Boolean
    protected abstract val selectCount: Int
    protected abstract val errorLiveData: LiveData<String>
    protected abstract val successLiveData: LiveData<Int>

    protected open fun onSetupMenu() {}
    protected abstract fun startImport(source: String)
    protected abstract fun importSelect(finally: () -> Unit)
    protected abstract fun bindSourceItem(binding: ItemSourceImportBinding, item: T, position: Int)

    protected fun buildImportArgs(source: String, finishOnDismiss: Boolean): Bundle {
        return Bundle().apply {
            putString("source", source)
            putBoolean("finishOnDismiss", finishOnDismiss)
        }
    }

    override fun onStart() {
        super.onStart()
        setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        if (arguments?.getBoolean("finishOnDismiss") == true) {
            activity?.finish()
        }
    }

    @SuppressLint("NotifyDataSetChanged")
    override fun onFragmentCreated(view: View, savedInstanceState: Bundle?) {
        binding.toolBar.setBackgroundColor(backgroundColor)
        binding.toolBar.setTitle(titleRes)
        binding.rotateLoading.visible()
        onSetupMenu()
        binding.recyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerView.adapter = adapter
        binding.tvCancel.visible()
        binding.tvCancel.setOnClickListener {
            dismissAllowingStateLoss()
        }
        binding.tvOk.visible()
        binding.tvOk.setOnClickListener {
            val waitDialog = WaitDialog(requireContext())
            waitDialog.show()
            importSelect {
                waitDialog.dismiss()
                dismissAllowingStateLoss()
            }
        }
        binding.tvFooterLeft.visible()
        binding.tvFooterLeft.setOnClickListener {
            val selectAll = isSelectAll
            selectStatus.forEachIndexed { index, b ->
                if (b != !selectAll) {
                    selectStatus[index] = !selectAll
                }
            }
            adapter.notifyDataSetChanged()
            upSelectText()
        }
        errorLiveData.observe(this) {
            binding.rotateLoading.gone()
            binding.tvMsg.apply {
                text = it
                visible()
            }
        }
        successLiveData.observe(this) {
            binding.rotateLoading.gone()
            if (it > 0) {
                adapter.setItems(allItems)
                upSelectText()
            } else {
                binding.tvMsg.apply {
                    setText(R.string.wrong_format)
                    visible()
                }
            }
        }
        val source = arguments?.getString("source")
        if (source.isNullOrEmpty()) {
            dismiss()
            return
        }
        startImport(source)
    }

    protected fun upSelectText() {
        val stringRes = if (isSelectAll) {
            R.string.select_cancel_count
        } else {
            R.string.select_all_count
        }
        binding.tvFooterLeft.text = getString(stringRes, selectCount, allItems.size)
    }

    protected fun updateItemAt(position: Int, item: T) {
        allItems[position] = item
        adapter.setItem(position, item)
    }

    protected fun showCustomGroupDialog(
        item: MenuItem,
        groups: List<String>,
        useNoButton: Boolean = false,
        onApply: (isAddGroup: Boolean, groupName: String?) -> Unit
    ) {
        alert(R.string.diy_edit_source_group) {
            val alertBinding = DialogCustomGroupBinding.inflate(layoutInflater).apply {
                textInputLayout.setHint(R.string.group_name)
                editView.setFilterValues(groups)
                editView.dropDownHeight = 180.dpToPx()
            }
            customView {
                alertBinding.root
            }
            okButton {
                val isAdd = alertBinding.swAddGroup.isChecked
                val groupName = alertBinding.editView.text?.toString()
                onApply(isAdd, groupName)
                if (groupName.isNullOrBlank()) {
                    item.title = getString(R.string.diy_source_group)
                } else {
                    val group = getString(R.string.diy_edit_source_group_title, groupName)
                    item.title = if (isAdd) "+$group" else group
                }
            }
            if (useNoButton) {
                noButton()
            } else {
                cancelButton()
            }
        }
    }

    inner class SourcesAdapter(context: Context) :
        RecyclerAdapter<T, ItemSourceImportBinding>(context) {

        override fun getViewBinding(parent: ViewGroup): ItemSourceImportBinding {
            return ItemSourceImportBinding.inflate(inflater, parent, false)
        }

        override fun convert(
            holder: ItemViewHolder,
            binding: ItemSourceImportBinding,
            item: T,
            payloads: MutableList<Any>
        ) {
            val pos = holder.layoutPosition
            binding.cbSourceName.isChecked = selectStatus[pos]
            bindSourceItem(binding, item, pos)
        }

        override fun registerListener(holder: ItemViewHolder, binding: ItemSourceImportBinding) {
            binding.apply {
                cbSourceName.setOnUserCheckedChangeListener { isChecked ->
                    selectStatus[holder.layoutPosition] = isChecked
                    upSelectText()
                }
                root.onClick {
                    cbSourceName.isChecked = !cbSourceName.isChecked
                    selectStatus[holder.layoutPosition] = cbSourceName.isChecked
                    upSelectText()
                }
                tvOpen.setOnClickListener {
                    val source = allItems[holder.layoutPosition]
                    showDialogFragment(
                        CodeDialog(
                            GSON.toJson(source),
                            disableEdit = false,
                            requestId = holder.layoutPosition.toString()
                        )
                    )
                }
            }
        }
    }
}
