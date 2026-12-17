package net.minecraft.backport.v1_13;

import net.minecraft.backport.BackportRegistry;
import net.minecraft.backport.core.BackportEra;
import net.minecraft.backport.core.BackportIds;
import net.minecraft.block.Block;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.util.ResourceLocation;

/**
 * 1.13 Update Aquatic.
 *
 * Block ids (BackportIds.BLOCKS_1_13, 1000-1149). Never renumber these: worlds store them.
 *  1000-1005 stripped_{oak,spruce,birch,jungle,acacia,dark_oak}_log
 *  1006-1011 {wood}_wood            1012-1017 stripped_{wood}_wood
 *  1018-1022 {spruce,birch,jungle,acacia,dark_oak}_trapdoor
 *  1023-1027 {...}_button           1028-1032 {...}_pressure_plate
 *  1033 blue_ice  1034 dried_kelp_block
 *  1035 prismarine_stairs  1036 prismarine_brick_stairs  1037 dark_prismarine_stairs
 *  1038 kelp  1039 kelp_plant  1040 seagrass  1041 tall_seagrass  1042 sea_pickle
 * Item ids (BackportIds.ITEMS_1_13, 5000-5199):
 *  5000 dried_kelp  5001 phantom_membrane
 * Entity ids (BackportIds.ENTITIES_1_13, 1000-1019):
 *  1000 drowned  1001 phantom  1002 dolphin  1003 cod  1004 salmon
 */
public class Backport113 implements BackportEra {

	public static final String[] WOODS = { "oak", "spruce", "birch", "jungle", "acacia", "dark_oak" };
	private static final String[] OTHER_WOODS = { "spruce", "birch", "jungle", "acacia", "dark_oak" };

	public static Block[] STRIPPED_LOGS, WOOD, STRIPPED_WOOD;
	public static Block[] TRAPDOORS, BUTTONS, PRESSURE_PLATES;
	public static Block BLUE_ICE, DRIED_KELP_BLOCK;
	public static Block PRISMARINE_STAIRS, PRISMARINE_BRICK_STAIRS, DARK_PRISMARINE_STAIRS;
	public static BlockKelp KELP;
	public static BlockKelpPlant KELP_PLANT;
	public static BlockSeagrass SEAGRASS;
	public static BlockTallSeagrass TALL_SEAGRASS;
	public static BlockSeaPickle SEA_PICKLE;
	public static Item DRIED_KELP, PHANTOM_MEMBRANE, SCUTE, TURTLE_HELMET, COD_BUCKET, SALMON_BUCKET, PUFFERFISH_BUCKET, TROPICAL_FISH_BUCKET;

	public String name() {
		return "1.13";
	}

	public void registerBlocks() {
		BackportIds.Range r = BackportIds.BLOCKS_1_13;
		STRIPPED_LOGS = new Block[6];
		WOOD = new Block[6];
		STRIPPED_WOOD = new Block[6];
		for (int i = 0; i < 6; i++) {
			MapColor c = BlockPlanks.EnumType.byMetadata(i).getMapColor();
			STRIPPED_LOGS[i] = BackportRegistry.block(r, 1000 + i, "stripped_" + WOODS[i] + "_log", new BlockBPWood(c, i)).setUnlocalizedName("stripped_" + WOODS[i] + "_log");
			WOOD[i] = BackportRegistry.block(r, 1006 + i, WOODS[i] + "_wood", new BlockBPWood(c, i)).setUnlocalizedName(WOODS[i] + "_wood");
			STRIPPED_WOOD[i] = BackportRegistry.block(r, 1012 + i, "stripped_" + WOODS[i] + "_wood", new BlockBPWood(c, i)).setUnlocalizedName("stripped_" + WOODS[i] + "_wood");
		}
		TRAPDOORS = new Block[5];
		BUTTONS = new Block[5];
		PRESSURE_PLATES = new Block[5];
		for (int i = 0; i < 5; i++) {
			String w = OTHER_WOODS[i];
			TRAPDOORS[i] = BackportRegistry.block(r, 1018 + i, w + "_trapdoor", new BlockBPTrapDoor()).setUnlocalizedName(w + "_trapdoor");
			BUTTONS[i] = BackportRegistry.block(r, 1023 + i, w + "_button", new BlockBPButton()).setUnlocalizedName(w + "_button");
			PRESSURE_PLATES[i] = BackportRegistry.block(r, 1028 + i, w + "_pressure_plate", new BlockBPPressurePlate()).setUnlocalizedName(w + "_pressure_plate");
		}
		BLUE_ICE = BackportRegistry.block(r, 1033, "blue_ice", new BlockBlueIce()).setUnlocalizedName("blue_ice");
		DRIED_KELP_BLOCK = BackportRegistry.block(r, 1034, "dried_kelp_block",
				new BlockSimple(Material.GRASS, MapColor.GREEN, 0.5F, 2.5F, SoundType.PLANT, CreativeTabs.BUILDING_BLOCKS)).setUnlocalizedName("dried_kelp_block");
		Block prismarine = Block.REGISTRY.getObject(new ResourceLocation("prismarine"));
		PRISMARINE_STAIRS = BackportRegistry.block(r, 1035, "prismarine_stairs", new BlockBPStairs(prismarine.getStateFromMeta(0))).setUnlocalizedName("prismarine_stairs");
		PRISMARINE_BRICK_STAIRS = BackportRegistry.block(r, 1036, "prismarine_brick_stairs", new BlockBPStairs(prismarine.getStateFromMeta(1))).setUnlocalizedName("prismarine_brick_stairs");
		DARK_PRISMARINE_STAIRS = BackportRegistry.block(r, 1037, "dark_prismarine_stairs", new BlockBPStairs(prismarine.getStateFromMeta(2))).setUnlocalizedName("dark_prismarine_stairs");
		KELP = BackportRegistry.block(r, 1038, "kelp", new BlockKelp());
		KELP.setUnlocalizedName("kelp");
		KELP_PLANT = BackportRegistry.block(r, 1039, "kelp_plant", new BlockKelpPlant());
		KELP_PLANT.setUnlocalizedName("kelp_plant");
		SEAGRASS = BackportRegistry.block(r, 1040, "seagrass", new BlockSeagrass());
		SEAGRASS.setUnlocalizedName("seagrass");
		TALL_SEAGRASS = BackportRegistry.block(r, 1041, "tall_seagrass", new BlockTallSeagrass());
		TALL_SEAGRASS.setUnlocalizedName("tall_seagrass");
		SEA_PICKLE = BackportRegistry.block(r, 1042, "sea_pickle", new BlockSeaPickle());
		SEA_PICKLE.setUnlocalizedName("sea_pickle");
	}

