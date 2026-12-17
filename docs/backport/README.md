# Borealis backport (1.12.2)

Newer-version features rebuilt for the 1.12.2 client. Everything lives in
`src/game/java/net/minecraft/backport/` and is wired in through
`BackportRegistry`. Updates land one phase at a time.

## Phase 1: core engine (done)

### 1. Block and item ID room

1.12.2 already supports block IDs up to 4095 in saves and on the network.
Vanilla uses only 0–255. Each block's item uses the block's number, so block
IDs must also avoid the vanilla item IDs: 256–452, and 2256–2267 for the music
discs. **Backport blocks use 1000–4095.** That needs no format changes, and
vanilla servers and existing worlds work exactly as before.

IDs 4096–65535 also work now, as spare room:

| Where | Change |
|---|---|
| `world/chunk/BlockStateContainer.java` | `read()` keeps the bit width the sender used instead of recomputing it from our (bigger) block list, so a vanilla server's 13-bit chunks still decode. The global palette width is `max(13, bits for the largest state id)`. New `getAdd2ForNBT()` and a 4-argument `setDataFromNBT(...)`. Unknown IDs load as air. |
| `world/chunk/storage/AnvilChunkLoader.java` | Saves and loads an extra `Add2` nibble array (block ID bits 12–15), written only when a section has an ID of 4096 or more. |
| `block/Block.java` | `getStateId` / `getStateById`: IDs ≥ 4096 use `id << 4 \| meta`, which is always ≥ 65536, so it can't clash with vanilla values (always < 65536). New `registerBackportBlock(...)`. The `BackportRegistry.registerBlocks()` hook sits just before `REGISTRY.validateKey()`. |
| `world/chunk/ChunkPrimer.java` | `int[]` instead of `char[]`, so world generation can place IDs ≥ 4096. |
| `util/ObjectIntIdentityMap.java` | `valueBound()`: the largest stored value + 1. |
| `client/network/NetHandlerPlayClient.java` | Falling-block spawn data keeps values ≥ 65536. |
| `item/Item.java` | New `registerBackportItem(...)` and `registerBackportItemBlock(...)`. The `BackportRegistry.registerItems()` hook is at the end of `registerItems()`. |
| `entity/EntityList.java` | New `registerBackportEntity(...)`. The `BackportRegistry.registerEntities()` hook is at the end of `init()`. |

Tested in the browser build (the test block was at ID 4500):
- state-ID round trip;
- network round trip with a 4-bit palette, and with the global palette at 17 bits;
- save round trip through `Add2`;
- chunk primer;
- a hand-made vanilla 13-bit server chunk decoded with 0 mismatches and 0 bytes left over.

Each update has fixed ranges in `core/BackportIds.java`. **Never renumber or
reuse an ID; worlds store them.**

| Update | Blocks | Items (not blocks) | Entities |
|---|---|---|---|
| 1.13 | 1000–1149 | 5000–5199 | 1000–1019 |
| 1.14 | 1150–1299 | 5200–5399 | 1020–1049 |
| 1.15 | 1300–1339 | 5400–5449 | 1050–1059 |
| 1.16 | 1340–1549 | 5450–5699 | 1060–1089 |
| 1.17/1.18 | 1550–1849 | 5700–5899 | 1090–1119 |
| 1.19 | 1850–1999 | 5900–6049 | 1120–1149 |
| 1.20 | 2000–2199 | 6050–6299 | 1150–1169 |
| (skipped) | 2200–2299, which holds the music disc items | | |
| 1.21 | 2300–2599 | 6300–6599 | 1170–1209 |
| 1.21.11 | 2600–2699 | 6600–6799 | 1210–1239 |
| 26.3 | 2700–2999 | 6800–6999 | 1240–1269 |

`BackportRegistry.block/item/entity(...)` refuses an ID outside its update's
range, a vanilla ID, or one already taken, so mistakes fail at startup instead
of corrupting worlds.

### 2. Swimming (1.13) and crawling (1.14)

