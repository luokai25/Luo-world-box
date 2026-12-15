package com.luokai.luoworldbox.core

import org.junit.Assert.assertEquals
import org.junit.Test

class TradeSystemsTest {
    @Test fun exportsTheStrongestItemFromASurplusJobCategory() {
        val origin = listOf(11, 12, 21)
        val destination = listOf(21, 22, 23)
        val index = TradeSystems.chooseExportIndex(
            origin, destination,
            jobOf = { it / 10 },
            powerOf = { (it % 10).toFloat() }
        )
        assertEquals(1, index)
    }

    @Test fun doesNotExportWhenThereIsNoSurplusOrDestinationIsFull() {
        assertEquals(
            -1,
            TradeSystems.chooseExportIndex(
                listOf(11), listOf(12),
                jobOf = { it / 10 },
                powerOf = { it.toFloat() }
            )
        )
        assertEquals(
            -1,
            TradeSystems.chooseExportIndex(
                listOf(11, 12), emptyList(), maxStock = 0,
                jobOf = { it / 10 },
                powerOf = { it.toFloat() }
            )
        )
    }
}