	public void registerItems() {
		for (int i = 0; i < 6; i++) {
			BackportRegistry.itemBlock(STRIPPED_LOGS[i]);
			BackportRegistry.itemBlock(WOOD[i]);
			BackportRegistry.itemBlock(STRIPPED_WOOD[i]);
		}
		for (int i = 0; i < 5; i++) {
			BackportRegistry.itemBlock(TRAPDOORS[i]);
			BackportRegistry.itemBlock(BUTTONS[i]);
			BackportRegistry.itemBlock(PRESSURE_PLATES[i]);
		}
		BackportRegistry.itemBlock(BLUE_ICE);
		BackportRegistry.itemBlock(DRIED_KELP_BLOCK);
		BackportRegistry.itemBlock(PRISMARINE_STAIRS);
		BackportRegistry.itemBlock(PRISMARINE_BRICK_STAIRS);
		BackportRegistry.itemBlock(DARK_PRISMARINE_STAIRS);
		BackportRegistry.itemBlock(KELP); // the kelp item places a kelp top
		BackportRegistry.itemBlock(SEAGRASS);
		BackportRegistry.itemBlock(SEA_PICKLE);
		DRIED_KELP = BackportRegistry.item(BackportIds.ITEMS_1_13, 5000, "dried_kelp", new ItemDriedKelp()).setUnlocalizedName("dried_kelp");
		PHANTOM_MEMBRANE = BackportRegistry.item(BackportIds.ITEMS_1_13, 5001, "phantom_membrane",
				new Item().setCreativeTab(CreativeTabs.BREWING)).setUnlocalizedName("phantom_membrane");
		SCUTE = BackportRegistry.item(BackportIds.ITEMS_1_13, 5002, "scute", new Item().setCreativeTab(CreativeTabs.MATERIALS)).setUnlocalizedName("scute");
		TURTLE_HELMET = BackportRegistry.item(BackportIds.ITEMS_1_13, 5003, "turtle_helmet", new ItemTurtleHelmet()).setUnlocalizedName("turtle_helmet");
		String[] fish = { "cod", "salmon", "pufferfish", "tropical_fish" };
		Item[] buckets = new Item[4];
		for (int i = 0; i < 4; i++)
			buckets[i] = BackportRegistry.item(BackportIds.ITEMS_1_13, 5004 + i, fish[i] + "_bucket", new net.minecraft.backport.core.ItemMobBucket(fish[i])).setUnlocalizedName(fish[i] + "_bucket");
		COD_BUCKET = buckets[0];
		SALMON_BUCKET = buckets[1];
		PUFFERFISH_BUCKET = buckets[2];
		TROPICAL_FISH_BUCKET = buckets[3];
	}

