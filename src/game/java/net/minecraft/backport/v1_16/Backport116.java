package net.minecraft.backport.v1_16;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.backport.BackportRegistry;
import net.minecraft.backport.core.BackportEra;
import net.minecraft.backport.core.BackportIds;
import net.minecraft.backport.v1_13.BlockBPButton;
import net.minecraft.backport.v1_13.BlockBPPressurePlate;
import net.minecraft.backport.v1_13.BlockBPStairs;
import net.minecraft.backport.v1_13.BlockBPTrapDoor;
import net.minecraft.backport.v1_13.BlockSimple;
import net.minecraft.backport.v1_14.BlockCampfire;
import net.minecraft.backport.v1_14.BlockChain;
import net.minecraft.backport.v1_14.BlockLantern;
import net.minecraft.block.Block;
import net.minecraft.block.BlockFence;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockPlanks;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemHoe;
import net.minecraft.item.ItemSpade;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * 1.16 Nether Update (blocks, items and nether generation so far; piglins, hoglins
 * and striders come with the mobs).
 *
 * Block ids (BackportIds.BLOCKS_1_16, 1340-1549). Never renumber.
 *  1340 ancient_debris 1341 netherite_block
 *  1342/1343 crimson/warped_stem 1344/1345 stripped_crimson/warped_stem 1346/1347 crimson/warped_hyphae
 *  1348/1349 stripped_crimson/warped_hyphae 1350/1351 planks 1352/1353 stairs 1354/1355 trapdoor
 *  1356/1357 button 1358/1359 pressure_plate 1360/1361 fence 1362/1363 fence_gate
 *  1364/1365 crimson/warped_nylium 1366/1367 fungus 1368/1369 roots 1370 nether_sprouts
 *  1371 warped_wart_block 1372 shroomlight 1373 soul_soil 1374 soul_torch 1375 soul_lantern 1376 soul_campfire
 *  1377 basalt 1378 polished_basalt 1379 blackstone 1380 polished_blackstone 1381 polished_blackstone_bricks
 *  1382 chiseled_polished_blackstone 1383 cracked_polished_blackstone_bricks 1384 gilded_blackstone
 *  1385 blackstone_stairs 1386 polished_blackstone_stairs 1387 polished_blackstone_brick_stairs
 *  1388 crying_obsidian 1389 chain 1390 target 1391 lodestone 1392 quartz_bricks
 * Item ids (BackportIds.ITEMS_1_16, 5450-5699):
 *  5450 netherite_scrap 5451 netherite_ingot 5452-5456 netherite sword/shovel/pickaxe/axe/hoe
 *  5457-5460 netherite helmet/chestplate/leggings/boots
 *  5461 warped fungus on a stick
 * Entity ids (BackportIds.ENTITIES_1_16, 1060-1089): 1060 piglin, 1061 hoglin, 1062 zoglin, 1063 strider
 */
public class Backport116 implements BackportEra {

	static final String[] NETHER_WOODS = { "crimson", "warped" };

	public static Block ANCIENT_DEBRIS, NETHERITE_BLOCK, CRIMSON_STEM, WARPED_STEM, CRIMSON_NYLIUM, WARPED_NYLIUM;
	public static Block CRIMSON_FUNGUS, WARPED_FUNGUS, CRIMSON_ROOTS, WARPED_ROOTS, NETHER_SPROUTS, WARPED_WART_BLOCK, SHROOMLIGHT;
	public static Block SOUL_SOIL, SOUL_TORCH, SOUL_LANTERN, SOUL_CAMPFIRE, BASALT, POLISHED_BASALT, BLACKSTONE, CRYING_OBSIDIAN;
	public static Block CHAIN, TARGET, LODESTONE, QUARTZ_BRICKS;
	public static Block[] NETHER_WOOD_BLOCKS = new Block[22];
	public static Block[] BLACKSTONE_BLOCKS = new Block[9];
	public static Item NETHERITE_SCRAP, NETHERITE_INGOT, WARPED_FUNGUS_ON_A_STICK;
	/** sword, shovel, pickaxe, axe, hoe, helmet, chestplate, leggings, boots */
	public static Item[] NETHERITE_GEAR = new Item[9];