All the logic is in `core/SwimPose.java`. Hooks:

| Where | Change |
|---|---|
| `entity/player/EntityPlayer.java` | `onUpdate()` works out `bpSwimming` and steps the animation blend (`bpSwimAmount`) before `updateSize()`. `updateSize()`: swimming is 0.6 × 0.6; if the current box is stuck in blocks but a 0.6 box fits, the player squeezes down (crawling). `getEyeHeight()` is 0.4 at 0.6 tall. Travel: while swimming, `motionY` follows the look direction (1.13 numbers: 0.06, or 0.085 when diving). |
| `entity/EntityLivingBase.java` | Water drag is 0.9 instead of 0.8 while sprinting. |
| `client/entity/EntityPlayerSP.java` | Double-tap W starts a swim under water. Hitting a wall doesn't end a swim; leaving the water does. Crawling moves at sneak speed and can't sprint. `isOpenBlockSpace` lets a player under 1 block tall stay in 1-block gaps. |
| `client/renderer/entity/RenderPlayer.java` | `rotateCorpse`: lies flat (facing your look direction in water) using the 1.13 transform. |
| `client/model/ModelBiped.java` | `swimAnimation` (set in `setLivingAnimations`, copied to armour), the 1.13 front-crawl arm stroke and flutter kick, and head pitch. |

**Servers.** The pose sends nothing new over the network. It's worked out from
the sprint flag (which every server already sends) and water, so other Borealis
players see swimmers on any server. The physics (small hitbox, faster swimming,
crawling) only runs where Borealis is the server: singleplayer and worlds you
host. A normal 1.12 server checks your position against its own physics, so
changing them there would only rubber-band you. On those servers you just get
the look of swimming.

### Mapping notes for modern servers (ViaVersion / ViaBackwards)

- **Pose:** 1.14+ servers send the player pose in entity metadata.
  ViaBackwards drops it for 1.12 clients. Nothing needs mapping, because this
  client works the pose out by itself.
- **New blocks and items (later phases):** each one is registered as
  `minecraft:<modern id>` (for example `minecraft:kelp`) with the fixed number
  from the table above. A custom ViaBackwards mapping can send that number
  instead of a vanilla stand-in.
  - Block-state values on the wire are `id << 4 | meta` (16-bit global palette
    once IDs 1000+ exist).
  - Item IDs go over the wire as shorts.

### Known limits

- A vanilla Eaglercraft player joining a world hosted by Borealis won't know
  the backport blocks. A chunk section crowded enough to use the global
  palette would also look wrong to them, because the width grows past 13 bits
  once IDs 1000+ exist. Other Borealis players are fine.
- Phase 1 adds no blocks yet, so nothing differs on vanilla servers.

## Phase 2: 1.13 Update Aquatic (in progress)

Done so far:
- **Blocks (IDs 1000–1042):** stripped logs, wood and stripped wood for all six trees; spruce, birch, jungle, acacia and dark oak trapdoors, buttons and pressure plates; blue ice; dried kelp block; prismarine, prismarine brick and dark prismarine stairs; kelp and kelp plant; seagrass and tall seagrass; sea pickles.
- **Items (ID 5000):** dried kelp.
- **Mechanics:**
  - An axe strips logs and wood (`v1_13/Stripping.java`, hooked from `ItemAxe.onItemUse`). It keeps the axis, and 1.12's all-bark logs become stripped wood.
  - Backport logs hold leaves (`BlockLeaves`).
  - Kelp grows upwards while there's water above it. Bone meal turns seagrass into tall seagrass.
  - Sea pickles stack up to 4 and glow (light 6 to 15) only in water.
  - Kelp smelts into dried kelp. A dried kelp block burns for 4000 ticks.
  - 1.12's oak trapdoor, button and pressure plate recipes now take only oak planks, as in 1.13.