	public void registerEntities() {
		BackportIds.Range r = BackportIds.ENTITIES_1_13;
		BackportRegistry.mob(r, 1000, "drowned", net.minecraft.backport.v1_13.mob.EntityDrowned.class, net.minecraft.backport.v1_13.mob.EntityDrowned::new, 9433559, 7969893);
		BackportRegistry.mob(r, 1001, "phantom", net.minecraft.backport.v1_13.mob.EntityPhantom.class, net.minecraft.backport.v1_13.mob.EntityPhantom::new, 4411786, 8978176);
		BackportRegistry.mob(r, 1002, "dolphin", net.minecraft.backport.v1_13.mob.EntityDolphin.class, net.minecraft.backport.v1_13.mob.EntityDolphin::new, 2243405, 16382457);
		BackportRegistry.mob(r, 1003, "cod", net.minecraft.backport.v1_13.mob.EntityBPFish.Cod.class, net.minecraft.backport.v1_13.mob.EntityBPFish.Cod::new, 12691306, 15058059);
		BackportRegistry.mob(r, 1005, "turtle", net.minecraft.backport.v1_13.mob.EntityTurtle.class, net.minecraft.backport.v1_13.mob.EntityTurtle::new, 15198183, 44975);
		BackportRegistry.mob(r, 1006, "pufferfish", net.minecraft.backport.v1_13.mob.EntityPufferfish.class, net.minecraft.backport.v1_13.mob.EntityPufferfish::new, 16167425, 3654642);
		BackportRegistry.mob(r, 1007, "tropical_fish", net.minecraft.backport.v1_13.mob.EntityTropicalFish.class, net.minecraft.backport.v1_13.mob.EntityTropicalFish::new, 15690005, 16775663);
		BackportRegistry.mob(r, 1004, "salmon", net.minecraft.backport.v1_13.mob.EntityBPFish.Salmon.class, net.minecraft.backport.v1_13.mob.EntityBPFish.Salmon::new, 10489616, 951412);
	}

	public void registerRenders(net.minecraft.client.renderer.entity.RenderManager rm) {
		net.minecraft.backport.v1_13.mob.Renders113.register(rm);
	}

	/** 1.13 phantoms: at night, players who haven't slept for 3+ days get visits from above. */
	public void serverTick(net.minecraft.world.WorldServer world) {
		if (world.provider.getDimensionType() != net.minecraft.world.DimensionType.OVERWORLD || !world.getGameRules().getBoolean("doMobSpawning")) return;
		if (world.getDifficulty() == net.minecraft.world.EnumDifficulty.PEACEFUL || world.getTotalWorldTime() % 1200L != 0L) return;
		if (world.getSkylightSubtracted() < 5 && !world.isThundering()) return; // only at night
		for (net.minecraft.entity.player.EntityPlayer p : world.playerEntities) {
			if (p.isSpectator() || p.capabilities.isCreativeMode || p.bpTicksSinceRest < 72000) continue;
			net.minecraft.util.math.BlockPos pos = new net.minecraft.util.math.BlockPos(p);
			if (pos.getY() < world.getSeaLevel() || !world.canSeeSky(pos)) continue;
			if (world.rand.nextInt(Math.max(1, p.bpTicksSinceRest)) < 72000) continue;
			int n = 1 + world.rand.nextInt(world.getDifficulty().getDifficultyId() + 1);
			for (int i = 0; i < n; i++) {
				net.minecraft.backport.v1_13.mob.EntityPhantom ph = new net.minecraft.backport.v1_13.mob.EntityPhantom(world);
				ph.setLocationAndAngles(p.posX - 10 + world.rand.nextInt(21), p.posY + 20 + world.rand.nextInt(15), p.posZ - 10 + world.rand.nextInt(21), 0.0F, 0.0F);
				if (world.isAirBlock(new net.minecraft.util.math.BlockPos(ph))) world.spawnEntityInWorld(ph);
			}
		}
	}

	public void decorate(net.minecraft.world.World world, net.lax1dude.eaglercraft.EaglercraftRandom rand, net.minecraft.world.biome.Biome biome,
			net.minecraft.util.math.BlockPos chunkCorner) {
		if (biome instanceof net.minecraft.world.biome.BiomeRiver) OceanPlants.decorateRiver(world, rand, chunkCorner);
	}

	public void retrogen(net.minecraft.world.World world, net.minecraft.world.chunk.Chunk chunk, int fromVersion) {
		if (fromVersion < 1) OceanPlants.retrogen(world, chunk);
		if (fromVersion < 2) { // 1.13 water is clearer: recompute sky light under water with the new opacity
			chunk.generateSkylightMap();
			chunk.setLightPopulated(false);
		}
	}

