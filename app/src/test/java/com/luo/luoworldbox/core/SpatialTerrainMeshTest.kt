package com.luo.luoworldbox.core

import com.luokai.luoworldbox.core.Tile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpatialTerrainMeshTest {
    @Test fun tileProducesTopSurfaceAndOneVisibleEastCliff() {
        val mountain = SpatialTerrain.sample(4, 4, Tile.MOUNTAIN, 3L)
        val grass = SpatialTerrain.sample(5, 4, Tile.GRASS, 3L)
        val camera = Camera3DState(4f, 4f, yawDegrees = 0f, pitchDegrees = 35f, zoom = 8f)
        val mesh = SpatialTerrainMesh.buildTile(mountain, listOf(grass), camera, 800f, 600f)

        assertEquals(2, mesh.size)
        assertTrue(!mesh[0].isVerticalFace)
        assertTrue(mesh[1].isVerticalFace)
        assertEquals(SpatialTerrainFace.Direction.EAST, mesh[1].direction)
        assertTrue(mesh[1].c.y > mesh[1].b.y)
    }

    @Test fun flatTileProducesOnlyItsTopSurface() {
        val grass = SpatialTerrain.sample(4, 4, Tile.GRASS, 3L)
        val neighbor = SpatialTerrain.sample(5, 4, Tile.GRASS, 3L)
        val mesh = SpatialTerrainMesh.buildTile(
            grass, listOf(neighbor),
            Camera3DState(4f, 4f, pitchDegrees = 40f),
            800f, 600f
        )
        assertEquals(1, mesh.size)
        assertTrue(!mesh[0].isVerticalFace)
    }

    @Test fun elevationMovesProjectedTopAboveItsGroundPlane() {
        val camera = Camera3DState(0f, 0f, pitchDegrees = 30f, zoom = 10f)
        val low = camera.project(2f, 2f, 0f, 500f, 500f)
        val high = camera.project(2f, 2f, 3f, 500f, 500f)
        assertTrue(high.y < low.y)
    }
}
