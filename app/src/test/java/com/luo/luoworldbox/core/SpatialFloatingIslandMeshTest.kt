package com.luo.luoworldbox.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpatialFloatingIslandMeshTest {
    @Test fun islandHasClosedTopUndersideAndSideWallGeometry() {
        val transform = SpatialWorldTransform(
            Camera3DState(0f, 0f, pitchDegrees = 38f, zoom = 10f), 800f, 600f
        )
        val mesh = SpatialFloatingIslandMesh.build(
            islandId = 7, centerX = 12f, centerY = 9f, radius = 6f,
            altitude = 14f, transform = transform, segments = 20
        )
        assertEquals(20, mesh.topRing.size)
        assertEquals(20, mesh.undersideRing.size)
        assertEquals(20, mesh.sideFaces.size)
        assertEquals(mesh.topRing.first(), mesh.sideFaces.first().a)
        assertEquals(mesh.topRing.first(), mesh.sideFaces.last().b)
    }

    @Test fun undersideProjectsLowerThanTopAtAnAngledCamera() {
        val transform = SpatialWorldTransform(
            Camera3DState(0f, 0f, pitchDegrees = 35f, zoom = 8f), 500f, 500f
        )
        val mesh = SpatialFloatingIslandMesh.build(2, 10f, 10f, 5f, 12f, transform)
        assertTrue(mesh.undersideRing[0].y > mesh.topRing[0].y)
        assertNotEquals(mesh.topRing[0], mesh.undersideRing[0])
    }

    @Test fun islandSilhouetteIsDeterministicForTheSameIslandId() {
        val transform = SpatialWorldTransform(Camera3DState(0f, 0f), 400f, 400f)
        val first = SpatialFloatingIslandMesh.build(99, 20f, 30f, 8f, 6f, transform)
        val second = SpatialFloatingIslandMesh.build(99, 20f, 30f, 8f, 6f, transform)
        assertEquals(first, second)
    }
}
