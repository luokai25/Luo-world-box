package com.luo.luoworldbox.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test

class SpatialIslandPickerTest {
    @Test fun picksIslandAtItsAnimatedProjectedTopCenter() {
        val camera = Camera3DState(30f, 30f, yawDegrees = 24f, pitchDegrees = 46f, zoom = 9f)
        val island = SpatialIslandInput(4, 34f, 27f, 6f, 18f)
        val point = SpatialWorldTransform(camera, 800f, 600f).project(
            island.centerX, island.centerY,
            island.altitude + (kotlin.math.sin(5.0 * 0.55 + island.id * 1.7) * 0.22).toFloat()
        )
        val hit = SpatialIslandPicker.pick(
            listOf(island), camera, 800f, 600f, point.x, point.y, 5.0
        )
        assertNotNull(hit)
        assertEquals(island.id, hit!!.island.id)
        assertEquals(0f, hit.normalizedDistance, 0.0001f)
    }

    @Test fun returnsNullOutsideEveryIslandHitEllipse() {
        val island = SpatialIslandInput(1, 20f, 20f, 4f, 10f)
        val hit = SpatialIslandPicker.pick(
            listOf(island), Camera3DState(20f, 20f, pitchDegrees = 55f, zoom = 8f),
            500f, 500f, 20f, 20f, 0.0
        )
        assertNull(hit)
    }

    @Test fun hitEllipseRotatesWithCameraYaw() {
        val camera = Camera3DState(30f, 30f, yawDegrees = 90f, pitchDegrees = 48f, zoom = 8f)
        val island = SpatialIslandInput(7, 30f, 30f, 6f, 14f)
        val transform = SpatialWorldTransform(camera, 720f, 520f)
        val pointAlongWorldX = transform.project(33f, 30f, 14f)
        val hit = SpatialIslandPicker.pick(
            listOf(island), camera, 720f, 520f,
            pointAlongWorldX.x, pointAlongWorldX.y, 0.0
        )
        assertEquals(island.id, hit?.island?.id)
    }

    @Test fun rejectsTouchesOutsideTheRenderedEllipticalMinorAxis() {
        val camera = Camera3DState(30f, 30f, yawDegrees = 0f, pitchDegrees = 90f, zoom = 8f)
        val island = SpatialIslandInput(8, 30f, 30f, 6f, 14f)
        val transform = SpatialWorldTransform(camera, 720f, 520f)
        val outsideMinorAxis = transform.project(30f, 30f + 5.1f, 14f)
        val hit = SpatialIslandPicker.pick(
            listOf(island), camera, 720f, 520f,
            outsideMinorAxis.x, outsideMinorAxis.y, 0.0
        )
        assertNull(hit)
    }

    @Test fun overlappingIslandHitsChooseTheClosestProjectedCenter() {
        val camera = Camera3DState(0f, 0f, pitchDegrees = 52f, zoom = 8f)
        val islands = listOf(
            SpatialIslandInput(1, 12f, 12f, 8f, 10f),
            SpatialIslandInput(2, 13f, 12f, 8f, 10f)
        )
        val transform = SpatialWorldTransform(camera, 600f, 600f)
        val nearer = transform.project(13f, 12f, 10f)
        val hit = SpatialIslandPicker.pick(
            islands, camera, 600f, 600f, nearer.x, nearer.y, 0.0
        )
        assertEquals(2, hit?.island?.id)
    }
}
