# Luo World Box — Community Intelligence Register

**Purpose:** collect player observations, mechanics proposals, practical techniques, bugs, balancing concerns and visual descriptions from public WorldBox communities. Convert useful ideas into original Luo features without copying proprietary code or art.

**Reviewed:** 2026-12-04  
**Scope:** public and indexed Reddit posts, Steam discussions, the official WorldBox IdeaBox, public Discord directory/channel descriptions, developer announcements and community-maintained references. Private Discord messages, private groups and unindexed conversations are not accessible and are not represented as reviewed.

## How community evidence is handled

- **Player observation:** evidence of a perceived pain point, not proof that the same issue exists in Luo.
- **Proposal:** a player idea, not an official feature or developer commitment.
- **Technique:** a described way players use or combine mechanics.
- **Community signal:** votes, comments or repeated themes; popularity is not proof of quality.
- **Implementation decision:** Luo-specific adaptation after checking our source, existing systems, performance and save compatibility.
- Record the source URL and access date. Recheck changing vote counts and statuses before prioritising.
- Never copy another game's source code, proprietary art, UI assets, or long passages. Rebuild mechanics and visuals in original Luo systems.

## High-signal community findings

### 1. Civilization depth and political agency

**Official IdeaBox — War Goals**  
https://ideabox.featureupvote.com/?tag=civilizations  
A high-vote proposal asks for wars with specific objectives such as seizing territory or a particular village. The same board lists improved rebellions, crime, faction/vassal relationships, nomads, governments, professions, tactics, kingdom laws, festivals, protests and histories.

**Luo adaptation — Stage 8: diplomacy, politics and warfare**
- War declaration must carry an explicit goal, target and acceptable end condition.
- A campaign can end through conquest, negotiated settlement, tribute, border adjustment or exhaustion.
- Army orders should include defend, raid, capture target, protect convoy, siege and withdraw.
- Morale, supply, leadership, terrain and tactical doctrine should influence outcomes; troop count alone must not decide every battle.
- Rebellions should model grievances, organisation, support, leadership and negotiation, avoiding permanent revolt loops.
- Vassalage should define obligations, tribute, autonomy, military support and possible independence.
- Government, laws and succession should change behaviour, not merely add descriptive labels.

### 2. Late-game repetition and shallow interaction

**Reddit — Ideas for More Dynamic Society and Warfare**  
https://www.reddit.com/r/Worldbox/comments/1sjmgwk/ideas_for_more_dynamic_society_and_warfare/  
Players described repetitive peacetime behaviour and predictable wars. Suggestions included morale and army tactics, target priorities, animal taming, inter-kingdom parties, sharing books and traits, trade, merchants, and ruler attributes that influence diplomacy, warfare and stewardship.

**Reddit — limitations that hold the game back**  
https://www.reddit.com/r/Worldbox/comments/1vpi87y/currently_what_do_you_think_are_some_big/  
A high-engagement discussion identified limited long-term progression, similar-feeling species, war as the dominant interaction, weak trade/economy, shallow strategy and leaders with insufficient impact.

**Luo adaptation — Stages 5, 6, 7 and 8**
- Build peaceful goals: trade, exploration, construction, festivals, learning, pilgrimage, diplomacy and public works.
- Add merchant and caravan agents with routes, cargo, contracts, escort needs, theft risk and destination demand.
- Add inter-realm knowledge exchange and diplomacy events with real resource and relationship consequences.
- Give rulers measurable stewardship, diplomacy, logistics, scholarship and command effects.
- Add distinct army doctrine and morale with counterplay; avoid one universally dominant tactic.
- Add taming/animal husbandry only where ecology, food, housing and job systems can support it.

### 3. Culture, technology and architecture

**Reddit — What needs more detail?**  
https://www.reddit.com/r/Worldbox/comments/1fbppdl  
Players suggested specialised settlements (outposts, forts, farming/mining villages, trade hubs and religious centres), region-dependent technology unlocks, culture-specific ornaments, banners, shrines, torches, flowers and architecture, plus more everyday village interactions.

