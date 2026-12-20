package com.mt.wish.ui.components

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Visibility and payload for a Miuix dialog.
 *
 * Miuix plays the exit animation while `show` is false and only reports completion through
 * `onDismissFinished`; keep the payload until then so the closing panel does not blank out and
 * defer any navigation until the animation can finish.
 */
@Stable
class RetainedDialogState<T> {
    var visible by mutableStateOf(false)
        private set
    var content by mutableStateOf<T?>(null)
        private set

    fun show(content: T) {
        this.content = content
        visible = true
    }

    fun dismiss() {
        visible = false
    }

    fun onDismissFinished() {
        if (!visible) content = null
    }
}

/** Title/message payload for plain informational dialogs. */
data class DialogMessage(val title: String, val message: String)
