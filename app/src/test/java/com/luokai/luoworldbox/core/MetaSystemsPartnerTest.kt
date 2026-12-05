package com.luokai.luoworldbox.core

import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class MetaSystemsPartnerTest {
    @Test fun partnersAreRecordedAndSurviveSidecarSaveLoad() {
        val directory = Files.createTempDirectory("luo-meta-partners").toFile()
        try {
            val world = World(24, 24, 481L)
            val mother = Creature(1, Sp.HUMAN.id, 4f, 4f, false)
            val father = Creature(2, Sp.HUMAN.id, 5f, 4f, true)
            val child = Creature(3, Sp.HUMAN.id, 4f, 5f, true)
            world.creatures.addAll(listOf(mother, father, child))

            MetaSystems.onBirth(world, child, mother, father)
            assertEquals(father.id, MetaSystems.partner(world, mother.id)?.creatureId)
            assertEquals(mother.id, MetaSystems.partner(world, father.id)?.creatureId)

            MetaSystems.save(directory, "slot", world)

            val restored = World(24, 24, 481L)
            restored.creatures.addAll(listOf(
                Creature(1, Sp.HUMAN.id, 4f, 4f, false),
                Creature(2, Sp.HUMAN.id, 5f, 4f, true),
                Creature(3, Sp.HUMAN.id, 4f, 5f, true)
            ))
            MetaSystems.load(directory, "slot", restored)
            assertNotNull(MetaSystems.partner(restored, 1))
            assertEquals(2, MetaSystems.partner(restored, 1)?.creatureId)
            assertEquals(1, MetaSystems.partner(restored, 2)?.creatureId)
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test fun founderPairingRecordsPartnersEvenWhenTheyAlreadyShareAFamily() {
        val world = World(24, 24, 482L)
        val first = Creature(1, Sp.HUMAN.id, 4f, 4f, false)
        val second = Creature(2, Sp.HUMAN.id, 5f, 4f, true)
        world.creatures.addAll(listOf(first, second))
        MetaSystems.pairFounders(world, first, second)
        MetaSystems.pairFounders(world, first, second)
        assertEquals(2, MetaSystems.partner(world, 1)?.creatureId)
        assertEquals(1, MetaSystems.partner(world, 2)?.creatureId)
    }
}
