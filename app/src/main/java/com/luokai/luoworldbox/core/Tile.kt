package com.luokai.luoworldbox.core

/** Terrain tile ids. Pure Kotlin so the simulation can be tested without Android. */
object Tile {
    const val DEEP = 0
    const val SHALLOW = 1
    const val SAND = 2
    const val SOIL = 3
    const val GRASS = 4
    const val FOREST = 5
    const val HILLS = 6
    const val MOUNTAIN = 7
    const val SNOW = 8
    const val LAVA = 9
    const val WASTE = 10
    const val FIELD = 11
    const val SPIRIT = 12     // luminous spirit grass on floating islands
    const val CRYSTAL = 13    // qi crystal outcrops (impassable)
    const val SAVANNA = 14
    const val JUNGLE = 15
    const val SWAMP = 16
    const val PERMAFROST = 17
    const val MAPLE = 18
    const val MUSHROOM = 19
    const val ENCHANTED = 20
    const val ARCANE_DESERT = 21
    const val WASTELAND = 22
    const val INFERNAL = 23
    const val CORRUPTED = 24
    const val CELESTIAL = 25

    private fun c(rgb: Int): Int = rgb or (0xFF shl 24)

    val COLORS = intArrayOf(
        c(0x1B4A9E), // deep
        c(0x3A86D6), // shallow
        c(0xE0C878), // sand
        c(0x8B5E34), // soil
        c(0x4C9A2A), // grass
        c(0x2B6B1C), // forest
        c(0x7C7B64), // hills
        c(0x55575C), // mountain
        c(0xF0F4F8), // snow
        c(0xE8480C), // lava
        c(0x4A4038), // wasteland (burnt)
        c(0xC9B24A), // farm field
        c(0x4AD8B0), // spirit grass
        c(0x9A7AF0), // qi crystal
        c(0xC8A34A), // sunfire savanna
        c(0x176B38), // emerald rainforest
        c(0x496B52), // mirefen wetlands
        c(0xB9D8E8), // everfrost
        c(0xB66A35), // amberleaf woods
        c(0x73508E), // mycelium wilds
        c(0x56B98A), // enchanted glade
        c(0xD8B65B), // runesand expanse
        c(0x514B48), // ashen wastes
        c(0xA63A24), // infernal marches
        c(0x62435F), // blightmoor
        c(0xF3D98B)  // celestial bloom
    )

    fun isWater(t: Int) = t == DEEP || t == SHALLOW
    fun isFlammable(t: Int) = t == GRASS || t == FOREST || t == FIELD || t == SAVANNA || t == JUNGLE || t == MAPLE || t == ENCHANTED || t == CELESTIAL
}
