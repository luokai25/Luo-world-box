package com.luokai.luoworldbox.core

import org.junit.Assert.*
import org.junit.Test

class DimensionalSystemsTest {
    @Test fun legacyDimensionalStateSerialUidRemainsStable() {
        assertEquals(1612876068032573844L, java.io.ObjectStreamClass.lookup(DimensionalState::class.java).serialVersionUID)
    }

    @Test fun observerMovesIndependentlyAlongFourthAxis() {
        val world = World(64, 64, 101L)
        assertEquals(0f, DimensionalSystems.state(world).observerW, 0.0001f)
        assertEquals(2.5f, DimensionalSystems.moveObserver(world, 2.5f), 0.0001f)
        assertEquals(1.5f, DimensionalSystems.moveObserver(world, -1f), 0.0001f)
        assertEquals(2f, DimensionalSystems.moveObserverZ(world, 2f), 0.0001f)
    }

    @Test fun playerCanCreateInspectAndMovePersistentFourDimensionalStructures() {
        val world = World(64, 64, 102L)
        DimensionalSystems.setObserverW(world, 4f)
        val item = DimensionalSystems.create(world, 12f, 18f)!!
        assertEquals(4f, item.w, 0.0001f)
        assertSame(item, DimensionalSystems.nearest(world, 12f, 18f, 0f, 4f, 3f))
        assertTrue(DimensionalSystems.moveTo(world, item.id, 22f, 26f))
        assertEquals(22f, item.x, 0.0001f)
        assertEquals(7f, DimensionalSystems.moveStructureW(world, item.id, 3f)!!, 0.0001f)
        assertEquals(2f, DimensionalSystems.moveStructureZ(world, item.id, 2f)!!, 0.0001f)
        assertTrue(DimensionalSystems.delete(world, item.id))
        assertNull(DimensionalSystems.nearest(world, 22f, 26f, 0f, 0f, 1f))
    }

    @Test fun tesseractProjectionProducesSixteenFiniteVertices() {
        val vertices = (0..15).map { DimensionalSystems.projectVertex(it, 0.7f) }
        assertEquals(16, vertices.size)
        assertTrue(vertices.all { it.size == 4 && it.all { value -> value.isFinite() } })
        assertTrue(vertices.distinctBy { it.joinToString(",") }.size > 8)
        val packed = FloatArray(64)
        DimensionalSystems.projectVertices(0.7f, packed)
        for (i in 0..15) {
            val reference = DimensionalSystems.projectVertex(i, 0.7f)
            for (axis in 0..3) assertEquals(reference[axis], packed[i * 4 + axis], 0.00001f)
        }
    }

    @Test fun fourDimensionalCellsCanBePaintedReplacedAndErasedAtDifferentSlices() {
        val world = World(64, 64, 105L)
        val first = DimensionalSystems.placeCell(world, 12f, 14f, 2f, 5f)!!
        assertEquals(2, first.z)
        assertEquals(5, first.w)
        assertEquals(1, DimensionalSystems.snapshotCells(world).size)
        val replacement = DimensionalSystems.placeCell(world, 12f, 14f, 2f, 5f)!!
        assertEquals(first.x, replacement.x)
        assertEquals(1, DimensionalSystems.snapshotCells(world).size)
        assertNotEquals(first.material, replacement.material)
        assertNotNull(DimensionalSystems.nearestCell(world, 12f, 14f, 2f, 5f, 1f))
        assertNull(DimensionalSystems.nearestCell(world, 12f, 14f, 0f, 0f, 1f))
        assertTrue(DimensionalSystems.removeCell(world, 12f, 14f, 2f, 5f))
        assertTrue(DimensionalSystems.snapshotCells(world).isEmpty())
    }

    @Test fun intermediateFourDimensionalSaveShapeMigrates() {
        val dir = createTempDir(prefix = "luo-dim4-intermediate-")
        try {
            val intermediate = DimensionalStateIntermediateCompat()
            intermediate.observerW = 7.5f
            intermediate.observerZ = 3f
            intermediate.structures.add(DimensionalStructure(11, "Intermediate Gate #11", "W-Gate", 9f, 10f, 3f, 7.5f))
            intermediate.cells.add(DimensionalCell(8, 9, 3, 7, "Axiom Glass"))
            java.io.ObjectOutputStream(java.io.File(dir, "mid.dim4").outputStream().buffered()).use { it.writeObject(intermediate) }
            val restored = World(64, 64, 107L)
            DimensionalSystems.load(dir, "mid", restored)
            assertEquals(7.5f, DimensionalSystems.state(restored).observerW, 0.0001f)
            assertEquals(3f, DimensionalSystems.state(restored).observerZ, 0.0001f)
            assertEquals(1, DimensionalSystems.snapshot(restored).size)
            assertEquals(1, DimensionalSystems.snapshotCells(restored).size)
        } finally { dir.deleteRecursively() }
    }

