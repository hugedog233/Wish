package com.mt.wish

import com.mt.wish.ui.components.RetainedDialogState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RetainedDialogStateTest {
    @Test
    fun dismissKeepsContentUntilExitFinishes() {
        val state = RetainedDialogState<String>()
        state.show("saved")
        assertTrue(state.visible)
        assertEquals("saved", state.content)

        state.dismiss()
        assertFalse(state.visible)
        assertEquals("saved", state.content)

        state.onDismissFinished()
        assertNull(state.content)
    }

    @Test
    fun reopenBeforeExitFinishesKeepsNewContent() {
        val state = RetainedDialogState<String>()
        state.show("first")
        state.dismiss()
        state.show("second")
        state.onDismissFinished()

        assertTrue(state.visible)
        assertEquals("second", state.content)
    }

    @Test
    fun finishWhileVisibleDoesNotClearContent() {
        val state = RetainedDialogState<String>()
        state.show("open")
        state.onDismissFinished()

        assertTrue(state.visible)
        assertEquals("open", state.content)
    }
}