**Luo adaptation — Stages 4, 5 and 9**
- Technologies should have prerequisites grounded in resources, terrain, contact, institutions and prior knowledge.
- Culture should influence building motifs, materials, public spaces, clothing, banners and rituals.
- Settlement specialisation should emerge from local resources, geography, trade access, population and strategic position.
- Visual differences must be generated from culture, biome, available materials, wealth, era and faith rather than arbitrary colour swaps.
- Markets, plazas, workshops, shrines and roads should attract actual resident behaviour.

### 4. Religion and social rituals

**Reddit — four ideas to keep players playing longer**  
https://www.reddit.com/r/Worldbox/comments/1xw3fpi/worldbox_idea_box/  
Players proposed active religion, offerings, secret cults, public dissatisfaction, resource-aware survival, environmental disasters, elite workshops and government evolution.

**Reddit — religion, scripture and rituals**  
https://www.reddit.com/r/Worldbox/comments/1r789p6/just_some_ideas/  
Suggestions included doctrines, scriptures, laws, values, prophecies, oral traditions, priests, prophets, pilgrimage, meditation and destructive rites.

**Luo adaptation — Stages 7 and 10**
- Faith should produce institutions, calendars, sacred places, pilgrimages, offerings, doctrine disputes and schisms.
- Belief should spread through families, teachers, travellers, conquest and trade, with resistance and syncretism.
- Cults and sects need organisation, leadership, recruitment and consequences, not random hostile spawns.
- Religious buildings should have unique architecture and actual community functions.

### 5. Equipment, traits and specialist units

**Reddit — trait and equipment behaviour**  
https://www.reddit.com/r/Worldbox/comments/1wagxpm/updated_traitsnew_traits/  
Players discussed equipment being replaced unexpectedly, regeneration and injury recovery, and ways to influence soldier/captain roles.

**Reddit — future update ideas**  
https://www.reddit.com/r/Worldbox/comments/1m5caia  
Suggestions included blacklists, player assignment of units to groups, ruler/heir selection, more wildlife, weapon-stat editing, and elemental weapon effects.

**Luo adaptation — Stages 6, 9 and 11**
- Equipment should have ownership, durability, compatibility, quality, provenance and upgrade rules.
- Elite equipment should be concentrated in a bounded specialist cohort to avoid per-unit performance explosion.
- Traits and injuries need explicit acquisition, loss, recovery and interaction rules.
- Weapon effects must participate in combat resolution, status effects, damage attribution and kill history.
- Player editing must be permissioned, inspectable and undoable.

### 6. Civil conflict, conquest and logistics

**Reddit — new ideas for WorldBox**  
https://www.reddit.com/r/Worldbox/comments/1qfqact/new_ideas_for_worldbox_image_not_related/  
Players proposed internal civil-war factions competing for control of the existing state and looting captured resources for a war effort rather than simply destroying them.

**Luo adaptation — Stage 8**
- Separate civil war from secession: factions can contest the capital, succession, military command or legitimacy while remaining inside one political entity.
- Looting should transfer bounded resources into an army's supply or the occupying state's treasury.
- Occupation should create resistance, collaboration, negotiation and integration paths.
- War outcomes should alter borders, population movement, institutions, wealth and historical memory.

### 7. Player agency and control

**Steam community suggestions forum**  
https://steamcommunity.com/app/1206560/discussions/2/  
The active forum includes proposals around time control, traits, walls, bunkers, weather, vehicles, species and creature behaviour, alongside practical performance and UI feedback.

**Luo adaptation — Stage 12: Creator Studio**
- Make simulation speed, pause, inspection, selection, camera navigation, world editing and recovery reliable.
- Add safe controls for laws, traits, rulers, populations and equipment, with clear consequences and undo where feasible.
- Record creator interventions in world history so the player can understand why the world changed.

## Source register and public community entry points

| Source | What to monitor | URL |
|---|---|---|
| Official IdeaBox | Top, trending, new, planned, under consideration, completed, comments and tags | https://ideabox.featureupvote.com/ |
| Reddit r/Worldbox | New/high-engagement posts, comments, bug reports, mechanics and player techniques | https://www.reddit.com/r/Worldbox/ |
| Steam Ideas / Suggestions | Recent and older proposals, discussion threads, Workshop techniques and bug reports | https://steamcommunity.com/app/1206560/discussions/2/ |
| Official Discord directory | Public channel categories, community creations, maps, screenshots, modding and discussions | https://discord.com/servers/522561390330904585 |
| Official WorldBox announcements | Developer explanations, previews, patches and shipped behaviour | https://steamcommunity.com/app/1206560/announcements/ |
| Official changelog | Confirmed released features and changes | https://www.superworldbox.com/changelog |