	public String name() {
		return "1.16";
	}

	private static <T extends Block> T reg(int id, String name, T b) {
		b.setUnlocalizedName(name);
		return BackportRegistry.block(BackportIds.BLOCKS_1_16, id, name, b);
	}

	public void registerBlocks() {
		ANCIENT_DEBRIS = reg(1340, "ancient_debris", new BlockSimple(Material.IRON, MapColor.BLACK, 30.0F, 400.0F, SoundType.METAL, CreativeTabs.BUILDING_BLOCKS));
		NETHERITE_BLOCK = reg(1341, "netherite_block", new BlockSimple(Material.IRON, MapColor.BLACK, 50.0F, 400.0F, SoundType.METAL, CreativeTabs.BUILDING_BLOCKS));
		int n = 0;
		for (int w = 0; w < 2; w++) {
			String wood = NETHER_WOODS[w];
			MapColor c = w == 0 ? MapColor.RED : MapColor.CYAN;
			NETHER_WOOD_BLOCKS[n++] = reg(1342 + w, wood + "_stem", new BlockPillar(Material.WOOD, c, 2.0F, 2.0F, SoundType.WOOD));
			NETHER_WOOD_BLOCKS[n++] = reg(1344 + w, "stripped_" + wood + "_stem", new BlockPillar(Material.WOOD, c, 2.0F, 2.0F, SoundType.WOOD));
			NETHER_WOOD_BLOCKS[n++] = reg(1346 + w, wood + "_hyphae", new BlockPillar(Material.WOOD, c, 2.0F, 2.0F, SoundType.WOOD));
			NETHER_WOOD_BLOCKS[n++] = reg(1348 + w, "stripped_" + wood + "_hyphae", new BlockPillar(Material.WOOD, c, 2.0F, 2.0F, SoundType.WOOD));
			Block planks = reg(1350 + w, wood + "_planks", new BlockSimple(Material.WOOD, c, 2.0F, 3.0F, SoundType.WOOD, CreativeTabs.BUILDING_BLOCKS));
			NETHER_WOOD_BLOCKS[n++] = planks;
			NETHER_WOOD_BLOCKS[n++] = reg(1352 + w, wood + "_stairs", new BlockBPStairs(planks.getDefaultState()));
			NETHER_WOOD_BLOCKS[n++] = reg(1354 + w, wood + "_trapdoor", new BlockBPTrapDoor());
			NETHER_WOOD_BLOCKS[n++] = reg(1356 + w, wood + "_button", new BlockBPButton());
			NETHER_WOOD_BLOCKS[n++] = reg(1358 + w, wood + "_pressure_plate", new BlockBPPressurePlate());
			BlockFence fence = new BlockFence(Material.WOOD, c) {
				{
					this.setHardness(2.0F);
					this.setResistance(5.0F);
					this.setSoundType(SoundType.WOOD);
				}
			};
			NETHER_WOOD_BLOCKS[n++] = reg(1360 + w, wood + "_fence", fence);
			BlockFenceGate gate = new BlockFenceGate(BlockPlanks.EnumType.OAK) {
				{
					this.setHardness(2.0F);
					this.setResistance(5.0F);
					this.setSoundType(SoundType.WOOD);
				}
			};
			NETHER_WOOD_BLOCKS[n++] = reg(1362 + w, wood + "_fence_gate", gate);
		}
		CRIMSON_STEM = NETHER_WOOD_BLOCKS[0];
		WARPED_STEM = NETHER_WOOD_BLOCKS[11];
		CRIMSON_NYLIUM = reg(1364, "crimson_nylium", new BlockNylium(false));
		WARPED_NYLIUM = reg(1365, "warped_nylium", new BlockNylium(true));
		CRIMSON_FUNGUS = reg(1366, "crimson_fungus", new BlockNetherPlant(BlockNetherPlant.Kind.FUNGUS, false));
		WARPED_FUNGUS = reg(1367, "warped_fungus", new BlockNetherPlant(BlockNetherPlant.Kind.FUNGUS, true));
		CRIMSON_ROOTS = reg(1368, "crimson_roots", new BlockNetherPlant(BlockNetherPlant.Kind.ROOTS, false));
		WARPED_ROOTS = reg(1369, "warped_roots", new BlockNetherPlant(BlockNetherPlant.Kind.ROOTS, true));
		NETHER_SPROUTS = reg(1370, "nether_sprouts", new BlockNetherPlant(BlockNetherPlant.Kind.SPROUTS, true));
		WARPED_WART_BLOCK = reg(1371, "warped_wart_block", new BlockSimple(Material.GRASS, MapColor.CYAN, 1.0F, 1.0F, SoundType.WOOD, CreativeTabs.BUILDING_BLOCKS));
		SHROOMLIGHT = reg(1372, "shroomlight", new BlockSimple(Material.GRASS, MapColor.RED, 1.0F, 1.0F, SoundType.WOOD, CreativeTabs.BUILDING_BLOCKS).light(15));
		SOUL_SOIL = reg(1373, "soul_soil", new BlockSimple(Material.SAND, MapColor.BROWN, 0.5F, 0.5F, SoundType.SAND, CreativeTabs.BUILDING_BLOCKS));
		SOUL_TORCH = reg(1374, "soul_torch", new BlockSoulTorch());
		SOUL_LANTERN = reg(1375, "soul_lantern", new BlockLantern(10));
		SOUL_CAMPFIRE = reg(1376, "soul_campfire", new BlockCampfire(true));
		BASALT = reg(1377, "basalt", new BlockPillar(Material.ROCK, MapColor.BLACK, 1.25F, 4.2F, SoundType.STONE));
		POLISHED_BASALT = reg(1378, "polished_basalt", new BlockPillar(Material.ROCK, MapColor.BLACK, 1.25F, 4.2F, SoundType.STONE));
		String[] bs = { "blackstone", "polished_blackstone", "polished_blackstone_bricks", "chiseled_polished_blackstone",
				"cracked_polished_blackstone_bricks" };
		for (int i = 0; i < bs.length; i++) {
			BLACKSTONE_BLOCKS[i] = reg(1379 + i, bs[i], new BlockSimple(Material.ROCK, MapColor.BLACK, i == 0 ? 1.5F : 2.0F, 6.0F, SoundType.STONE, CreativeTabs.BUILDING_BLOCKS));
		}
		BLACKSTONE = BLACKSTONE_BLOCKS[0];
		BLACKSTONE_BLOCKS[5] = reg(1384, "gilded_blackstone", new BlockGildedBlackstone());
		BLACKSTONE_BLOCKS[6] = reg(1385, "blackstone_stairs", new BlockBPStairs(BLACKSTONE_BLOCKS[0].getDefaultState()));
		BLACKSTONE_BLOCKS[7] = reg(1386, "polished_blackstone_stairs", new BlockBPStairs(BLACKSTONE_BLOCKS[1].getDefaultState()));
		BLACKSTONE_BLOCKS[8] = reg(1387, "polished_blackstone_brick_stairs", new BlockBPStairs(BLACKSTONE_BLOCKS[2].getDefaultState()));
		CRYING_OBSIDIAN = reg(1388, "crying_obsidian", new BlockSimple(Material.ROCK, MapColor.BLACK, 50.0F, 400.0F, SoundType.STONE, CreativeTabs.BUILDING_BLOCKS).light(10));
		CHAIN = reg(1389, "chain", new BlockChain());
		TARGET = reg(1390, "target", new BlockTarget());
		LODESTONE = reg(1391, "lodestone", new BlockSimple(Material.ANVIL, MapColor.IRON, 3.5F, 3.5F, SoundType.ANVIL, CreativeTabs.DECORATIONS));
		QUARTZ_BRICKS = reg(1392, "quartz_bricks", new BlockSimple(Material.ROCK, MapColor.QUARTZ, 0.8F, 0.8F, SoundType.STONE, CreativeTabs.BUILDING_BLOCKS));
	}

