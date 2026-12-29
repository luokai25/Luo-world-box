package com.luo.luoworldbox.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpatialIslandWorldLayoutTest {
    @Test fun miniWorldsArePlacedOutsideParentAndDoNotOverlap() {
        val placements = SpatialIslandWorldLayout.placements(
            parentWidth = 128,
            worlds = listOf(Triple(3, 128, 128), Triple(1, 96, 96), Triple(2, 128, 96), Triple(4, 64, 128))
        )
        assertEquals(listOf(1, 2, 3, 4), placements.map { it.islandId })
        assertTrue(placements.all { it.offsetX >= 128 + SpatialIslandWorldLayout.GAP_TILES })
        for (i in placements.indices) for (j in i + 1 until placements.size) {
            val a = placements[i]; val b = placements[j]
            val separated = a.offsetX + a.width <= b.offsetX || b.offsetX + b.width <= a.offsetX ||
                a.offsetY + a.height <= b.offsetY || b.offsetY + b.height <= a.offsetY
            assertTrue("island boxes $i and $j overlap", separated)
        }
    }

    @Test fun groupBoundsIncludeAllExternalBoxes() {
        val p = SpatialIslandWorldLayout.placements(128, listOf(Triple(7, 128, 128), Triple(8, 128, 128)))
        val bounds = SpatialIslandWorldLayout.bounds(128, 128, p)
        assertTrue(bounds.width > 128)
        assertEquals(128, bounds.height)
    }

    @Test fun localCameraPreservesTheVirtualWorldProjection() {
        val camera = Camera3DState(220f, 40f, yawDegrees = 17f, pitchDegrees = 58f, zoom = 2f)
        val placement = SpatialIslandWorldPlacement(5, 146f, 0f, 128, 128)
        val local = SpatialIslandWorldLayout.localCamera(camera, placement)
        val globalPoint = camera.project(146f + 12f, 7f, 2f, 800f, 600f)
        val localPoint = local.project(12f, 7f, 2f, 800f, 600f)
        assertEquals(globalPoint.x, localPoint.x, 0.0001f)
        assertEquals(globalPoint.y, localPoint.y, 0.0001f)
    }
}
