package com.luokai.luoworldbox.core.civ

import com.luokai.luoworldbox.core.Creature
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.io.ObjectStreamClass
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CreatureTechniqueSaveCompatibilityTest {
    @Test
    fun legacyCreatureSaveLoadsWithEmptyTechniqueMask() {
        val encoded = javaClass.getResourceAsStream("/legacy-creature-v0.1.56.b64")!!
            .bufferedReader().use { it.readText().trim() }
        val bytes = Base64.getDecoder().decode(encoded)
        val creature = ObjectInputStream(ByteArrayInputStream(bytes)).use { it.readObject() as Creature }

        assertEquals(42, creature.id)
        assertEquals("Legacy Adept", creature.name)
        assertEquals(1L shl 3, creature.spells)
        assertEquals(0L, creature.cultivationTechniques)
        assertEquals(0f, creature.towerPower, 0.0001f)
        assertEquals(0, creature.towerWins)
        assertEquals(0, creature.towerBestFloor)
        creature.cultivationTechniques = 1L shl 13
        assertTrue((creature.cultivationTechniques and (1L shl 13)) != 0L)
    }

    @Test
    fun newTechniqueMaskRoundTripsAndKeepsOriginalSerialUid() {
        assertEquals(-7614730535761488645L, ObjectStreamClass.lookup(Creature::class.java).serialVersionUID)
        val creature = Creature(43, 0, 3f, 4f, true)
        creature.spells = 1L shl 7
        creature.cultivationTechniques = (1L shl 0) or (1L shl 13)

        val bytes = ByteArrayOutputStream()
        ObjectOutputStream(bytes).use { it.writeObject(creature) }
        val restored = ObjectInputStream(ByteArrayInputStream(bytes.toByteArray())).use { it.readObject() as Creature }

        assertEquals(creature.spells, restored.spells)
        assertEquals(creature.cultivationTechniques, restored.cultivationTechniques)
        assertEquals(-7614730535761488645L, ObjectStreamClass.lookup(Creature::class.java).serialVersionUID)
        assertEquals(creature.towerPower, restored.towerPower, 0.0001f)
        assertEquals(creature.towerWins, restored.towerWins)
        assertEquals(creature.towerBestFloor, restored.towerBestFloor)
    }
}
