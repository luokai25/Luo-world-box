package com.luokai.luoworldbox

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LuoUIControllersTest {
    @Test
    fun panelManagerRestoresNestedPanelsInLastInFirstOutOrder() {
        val panels = LuoUIControllers.PanelManager<String>(4)
        panels.push("world")
        panels.push("creature")
        panels.push("building")

        assertEquals("building", panels.pop())
        assertEquals("creature", panels.peek())
        assertEquals("creature", panels.pop())
        assertEquals("world", panels.pop())
        assertTrue(panels.isEmpty)
        assertNull(panels.pop())
    }

    @Test
    fun panelManagerBoundsHistoryWithoutChangingNewestEntryOrder() {
        val panels = LuoUIControllers.PanelManager<Int>(2)
        panels.push(1)
        panels.push(2)
        panels.push(3)

        assertEquals(3, panels.pop())
        assertEquals(2, panels.pop())
        assertNull(panels.pop())
    }

    @Test
    fun worldPauseManagerRestoresOriginalRunningStateAfterNestedDialogs() {
        val pause = LuoUIControllers.WorldPauseManager()
        pause.opened(false)
        pause.opened(true)

        assertTrue(pause.isOpen)
        assertNull(pause.closed())
        assertEquals(false, pause.closed())
        assertFalse(pause.isOpen)
        assertNull(pause.closed())
    }

    @Test
    fun worldPauseManagerPreservesAnAlreadyPausedWorld() {
        val pause = LuoUIControllers.WorldPauseManager()
        pause.opened(true)

        assertEquals(true, pause.closed())
        assertFalse(pause.isOpen)
    }

    @Test
    fun inputManagerSeparatesTapLongPressAndMovement() {
        val input = LuoUIControllers.InputManager

        assertTrue(input.isTap(180L, moved = false))
        assertFalse(input.isTap(420L, moved = false))
        assertTrue(input.isLongPress(420L, moved = false))
        assertFalse(input.isLongPress(900L, moved = true))
        assertFalse(input.isTap(90L, moved = true))
    }
}