- **Generation:** `BiomeOcean.decorate` → `v1_13/OceanPlants.java` adds seagrass meadows, kelp forests (not in frozen oceans) and rare sea pickles, in new chunks only.
- **Swimming camera:** the first-person view glides to a new eye height instead of snapping, as in 1.14. While swimming on a normal server, the camera drops to swim height but the hitbox stays full size.
  - `EntityPlayer.getCameraEyeHeight` is used by `EntityRenderer.orientCamera`, `ActiveRenderInfo` and `RenderGlobal`.
  - `getPositionEyes` aims from the lowered camera, so the crosshair matches the view.

### Waterlogging (`core/Waterlogged`, `core/BackportWater`)

1.12 has no waterlogging. A block that implements `Waterlogged` counts as a full water source wherever the game asks "is this water?". Each hook is one line:

| Where | What it checks |
|---|---|
| `World.handleMaterialAcceleration` | swimming, items and boats floating |
| `Entity.isInsideOfMaterial` | eyes under water: drowning, swimming |
| `ActiveRenderInfo.getBlockStateAtEntityViewpoint` | underwater fog |
| `BlockLiquid.shouldSideBeRendered` | no water surface drawn against the plant |
| `BlockFluidRenderer.getFluidHeight` | water next to or under the plant stays full height |
| `BlockDynamicLiquid.isBlocked` | flowing water doesn't wash the plant away |

The plant's model includes a water box: the `blocks/water_still` texture, tintindex 0, tinted like real water by `BackportClient.registerBlockColors`. The block hides each box face next to water or solid blocks. Breaking the plant, or losing its floor, puts water back.

Tested in the browser:
- Every ID, recipe, smelting and fuel value matched.
- A real axe right-click stripped a sideways oak log into a sideways stripped log.
- An ocean superflat world grew about 2,000 kelp blocks, 800 seagrass, 460 tall seagrass and some sea pickles in 80×80 blocks.
- Breaking seagrass left water.
- Standing inside kelp gave isInWater, eyes-in-water and underwater fog.

### Assets

`python3 tools/backport_assets.py <26.3 template.zip>` writes:
- textures, copied from the template into `textures/blocks` and `textures/items`;
- 1.12 models and blockstates;
- lang lines (between `# Backport begin` and `# Backport end` in `lang/en_us.lang`);
- recipes and the recipe index.

Then run `python3 tools/build_epk.py`.

Still to do for 1.13: trident, turtles (eggs, scute, turtle shell), drowned, phantoms (and membrane), dolphins, fish (cod, salmon, pufferfish, tropical fish and their buckets), coral, conduit, bubble columns.

## Phase 3: 1.14, 1.15 and 1.16 (blocks, items and generation; the mobs come later)

- **1.14 (IDs 1150–1182, item 5200):**
  - Lantern; campfire (a shovel puts it out, flint and steel lights it, it burns whoever walks on it).
  - Sweet berry bush and berries (they generate in taigas).
  - Cornflower, lily of the valley and wither rose (they generate in plains and forests).
  - Smooth stone; barrel; smoker and blast furnace.
  - Smithing, fletching and cartography tables (decorative, as in 1.14); 13 stairs.
- **1.15 (IDs 1300–1301, items 5400–5401):**
  - Honey block: slow to walk on, half-height jumps, slow slide down the sides, 80% less fall damage, sticky with pistons.
  - Honeycomb block, honey bottle and honeycomb.
- **1.16 (IDs 1340–1392, items 5450–5460):**
  - Ancient debris, netherite scrap, ingot and block, and all netherite tools and armour.
    - Netherite armour adds knockback resistance and netherite never burns.
    - `NetheriteUpgradeRecipe` upgrades diamond gear in the crafting grid and keeps enchantments and wear.
  - Crimson and warped wood sets: stem, hyphae, stripped, planks, stairs, trapdoor, button, pressure plate, fence, fence gate.
  - Nylium; fungi (bone meal grows a huge fungus); roots and sprouts; warped wart block; shroomlight.
  - Soul soil, soul torch, soul lantern and soul campfire.
  - Basalt; the blackstone family and its stairs; crying obsidian; chain; target; lodestone; quartz bricks.

**New hooks:**

