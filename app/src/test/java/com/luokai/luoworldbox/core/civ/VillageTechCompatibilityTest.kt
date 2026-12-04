package com.luokai.luoworldbox.core.civ

import com.luokai.luoworldbox.core.Village
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.io.ObjectStreamClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VillageTechCompatibilityTest {
    private fun replaceTechArray(village: Village, flags: BooleanArray) {
        val field = Village::class.java.getDeclaredField("techs")
        field.isAccessible = true
        field.set(village, flags)
    }

    @Test
    fun legacy144EntryTechArrayCanLearnNewAppendedTechnologies() {
        val village = Village(1, "Legacy village", 0, 4f, 5f)
        replaceTechArray(village, BooleanArray(144))

        val lastLegacyTech = Content.TECHS[143]
        val firstAppendedTech = Content.TECHS[144]
        val lastAppendedTech = Content.TECHS.last()
        village.setTech(lastLegacyTech.index)
        village.setTech(firstAppendedTech.index)
        village.setTech(lastAppendedTech.index)

        assertTrue(village.knows(lastLegacyTech.id))
        assertTrue(village.knows(firstAppendedTech.id))
        assertTrue(village.knows(lastAppendedTech.id))
        assertEquals(3, village.techCount())
    }

    @Test
    fun appendedTechFlagsSurviveVillageSerialization() {
        val village = Village(2, "Saved village", 0, 2f, 3f)
        replaceTechArray(village, BooleanArray(144))
        village.setTech(Content.TECHS.last().index)

        val bytes = ByteArrayOutputStream()
        ObjectOutputStream(bytes).use { it.writeObject(village) }
        val restored = ObjectInputStream(ByteArrayInputStream(bytes.toByteArray())).use { it.readObject() as Village }

        assertTrue(restored.knows(Content.TECHS.last().id))
        assertEquals(1, restored.techCount())
    }

    @Test
    fun legacyTechStorageExpandsBeyondTheOriginalSixtyFourBitExtension() {
        val village = Village(3, "Far-future village", 0, 2f, 3f)
        replaceTechArray(village, BooleanArray(144))
        val futureIndex = village.techs.size + 64 + 23
        village.setTech(futureIndex)
        assertEquals(1, village.techCount())

        val bytes = ByteArrayOutputStream()
        ObjectOutputStream(bytes).use { it.writeObject(village) }
        val restored = ObjectInputStream(ByteArrayInputStream(bytes.toByteArray())).use { it.readObject() as Village }

        assertEquals(1, restored.techCount())
        assertTrue(restored.techsBeyond!![23])
        restored.setTech(futureIndex, false)
        assertEquals(0, restored.techCount())
    }

    @Test
    fun villageSerialVersionUidRemainsCompatibleWithExistingSaves() {
        assertEquals(-1280351550988699679L, ObjectStreamClass.lookup(Village::class.java).serialVersionUID)
    }
}
