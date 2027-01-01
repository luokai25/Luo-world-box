package com.luokai.luoworldbox.core

/** Player-facing meta-object families. IDs are scoped by kind, never globally assumed unique. */
enum class WorldMetaKind(val label: String, val section: String) {
    KINGDOM("Kingdom", "POLITIES & SETTLEMENTS"),
    SETTLEMENT("Settlement", "POLITIES & SETTLEMENTS"),
    FAMILY("Family", "PEOPLE & LINEAGES"),
    SUBSPECIES("Subspecies", "PEOPLE & LINEAGES"),
    CLAN("Clan", "PEOPLE & LINEAGES"),
    CULTURE("Culture", "CULTURE & FAITH"),
    LANGUAGE("Language", "CULTURE & FAITH"),
    RELIGION("Religion", "CULTURE & FAITH"),
    ARMY("Army", "ARMIES & DIPLOMACY"),
    WAR("War", "ARMIES & DIPLOMACY"),
    ALLIANCE("Alliance", "ARMIES & DIPLOMACY"),
    POLITICAL_PLAN("Political plan", "ARMIES & DIPLOMACY"),
    SECT("Sect", "LUO WORLD SYSTEMS"),
    SKY_ISLAND("Sky island", "LUO WORLD SYSTEMS"),
    DIMENSIONAL_STRUCTURE("Dimensional structure", "LUO WORLD SYSTEMS"),
    DIMENSIONAL_LIFEFORM("Dimensional organism", "LUO WORLD SYSTEMS"),
    DIVINE_BEING("Divine being", "LUO WORLD SYSTEMS")
}

data class WorldMetaKey(val kind: WorldMetaKind, val id: Int)

data class WorldMetaRecord(
    val key: WorldMetaKey,
    val name: String,
    val detail: String,
    val memberCount: Int = 0,
    val foundedYear: Int = -1,
    val active: Boolean = true,
    val worldX: Float? = null,
    val worldY: Float? = null
)

/**
 * Read-only projection of existing game entities into one inspectable meta directory.
 * This deliberately owns no state and writes no save data: each domain remains authoritative
 * in its current system, while the UI gets one stable (kind, id) key and common presentation.
 */
object WorldMetaCatalog {
    private fun averagePosition(points: Sequence<Pair<Float, Float>>): Pair<Float, Float>? {
        var sumX = 0f
        var sumY = 0f
        var count = 0
        for ((x, y) in points) { sumX += x; sumY += y; count++ }
        return if (count == 0) null else (sumX / count) to (sumY / count)
    }

    private fun memberPosition(ids: Iterable<Int>, livingById: Map<Int, Creature>): Pair<Float, Float>? =
        averagePosition(ids.asSequence().mapNotNull { livingById[it]?.let { creature -> creature.x to creature.y } })

