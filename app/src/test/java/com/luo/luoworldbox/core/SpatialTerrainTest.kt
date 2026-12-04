package com.luo.luoworldbox.core

import com.luokai.luoworldbox.core.Tile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpatialTerrainTest {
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