	public void postInit() {
		for (int i = 0; i < 6; i++) {
			Blocks.FIRE.setFireInfo(STRIPPED_LOGS[i], 5, 5);
			Blocks.FIRE.setFireInfo(WOOD[i], 5, 5);
			Blocks.FIRE.setFireInfo(STRIPPED_WOOD[i], 5, 5);
		}
		Blocks.FIRE.setFireInfo(DRIED_KELP_BLOCK, 30, 60);
		FurnaceRecipes.instance().addSmeltingRecipe(new ItemStack(KELP), new ItemStack(DRIED_KELP), 0.1F);
		net.minecraft.entity.EntitySpawnPlacementRegistry.bpSetPlacement(net.minecraft.backport.v1_13.mob.EntityDrowned.class, net.minecraft.entity.EntityLiving.SpawnPlacementType.IN_WATER);
		net.minecraft.entity.EntitySpawnPlacementRegistry.bpSetPlacement(net.minecraft.backport.v1_13.mob.EntityDolphin.class, net.minecraft.entity.EntityLiving.SpawnPlacementType.IN_WATER);
		net.minecraft.entity.EntitySpawnPlacementRegistry.bpSetPlacement(net.minecraft.backport.v1_13.mob.EntityBPFish.Cod.class, net.minecraft.entity.EntityLiving.SpawnPlacementType.IN_WATER);
		net.minecraft.entity.EntitySpawnPlacementRegistry.bpSetPlacement(net.minecraft.backport.v1_13.mob.EntityBPFish.Salmon.class, net.minecraft.entity.EntityLiving.SpawnPlacementType.IN_WATER);
		BackportRegistry.addSpawn(net.minecraft.backport.v1_13.mob.EntityDrowned.class, net.minecraft.entity.EnumCreatureType.MONSTER, 5, 1, 1,
				b -> b instanceof net.minecraft.world.biome.BiomeOcean);
		BackportRegistry.addSpawn(net.minecraft.backport.v1_13.mob.EntityDrowned.class, net.minecraft.entity.EnumCreatureType.MONSTER, 100, 1, 1,
				b -> b instanceof net.minecraft.world.biome.BiomeRiver);
		BackportRegistry.addSpawn(net.minecraft.backport.v1_13.mob.EntityBPFish.Cod.class, net.minecraft.entity.EnumCreatureType.WATER_CREATURE, 10, 3, 6,
				b -> b instanceof net.minecraft.world.biome.BiomeOcean && b.getTemperature() < 0.8F);
		BackportRegistry.addSpawn(net.minecraft.backport.v1_13.mob.EntityBPFish.Salmon.class, net.minecraft.entity.EnumCreatureType.WATER_CREATURE, 15, 1, 5,
				b -> (b instanceof net.minecraft.world.biome.BiomeOcean && b.getTemperature() < 0.3F) || b instanceof net.minecraft.world.biome.BiomeRiver);
		BackportRegistry.addSpawn(net.minecraft.backport.v1_13.mob.EntityDolphin.class, net.minecraft.entity.EnumCreatureType.WATER_CREATURE, 2, 1, 2,
				b -> b instanceof net.minecraft.world.biome.BiomeOcean && b.getTemperature() >= 0.3F);
		net.minecraft.entity.EntitySpawnPlacementRegistry.bpSetPlacement(net.minecraft.backport.v1_13.mob.EntityPufferfish.class, net.minecraft.entity.EntityLiving.SpawnPlacementType.IN_WATER);
		net.minecraft.entity.EntitySpawnPlacementRegistry.bpSetPlacement(net.minecraft.backport.v1_13.mob.EntityTropicalFish.class, net.minecraft.entity.EntityLiving.SpawnPlacementType.IN_WATER);
		BackportRegistry.addSpawn(net.minecraft.backport.v1_13.mob.EntityPufferfish.class, net.minecraft.entity.EnumCreatureType.WATER_CREATURE, 5, 1, 3,
				b -> b instanceof net.minecraft.world.biome.BiomeOcean && b.getTemperature() >= 0.5F);
		BackportRegistry.addSpawn(net.minecraft.backport.v1_13.mob.EntityTropicalFish.class, net.minecraft.entity.EnumCreatureType.WATER_CREATURE, 25, 4, 8,
				b -> b instanceof net.minecraft.world.biome.BiomeOcean && b.getTemperature() >= 0.5F);
		BackportRegistry.addSpawn(net.minecraft.backport.v1_13.mob.EntityTurtle.class, net.minecraft.entity.EnumCreatureType.CREATURE, 5, 2, 5,
				b -> b instanceof net.minecraft.world.biome.BiomeBeach && b.getTemperature() >= 0.5F);
	}

	/** Fuel time in ticks for 1.13 items, or -1 to use vanilla's rule. */
	public int burnTime(ItemStack stack) {
		if (stack.getItem() == Item.getItemFromBlock(DRIED_KELP_BLOCK)) return 4000;
		for (int i = 0; i < 5; i++) {
			if (stack.getItem() == Item.getItemFromBlock(BUTTONS[i])) return 100;
		}
		return -1;
	}
}
