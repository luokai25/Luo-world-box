package com.luokai.luoworldbox.core.civ

import kotlin.math.sqrt

/**
 * An item is one Int: kind (8 bits) | material (5) | quality (3) | affix (8) | spare (8).
 * 0 means "nothing". That keeps every villager's inventory tiny and makes items trivially serialisable.
 */
object Items {
    fun make(kind: Int, mat: Int, quality: Int, affix: Int): Int =
        (kind shl 24) or (mat shl 19) or (quality.coerceIn(0, 7) shl 16) or (affix.coerceIn(0, 255) shl 8)

    fun kind(code: Int) = code ushr 24 and 255
    fun mat(code: Int) = code ushr 19 and 31
    fun quality(code: Int) = code ushr 16 and 7
    fun affix(code: Int) = code ushr 8 and 255

    fun kindOf(code: Int): Kind = Content.KINDS[kind(code).coerceIn(0, Content.KINDS.size - 1)]
    fun matOf(code: Int): Mat = Content.MATS[mat(code).coerceIn(0, Content.MATS.size - 1)]
    fun affixOf(code: Int): Content.Affix = Content.AFFIXES[affix(code).coerceIn(0, Content.AFFIXES.size - 1)]

    fun name(code: Int): String {
        if (code == 0) return "nothing"
        val k = kindOf(code)
        val a = affixOf(code).name
        val q = Content.QUALITY[quality(code)]
        return (if (k.cls == 'P') "$q ${k.name}" else "$q ${matOf(code).name} ${k.name}") + (if (a.isEmpty()) "" else " $a")
    }

    /** raw power of the item: kind base x material tier x quality x affix */
    fun power(code: Int): Float {
        if (code == 0) return 0f
        val k = kindOf(code)
        val m = if (k.cls == 'P') 1f else matOf(code).tier
        return k.power * m * (0.8f + 0.12f * quality(code)) * (1f + affixOf(code).bonus)
    }

    /** work speed multiplier for tools */
    fun speed(code: Int): Float = if (code == 0) 1f else 1f + 0.2f * sqrt(power(code))

    /** units gathered per trip with this tool */
    fun yield(code: Int): Int = 1 + (power(code) / 7f).toInt()

    fun damage(code: Int): Float = power(code) * 1.4f

    fun defense(code: Int): Float = power(code) * 0.9f

    fun elementOf(code: Int): Int = if (code == 0) -1 else affixOf(code).element

    fun describe(code: Int): String {
        if (code == 0) return "nothing"
        val k = kindOf(code)
        return name(code) + when (k.cls) {
            'T' -> "  (work speed x${"%.1f".format(speed(code))}, gathers ${yield(code)})"
            'W', 'R' -> "  (damage ${damage(code).toInt()})"
            'A' -> "  (defence ${defense(code).toInt()})"
            'M' -> "  (spell power x${"%.1f".format(1f + power(code) / 8f)})"
            'X' -> "  (qi flow x${"%.1f".format(1f + power(code) / 10f)})"
            else -> "  (+${(power(code) * 20).toInt()} qi)"
        }
    }

    /** Materials a village can currently use for a kind, best first. */
    fun usableMaterials(kind: Kind, hasTech: (String) -> Boolean): List<Mat> {
        val out = ArrayList<Mat>()
        for (id in kind.mats.split(',')) {
            val m = Content.matById[id] ?: continue
            if (hasTech(m.tech)) out.add(m)
        }
        out.sortByDescending { it.tier }
        return out
    }
}