	public void registerItems() {
		for (Block b : new Block[] { ANCIENT_DEBRIS, NETHERITE_BLOCK, CRIMSON_NYLIUM, WARPED_NYLIUM, CRIMSON_FUNGUS, WARPED_FUNGUS, CRIMSON_ROOTS,
				WARPED_ROOTS, NETHER_SPROUTS, WARPED_WART_BLOCK, SHROOMLIGHT, SOUL_SOIL, SOUL_TORCH, SOUL_LANTERN, SOUL_CAMPFIRE, BASALT, POLISHED_BASALT,
				CRYING_OBSIDIAN, CHAIN, TARGET, LODESTONE, QUARTZ_BRICKS }) BackportRegistry.itemBlock(b);
		for (Block b : NETHER_WOOD_BLOCKS) BackportRegistry.itemBlock(b);
		for (Block b : BLACKSTONE_BLOCKS) BackportRegistry.itemBlock(b);
		BackportIds.Range r = BackportIds.ITEMS_1_16;
		NETHERITE_SCRAP = BackportRegistry.item(r, 5450, "netherite_scrap", new Item().setCreativeTab(CreativeTabs.MATERIALS)).setUnlocalizedName("netherite_scrap");
		NETHERITE_INGOT = BackportRegistry.item(r, 5451, "netherite_ingot", new Item().setCreativeTab(CreativeTabs.MATERIALS)).setUnlocalizedName("netherite_ingot");
		Item[] gear = { new ItemSword(Item.ToolMaterial.NETHERITE), new ItemSpade(Item.ToolMaterial.NETHERITE), new NetheriteTools.Pickaxe(),
				new NetheriteTools.Axe(), new ItemHoe(Item.ToolMaterial.NETHERITE),
				new ItemArmor(ItemArmor.ArmorMaterial.NETHERITE, 3, EntityEquipmentSlot.HEAD), new ItemArmor(ItemArmor.ArmorMaterial.NETHERITE, 3, EntityEquipmentSlot.CHEST),
				new ItemArmor(ItemArmor.ArmorMaterial.NETHERITE, 3, EntityEquipmentSlot.LEGS), new ItemArmor(ItemArmor.ArmorMaterial.NETHERITE, 3, EntityEquipmentSlot.FEET) };
		String[] names = { "netherite_sword", "netherite_shovel", "netherite_pickaxe", "netherite_axe", "netherite_hoe", "netherite_helmet",
				"netherite_chestplate", "netherite_leggings", "netherite_boots" };
		for (int i = 0; i < gear.length; i++) NETHERITE_GEAR[i] = BackportRegistry.item(r, 5452 + i, names[i], gear[i]).setUnlocalizedName(names[i]);
		WARPED_FUNGUS_ON_A_STICK = BackportRegistry.item(r, 5461, "warped_fungus_on_a_stick", new ItemFungusStick()).setUnlocalizedName("warped_fungus_on_a_stick");
	}

