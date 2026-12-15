package com.luokai.luoworldbox.core

enum class Kind { SAPIENT, HERBIVORE, CARNIVORE, MONSTER }

class Species(
    val id: Int,
    val key: String,
    val name: String,
    val kind: Kind,
    val emoji: String,
    val color: Int,
    val speed: Float,      // tiles per second
    val maxAge: Float,     // years
    val adultAge: Float,   // years
    val hp: Float,
    val dmg: Float,
    val vision: Float,
    val swims: Boolean,
    val flies: Boolean,
    val climbs: Boolean,
    val scale: Float = 1f
) {
    val hungerRate: Float
        get() = when (kind) {
            Kind.SAPIENT -> 0.0045f
            Kind.HERBIVORE -> 0.0075f
            Kind.CARNIVORE -> 0.009f
            Kind.MONSTER -> 0.003f
        }
}

object Sp {
    val all = ArrayList<Species>()

    private fun c(rgb: Int): Int = rgb or (0xFF shl 24)

    private fun r(
        key: String, name: String, kind: Kind, emoji: String, rgb: Int,
        speed: Float, maxAge: Float, adult: Float, hp: Float, dmg: Float,
        vision: Float = 8f, swims: Boolean = false, flies: Boolean = false, climbs: Boolean = false,
        scale: Float = 1f
    ): Species {
        val s = Species(all.size, key, name, kind, emoji, c(rgb), speed, maxAge, adult, hp, dmg, vision, swims, flies, climbs, scale)
        all.add(s)
        return s
    }

    val HUMAN = r("human", "Human", Kind.SAPIENT, "🧑", 0xE8B88A, 1.6f, 70f, 12f, 100f, 9f, 9f)
    val ELF = r("elf", "Elf", Kind.SAPIENT, "🧝", 0x9BE08A, 1.9f, 140f, 18f, 90f, 8f, 10f)
    val ORC = r("orc", "Orc", Kind.SAPIENT, "👹", 0x6FA84A, 1.7f, 60f, 10f, 140f, 12f, 8f, scale = 1.1f)
    val DWARF = r("dwarf", "Dwarf", Kind.SAPIENT, "🧔", 0xC98A4B, 1.3f, 110f, 16f, 120f, 10f, 8f, climbs = true, scale = 0.9f)

    val SHEEP = r("sheep", "Sheep", Kind.HERBIVORE, "🐑", 0xF2F2F2, 1.1f, 14f, 1.5f, 40f, 0f, 6f, scale = 0.95f)
    val COW = r("cow", "Cow", Kind.HERBIVORE, "🐄", 0xE0D2BE, 1.0f, 18f, 2f, 70f, 0f, 6f, scale = 1.2f)
    val CHICKEN = r("chicken", "Chicken", Kind.HERBIVORE, "🐔", 0xF5E3A0, 1.3f, 8f, 1f, 15f, 0f, 6f, scale = 0.6f)
    val RABBIT = r("rabbit", "Rabbit", Kind.HERBIVORE, "🐇", 0xD8C8B8, 2.0f, 7f, 1f, 12f, 0f, 7f, scale = 0.65f)
    val PIG = r("pig", "Pig", Kind.HERBIVORE, "🐖", 0xF0A8A8, 1.1f, 15f, 2f, 50f, 0f, 6f, scale = 0.95f)
    val DEER = r("deer", "Deer", Kind.HERBIVORE, "🦌", 0xB07A4A, 2.3f, 16f, 2f, 55f, 0f, 8f, scale = 1.15f)
    val GOAT = r("goat", "Goat", Kind.HERBIVORE, "🐐", 0xE8E4D8, 1.4f, 15f, 1.5f, 45f, 0f, 6f, climbs = true, scale = 0.9f)
    val DOG = r("dog", "Dog", Kind.HERBIVORE, "🐕", 0xB88A5A, 2.2f, 15f, 2f, 55f, 6f, 6f, scale = 0.85f)
    val CRAB = r("crab", "Crab", Kind.HERBIVORE, "🦀", 0xE05A3A, 1.0f, 10f, 1f, 30f, 4f, 5f, swims = true, scale = 0.6f)