| Hook | What it does |
|---|---|
| `TileEntity` static block | `registerTileEntities` |
| `BiomeDecorator.decorate` | `decorate`, for every overworld biome |
| `ChunkGeneratorHell.populate` | `decorateNether` |
| `BlockFurnace.setState` | smoker and blast furnace light up in place |
| `TileEntityFurnace.bpAccepts` | limits what those furnaces cook |
| `Bootstrap.register2` | non-JSON recipes |
| `ItemPickaxe` | obsidian check becomes `>= 3`, plus `needsDiamondPickaxe` |
| `EntityItem.attackEntityFrom` | fireproof items |
| `EntityLivingBase.jump` | honey halves jump height |
| `BlockPistonStructureHelper` | uses `Block.bpIsSticky` |
| `Item.ToolMaterial` / `ItemArmor.ArmorMaterial` | `NETHERITE` (`ItemAxe` damage tables extended) |

**Nether (`v1_16/NetherPatches`):** a simplex noise splits the single 1.12 nether biome into crimson forest, warped forest, soul sand valley, basalt delta and wastes. Each zone redresses exposed netherrack and adds its plants or basalt columns. Ancient debris and blackstone blobs generate everywhere.

**Old worlds:** `Chunk.bpRetroVersion` is saved as `BpRetro`. A saved chunk below `BackportRegistry.RETRO_VERSION` runs each era's `retrogen` once when it loads; version 1 adds the ocean and river plants. New chunks are stamped with the current version.

Tested in the browser:
- Every ID and recipe matched.
- The upgrade kept Sharpness V and the item's damage.
- Ancient debris needs a diamond pickaxe; the netherite pickaxe mines obsidian.
- Old chunks went from 0 plants to 4,271 after reloading.
- The first-person hand shows while swimming.
- A nether 128×128 area had about 22,000 nylium blocks, 4,900 fungi and roots, 1,500 huge-fungus stem blocks and 31 ancient debris.

## Phase 4: mobs, batch 1

| Update | Entity ID | Mob | Notes |
|---|---|---|---|
| 1.13 | 1000 | drowned | Zombie AI without the swim-to-surface task; spawns in dark ocean and river water. |
| 1.13 | 1001 | phantom | Circles, swoops and bites. `serverTick` spawns them over players with `bpTicksSinceRest` ≥ 72000 at night; that counter resets when you sleep and is saved as `BpTimeSinceRest`. |
| 1.13 | 1002 | dolphin | Swims alongside swimming players; bites back when hit. |
| 1.13 | 1003 / 1004 | cod / salmon | |
| 1.15 | 1050 | bee | Flies between flowers and hive. |
| 1.16 | 1060 | piglin | Gold armour keeps it friendly; barters gold for the 1.16.5 bartering table; zombifies after 300 ticks outside the nether. |

- **Water mobs:** dolphins, cod and salmon share `core/BPWaterMob`. It uses the guardian's swim movement and implements `IAnimals`; without that interface `EntityTracker` never sends the mob to clients.
- **Beehive and bee nest (blocks 1302/1303):** `TileEntityBeehive` holds up to 3 bees as NBT, plus a honey level from 0 to 5.
- **Phantom membrane (item 5001):** also repairs elytra.
- **Bee nests** generate in plains and flower forests.
- **Zombie pigmen** are drawn with the piglin model and the zombified piglin texture.

**New hooks:**
- `RenderManager.bpRegisterRender`
- `EntitySpawnPlacementRegistry.bpSetPlacement`
- `EntityList.registerBackportEgg`
- `WorldServer.tick` → `serverTick`
- `BackportRegistry.mob` / `addSpawn`

**Names:** `Block.registerBackportBlock` and `Item.registerBackportItem` refuse any name 1.12 already uses. The 1.14 stone stairs had taken `stone_stairs`, which is cobblestone stairs in 1.12, and that broke cobblestone stairs. They are now `plain_stone_stairs`.