	public void registerEntities() {
		BackportRegistry.mob(BackportIds.ENTITIES_1_16, 1060, "piglin", net.minecraft.backport.v1_16.mob.EntityPiglin.class,
				net.minecraft.backport.v1_16.mob.EntityPiglin::new, 10051392, 16380836);
		BackportRegistry.mob(BackportIds.ENTITIES_1_16, 1061, "hoglin", net.minecraft.backport.v1_16.mob.EntityHoglin.class,
				net.minecraft.backport.v1_16.mob.EntityHoglin::new, 13004373, 6251620);
		BackportRegistry.mob(BackportIds.ENTITIES_1_16, 1062, "zoglin", net.minecraft.backport.v1_16.mob.EntityZoglin.class,
				net.minecraft.backport.v1_16.mob.EntityZoglin::new, 13004373, 15132390);
		BackportRegistry.mob(BackportIds.ENTITIES_1_16, 1063, "strider", net.minecraft.backport.v1_16.mob.EntityStrider.class,
				net.minecraft.backport.v1_16.mob.EntityStrider::new, 10236982, 5065037);
	}

	/**
	 * Striders spawn on the lava sea (1.12 has no fluid spawn placement for lava), and endermen in
	 * warped forests, where in 1.16 they are almost the only mob.
	 */
	public void serverTick(net.minecraft.world.WorldServer world) {
		if (world.provider.getDimensionType() != net.minecraft.world.DimensionType.NETHER || world.playerEntities.isEmpty()) return;
		if (world.getTotalWorldTime() % 40L == 20L && world.getGameRules().getBoolean("doMobSpawning")) warpedEndermen(world);
		if (world.getTotalWorldTime() % 100L != 0L || !world.getGameRules().getBoolean("doMobSpawning")) return;
		net.minecraft.entity.player.EntityPlayer p = world.playerEntities.get(world.rand.nextInt(world.playerEntities.size()));
		if (p.isSpectator()) return;
		if (world.getEntitiesWithinAABB(net.minecraft.backport.v1_16.mob.EntityStrider.class, p.getEntityBoundingBox().expandXyz(64.0D)).size() >= 6) return;
		for (int i = 0; i < 8; i++) {
			double a = world.rand.nextDouble() * Math.PI * 2.0D;
			int d = 24 + world.rand.nextInt(25);
			int x = (int) (p.posX + Math.cos(a) * d), z = (int) (p.posZ + Math.sin(a) * d);
			BlockPos lava = new BlockPos(x, 31, z); // top of the nether lava sea
			if (!world.isBlockLoaded(lava) || world.getBlockState(lava).getMaterial() != net.minecraft.block.material.Material.LAVA) continue;
			if (!world.isAirBlock(lava.up()) || !world.isAirBlock(lava.up(2))) continue;
			int n = 1 + world.rand.nextInt(2);
			for (int k = 0; k < n; k++) {
				net.minecraft.backport.v1_16.mob.EntityStrider s = new net.minecraft.backport.v1_16.mob.EntityStrider(world);
				s.setLocationAndAngles(x + 0.5D + k, lava.getY() + 0.9D, z + 0.5D, world.rand.nextFloat() * 360.0F, 0.0F);
				s.onInitialSpawn(world.getDifficultyForLocation(lava), null);
				if (k == 1 || world.rand.nextInt(20) == 0) s.setGrowingAge(-24000);
				world.spawnEntityInWorld(s);
			}
			return;
		}
	}