    fun snapshot(world: World): List<WorldMetaRecord> {
        val records = ArrayList<WorldMetaRecord>()
        val livingById = world.creatures.asSequence().filter { it.alive }.associateBy { it.id }
        val families = MetaSystems.families(world)
        val familiesById = families.associateBy { it.id }
        val kingdomLocations = world.kingdoms.associate { kingdom ->
            kingdom.id to averagePosition(world.villages.asSequence()
                .filter { it.kingdomId == kingdom.id }.map { it.cx to it.cy })
        }

        for (kingdom in world.kingdoms) {
            val location = kingdomLocations[kingdom.id]
            records += WorldMetaRecord(
                WorldMetaKey(WorldMetaKind.KINGDOM, kingdom.id), kingdom.name,
                "${kingdom.pop} inhabitants · ${kingdom.villages} settlements · Ruler: ${kingdom.kingName}",
                kingdom.pop, kingdom.founded, worldX = location?.first, worldY = location?.second
            )
        }
        for (village in world.villages) {
            val kingdom = world.kingdoms.firstOrNull { it.id == village.kingdomId }
            records += WorldMetaRecord(
                WorldMetaKey(WorldMetaKind.SETTLEMENT, village.id), village.name,
                "${village.pop} inhabitants · ${village.houses.size} homes · ${village.buildings.size} buildings · ${kingdom?.name ?: "Independent"}",
                village.pop, active = village.pop > 0, worldX = village.cx, worldY = village.cy
            )
        }
        for (family in families) {
            val species = Sp.all.getOrNull(family.speciesId)?.name ?: "Unknown species"
            val location = memberPosition(family.members, livingById)
            records += WorldMetaRecord(
                WorldMetaKey(WorldMetaKind.FAMILY, family.id), family.name,
                "$species · ${family.births} births · ${family.deaths} recorded deaths",
                family.members.size, family.foundedYear, family.members.isNotEmpty(), location?.first, location?.second
            )
        }
        for (lineage in SubspeciesSystems.groups(world)) {
            val species = Sp.all.getOrNull(lineage.speciesId)?.name ?: "Unknown species"
            val terrain = SubspeciesSystems.terrainName(lineage.terrainId)
            val location = memberPosition(lineage.members, livingById)
            records += WorldMetaRecord(
                WorldMetaKey(WorldMetaKind.SUBSPECIES, lineage.id), lineage.name,
                "$species · $terrain habitat · ${lineage.members.size} members · ${SubspeciesSystems.adaptationSummary(lineage)} · ${lineage.generations} generations · ${lineage.splits} splits",
                lineage.members.size, lineage.foundedYear, lineage.members.isNotEmpty(), location?.first, location?.second
            )
        }
        for (kind in listOf(IdentitySystems.CULTURE, IdentitySystems.LANGUAGE, IdentitySystems.RELIGION)) {
            val metaKind = when (kind) {
                IdentitySystems.CULTURE -> WorldMetaKind.CULTURE
                IdentitySystems.LANGUAGE -> WorldMetaKind.LANGUAGE
                else -> WorldMetaKind.RELIGION
            }
            for (group in IdentitySystems.groups(world, kind)) {
                val location = memberPosition(group.members, livingById)
                val detail = when (metaKind) {
                    WorldMetaKind.CULTURE -> "${group.members.size} members · ${(group.warlike * 100f).toInt()}% warlike · ${(group.scholarly * 100f).toInt()}% scholarly · ${(group.spiritual * 100f).toInt()}% spiritual"
                    WorldMetaKind.LANGUAGE -> "${group.members.size} speakers · ${group.splits} recorded splits"
                    else -> "${group.members.size} followers · ${group.conversions} conversions · ${group.splits} splits"
                }
                records += WorldMetaRecord(
                    WorldMetaKey(metaKind, group.id), group.name, detail,
                    group.members.size, group.foundedYear, group.members.isNotEmpty(), location?.first, location?.second
                )
            }
        }
        for (clan in PoliticsSystems.clans(world)) {
            val clanMembers = clan.familyIds.asSequence().mapNotNull { familiesById[it] }
                .flatMap { it.members.asSequence() }.asIterable()
            val location = memberPosition(clanMembers, livingById)
            records += WorldMetaRecord(
                WorldMetaKey(WorldMetaKind.CLAN, clan.id), clan.name,
                "${clan.familyIds.size} family lines · ${clan.influence.toInt()} influence · ${clan.renown} renown · Chief: ${world.creatures.firstOrNull { it.id == clan.chiefId }?.name?.ifBlank { "Unappointed" } ?: "Unappointed"}",
                clan.familyIds.size, clan.foundedYear, clan.dissolvedYear < 0, location?.first, location?.second
            )
        }
        for (army in PoliticsSystems.armies(world)) {
            val location = memberPosition(army.soldierIds, livingById)
            records += WorldMetaRecord(
                WorldMetaKey(WorldMetaKind.ARMY, army.id), army.name,
                "${army.soldierIds.size} soldiers · Captain ${world.creatures.firstOrNull { it.id == army.captainId }?.name?.ifBlank { "Unassigned" } ?: "Unassigned"} · Target: ${world.kingdoms.firstOrNull { it.id == army.targetKingdomId }?.name ?: "None"} · ${if (army.active) "Active" else "Disbanded"}",
                army.soldierIds.size, army.formedYear, army.active, location?.first, location?.second
            )
        }
        for (war in PoliticsSystems.wars(world)) {
            val location = averagePosition(listOfNotNull(kingdomLocations[war.kingdomAId], kingdomLocations[war.kingdomBId]).asSequence())
            records += WorldMetaRecord(
                WorldMetaKey(WorldMetaKind.WAR, war.id), "${war.kingdomAName} vs ${war.kingdomBName}",
                "${war.result} · ${war.populationLossA + war.populationLossB} recorded population losses · Winner ${world.kingdoms.firstOrNull { it.id == war.winnerId }?.name ?: "Undecided"}",
                war.populationLossA + war.populationLossB, war.startedYear, war.endedYear < 0, location?.first, location?.second
            )
        }
        for (alliance in PoliticsSystems.alliances(world)) {
            val location = averagePosition(alliance.memberIds.asSequence().mapNotNull { kingdomLocations[it] })
            records += WorldMetaRecord(
                WorldMetaKey(WorldMetaKind.ALLIANCE, alliance.id), alliance.name,
                "${alliance.memberIds.size} kingdoms · ${alliance.renown} renown · ${alliance.warsWon} wars won",
                alliance.memberIds.size, alliance.foundedYear, alliance.dissolvedYear < 0, location?.first, location?.second
            )
        }
        for (plan in PoliticsSystems.plans(world)) {
            val status = when (plan.status) { 0 -> "Preparing"; 1 -> "Completed"; else -> "Cancelled" }
            val actor = world.kingdoms.firstOrNull { it.id == plan.actorId }?.name ?: "Unknown actor"
            val target = world.kingdoms.firstOrNull { it.id == plan.targetId }?.name ?: "Unknown target"
            records += WorldMetaRecord(
                WorldMetaKey(WorldMetaKind.POLITICAL_PLAN, plan.id), "${plan.reason} · Plan ${plan.id}",
                "$actor → $target · $status · ${(plan.progress.coerceIn(0f, 1f) * 100f).toInt()}% prepared · ${plan.outcome}",
                foundedYear = plan.startedYear, active = plan.status == 0,
                worldX = kingdomLocations[plan.actorId]?.first, worldY = kingdomLocations[plan.actorId]?.second
            )
        }
        for (sect in world.sects) {
            val village = world.villages.firstOrNull { it.id == sect.villageId }
            records += WorldMetaRecord(
                WorldMetaKey(WorldMetaKind.SECT, sect.id), sect.name,
                "${sect.members} disciples · Master: ${sect.masterName} · ${village?.name ?: "Wandering sect"}",
                sect.members, sect.founded, sect.members > 0, village?.cx, village?.cy
            )
        }
        for (island in world.islands) {
            records += WorldMetaRecord(
                WorldMetaKey(WorldMetaKind.SKY_ISLAND, island.id), "Sky Island ${island.id}",
                "Altitude ${"%.1f".format(island.alt)} · radius ${island.r.toInt()} tiles · bounds ${island.x0},${island.y0}–${island.x1},${island.y1}",
                foundedYear = -1, worldX = island.cx, worldY = island.cy
            )
        }
        val dimensionalSeeds = DimensionalSystems.snapshotWorldSeeds(world).associateBy { it.structureId }
        for (structure in DimensionalSystems.snapshot(world)) {
            val seed = dimensionalSeeds[structure.id]
            val seedDetail = seed?.let {
                " · ${it.stage} · ${(it.maturity * 100f).toInt()}% mature · ${(it.stability * 100f).toInt()}% stable · ${it.biomass.toInt()} biomass"
            } ?: ""
            records += WorldMetaRecord(
                WorldMetaKey(WorldMetaKind.DIMENSIONAL_STRUCTURE, structure.id), structure.name,
                "${structure.form} · Z ${"%.1f".format(structure.z)} · W ${"%.1f".format(structure.w)} · scale ${"%.2f".format(structure.scale)}$seedDetail",
                foundedYear = -1, worldX = structure.x, worldY = structure.y
            )
        }
        for (life in DimensionalSystems.snapshotLifeForms(world)) {
            records += WorldMetaRecord(
                WorldMetaKey(WorldMetaKind.DIMENSIONAL_LIFEFORM, life.id), life.species,
                "4D organism · Z ${"%.1f".format(life.z)} · W ${"%.1f".format(life.w)} · ${life.health.toInt()} health · ${(life.adaptation * 100f).toInt()}% adapted · generation ${life.generation}",
                foundedYear = -1, active = life.alive, worldX = life.x, worldY = life.y
            )
        }
        for (being in world.divineEntities.orEmpty()) {
            records += WorldMetaRecord(
                WorldMetaKey(WorldMetaKind.DIVINE_BEING, being.id), being.name,
                "${being.tier} · ${being.domain} · ${being.followers} followers · ${being.influence.toInt()} influence",
                being.followers, active = being.alive, worldX = being.x, worldY = being.y
            )
        }
        return records.sortedWith(compareBy<WorldMetaRecord> { it.key.kind.ordinal }.thenBy { it.name.lowercase() }.thenBy { it.key.id })
    }
}
