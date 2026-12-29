package com.luokai.luoworldbox.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CreatureMotionTest {
    @Test fun stationaryCreatureUsesIdlePose() {
        val c = Creature(1, Sp.HUMAN.id, 2f, 2f, true)
        val pose = CreatureMotion.sample(c, 1.0, Tile.GRASS)
        assertEquals(CreatureMotionMode.IDLE, pose.mode)
        assertTrue(pose.bob.isFinite())
    }

    @Test fun targetMovementProducesWalkingPose() {
        val c = Creature(2, Sp.HUMAN.id, 2f, 2f, true)
        c.hasTarget = true
        c.velocityX = 0.8f
        val pose = CreatureMotion.sample(c, 2.0, Tile.GRASS)
        assertEquals(CreatureMotionMode.WALK, pose.mode)
        assertTrue(kotlin.math.abs(pose.legSwing) > 0f)
    }

    @Test fun swimmersUseWaterLocomotion() {
        val c = Creature(3, Sp.FROG.id, 2f, 2f, true)
        c.hasTarget = true
        c.velocityX = 0.7f
        assertEquals(CreatureMotionMode.SWIM, CreatureMotion.sample(c, 3.0, Tile.SHALLOW).mode)
    }

    @Test fun flyingSpeciesUseWingPose() {
        val c = Creature(4, Sp.DRAGON.id, 2f, 2f, true)
        assertEquals(CreatureMotionMode.FLY, CreatureMotion.sample(c, 3.0, Tile.GRASS).mode)
        assertTrue(kotlin.math.abs(CreatureMotion.sample(c, 3.0, Tile.GRASS).wingFlap) > 0f)
    }

    @Test fun workAndCombatHaveDifferentActionPoses() {
        val worker = Creature(5, Sp.HUMAN.id, 2f, 2f, true).apply { act = Act.WORK; job = Job.MINE }
        val fighter = Creature(6, Sp.HUMAN.id, 2f, 2f, true).apply { chase = Creature(7, Sp.WOLF.id, 3f, 2f, false) }
        assertEquals(CreatureMotionMode.MINE, CreatureMotion.sample(worker, 1.0, Tile.GRASS).mode)
        assertEquals(CreatureMotionMode.ATTACK, CreatureMotion.sample(fighter, 1.0, Tile.GRASS).mode)
    }

    @Test fun fastKnockbackUsesFallPose() {
        val c = Creature(9, Sp.HUMAN.id, 2f, 2f, true)
        c.velocityX = 4.5f
        assertEquals(CreatureMotionMode.FALL, CreatureMotion.sample(c, 2.0, Tile.GRASS).mode)
    }

    @Test fun climbersAndHoppersUseSpeciesLocomotion() {
        val dwarf = Creature(10, Sp.DWARF.id, 2f, 2f, true)
        assertEquals(CreatureMotionMode.CLIMB, CreatureMotion.sample(dwarf, 2.0, Tile.MOUNTAIN).mode)
        val frog = Creature(11, Sp.FROG.id, 2f, 2f, true).apply { hasTarget = true; velocityX = 0.8f }
        assertEquals(CreatureMotionMode.JUMP, CreatureMotion.sample(frog, 2.0, Tile.GRASS).mode)
    }

    @Test fun eightWayFacingQuantizesAllCompassDirections() {
        val c = Creature(20, Sp.HUMAN.id, 2f, 2f, true)
        val headings = listOf(0 to 0, 1 to 1, 2 to 2, 3 to 3, 4 to 4, 5 to 5, 6 to 6, 7 to 7)
        for ((octant, expected) in headings) {
            val angle = octant * Math.PI / 4.0
            c.velocityX = kotlin.math.cos(angle).toFloat()
            c.velocityY = kotlin.math.sin(angle).toFloat()
            assertEquals(expected, CreatureMotion.facingOctant(c))
        }
    }

    @Test fun ageChangesBodyProportionsAndIdentityAddsPersonality() {
        val child = Creature(21, Sp.HUMAN.id, 2f, 2f, true).apply { age = 0f }
        val adult = Creature(21, Sp.HUMAN.id, 2f, 2f, true).apply { age = sp.adultAge }
        val youngPose = CreatureMotion.sample(child, 1.0, Tile.GRASS)
        val adultPose = CreatureMotion.sample(adult, 1.0, Tile.GRASS)
        assertTrue(youngPose.ageScale < adultPose.ageScale)
        val other = Creature(22, Sp.HUMAN.id, 2f, 2f, true)
        assertTrue(CreatureMotion.sample(other, 1.0, Tile.GRASS).personality != adultPose.personality)
    }

    @Test fun miningAndBuildingHaveDistinctPhysicalActionModes() {
        val miner = Creature(23, Sp.HUMAN.id, 2f, 2f, true).apply { act = Act.WORK; job = Job.MINE }
        val builder = Creature(24, Sp.HUMAN.id, 2f, 2f, true).apply { act = Act.WORK; job = Job.BUILD }
        assertEquals(CreatureMotionMode.MINE, CreatureMotion.sample(miner, 2.0, Tile.GRASS).mode)
        assertEquals(CreatureMotionMode.BUILD, CreatureMotion.sample(builder, 2.0, Tile.GRASS).mode)
    }

    @Test fun everydayProfessionsHaveIndividualActionCycles() {
        val jobs = listOf(
            Job.WOOD to CreatureMotionMode.CHOP,
            Job.FARM to CreatureMotionMode.FARM,
            Job.SMITH to CreatureMotionMode.SMITH,
            Job.SCHOLAR to CreatureMotionMode.STUDY,
            Job.MERCHANT to CreatureMotionMode.TRADE,
            Job.HUNT to CreatureMotionMode.HUNT
        )
        for ((job, expected) in jobs) {
            val worker = Creature(30 + job, Sp.HUMAN.id, 2f, 2f, true).apply { act = Act.WORK; this.job = job }
            assertEquals(expected, CreatureMotion.sample(worker, 2.0, Tile.GRASS).mode)
        }
    }

    @Test fun poseIsDeterministicAndFinite() {
        val c = Creature(8, Sp.ELF.id, 2f, 2f, true).apply { hasTarget = true; velocityX = 2f; velocityY = 0.5f }
        val first = CreatureMotion.sample(c, 5.25, Tile.FOREST)
        val second = CreatureMotion.sample(c, 5.25, Tile.FOREST)
        assertEquals(first, second)
        assertTrue(first.stride.isFinite() && first.armSwing.isFinite() && first.jumpLift.isFinite())
    }
}