    @Test fun intermediateReleasedBinaryDescriptorMigratesWithoutLosingObserverCoordinates() {
        val dir = createTempDir(prefix = "luo-dim4-binary-compat-")
        try {
            val sourceDir = java.io.File(dir, "src/com/luokai/luoworldbox/core")
            sourceDir.mkdirs()
            val source = java.io.File(sourceDir, "DimensionalState.java")
            source.writeText(
                """
                package com.luokai.luoworldbox.core;
                import java.io.Serializable;
                import java.util.ArrayList;
                public final class DimensionalState implements Serializable {
                    private int version = 1;
                    private float observerW = 0f;
                    private float observerZ = 0f;
                    private int nextId = 1;
                    private int nextForm = 0;
                    private int nextMaterial = 0;
                    private final ArrayList structures = new ArrayList();
                    private final ArrayList cells = new ArrayList();
                    public final int getVersion(){return version;}
                    public final void setVersion(int v){version=v;}
                    public final float getObserverW(){return observerW;}
                    public final void setObserverW(float v){observerW=v;}
                    public final float getObserverZ(){return observerZ;}
                    public final void setObserverZ(float v){observerZ=v;}
                    public final int getNextId(){return nextId;}
                    public final void setNextId(int v){nextId=v;}
                    public final int getNextForm(){return nextForm;}
                    public final void setNextForm(int v){nextForm=v;}
                    public final int getNextMaterial(){return nextMaterial;}
                    public final void setNextMaterial(int v){nextMaterial=v;}
                    public final ArrayList getStructures(){return structures;}
                    public final ArrayList getCells(){return cells;}
                    public DimensionalState(){}
                }
                """.trimIndent()
            )
            val compiler = javax.tools.ToolProvider.getSystemJavaCompiler()!!
            assertEquals(0, compiler.run(null, null, null, "-d", dir.absolutePath, source.absolutePath))
            val loader = java.net.URLClassLoader(arrayOf(dir.toURI().toURL()), null)
            try {
                val oldClass = loader.loadClass("com.luokai.luoworldbox.core.DimensionalState")
                val oldState = oldClass.getDeclaredConstructor().newInstance()
                oldClass.getMethod("setObserverW", java.lang.Float.TYPE).invoke(oldState, 7.5f)
                oldClass.getMethod("setObserverZ", java.lang.Float.TYPE).invoke(oldState, -4f)
                java.io.ObjectOutputStream(java.io.File(dir, "binary.dim4").outputStream().buffered()).use { it.writeObject(oldState) }
            } finally { loader.close() }
            val restored = World(64, 64, 108L)
            DimensionalSystems.load(dir, "binary", restored)
            assertEquals(7.5f, DimensionalSystems.state(restored).observerW, 0.0001f)
            assertEquals(-4f, DimensionalSystems.state(restored).observerZ, 0.0001f)
        } finally { dir.deleteRecursively() }
    }

    @Test fun compatibilityDescriptorsKeepTheirReleasedSerialUids() {
        assertEquals(1612876068032573844L, java.io.ObjectStreamClass.lookup(DimensionalState::class.java).serialVersionUID)
        assertEquals(1612876068032573844L, java.io.ObjectStreamClass.lookup(DimensionalStateLegacyCompat::class.java).serialVersionUID)
        assertEquals(4232281567495990791L, java.io.ObjectStreamClass.lookup(DimensionalStateIntermediateCompat::class.java).serialVersionUID)
    }

    @Test fun firstFourDimensionalReleaseSaveStillLoads() {
        val dir = createTempDir(prefix = "luo-dim4-legacy-")
        try {
            val legacy = DimensionalState()
            legacy.observerW = 12.5f
            legacy.observerZ = -2f
            legacy.structures.add(DimensionalStructure(7, "Legacy Tesseract #7", "Tesseract Anchor", 4f, 5f, 0f, 12.5f))
            java.io.ObjectOutputStream(java.io.File(dir, "legacy.dim4").outputStream().buffered()).use { it.writeObject(legacy) }
            val restored = World(64, 64, 106L)
            DimensionalSystems.load(dir, "legacy", restored)
            assertEquals(12.5f, DimensionalSystems.state(restored).observerW, 0.0001f)
            assertEquals(-2f, DimensionalSystems.state(restored).observerZ, 0.0001f)
            assertEquals(1, DimensionalSystems.snapshot(restored).size)
            assertTrue(DimensionalSystems.snapshotCells(restored).isEmpty())
        } finally { dir.deleteRecursively() }
    }

    @Test fun corruptPrimaryFallsBackToLastKnownGoodBackup() {
        val dir = createTempDir(prefix = "luo-dim4-backup-")
        try {
            val world = World(64, 64, 104L)
            DimensionalSystems.setObserverW(world, 1f)
            DimensionalSystems.save(dir, "slot2", world)
            DimensionalSystems.setObserverW(world, 9f)
            DimensionalSystems.save(dir, "slot2", world)
            java.io.File(dir, "slot2.dim4").writeText("corrupt")
            val restored = World(64, 64, 104L)
            DimensionalSystems.load(dir, "slot2", restored)
            assertEquals(1f, DimensionalSystems.state(restored).observerW, 0.0001f)
        } finally { dir.deleteRecursively() }
    }

    @Test fun dimensionalStateSurvivesIndependentSaveAndLoad() {
        val dir = createTempDir(prefix = "luo-dim4-")
        try {
            val world = World(64, 64, 103L)
            DimensionalSystems.setObserverW(world, -3.25f)
            DimensionalSystems.moveObserverZ(world, 6.5f)
            DimensionalSystems.create(world, 8f, 9f)
            DimensionalSystems.placeCell(world, 7f, 8f, 3f, -2f)
            DimensionalSystems.save(dir, "slot1", world)
            val restored = World(64, 64, 103L)
            DimensionalSystems.load(dir, "slot1", restored)
            assertEquals(-3.25f, DimensionalSystems.state(restored).observerW, 0.0001f)
            assertEquals(6.5f, DimensionalSystems.state(restored).observerZ, 0.0001f)
            assertEquals(1, DimensionalSystems.state(restored).structures.size)
            assertEquals(1, DimensionalSystems.snapshotCells(restored).size)
        } finally { dir.deleteRecursively() }
    }
}