	/** Endermen on warped nylium near a player in a warped forest, up to 10 around them. */
	private static void warpedEndermen(net.minecraft.world.WorldServer world) {
		if (world.getDifficulty() == net.minecraft.world.EnumDifficulty.PEACEFUL) return;
		net.minecraft.entity.player.EntityPlayer p = world.playerEntities.get(world.rand.nextInt(world.playerEntities.size()));
		if (p.isSpectator()) return;
		if (world.getEntitiesWithinAABB(net.minecraft.entity.monster.EntityEnderman.class, p.getEntityBoundingBox().expandXyz(48.0D)).size() >= 10) return;
		for (int i = 0; i < 6; i++) {
			double a = world.rand.nextDouble() * Math.PI * 2.0D;
			int d = 12 + world.rand.nextInt(29);
			int x = (int) Math.floor(p.posX + Math.cos(a) * d), z = (int) Math.floor(p.posZ + Math.sin(a) * d);
			if (NetherPatches.zoneAt(world, x, z) != NetherPatches.Zone.WARPED) continue;
			int y0 = Math.min(118, (int) p.posY + 16), y1 = Math.max(32, (int) p.posY - 16);
			for (int y = y0; y >= y1; y--) {
				BlockPos ground = new BlockPos(x, y, z);
				if (!world.isBlockLoaded(ground) || world.getBlockState(ground).getBlock() != WARPED_NYLIUM) continue;
				if (!world.isAirBlock(ground.up()) || !world.isAirBlock(ground.up(2)) || !world.isAirBlock(ground.up(3))) continue;
				int n = 1 + world.rand.nextInt(2);
				for (int k = 0; k < n; k++) {
					net.minecraft.entity.monster.EntityEnderman e = new net.minecraft.entity.monster.EntityEnderman(world);
					e.setLocationAndAngles(x + 0.5D, y + 1.0D, z + 0.5D, world.rand.nextFloat() * 360.0F, 0.0F);
					if (!world.getCollisionBoxes(e, e.getEntityBoundingBox()).isEmpty()) break;
					e.onInitialSpawn(world.getDifficultyForLocation(ground), null);
					world.spawnEntityInWorld(e);
				}
				return;
			}
		}
	}

