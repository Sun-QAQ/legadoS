package io.legado.app.lib.theme.view

import android.widget.CompoundButton

/**
 * 区分用户主动点击与代码修改选中状态的公共委托。
 */
internal class UserCheckedChangeHelper {

    private var isUserAction = false

    inline fun performUserClick(superPerformClick: () -> Boolean): Boolean {
        isUserAction = true
        val result = superPerformClick()
        isUserAction = false
        return result
    }

    fun setOnUserCheckedChangeListener(
        button: CompoundButton,
        listener: ((Boolean) -> Unit)?
    ) {
        if (listener == null) {
            button.setOnCheckedChangeListener(null)
            return
        }
        button.setOnCheckedChangeListener { _, isChecked ->
            if (isUserAction) {
                listener.invoke(isChecked)
            }
        }
    }
}