**Waterlogged blocks:** they have a display-only `surface` state (`BackportWater.SURFACE`, set in `getActualState`). At the top of the water, the water box stops at 14.22/16.

**Nether:** `NetherPatches.dressPrimer` now redresses the ground while the chunk is generated, from `ChunkGeneratorHell.provideChunk`. Zones are chosen per column, and basalt deltas replace all netherrack.

**Sounds:** the template has no sound files, so the new mobs use the closest 1.12 sounds for now.

## Phase 5: mobs, batch 2, and basalt deltas

| Update | Entity ID | Mob | Notes |
|---|---|---|---|
| 1.13 | 1005 | turtle | Beaches in warm biomes; breeds with seagrass; a baby that grows up drops a scute. |
| 1.13 | 1006 | pufferfish | `PuffState` 0-2 (data id 12); puffs up within 2 blocks of a threat and poisons on contact. |
| 1.13 | 1007 | tropical_fish | `Variant` packs shape, pattern, body colour and pattern colour (1.13 layout); the pattern layer is tinted. |
| 1.14 | 1020 | fox | Red, or snow in snowy biomes. Sleeps by day, hunts chickens and rabbits, breeds with sweet berries. |
| 1.14 | 1021 | panda | `MainGene`: normal, lazy, worried, playful, brown, weak, aggressive. Sugar cane stands in for bamboo. |
| 1.14 | 1022 | cat | Subclass of `EntityOcelot` with `CatType` (11 coats) and a dyeable `CollarColor`. Spawned into villages by `MobSpawners114`. |
| 1.14 | 1023 | pillager | `AbstractIllager` with a bow (no crossbow yet). Patrols from day 5; the captain wears the ominous banner. |
| 1.14 | 1024 | ravager | 100 health; tramples leaves and crops. Egg/summon only, since raids aren't backported. |
| 1.14 | 1025 | wandering_trader | Own `IMerchant` with the 1.14 trade pool. Comes with 2 leashed llamas and despawns after 48000 ticks. |
| 1.16 | 1061 | hoglin | Spawns only on crimson nylium. Avoids warped fungus, breeds with crimson fungus, becomes a zoglin outside the nether. |
| 1.16 | 1062 | zoglin | Attacks everything but creepers and zoglins. |
| 1.16 | 1063 | strider | Walks on lava (own `walkOnLava` movement); cold and purple on land. Spawned on the lava sea by `Backport116.serverTick`. Saddle + warped fungus on a stick (item 5461) to ride. |

**Items:**
- 5002 scute.
- 5003 turtle_helmet (`ArmorMaterial.TURTLE`, 10 s of water breathing out of the water).
- 5461 warped_fungus_on_a_stick.

**New hooks:**
- `RenderLivingBase.bpAddLayer`.
- `WorldProviderHell.getFogColor` → `NetherAmbience.fogColor`. This picks the zone from the blocks around the player, so it works on servers too, and spawns ash in the deltas.

**Basalt deltas (`NetherPatches`):**
- `dressPrimer` sinks 1-block lava pools into the delta floor wherever `isDelta` noise allows and all four sides and the bottom are solid, then rims them with magma.
- `decorate` adds 1.16 basalt column clusters: small, large and hanging.

## Phase 6: crossbows, bamboo, raids, shields

**Crossbow (item 5201, `ItemCrossbow`)**
- Saved in the 1.14 NBT format (`Charged`, `ChargedProjectiles`), so the stand-in crossbow models already in the pack apply to it as well.
- Enchantments 100-102 (`CrossbowEnchantments`) use `EnumEnchantmentType.CROSSBOW`.
- `EntityArrow.bpPierce`: Piercing. Within one tick the arrow keeps searching its path for the next mob, and it ignores shields (`EntityLivingBase.canBlockDamageSource`).
- `EntityFireworkRocket.bpShootStraight`: data id 8, saved as `ShotAtAngle`.
- Arm poses: `ModelBiped.ArmPose.CROSSBOW_CHARGE` / `CROSSBOW_HOLD`, and `AbstractIllager.IllagerArmPose.CROSSBOW_*` / `NEUTRAL`.
- `EntityAICrossbowAttack` is the 1.14 RangedCrossbowAttackGoal.