	public void registerRenders(net.minecraft.client.renderer.entity.RenderManager rm) {
		net.minecraft.backport.v1_16.mob.Renders116.register(rm);
		rm.bpRegisterRender(net.minecraft.backport.v1_16.mob.EntityPiglin.class, new net.minecraft.backport.v1_16.mob.RenderPiglin<net.minecraft.backport.v1_16.mob.EntityPiglin>(rm,
				new ResourceLocation("textures/entity/piglin/piglin.png")));
		// zombie pigmen became zombified piglins in 1.16: same mob, new look
		rm.bpRegisterRender(net.minecraft.entity.monster.EntityPigZombie.class, new net.minecraft.backport.v1_16.mob.RenderPiglin<net.minecraft.entity.monster.EntityPigZombie>(rm,
				new ResourceLocation("textures/entity/piglin/zombified_piglin.png")));
	}

	public void postInit() {
		for (int w = 0; w < 2; w++) { // stems and hyphae strip like logs (NETHER_WOOD_BLOCKS: stem, stripped stem, hyphae, stripped hyphae, ...)
			net.minecraft.backport.v1_13.Stripping.EXTRA.put(NETHER_WOOD_BLOCKS[w * 11], NETHER_WOOD_BLOCKS[w * 11 + 1]);
			net.minecraft.backport.v1_13.Stripping.EXTRA.put(NETHER_WOOD_BLOCKS[w * 11 + 2], NETHER_WOOD_BLOCKS[w * 11 + 3]);
		}
		FurnaceRecipes.instance().addSmeltingRecipe(new ItemStack(ANCIENT_DEBRIS), new ItemStack(NETHERITE_SCRAP), 2.0F);
		FurnaceRecipes.instance().addSmeltingRecipe(new ItemStack(BASALT), new ItemStack(POLISHED_BASALT), 0.1F);
		BackportRegistry.addSpawn(net.minecraft.backport.v1_16.mob.EntityPiglin.class, net.minecraft.entity.EnumCreatureType.MONSTER, 25, 2, 4,
				b -> b instanceof net.minecraft.world.biome.BiomeHell);
		// hoglins only pass getCanSpawnHere on crimson nylium, i.e. in crimson forests
		BackportRegistry.addSpawn(net.minecraft.backport.v1_16.mob.EntityHoglin.class, net.minecraft.entity.EnumCreatureType.MONSTER, 40, 3, 4,
				b -> b instanceof net.minecraft.world.biome.BiomeHell);
	}

	public static void registerRecipes() {
		CraftingManager.func_193372_a(new ResourceLocation("netherite_upgrade"), new NetheriteUpgradeRecipe());
	}

	public int burnTime(ItemStack stack) {
		return -1;
	}

	public void decorateNether(World world, EaglercraftRandom rand, BlockPos corner) {
		NetherPatches.decorate(world, rand, corner);
		Bastions.decorate(world, corner);
	}

	public static boolean needsDiamondPickaxe(Block block) {
		return block != null && (block == ANCIENT_DEBRIS || block == NETHERITE_BLOCK || block == CRYING_OBSIDIAN);
	}

	public static boolean isFireproof(ItemStack stack) {
		if (stack == null || stack.func_190926_b() || NETHERITE_INGOT == null) return false;
		Item i = stack.getItem();
		if (i == NETHERITE_SCRAP || i == NETHERITE_INGOT || i == Item.getItemFromBlock(ANCIENT_DEBRIS) || i == Item.getItemFromBlock(NETHERITE_BLOCK)) return true;
		for (Item g : NETHERITE_GEAR) if (i == g) return true;
		return false;
	}
}
