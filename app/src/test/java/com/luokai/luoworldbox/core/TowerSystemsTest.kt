package com.luokai.luoworldbox.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TowerSystemsTest {
    private fun world(seed: Long = 8181L) =
        World(64, 64, seed).also { it.tiles.fill(Tile.GRASS.toByte()) }

    @Test
    fun towerContainsNinetyNineUniqueFloorsAcrossElevenNineFloorArcs() {
        val floors = TowerSystems.allFloors()
        assertEquals(99, floors.size)
        assertEquals((1..99).toList(), floors.map { it.number })
        assertEquals(11, floors.map { it.arc }.toSet().size)
        for (arc in 0 until 11) {
            val section = floors.filter { it.arc == arc }
            assertEquals(9, section.size)
            assertEquals(9, section.map { it.kind }.toSet().size)
        }
        assertEquals(99, floors.map { it.title }.toSet().size)
        assertEquals(99, floors.map { it.guardianName }.toSet().size)
        assertEquals(99, floors.map { it.description }.toSet().size)
    }

    @Test
    fun floorThreatRisesMonotonicallyAndFinalFloorIsARealAscensionTrial() {
        val floors = TowerSystems.allFloors()
        assertTrue(floors.zipWithNext().all { (a, b) -> b.threat > a.threat })
        assertTrue(floors.last().title.isNotBlank())
        assertEquals(99, floors.last().number)
        assertTrue(floors.last().kind == TowerTrialKind.ASCENSION)
    }

    @Test
    fun trialResolutionIsReproducibleAndSeedSensitive() {
        val c = Creature(7, 0, 12f, 12f, true)
        val floor = TowerSystems.floor(37)!!
        val first = TowerSystems.resolveTrial(c, floor, 912345L, 1)
        val repeat = TowerSystems.resolveTrial(c, floor, 912345L, 1)
        assertEquals(first, repeat)
        val other = TowerSystems.resolveTrial(c, floor, 912346L, 1)
        assertNotEquals(first, other)
    }

    @Test
    fun victoriesGrantBoundedPermanentMastery() {
        val c = Creature(8, 0, 10f, 10f, true)
        repeat(200) { TowerSystems.grantVictory(c, TowerSystems.floor(99)!!) }
        assertTrue(c.towerPower > 0f)
        assertTrue(c.towerPower <= TowerSystems.MAX_TOWER_POWER)
        assertEquals(200, c.towerWins)
        assertEquals(99, c.towerBestFloor)
    }

    @Test
    fun plantingRejectsWaterEdgesAndOverlappingTowers() {
        val w = world()
        w.setTile(10 * w.w + 10, Tile.DEEP)
        assertFalse(TowerSystems.plant(w, 10.5f, 10.5f))
        assertFalse(TowerSystems.plant(w, -0.5f, 4f))
        assertFalse(TowerSystems.plant(w, 63.5f, 4f))
        assertTrue(TowerSystems.plant(w, 24.5f, 24.5f))
        assertFalse(TowerSystems.plant(w, 26f, 24.5f))
        assertEquals(1, TowerSystems.towers(w).size)
    }

    @Test
    fun towerPlacementValidatesItsWholeFourBySixTileFootprint() {
        val w = world()
        // Water under the rear edge must reject the whole structure even when
        // the entrance/anchor tile itself is dry.
        w.setTile(20 * w.w + 23, Tile.DEEP)
        assertFalse(TowerSystems.plant(w, 24.5f, 24.5f))
        assertTrue(TowerSystems.plant(w, 32.5f, 24.5f))
        assertEquals(1, TowerSystems.towers(w).size)
        assertEquals(4f, TowerSystems.WORLD_FOOTPRINT_WIDTH, 0.001f)
        assertEquals(6f, TowerSystems.WORLD_FOOTPRINT_HEIGHT, 0.001f)
    }

    @Test
    fun threeTrialPhasesRewardDifferentCreatureBuilds() {
        val durable = Creature(81, Sp.ORC.id, 20f, 20f, true).also {
            it.realm = 1
            it.stage = 1
            it.talent = 0.2f
        }
        val scholar = Creature(82, Sp.ELF.id, 20f, 20f, true).also {
            it.realm = 2
            it.stage = 9
            it.talent = 0.9f
            it.qi = 180f
            it.mana = 100f
            it.skill[Job.SCHOLAR] = 60f
        }
        val fighter = Creature(83, Sp.DRAGON.id, 20f, 20f, true).also {
            it.skill[Job.SOLDIER] = 60f
        }
        assertTrue(TowerSystems.phaseAptitude(durable, 0) > TowerSystems.phaseAptitude(durable, 2))
        assertTrue(TowerSystems.phaseAptitude(scholar, 1) > TowerSystems.phaseAptitude(scholar, 0))
        assertTrue(TowerSystems.phaseAptitude(fighter, 2) > TowerSystems.phaseAptitude(fighter, 1))
    }

    @Test
    fun emergenceAnimationBuildsFourGroundShockwaveMilestones() {
        val w = world()
        assertTrue(TowerSystems.plant(w, 24f, 24f))
        val before = w.fxs().size
        TowerSystems.tick(w, TowerSystems.RISE_DURATION_SECONDS)
        val emergenceFx = w.fxs().drop(before)
        assertEquals(1f, TowerSystems.towers(w).single().riseProgress, 0.001f)
        assertTrue(emergenceFx.count { it.type == Fx.RING } >= 4)
        assertTrue(emergenceFx.count { it.type == Fx.QUAKE } >= 2)
    }

    @Test
    fun eachFloorRequiresThreeSuccessfulPhasesBeforeReward() {
        val w = world()
        val c = Creature(77, 0, 24.5f, 24.5f, true).also {
            it.realm = 10
            it.talent = 1f
            it.towerPower = TowerSystems.MAX_TOWER_POWER
        }
        w.creatures.add(c)
        assertTrue(TowerSystems.plant(w, 24f, 24f))
        TowerSystems.tick(w, 1f)
        val run = TowerSystems.runs(w).single()
        assertEquals(0, run.phase)
        assertEquals(1, run.floor)

        TowerSystems.tick(w, TowerSystems.FLOOR_DURATION_SECONDS)
        assertEquals(1, run.phase)
        assertEquals(0, c.towerWins)
        TowerSystems.tick(w, TowerSystems.FLOOR_DURATION_SECONDS)
        assertEquals(2, run.phase)
        assertEquals(0, c.towerWins)
        TowerSystems.tick(w, TowerSystems.FLOOR_DURATION_SECONDS)
        assertEquals(1, c.towerWins)
        assertEquals(2, run.floor)
        assertEquals(0, run.phase)
        assertEquals(3, TowerSystems.PHASES_PER_FLOOR)
    }

    @Test
    fun divineArcBossFloorsAddAPatronLedFourthTrial() {
        val w = world()
        val odin = GodSystems.summon(w, "odin", 20f, 20f)!!
        assertEquals(odin.id, GodSystems.trialPatron(w, 9)?.id)
        assertEquals(4, TowerSystems.phasesForFloor(9, true))
        assertEquals(3, TowerSystems.phasesForFloor(9, false))
        assertEquals(3, TowerSystems.phasesForFloor(8, true))
        assertEquals("Divine Trial", TowerSystems.phaseName(3))
        assertTrue(TowerSystems.phasePressure(3) > TowerSystems.phasePressure(2))
    }

    @Test
    fun divineTowerVictoryGrantsPermanentGodSpecificSkillsAndSpell() {
        val w = world()
        val thor = GodSystems.summon(w, "thor", 20f, 20f)!!
        val creature = Creature(191, Sp.HUMAN.id, 24f, 24f, true)
        val floor = TowerSystems.floor(9)!!
        TowerSystems.grantVictory(creature, floor, w, thor)
        assertTrue(creature.divineBlessings != 0L)
        assertTrue(creature.divineFavor > 0f)
        assertTrue(creature.skill[Job.SOLDIER] >= 16f)
        assertTrue(creature.skill[com.luokai.luoworldbox.core.civ.SkillTracks.TRIBULATION_WILL] >= 8f)
        assertTrue(creature.spells != 0L)
        assertFalse(GodSystems.grantTowerBlessing(w, creature, thor, floor))
    }

    @Test
    fun creatureInspectionShowsEarnedDivineBlessings() {
        val w = world()
        val thor = GodSystems.summon(w, "thor", 20f, 20f)!!
        val creature = Creature(193, Sp.HUMAN.id, 24f, 24f, true)
        GodSystems.grantTowerBlessing(w, creature, thor, TowerSystems.floor(9)!!)
        val report = Report.creature(w, creature)
        assertTrue(report.contains("Divine blessings: Thor"))
        assertTrue(report.contains("Divine favor: 1"))
    }

    @Test
    fun eachGodTestsItsOwnDiscipline() {
        val w = world()
        val thor = GodSystems.summon(w, "thor", 20f, 20f)!!
        val odin = GodSystems.summon(w, "odin", 30f, 30f)!!
        val fighter = Creature(192, Sp.HUMAN.id, 24f, 24f, true).also {
            it.skill[Job.SOLDIER] = 100f
        }
        assertTrue(GodSystems.trialAptitude(fighter, thor) > GodSystems.trialAptitude(fighter, odin))
    }

    @Test
    fun trialPhasesHaveDistinctNamesAndEscalatingPressure() {
        assertEquals("Trial of Arrival", TowerSystems.phaseName(0))
        assertEquals("Core Trial", TowerSystems.phaseName(1))
        assertEquals("Guardian Trial", TowerSystems.phaseName(2))
        assertNotEquals(TowerSystems.phaseName(0), TowerSystems.phaseName(2))
        assertTrue(TowerSystems.phasePressure(0) < TowerSystems.phasePressure(1))
        assertTrue(TowerSystems.phasePressure(1) < TowerSystems.phasePressure(2))
        assertTrue(TowerSystems.phaseDescription(0).contains("approach"))
        assertTrue(TowerSystems.phaseDescription(1).contains("inner core"))
        assertTrue(TowerSystems.phaseDescription(2).contains("guardian"))
    }

    @Test
    fun activeChallengerQueriesReturnStableSnapshots() {
        val w = world()
        val creature = Creature(90, 0, 24.5f, 24.5f, true)
        w.creatures.add(creature)
        assertTrue(TowerSystems.plant(w, 24f, 24f))
        TowerSystems.tick(w, 1f)
        val snapshot = TowerSystems.activeCreatureIds(w)
        assertTrue(snapshot.contains(creature.id))
        creature.alive = false
        TowerSystems.tick(w, 0.1f)
        assertTrue(snapshot.contains(creature.id))
        assertFalse(TowerSystems.isChallenging(w, creature.id))
    }

    @Test
    fun towerEmergenceProgressIsBoundedAndSimulationDriven() {
        val w = world()
        assertTrue(TowerSystems.plant(w, 30f, 30f))
        val tower = TowerSystems.towers(w).single()
        assertEquals(0f, tower.riseProgress, 0.0001f)
        TowerSystems.tick(w, 7f)
        assertTrue(tower.riseProgress in 0f..1f)
        assertTrue(tower.riseProgress > 0f)
        TowerSystems.tick(w, 1000f)
        assertEquals(1f, tower.riseProgress, 0.0001f)
    }
    @Test
    fun towerInspectionUsesTheBuildingFootprintInsteadOfAnOversizedRadius() {
        val w = world()
        assertTrue(TowerSystems.plant(w, 24f, 24f))
        val tower = TowerSystems.towers(w).single()
        assertEquals(tower.id, TowerSystems.nearest(w, 24f, 21f, 0f)?.id)
        assertEquals(tower.id, TowerSystems.nearest(w, 26.8f, 21f, 1f)?.id)
        assertTrue(TowerSystems.nearest(w, 32f, 21f, 1f) == null)
    }

    @Test
    fun towerFootprintUsesExactlyFourBySixTiles() {
        val w = world()
        // These tiles are immediately outside the four-by-six footprint.
        w.setTile(20 * w.w + 26, Tile.DEEP)
        w.setTile(18 * w.w + 23, Tile.LAVA)
        assertTrue(TowerSystems.plant(w, 24.5f, 24.5f))
        assertEquals(1, TowerSystems.towers(w).size)
    }

}