## Recurring community-review checklist

At each substantial research pass:
1. Check IdeaBox **Top**, **Trending** and **New**, including comments and status changes; inspect tags for AI, unit, civilizations, building, equipment, environment, UI and performance.
2. Search Reddit for recent high-engagement posts and detailed technical comments, not just titles.
3. Review current Steam suggestions and practical Workshop/modding discussions for implementation techniques and failure reports.
4. Inspect public Discord-indexed material and public creator posts when discoverable. Do not imply access to private server channels.
5. Cross-check claims against official documentation and Luo source. Community descriptions can be outdated or speculative.
6. Add each useful finding to the appropriate stage, with source, observation, proposed Luo adaptation, dependencies, risks and validation plan.
7. Before implementation, search Luo source and roadmap to avoid duplicating existing features.
8. Update this register and the master roadmap progress ledger in the same commit as the feature.

## Research queue created from community evidence

| Stage | Community-driven work to research and eventually implement |
|---|---|
| 1 — Planet and terrain | Landmass formation ideas, hydrology, resource distribution, weather hazards and ecological consequences |
| 2 — Ecology | Animal taming, wildlife roles, disease, quarantine, food webs and habitat-specific survival |
| 3 — Creatures and species | Species identity, hybridisation constraints, trait inheritance and meaningful behavioural differences |
| 4 — Families and population | Genealogy, migration, succession, professions, household roles and population history |
| 5 — Settlements | Outposts, forts, trade hubs, religious centres, specialist villages, plazas, districts and class/wealth geography |
| 6 — Economy and knowledge | Merchants, caravans, markets, contracts, resource logistics, book/skill transmission and elite workshops |
| 7 — Culture and faith | Conditional technologies, ornaments, architecture, doctrines, scriptures, festivals, pilgrimage and schisms |
| 8 — Politics and warfare | War goals, morale, tactics, formations, supply, looting, civil wars, vassals, rebellions, laws and government |
| 9 — Technology and crafting | Region/contact prerequisites, weapon effects, equipment ownership, durability, specialist gear and craft lineages |
| 10 — Magic and divine systems | Active religious institutions, rituals, offerings, cults, prophecy and sacred object provenance |
| 11 — Artifacts and equipment | Elite item progression, compatibility, affixes, repair, inheritance, unique histories and visual readability |
| 12 — Creator Studio | More precise time control, inspection, history, selection, safe editing, undo and simulation debugging |
| 13 — World Genesis | Community ideas are secondary here; prioritise ecosystem succession, stability, law experiments and world stewardship |

## Important design filter

Luo World Box is not intended to become a literal clone of WorldBox. Use community ideas to discover missing player needs, friction and interesting mechanics. Then design original systems that fit Luo's anime-fantasy world, cultivation, magic, divine lineages, 4D world layer and long-form simulation.


## Community review addendum — 2026-12-04

This pass adds newer posts and high-vote IdeaBox items. Vote totals and statuses are snapshots, not permanent rankings.

### 8. Performance and complexity are part of feature design

**Reddit — WorldBox and its optimization problem (3 Dec 2026)**  
https://www.reddit.com/r/Worldbox/comments/1ybn5xt/worldbox_and_its_optimization_problem/  
Players report performance degradation in large simulations and debate per-unit AI workload, engine/runtime overhead and zoomed-out rendering. These are community diagnoses, not verified profiling results.

**Reddit — Is the game poorly optimized?**  
https://www.reddit.com/r/Worldbox/comments/1vzxzdx/is_the_game_poorly_optimized/  
A player reports severe slowdown around a large population and discusses main-thread limitations; comments speculate about single-thread simulation. Treat the explanation as a hypothesis, not confirmed engine internals.

