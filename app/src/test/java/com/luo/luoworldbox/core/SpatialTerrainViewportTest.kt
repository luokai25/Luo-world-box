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
        assertTrue(frame.quads.all { q ->
            listOf(q.a, q.b, q.c, q.d).all { it.x in 0f..480f && it.y in 0f..800f }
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
