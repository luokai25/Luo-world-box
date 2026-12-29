package com.luokai.luoworldbox

/**
 * Shared controllers for navigation history and simulation pause ownership.
 * They are UI-only state managers; world simulation remains owned by GameView.
 */
object LuoUIControllers {
    class PanelManager<T>(private val maxDepth: Int = 12) {
        private val entries = java.util.ArrayDeque<T>()

        val isEmpty: Boolean
            get() = entries.isEmpty()

        fun peek(): T? = entries.peekLast()

        fun push(value: T) {
            entries.addLast(value)
            while (entries.size > maxDepth.coerceAtLeast(1)) entries.removeFirst()
        }

        fun pop(): T? = if (entries.isEmpty()) null else entries.removeLast()

        fun clear() = entries.clear()
    }

    class WorldPauseManager {
        private var depth = 0
        private var wasPausedBeforeFirstDialog = false

        val isOpen: Boolean
            get() = depth > 0

        fun opened(currentAppPaused: Boolean) {
            if (depth == 0) wasPausedBeforeFirstDialog = currentAppPaused
            depth++
        }

        /**
         * Returns the state to restore when the final nested dialog closes.
         * Intermediate dismissals intentionally leave the simulation paused.
         */
        fun closed(): Boolean? {
            if (depth == 0) return null
            depth--
            return if (depth == 0) wasPausedBeforeFirstDialog else null
        }
    }
}
    object InputManager {
        const val LONG_PRESS_MS = 420L

        fun isTap(durationMs: Long, moved: Boolean): Boolean =
            !moved && durationMs < LONG_PRESS_MS

        fun isLongPress(durationMs: Long, moved: Boolean): Boolean =
            !moved && durationMs >= LONG_PRESS_MS
    }