    val CAT = r("cat", "Cat", Kind.CARNIVORE, "🐈", 0xD89A52, 2.4f, 14f, 1.5f, 35f, 4f, 8f, scale = 0.75f)
    val FOX = r("fox", "Fox", Kind.CARNIVORE, "🦊", 0xE8742A, 2.4f, 12f, 1.5f, 45f, 6f, 9f, scale = 0.85f)
    val WOLF = r("wolf", "Wolf", Kind.CARNIVORE, "🐺", 0x8E8E96, 2.8f, 15f, 2f, 80f, 10f, 10f, scale = 1.0f)
    val BEAR = r("bear", "Bear", Kind.CARNIVORE, "🐻", 0x6B4A2E, 1.5f, 25f, 3f, 160f, 18f, 9f, scale = 1.4f)

    val ZOMBIE = r("zombie", "Zombie", Kind.MONSTER, "🧟", 0x7FA06A, 0.9f, 9999f, 1f, 90f, 8f, 10f)
    val DRAGON = r("dragon", "Dragon", Kind.MONSTER, "🐉", 0xC0392B, 3.2f, 300f, 5f, 400f, 30f, 14f, flies = true, scale = 2.0f)

    // New fauna are appended so every species ID already stored in old worlds stays stable.
    val MONKEY = r("monkey", "Canopy Monkey", Kind.HERBIVORE, "🐒", 0xA96B3C, 2.4f, 18f, 2f, 42f, 3f, 9f, climbs = true, scale = 0.8f)
    val SNAKE = r("snake", "Viper", Kind.CARNIVORE, "🐍", 0x6B9A42, 2.1f, 16f, 2f, 38f, 8f, 9f, scale = 0.7f)
    val FROG = r("frog", "Marsh Frog", Kind.HERBIVORE, "🐸", 0x58A85A, 1.5f, 9f, 1f, 22f, 2f, 6f, swims = true, scale = 0.62f)
    val BUFFALO = r("buffalo", "Savanna Buffalo", Kind.HERBIVORE, "🐃", 0x72513A, 1.25f, 22f, 3f, 125f, 7f, 7f, scale = 1.35f)
    val HYENA = r("hyena", "Dusk Hyena", Kind.CARNIVORE, "🐾", 0xA68A58, 2.35f, 13f, 2f, 68f, 9f, 10f)
    val PENGUIN = r("penguin", "Frost Penguin", Kind.HERBIVORE, "🐧", 0x35475F, 1.3f, 18f, 2f, 48f, 2f, 7f, swims = true, scale = 0.78f)
    val UNICORN = r("unicorn", "Celestial Unicorn", Kind.HERBIVORE, "🦄", 0xE8D8F2, 2.1f, 180f, 8f, 150f, 12f, 11f, scale = 1.35f)
    val FAIRY = r("fairy", "Glimmer Fairy", Kind.HERBIVORE, "🧚", 0xE8C8FF, 2.8f, 90f, 6f, 36f, 5f, 12f, flies = true, scale = 0.55f)
    val SCORPION = r("scorpion", "Dune Scorpion", Kind.CARNIVORE, "🦂", 0xB87838, 1.7f, 20f, 2f, 55f, 11f, 8f, scale = 0.72f)
    val CROCODILE = r("crocodile", "Mire Crocodile", Kind.CARNIVORE, "🐊", 0x47744A, 1.35f, 50f, 5f, 180f, 22f, 9f, swims = true, scale = 1.5f)

    // Special biome spawners; appended to preserve every previously released species index.
    val TUMOR = r("tumor", "Living Tumor", Kind.MONSTER, "🧫", 0xA52B55, 0.8f, 35f, 1f, 110f, 11f, 8f, scale = 1.2f)
    val BIOMASS = r("biomass", "Biomass Horror", Kind.MONSTER, "🧟", 0x557A3A, 1.05f, 60f, 1f, 145f, 13f, 9f, scale = 1.35f)
    val PUMPKIN = r("pumpkin", "Pumpkin Fiend", Kind.MONSTER, "🎃", 0xE87828, 1.5f, 24f, 1f, 82f, 10f, 8f, scale = 1.1f)
    val CYBORG = r("cyborg", "Cyber Sentinel", Kind.MONSTER, "🤖", 0x667A91, 1.4f, 100f, 1f, 190f, 17f, 12f, scale = 1.25f)
    val WISP = r("wisp", "Spirit Wisp", Kind.MONSTER, "🧿", 0x9BE8D5, 2.6f, 90f, 1f, 72f, 9f, 13f, flies = true, scale = 0.7f)

    fun byKey(key: String): Species? = all.firstOrNull { it.key == key }
}
