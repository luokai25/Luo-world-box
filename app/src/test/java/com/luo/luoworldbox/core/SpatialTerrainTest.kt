package com.luo.luoworldbox.core

import com.luokai.luoworldbox.core.Tile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpatialTerrainTest {
 @Test fun terrainPickerSelectsElevatedTileAtShallowViewingAngle() {
  val width=48
  val height=48
  val mountainX=24
  val mountainY=24
  val camera=Camera3DState(24.5f,24.5f,yawDegrees=37f,pitchDegrees=12f,zoom=9f)
  val target=camera.project(24.5f,24.5f,SpatialTerrain.sample(mountainX,mountainY,Tile.MOUNTAIN,77L).elevation,900f,700f)
  val hit=SpatialTerrainPicker.pick(
   camera,width,height,77L,900f,700f,target.x,target.y
  ) { x,y -> if(x==mountainX && y==mountainY) Tile.MOUNTAIN else Tile.GRASS }
  assertEquals(mountainX,hit?.tileX)
  assertEquals(mountainY,hit?.tileY)
  assertTrue(hit!!.elevation>1.3f)
 }

 @Test fun terrainPickerRoundTripsOrdinaryGroundAtIsometricAngle() {
  val width=64
  val height=64
  val camera=Camera3DState(32f,32f,yawDegrees=45f,pitchDegrees=55f,zoom=8f)
  val tileX=35
  val tileY=29
  val elevation=SpatialTerrain.sample(tileX,tileY,Tile.GRASS,91L).elevation
  val target=camera.project(tileX+0.5f,tileY+0.5f,elevation,800f,600f)
  val hit=SpatialTerrainPicker.pick(
   camera,width,height,91L,800f,600f,target.x,target.y
  ) { _,_ -> Tile.GRASS }
  assertEquals(tileX,hit?.tileX)
  assertEquals(tileY,hit?.tileY)
 }
 @Test fun terrainElevationIsDeterministicAndTileAware() {
  val a=SpatialTerrain.sample(12,8,Tile.MOUNTAIN,991L)
  val b=SpatialTerrain.sample(12,8,Tile.MOUNTAIN,991L)
  val plain=SpatialTerrain.sample(12,8,Tile.GRASS,991L)
  assertEquals(a.elevation,b.elevation,0f)
  assertTrue(a.elevation>plain.elevation)
 }
 @Test fun exposedFaceAppearsWhereHigherLandMeetsLowerNeighbor() {
  val mountain=SpatialTerrain.sample(4,4,Tile.MOUNTAIN,3L)
  val grass=SpatialTerrain.sample(5,4,Tile.GRASS,3L)
  val faces=SpatialTerrain.exposedFaces(4,4,mountain,listOf(grass))
  assertEquals(1,faces.size)
  assertEquals(SpatialTerrainFace.Direction.EAST,faces[0].direction)
  assertTrue(SpatialTerrain.faceHeight(faces[0])>0f)
 }
 @Test fun equalHeightAndMissingNeighborsDoNotCreateFaces() {
  val grass=SpatialTerrain.sample(4,4,Tile.GRASS,3L)
  val same=SpatialTerrain.sample(5,4,Tile.GRASS,3L)
  assertTrue(SpatialTerrain.exposedFaces(4,4,grass,listOf(same)).isEmpty())
  assertTrue(SpatialTerrain.exposedFaces(4,4,grass,emptyList()).isEmpty())
 }
 @Test fun waterHasNegativeElevationAndIsNotLand() {
  val ocean=SpatialTerrain.sample(0,0,Tile.DEEP,77L)
  val beach=SpatialTerrain.sample(1,0,Tile.SAND,77L)
  assertTrue(ocean.elevation<beach.elevation)
  assertTrue(!ocean.isLand)
 }
}
