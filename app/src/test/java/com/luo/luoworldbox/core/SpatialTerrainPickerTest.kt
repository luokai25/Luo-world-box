package com.luo.luoworldbox.core

import com.luokai.luoworldbox.core.Tile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test

class SpatialTerrainPickerTest {
    @Test fun picksElevatedMountainTopAtShallowViewingAngle() {
        val camera = Camera3DState(150f, 150f, yawDegrees = 0f, pitchDegrees = 12f, zoom = 8f)
        val x = 150
        val y = 150
        val seed = 91L
        val tileAt: (Int, Int) -> Int = { tx, ty ->
            if (tx == x && ty == y) Tile.MOUNTAIN else Tile.GRASS
        }
        val elevation = SpatialTerrain.sample(x, y, Tile.MOUNTAIN, seed).elevation
        val screen = camera.project(x + 0.5f, y + 0.5f, elevation, 800f, 600f)
        val hit = SpatialTerrainPicker.pick(
            camera, 300, 300, seed, 800f, 600f, screen.x, screen.y, tileAt
        )
        assertNotNull(hit)
        assertEquals(x, hit!!.tileX)
        assertEquals(y, hit.tileY)
    }

    @Test fun picksTerrainAfterYawRotation() {
        val camera = Camera3DState(80f, 90f, yawDegrees = 67f, pitchDegrees = 24f, zoom = 9f)
        val x = 82
        val y = 91
        val seed = 17L
        val tileAt: (Int, Int) -> Int = { tx, ty ->
            if (tx == x && ty == y) Tile.MOUNTAIN else Tile.DEEP
        }
        val elevation = SpatialTerrain.sample(x, y, Tile.MOUNTAIN, seed).elevation
        val screen = camera.project(x + 0.5f, y + 0.5f, elevation, 720f, 520f)
        val hit = SpatialTerrainPicker.pick(
            camera, 180, 180, seed, 720f, 520f, screen.x, screen.y, tileAt
        )
        assertNotNull(hit)
        assertEquals(x, hit!!.tileX)
        assertEquals(y, hit.tileY)
    }

    @Test fun picksShallowWaterElevationAtLowPitch() {
        val camera = Camera3DState(60f, 60f, yawDegrees = 18f, pitchDegrees = 12f, zoom = 8f)
        val x = 61
        val y = 62
        val seed = 44L
        val tileAt: (Int, Int) -> Int = { tx, ty ->
            if (tx == x && ty == y) Tile.SHALLOW else Tile.DEEP
        }
        val elevation = SpatialTerrain.sample(x, y, Tile.SHALLOW, seed).elevation
        val screen = camera.project(x + 0.5f, y + 0.5f, elevation, 640f, 480f)
        val hit = SpatialTerrainPicker.pick(
            camera, 120, 120, seed, 640f, 480f, screen.x, screen.y, tileAt
        )
        assertNotNull(hit)
        assertEquals(x, hit!!.tileX)
        assertEquals(y, hit.tileY)
    }

    @Test fun returnsNullWhenTheScreenRayMissesTheWorld() {
        val hit = SpatialTerrainPicker.pick(
            Camera3DState(20f, 20f, pitchDegrees = 58f, zoom = 8f),
            40, 40, 12L, 400f, 400f, 10000f, 10000f
        ) { _, _ -> Tile.GRASS }
        assertNull(hit)
    }

    @Test fun stillPicksSubPixelTerrainAtWholeWorldZoom() {
        val camera = Camera3DState(
            1112f, 1112f, yawDegrees = 31f,
            pitchDegrees = Camera3DState.MIN_PITCH,
            zoom = Camera3DState.MIN_ZOOM
        )
        val x = 1112
        val y = 1112
        val seed = 73L
        val tileAt: (Int, Int) -> Int = { tx, ty ->
            if (tx == x && ty == y) Tile.MOUNTAIN else Tile.DEEP
        }
        val elevation = SpatialTerrain.sample(x, y, Tile.MOUNTAIN, seed).elevation
        val screen = camera.project(x + 0.5f, y + 0.5f, elevation, 393f, 780f)
        val hit = SpatialTerrainPicker.pick(
            camera, 2224, 2224, seed, 393f, 780f, screen.x, screen.y, tileAt
        )
        assertNotNull(hit)
        assertEquals(x, hit!!.tileX)
        assertEquals(y, hit.tileY)
    }
}
