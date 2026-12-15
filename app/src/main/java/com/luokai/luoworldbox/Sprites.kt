package com.luokai.luoworldbox

import android.graphics.Bitmap
import com.luokai.luoworldbox.core.CreatureGen
import com.luokai.luoworldbox.core.civ.BuildingGen
import com.luokai.luoworldbox.core.civ.Content
import com.luokai.luoworldbox.core.civ.ItemGen
import com.luokai.luoworldbox.core.Species
import com.luokai.luoworldbox.core.SpriteGen

/** Lazily builds and caches Bitmaps from the procedural pixel sprites. Used from the game thread only. */
class SpriteBank {
    private val creatures = HashMap<Int, Bitmap>()
    private val houses = HashMap<Int, Bitmap>()
    private val trees = arrayOfNulls<Bitmap>(3)
    private val sites = arrayOfNulls<Bitmap>(7)
    private data class BuildingSpriteKey(val type: Int, val style: Int, val roof: Int, val variant: Int)
    // Bounded LRU: instance-level art diversity must never turn into unbounded bitmap memory.
    private val buildings = object : LinkedHashMap<BuildingSpriteKey, Bitmap>(128, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<BuildingSpriteKey, Bitmap>?): Boolean = size > 384
    }
    private val items = HashMap<Int, Bitmap>()

    private fun make(px: IntArray): Bitmap =
        Bitmap.createBitmap(px, SpriteGen.N, SpriteGen.N, Bitmap.Config.ARGB_8888)

    /** frame 0..3 is the walk cycle; variant (0..3) picks clothes / coat colours. */
    fun creature(sp: Species, frame: Int, faceRight: Boolean, variant: Int = 0): Bitmap {
        val v = variant and 3
        val key = ((sp.id * 4 + v) * 4 + (frame and 3)) * 2 + (if (faceRight) 1 else 0)
        return creatures.getOrPut(key) {
            Bitmap.createBitmap(CreatureGen.creature(sp, frame and 3, faceRight, v), CreatureGen.N, CreatureGen.N, Bitmap.Config.ARGB_8888)
        }
    }

    fun tree(kind: Int): Bitmap {
        val k = kind.coerceIn(0, 2)
        var b = trees[k]
        if (b == null) { b = make(SpriteGen.tree(k)); trees[k] = b }
        return b
    }

    fun building(type: Int, style: Int, roof: Int, variant: Int = 0): Bitmap {
        val key = BuildingSpriteKey(type, style, roof, variant)
        return buildings.getOrPut(key) {
            val s = BuildingGen.sprite(Content.BUILDINGS[type], style, roof, variant)
            Bitmap.createBitmap(s.px, s.w, s.h, Bitmap.Config.ARGB_8888)
        }
    }

    fun item(code: Int): Bitmap {
        if (items.size > 600) items.clear()
        return items.getOrPut(code) { Bitmap.createBitmap(ItemGen.icon(code), ItemGen.N, ItemGen.N, Bitmap.Config.ARGB_8888) }
    }

    fun site(progress: Int): Bitmap {
        val k = progress.coerceIn(0, 6)
        var b = sites[k]
        if (b == null) { b = make(SpriteGen.site(k)); sites[k] = b }
        return b
    }

    fun house(tier: Int, roof: Int): Bitmap {
        val key = tier * 31 + roof
        return houses.getOrPut(key) { make(SpriteGen.house(tier, roof)) }
    }
}
