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

    @Test fun environmentalWindPushesLightBodiesMoreThanHeavyBodies() {
        val light = PhysicsSystems.windImpulse(1f, 0f, 10f, 0.25f, 1f)
        val heavy = PhysicsSystems.windImpulse(1f, 0f, 80f, 0.25f, 1f)
        assertTrue(light.first > heavy.first)
        assertEquals(0f, light.second, 0.0001f)
        assertTrue(light.first <= 0.35f)
    }

    @Test fun environmentalWindIsBoundedAndRejectsInvalidVectors() {
        val strong = PhysicsSystems.windImpulse(10f, 10f, 0.1f, 0.25f, 1.5f)
        assertTrue(kotlin.math.sqrt(strong.first * strong.first + strong.second * strong.second) <= 0.3501f)
        assertEquals(0f, PhysicsSystems.windImpulse(Float.NaN, 1f, 10f, 0.25f, 1f).first, 0.0001f)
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

    @Test fun vortexCreatesTangentialMassAwareContinuousImpulse() {
        val light = PhysicsSystems.vortexImpulse(1f, 0f, 4f, 10f, 0.25f, 1f)
        val heavy = PhysicsSystems.vortexImpulse(1f, 0f, 4f, 80f, 0.25f, 1f)
        assertTrue(kotlin.math.abs(light.second) > kotlin.math.abs(heavy.second))
        assertTrue(light.first < 0f) // inward component
        assertTrue(light.second > 0f) // tangential component
        assertEquals(0f, PhysicsSystems.vortexImpulse(0f, 0f, 4f, 10f, 0.25f, 1f).first, 0.0001f)
        assertEquals(0f, PhysicsSystems.vortexImpulse(5f, 0f, 4f, 10f, 0.25f, 1f).second, 0.0001f)
    }

    @Test fun gravityWellPullsTowardItsCentreAndRespectsMassAndTime() {
        val light = PhysicsSystems.radialPullImpulse(2f, 0f, 5f, 10f, 0.25f, 1f)
        val heavy = PhysicsSystems.radialPullImpulse(2f, 0f, 5f, 80f, 0.25f, 1f)
        val halfStep = PhysicsSystems.radialPullImpulse(2f, 0f, 5f, 10f, 0.125f, 1f)
        assertTrue(light.first < 0f)
        assertEquals(0f, light.second, 0.0001f)
        assertTrue(kotlin.math.abs(light.first) > kotlin.math.abs(heavy.first))
        assertEquals(light.first * 0.5f, halfStep.first, 0.0001f)
        assertEquals(0f, PhysicsSystems.radialPullImpulse(6f, 0f, 5f, 10f, 0.25f, 1f).first, 0.0001f)
    }

    @Test fun impulseRemainsBoundedForInvalidInputs() {
        assertTrue(PhysicsSystems.radialImpulse(4f, 0f) <= 5f)
        assertEquals(0f, PhysicsSystems.radialImpulse(-1f, 20f), 0.0001f)
    }
}
