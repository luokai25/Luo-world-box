package com.luo.luoworldbox.core

import com.luokai.luoworldbox.core.Tile

import kotlin.math.abs

data class SpatialTerrainSample(val tileX:Int,val tileY:Int,val tile:Int,val elevation:Float,val isLand:Boolean)
data class SpatialTerrainFace(val tileX:Int,val tileY:Int,val neighborX:Int,val neighborY:Int,val topElevation:Float,val bottomElevation:Float,val direction:Direction) {
 enum class Direction { NORTH,EAST,SOUTH,WEST }
}

/** Render-only elevation and visible cliff geometry derived from existing terrain IDs. */
object SpatialTerrain {
 fun sample(tileX:Int,tileY:Int,tile:Int,seed:Long):SpatialTerrainSample {
  val base=when(tile) {
   Tile.DEEP -> -1.6f
   Tile.SHALLOW -> -0.35f
   Tile.SAND -> 0.05f
   Tile.SOIL,Tile.GRASS,Tile.FIELD,Tile.FOREST,Tile.SAVANNA,Tile.JUNGLE,Tile.SWAMP,Tile.MAPLE,Tile.MUSHROOM,Tile.ENCHANTED,Tile.BIRCH,Tile.FLOWER,Tile.CLOVER,Tile.GARLIC,Tile.LEMON,Tile.CANDY,Tile.SPIRIT,Tile.SPIRIT_GROVE,Tile.BIOMASS,Tile.PUMPKIN,Tile.CYBER -> 0.35f
   Tile.HILLS,Tile.ROCKLANDS,Tile.PERMAFROST,Tile.WASTE,Tile.WASTELAND,Tile.ARCANE_DESERT,Tile.CORRUPTED -> 1.35f
   Tile.MOUNTAIN,Tile.CRYSTAL,Tile.CELESTIAL,Tile.PARADOX,Tile.SINGULARITY,Tile.TUMOR -> 2.8f
   Tile.LAVA,Tile.INFERNAL -> 0.9f
   else -> 0.25f
  }
  val variation=(hash(seed,tileX,tileY)%17)*0.0125f
  return SpatialTerrainSample(tileX,tileY,tile,base+variation,!Tile.isWater(tile))
 }
 fun exposedFaces(
  x:Int,y:Int,center:SpatialTerrainSample,neighbors:List<SpatialTerrainSample>,
  stepX:Int=1,stepY:Int=1
 ):List<SpatialTerrainFace> {
  require(stepX > 0 && stepY > 0)
  val result=ArrayList<SpatialTerrainFace>(4)
  for(direction in SpatialTerrainFace.Direction.values()) {
   val (dx,dy)=when(direction) {
    SpatialTerrainFace.Direction.NORTH -> 0 to -stepY
    SpatialTerrainFace.Direction.EAST -> stepX to 0
    SpatialTerrainFace.Direction.SOUTH -> 0 to stepY
    SpatialTerrainFace.Direction.WEST -> -stepX to 0
   }
   val neighbor=neighbors.firstOrNull { it.tileX==x+dx && it.tileY==y+dy } ?: continue
   if(center.elevation-neighbor.elevation>MIN_FACE_HEIGHT)
    result.add(SpatialTerrainFace(x,y,x+dx,y+dy,center.elevation,neighbor.elevation,direction))
  }
  return result
 }
 fun faceHeight(face:SpatialTerrainFace):Float=abs(face.topElevation-face.bottomElevation)
 private fun hash(seed:Long,x:Int,y:Int):Int {
  var v=seed xor (x.toLong()*-7046029254386353131L)
  v=java.lang.Long.rotateLeft(v,21) xor (y.toLong()*-4658895280553007687L)
  v=(v xor (v ushr 30))*-4658895280553007687L
  v=(v xor (v ushr 27))*-7723592293110705685L
  return ((v xor (v ushr 31)) ushr 1).toInt() and 15
 }
 const val MIN_FACE_HEIGHT=0.08f
}