**Bamboo (blocks 1163 `bamboo` and 1164 `bamboo_sapling`)**
- The bamboo item places a shoot on soil and a stalk on top of bamboo (`onBlockPlaced` returns the sapling state).
- Uses the 1.14 multipart blockstate.
- `Backport114.bambooPatch` makes the jungle groves.

**Raids (`v1_14/raid`)**
- `RaidEffects` registers Bad Omen (31) and Hero of the Village (32). Their icons come from `Potion.bpIcon`, drawn by `InventoryEffectRenderer` / `GuiIngame`.
- `Raids.tick` (from `serverTick`) starts a `Raid` when a player with Bad Omen is inside a village. It uses the 1.14.4 wave table, a `BossInfoServer` bar and a 48000-tick limit.
- Raids are not saved: if the world reloads mid-raid, that raid ends, and its raiders stay as ordinary persistent mobs.
- `HeroTrades` gives the hero discounted copies of villager trades (`EntityVillager.getRecipes` / `useRecipe`).

**Shields**
- `EntityRavager` is stunned for 40 ticks when its hit lands on a blocking shield, then roars (6 damage and knockback within 4 blocks).

**Fixes**
- `MobSpawners114` cats: picks a spot 8-32 blocks from a player and requires a village there.
- Patrols use the day clock.
- `GuiBossOverlay.bpHeight` lets the HUD keep clear of boss bars.

## Phase 7: 1.17 mobs and 1.19 The Wild Update

- `v1_17/mob`: axolotl, glow squid, goat; glow item frame (spawn object type 121); fish buckets (`core/ItemMobBucket`).
- `v1_19/Backport119`: ids 1850-1884 (mangrove `core/WoodSet`, roots, mud family, sculk family, reinforced
  deepslate, frogspawn, froglights), items 5900-5913, entities 1120-1124.
- `v1_19/Sculk`: catalysts absorb the XP of mobs killed nearby (hook in `EntityLivingBase.onDeathUpdate`) and
  spread sculk; shriekers keep a warning level per player and summon a warden at 4; sculk sensors pass the
  entity they heard to `Sculk.sensorActivated` (wool between muffles it).
- `v1_19/mob`: frog, tadpole, allay, warden (anger per entity, roar, sonic boom, dig/emerge), models in `Renders119`.
- `v1_19/EntityChestBoat`: boat with 27 slots (spawn object type 122); `EntityBoat.Type` gained MANGROVE, CHERRY,
  BAMBOO, PALE_OAK with `EntityBoat.BP_BOATS` / `BP_PLANKS` for their items.
- `v1_19/Effects119`: Darkness (potion 33; fog and lightmap in `EntityRenderer`), Swift Sneak (enchantment 103,
  `MovementInputFromOptions`).
- `v1_19/Gen119`: mangrove swamps (half the swamp patches), deep dark regions (192-block cells) and ancient
  cities, painted chunk by chunk from the seed. Lava/water springs skip city areas (`WorldGenLiquids`).
- `core/BPSounds`: newer sound events registered after the vanilla ones; `tools/backport_assets_modern.py`
  points them at 1.12 sounds in sounds.json until a pack brings the real ones.
- `core/HiddenProps`: block properties a blockstate file doesn't list; newer fence gates and doors hide
  `powered` like the 1.12 ones (`BlockModelShapes`).

## Adding an update

1. Create `net.minecraft.backport.v1_13.Backport113 implements BackportEra`.
2. Register blocks with `BackportRegistry.block(BackportIds.BLOCKS_1_13, id, "name", block)`,
   then items and entities the same way.
3. Add one line to the `static {}` block in `BackportRegistry`.
4. Add the models, blockstates, textures and `lang/en_us.lang` lines under
   `desktopRuntime/resources/assets/minecraft/`, then rebuild `assets.epk`
   (`python3 tools/build_epk.py`).
