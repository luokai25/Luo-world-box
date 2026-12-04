package com.luokai.luoworldbox.core

import org.junit.Test
import java.io.File

class SaveStorePathTest {
    @Test(expected = IllegalArgumentException::class)
    fun loadRejectsPathTraversalSlotNames() {
        SaveStore.load(File(System.getProperty("java.io.tmpdir")), "../outside")
    }

    @Test(expected = IllegalArgumentException::class)
    fun headerRejectsPathTraversalSlotNames() {
        SaveStore.header(File(System.getProperty("java.io.tmpdir")), "../../secrets")
    }

    @Test(expected = IllegalArgumentException::class)
    fun existsRejectsPathTraversalSlotNames() {
        SaveStore.exists(File(System.getProperty("java.io.tmpdir")), "nested/slot")
    }
}
