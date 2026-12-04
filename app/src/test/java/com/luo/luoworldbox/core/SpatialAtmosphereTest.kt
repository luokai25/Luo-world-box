package com.luo.luoworldbox.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpatialAtmosphereTest {
    @Test fun cloudLayoutIsDeterministicForASeedAndTime() {
        val first = SpatialAtmosphere.clouds(42L, 12.5, 900f, 700f, 35f, 54f)
        val second = SpatialAtmosphere.clouds(42L, 12.5, 900f, 700f, 35f, 54f)
        assertEquals(first, second)
        assertEquals(14, first.size)
    }

    @Test fun cloudsDriftOverTimeAndRespondToCameraPitchAndYaw() {
        val still = SpatialAtmosphere.clouds(42L, 1.0, 900f, 700f, 0f, 90f)
        val later = SpatialAtmosphere.clouds(42L, 8.0, 900f, 700f, 0f, 90f)
        val angled = SpatialAtmosphere.clouds(42L, 1.0, 900f, 700f, 45f, 45f)
        assertNotEquals(still, later)
        assertNotEquals(still, angled)
    }

    @Test fun cloudGeometryAndOpacityStayWithinSafeBounds() {
        val clouds = SpatialAtmosphere.clouds(99L, 0.0, 480f, 800f, 0f, 58f, 30)
        assertEquals(30, clouds.size)
        assertTrue(clouds.all { it.width > 0f && it.height > 0f && it.alpha in 12..58 && it.layer in 0..2 })
    }
}
