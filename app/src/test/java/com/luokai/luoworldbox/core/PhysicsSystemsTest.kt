package com.luokai.luoworldbox.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhysicsSystemsTest {
    @Test fun steeringAcceleratesRatherThanTeleportingVelocity() {
        val result = PhysicsSystems.steer(0f, 0f, 4f, 0f, 2f, 0.25f)
        assertEquals(0.5f, result.first, 0.0001f)
        assertEquals(0f, result.second, 0.0001f)
    }

    @Test fun steeringCanBrakeAndReverseDirection() {
        val result = PhysicsSystems.steer(2f, 0f, -2f, 0f, 4f, 0.25f)
        assertEquals(1f, result.first, 0.0001f)
    }

    @Test fun blastImpulseFallsWithDistanceAndMass() {
        val nearLight = PhysicsSystems.radialImpulse(1f, 10f)
        val farLight = PhysicsSystems.radialImpulse(0.25f, 10f)
        val nearHeavy = PhysicsSystems.radialImpulse(1f, 80f)
        assertTrue(nearLight > farLight)
        assertTrue(nearLight > nearHeavy)
        assertEquals(0f, PhysicsSystems.radialImpulse(0f, 10f), 0.0001f)
    }

    @Test fun strongerHitsAndLighterBodiesReceiveMoreImpactImpulse() {
        val lightStrong = PhysicsSystems.impactImpulse(40f, 10f)
        val heavyStrong = PhysicsSystems.impactImpulse(40f, 80f)
        val lightWeak = PhysicsSystems.impactImpulse(10f, 10f)
        assertTrue(lightStrong > heavyStrong)
        assertTrue(lightStrong > lightWeak)
        assertTrue(lightStrong <= 1.8f)
    }

    @Test fun impulseRemainsBoundedForInvalidInputs() {
        assertTrue(PhysicsSystems.radialImpulse(4f, 0f) <= 5f)
        assertEquals(0f, PhysicsSystems.radialImpulse(-1f, 20f), 0.0001f)
    }
}
