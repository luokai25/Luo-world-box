package com.luo.luoworldbox.core

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class SpatialIslandQuad(
    val a: Camera3DPoint,
    val b: Camera3DPoint,
    val c: Camera3DPoint,
    val d: Camera3DPoint
)

/**
 * Render-only geometry for an independently floating island.
 *
 * Inputs map directly to the persistent SkyIsland model (id, cx, cy, r, alt),
 * while the generated silhouette and underside remain outside simulation state.
 */
data class SpatialFloatingIslandGeometry(
    val topRing: List<Camera3DPoint>,
    val undersideRing: List<Camera3DPoint>,
    val sideFaces: List<SpatialIslandQuad>
)

object SpatialFloatingIslandMesh {
    fun build(
        islandId: Int,
        centerX: Float,
        centerY: Float,
        radius: Float,
        altitude: Float,
        transform: SpatialWorldTransform,
        segments: Int = 24,
        undersideDepth: Float = 4f
    ): SpatialFloatingIslandGeometry {
        require(radius > 0f)
        require(segments >= 6)
        require(undersideDepth > 0f)

        val top = ArrayList<Camera3DPoint>(segments)
        val bottom = ArrayList<Camera3DPoint>(segments)
        for (i in 0 until segments) {
            val angle = 2.0 * PI * i / segments
            val wave = sin(angle * 3.0 + islandId * 0.71) * 0.075 +
                cos(angle * 5.0 - islandId * 0.37) * 0.035
            val r = radius * (1.0 + wave).toFloat()
            val x = centerX + cos(angle).toFloat() * r
            val y = centerY + sin(angle).toFloat() * r * 0.78f
            top.add(transform.project(x, y, altitude))
            val lowerRadius = r * 0.68f
            bottom.add(transform.project(
                centerX + cos(angle).toFloat() * lowerRadius,
                centerY + sin(angle).toFloat() * lowerRadius * 0.72f,
                altitude - undersideDepth
            ))
        }
        val faces = ArrayList<SpatialIslandQuad>(segments)
        for (i in 0 until segments) {
            val next = (i + 1) % segments
            faces.add(SpatialIslandQuad(top[i], top[next], bottom[next], bottom[i]))
        }
        return SpatialFloatingIslandGeometry(top, bottom, faces)
    }
}
