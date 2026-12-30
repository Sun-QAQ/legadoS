package io.legado.app.ui.widget.text

import android.text.Editable
import android.text.TextWatcher
import android.view.View
import io.legado.app.R
import io.legado.app.databinding.ItemSourceEditBinding
import io.legado.app.ui.widget.code.SourceSyntaxHighlighter
import io.legado.app.ui.widget.code.useSourceSyntax

/**
 * 书源与订阅源编辑表单项的公共绑定逻辑。
 */
fun ItemSourceEditBinding.bindEditEntity(
    editEntity: EditEntity,
    maxLines: Int,
    setKeyTag: Boolean = false
) {
    if (setKeyTag) {
        editText.setTag(R.id.tag, editEntity.key)
    }
    editText.maxLines = maxLines
    if (editText.getTag(R.id.tag1) == null) {
        val listener = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                editText.isCursorVisible = false
                editText.isCursorVisible = true
                editText.isFocusable = true
                editText.isFocusableInTouchMode = true
            }

            override fun onViewDetachedFromWindow(v: View) {
            }
        }
        editText.addOnAttachStateChangeListener(listener)
        editText.setTag(R.id.tag1, listener)
    }
    editText.getTag(R.id.tag2)?.let {
        if (it is TextWatcher) {
            editText.removeTextChangedListener(it)
        }
    }
    editText.useSourceSyntax(SourceSyntaxHighlighter.languageForField(editEntity.key))
    editText.setText(editEntity.value)
    textInputLayout.hint = editEntity.hint
    val textWatcher = object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) {
        }

        override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {
        }

        override fun afterTextChanged(s: Editable?) {
            editEntity.value = s?.toString()
        }
    }
    editText.addTextChangedListener(textWatcher)
    editText.setTag(R.id.tag2, textWatcher)
}
