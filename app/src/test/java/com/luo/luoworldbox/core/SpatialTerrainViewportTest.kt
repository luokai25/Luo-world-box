package com.luo.luoworldbox.core

import com.luokai.luoworldbox.core.Tile
import org.junit.Assert.assertTrue
import org.junit.Test

class SpatialTerrainViewportTest {
    @Test fun viewportBuildsOnlyWorldBoundedProjectedGeometry() {
        val frame = SpatialTerrainViewport.build(
            worldWidth = 64,
            worldHeight = 48,
            camera = Camera3DState(32f, 24f, pitchDegrees = 42f, zoom = 8f),
            worldSeed = 1234L,
            viewportWidth = 480f,
            viewportHeight = 800f
        ) { x, y -> if (x == 32 && y == 24) Tile.MOUNTAIN else Tile.GRASS }

        assertTrue(frame.minTileX >= 0 && frame.minTileY >= 0)
        assertTrue(frame.maxTileX < 64 && frame.maxTileY < 48)
        assertTrue(frame.quads.isNotEmpty())
        // The mesher culls fully off-screen quads; it intentionally does not clip
        // partially visible quads because Canvas/GPU viewport clipping owns that.
        assertTrue(frame.quads.all { q ->
            val xs = listOf(q.a.x, q.b.x, q.c.x, q.d.x)
            val ys = listOf(q.a.y, q.b.y, q.c.y, q.d.y)
            xs.maxOrNull()!! >= 0f && xs.minOrNull()!! <= 480f &&
                ys.maxOrNull()!! >= 0f && ys.minOrNull()!! <= 800f
        })
    }

    @Test fun viewportReturnsEmptyGeometryWhenCameraLooksOutsideWorld() {
        val frame = SpatialTerrainViewport.build(
            worldWidth = 32,
            worldHeight = 32,
            camera = Camera3DState(1000f, 1000f, pitchDegrees = 90f, zoom = 20f),
            worldSeed = 55L,
            viewportWidth = 400f,
            viewportHeight = 400f
        ) { _, _ -> Tile.GRASS }
        assertTrue(frame.quads.isEmpty())
    }
}