**Reddit — Fix broken features Box**  
https://www.reddit.com/r/Worldbox/comments/1sw1o46/fix_broken_features_box/  
A high-engagement complaint focuses on settlement migration/repopulation, army behaviour, naval balance and progression regressions. The key lesson is to protect working core loops while adding complexity.

**Luo adaptation — every stage, especially Stage 12**
- Profile update cost by population, active systems, map size and camera zoom; record frame time and simulation throughput.
- Use multi-rate simulation: nearby/visible entities update frequently; distant entities use aggregated or slower updates.
- Prefer bounded populations and sparse state, event-driven work, spatial indexes and cached rendering.
- Add performance budgets and stress tests before enabling expensive features by default.
- Regression-test migration, settlement founding, army movement, ecosystem population and time-speed independence after related changes.
- Do not accept a feature solely because its small-world test passes.

### 9. More high-signal requests from the official IdeaBox

**Official IdeaBox — top and trending snapshots**  
https://ideabox.featureupvote.com/  
This pass surfaced:
- Kingdom walls — approximately 4.2K votes; destructible defensive structures.
- Peace conferences and puppet states — approximately 3.4K votes.
- Sea update — approximately 3K votes, covering marine life, wrecks, pirates and naval conflict.
- Mounts — approximately 2.8K votes.
- Bridges — approximately 2.6K votes.
- Heroes — approximately 2.2K votes.
- Military formations and named ranks — approximately 1.9K votes.
- Fog of war for AI — approximately 1.9K votes.
- Trade routes, festivals, biome-specific buildings and castles also appear among highly supported proposals.

**Luo adaptation**
- Stage 1: bridges, coast/river crossing rules, sea lanes and water terrain constraints.
- Stage 2: marine food webs, wreck ecology, migration corridors, predator/prey balance and stable animal populations.
- Stage 5: walls, castles, biome-aware building materials and defensive settlement layouts.
- Stage 6: trade route planning, caravan/ship capacity, markets, cargo and route safety.
- Stage 8: peace conferences, puppet/vassal settlement terms, military formations, ranks, heroes and fog-of-war intelligence.
- Stage 9: mounts as a mobility technology with breeding, feed, terrain suitability and cavalry counters.
- Stage 12: player-controlled fog-of-war, speed controls, world history and inspectable AI plans.

### 10. Community bug reports and practical player techniques

**Reddit — animal populations and mobile time passage**  
https://www.reddit.com/r/Worldbox/comments/1xpcnfw/who_desperately_neers_an_update/  
Players report unstable animal populations, weak predator/prey persistence and mobile time-passage/pathfinding problems. These reports should motivate controlled ecology and frame-rate-independent simulation tests, not automatic assumptions about the exact cause.

**Reddit — beginner tips and tricks**  
https://www.reddit.com/r/Worldbox/comments/1jinzxu  
A player documented a multi-power sequence for relocating a unit between kingdoms in an older 0.22 version. This is a useful example of emergent player technique: players combine pause, status changes and movement powers to achieve a result not exposed as a single command. The post explicitly warns that its knowledge is outdated; do not implement its exact sequence as a current WorldBox fact.

**Luo adaptation**
- Provide explicit, safe relocation/transfer tools rather than requiring hidden power combinations.
- Preserve allegiance, culture, family, inventory and history according to the selected transfer mode.
- Expose action previews and explain irreversible side effects.
- Add deterministic tests ensuring simulation results do not change when frame rate or speed setting changes.

### New tasks added to the cross-stage research queue

- [ ] **S1-Community:** study community landmass, bridges, sea lanes, coastlines, minerals and geological resource proposals; compare against Luo terrain/hydrology source.
- [ ] **S2-Community:** test ecological carrying capacity, predator/prey persistence, marine ecology, animal migration and quarantine.
- [ ] **S5-Community:** biome-aware buildings, walls, castles, forts, slums, outposts and settlement visual identity.
- [ ] **S6-Community:** trade routes, caravans, markets, merchant professions and route security.
- [ ] **S8-Community:** war goals, peace conferences, vassals, civil wars, army formations, morale, fog-of-war and occupation logistics.
- [ ] **S9-Community:** mounts, specialist equipment, elite units and region-gated technology.
- [ ] **S12-Community:** performance budgets, speed control, AI explainability, history, safe player control and regression tooling.

