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
 @Test fun shallowCameraIncludesElevatedTerrainWhoseGroundIsOutsideViewportBounds() {
  val camera = Camera3DState(128f, 128f, yawDegrees = 0f, pitchDegrees = 12f, zoom = 96f)
  val frame = SpatialTerrainViewport.build(
   worldWidth = 256,
   worldHeight = 256,
   camera = camera,
   worldSeed = 77L,
   viewportWidth = 500f,
   viewportHeight = 500f
  ) { _, _ -> Tile.MOUNTAIN }
  // The mountain top at Y=150 projects inside the viewport at this camera angle,
  // although its ground projection is outside the old six-tile sampling margin.
  assertTrue(frame.maxTileY >= 150)
  assertTrue(frame.quads.any { it.tileY == 150 })
 }

 @Test fun distantCosmicWorldUsesBoundedTerrainLevelOfDetail() {
  val camera = Camera3DState(
   1112f, 1112f, yawDegrees = 45f, pitchDegrees = 58f, zoom = 0.1f
  )
  val frame = SpatialTerrainViewport.build(
   worldWidth = 2224,
   worldHeight = 2224,
   camera = camera,
   worldSeed = 77L,
   viewportWidth = 393f,
   viewportHeight = 780f
  ) { _, _ -> Tile.GRASS }
  assertTrue(frame.sampleStep > 1)
  assertTrue(frame.quads.size <= SpatialTerrainViewport.MAX_TERRAIN_SAMPLES * 5)
 }
}
