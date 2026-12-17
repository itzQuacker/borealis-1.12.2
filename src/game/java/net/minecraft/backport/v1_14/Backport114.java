package net.minecraft.backport.v1_14;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.backport.BackportRegistry;
import net.minecraft.backport.core.BackportEra;
import net.minecraft.backport.core.BackportIds;
import net.minecraft.backport.v1_13.BlockBPStairs;
import net.minecraft.backport.v1_13.BlockSimple;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;

/**
 * 1.14 Village & Pillage (blocks so far).
 *
 * Block ids (BackportIds.BLOCKS_1_14, 1150-1299). Never renumber.
 *  1150 lantern  1151 campfire  1152 sweet_berry_bush  1153 cornflower  1154 lily_of_the_valley  1155 wither_rose
 *  1156 smooth_stone  1157 barrel  1158 smoker  1159 blast_furnace
 *  1160 smithing_table  1161 fletching_table  1162 cartography_table
 *  1170-1182 stairs: stone (plain_stone_stairs: 1.12 already uses stone_stairs for cobblestone), granite, polished_granite, diorite, polished_diorite, andesite, polished_andesite,
 *            mossy_cobblestone, mossy_stone_brick, end_stone_brick, red_nether_brick, smooth_sandstone, smooth_red_sandstone
 * Item ids (BackportIds.ITEMS_1_14, 5200-5399): 5200 sweet_berries
 */
public class Backport114 implements BackportEra {

	/** name, block registry name, metadata of the block the stairs copy. */
	static final Object[][] STAIRS = { { "plain_stone_stairs", "stone", 0 }, { "granite_stairs", "stone", 1 }, { "polished_granite_stairs", "stone", 2 },
			{ "diorite_stairs", "stone", 3 }, { "polished_diorite_stairs", "stone", 4 }, { "andesite_stairs", "stone", 5 },
			{ "polished_andesite_stairs", "stone", 6 }, { "mossy_cobblestone_stairs", "mossy_cobblestone", 0 },
			{ "mossy_stone_brick_stairs", "stonebrick", 1 }, { "end_stone_brick_stairs", "end_bricks", 0 },
			{ "red_nether_brick_stairs", "red_nether_brick", 0 }, { "smooth_sandstone_stairs", "sandstone", 2 },
			{ "smooth_red_sandstone_stairs", "red_sandstone", 2 } };

	public static Block LANTERN, CAMPFIRE, CORNFLOWER, LILY_OF_THE_VALLEY, WITHER_ROSE, SMOOTH_STONE, BARREL, SMOKER, BLAST_FURNACE;
	public static Block SMITHING_TABLE, FLETCHING_TABLE, CARTOGRAPHY_TABLE;
	public static BlockBamboo BAMBOO;
	public static BlockBambooSapling BAMBOO_SAPLING;
	public static BlockSweetBerryBush SWEET_BERRY_BUSH;
	public static Block[] STAIR_BLOCKS;
	public static Item SWEET_BERRIES, CROSSBOW;

	public String name() {
		return "1.14";
	}

	private static Block named(Block b, String name) {
		b.setUnlocalizedName(name);
		return b;
	}

	public void registerBlocks() {
		BackportIds.Range r = BackportIds.BLOCKS_1_14;
		LANTERN = BackportRegistry.block(r, 1150, "lantern", named(new BlockLantern(15), "lantern"));
		CAMPFIRE = BackportRegistry.block(r, 1151, "campfire", named(new BlockCampfire(false), "campfire"));
		SWEET_BERRY_BUSH = BackportRegistry.block(r, 1152, "sweet_berry_bush", new BlockSweetBerryBush());
		SWEET_BERRY_BUSH.setUnlocalizedName("sweet_berry_bush");
		CORNFLOWER = BackportRegistry.block(r, 1153, "cornflower", named(new BlockBPFlower(false), "cornflower"));
		LILY_OF_THE_VALLEY = BackportRegistry.block(r, 1154, "lily_of_the_valley", named(new BlockBPFlower(false), "lily_of_the_valley"));
		WITHER_ROSE = BackportRegistry.block(r, 1155, "wither_rose", named(new BlockBPFlower(true), "wither_rose"));
		SMOOTH_STONE = BackportRegistry.block(r, 1156, "smooth_stone",
				named(new BlockSimple(Material.ROCK, MapColor.STONE, 2.0F, 10.0F, SoundType.STONE, CreativeTabs.BUILDING_BLOCKS), "smooth_stone"));
		BARREL = BackportRegistry.block(r, 1157, "barrel", named(new BlockBarrel(), "barrel"));
		SMOKER = BackportRegistry.block(r, 1158, "smoker", named(new BlockBPFurnace(false), "smoker"));
		BLAST_FURNACE = BackportRegistry.block(r, 1159, "blast_furnace", named(new BlockBPFurnace(true), "blast_furnace"));
		SMITHING_TABLE = BackportRegistry.block(r, 1160, "smithing_table",
				named(new net.minecraft.backport.v1_20.Smithing.TableBlock(), "smithing_table"));
		FLETCHING_TABLE = BackportRegistry.block(r, 1161, "fletching_table",
				named(new BlockSimple(Material.WOOD, MapColor.WOOD, 2.5F, 2.5F, SoundType.WOOD, CreativeTabs.DECORATIONS), "fletching_table"));
		CARTOGRAPHY_TABLE = BackportRegistry.block(r, 1162, "cartography_table",
				named(new BlockSimple(Material.WOOD, MapColor.WOOD, 2.5F, 2.5F, SoundType.WOOD, CreativeTabs.DECORATIONS), "cartography_table"));
		BAMBOO = BackportRegistry.block(r, 1163, "bamboo", new BlockBamboo());
		BAMBOO.setUnlocalizedName("bamboo");
		BAMBOO_SAPLING = BackportRegistry.block(r, 1164, "bamboo_sapling", new BlockBambooSapling());
		BAMBOO_SAPLING.setUnlocalizedName("bamboo_sapling");
		STAIR_BLOCKS = new Block[STAIRS.length];
		for (int i = 0; i < STAIRS.length; i++) {
			IBlockState base = Block.REGISTRY.getObject(new ResourceLocation((String) STAIRS[i][1])).getStateFromMeta(((Integer) STAIRS[i][2]).intValue());
			STAIR_BLOCKS[i] = BackportRegistry.block(r, 1170 + i, (String) STAIRS[i][0], named(new BlockBPStairs(base), (String) STAIRS[i][0]));
		}
	}

	public void registerItems() {
		for (Block b : new Block[] { LANTERN, CAMPFIRE, CORNFLOWER, LILY_OF_THE_VALLEY, WITHER_ROSE, SMOOTH_STONE, BARREL, SMOKER, BLAST_FURNACE,
				SMITHING_TABLE, FLETCHING_TABLE, CARTOGRAPHY_TABLE, BAMBOO }) BackportRegistry.itemBlock(b);
		for (Block b : STAIR_BLOCKS) BackportRegistry.itemBlock(b);
		SWEET_BERRIES = BackportRegistry.item(BackportIds.ITEMS_1_14, 5200, "sweet_berries", new ItemSweetBerries()).setUnlocalizedName("sweet_berries");
		CROSSBOW = BackportRegistry.item(BackportIds.ITEMS_1_14, 5201, "crossbow", new ItemCrossbow()).setUnlocalizedName("crossbow");
	}

	public void registerEntities() {
		BackportIds.Range r = BackportIds.ENTITIES_1_14;
		BackportRegistry.mob(r, 1020, "fox", net.minecraft.backport.v1_14.mob.EntityFox.class, net.minecraft.backport.v1_14.mob.EntityFox::new, 14005919, 13396256);
		BackportRegistry.mob(r, 1021, "panda", net.minecraft.backport.v1_14.mob.EntityPanda.class, net.minecraft.backport.v1_14.mob.EntityPanda::new, 15198183, 1776418);
		BackportRegistry.mob(r, 1022, "cat", net.minecraft.backport.v1_14.mob.EntityCat.class, net.minecraft.backport.v1_14.mob.EntityCat::new, 15714446, 9794134);
		BackportRegistry.mob(r, 1023, "pillager", net.minecraft.backport.v1_14.mob.EntityPillager.class, net.minecraft.backport.v1_14.mob.EntityPillager::new, 5451574, 9804699);
		BackportRegistry.mob(r, 1024, "ravager", net.minecraft.backport.v1_14.mob.EntityRavager.class, net.minecraft.backport.v1_14.mob.EntityRavager::new, 7697520, 5984329);
		BackportRegistry.mob(r, 1025, "wandering_trader", net.minecraft.backport.v1_14.mob.EntityWanderingTrader.class, net.minecraft.backport.v1_14.mob.EntityWanderingTrader::new, 4547222, 15377456);
	}

	public void registerRenders(net.minecraft.client.renderer.entity.RenderManager rm) {
		net.minecraft.backport.v1_14.mob.Renders114.register(rm);
	}

	public void serverTick(net.minecraft.world.WorldServer world) {
		MobSpawners114.tick(world);
		net.minecraft.backport.v1_14.raid.Raids.tick(world);
	}

	public void registerTileEntities() {
		BackportRegistry.tileEntity("barrel", TileEntityBarrel.class, TileEntityBarrel::new);
		BackportRegistry.tileEntity("smoker", TileEntitySmoker.class, TileEntitySmoker::new);
		BackportRegistry.tileEntity("blast_furnace", TileEntityBlastFurnace.class, TileEntityBlastFurnace::new);
	}

	public void postInit() {
		Blocks.FIRE.setFireInfo(SWEET_BERRY_BUSH, 60, 100);
		Blocks.FIRE.setFireInfo(CORNFLOWER, 60, 100);
		Blocks.FIRE.setFireInfo(LILY_OF_THE_VALLEY, 60, 100);
		Blocks.FIRE.setFireInfo(BARREL, 5, 20);
		FurnaceRecipes.instance().addSmeltingRecipe(new ItemStack(Blocks.STONE, 1, 0), new ItemStack(SMOOTH_STONE), 0.1F);
		BackportRegistry.addSpawn(net.minecraft.backport.v1_14.mob.EntityFox.class, net.minecraft.entity.EnumCreatureType.CREATURE, 8, 2, 4,
				b -> b instanceof net.minecraft.world.biome.BiomeTaiga);
		BackportRegistry.addSpawn(net.minecraft.backport.v1_14.mob.EntityPanda.class, net.minecraft.entity.EnumCreatureType.CREATURE, 2, 1, 2,
				b -> b instanceof net.minecraft.world.biome.BiomeJungle);
	}

	public int burnTime(ItemStack stack) {
		if (BAMBOO != null && stack.getItem() == Item.getItemFromBlock(BAMBOO)) return 50;
		if (CROSSBOW != null && stack.getItem() == CROSSBOW) return 300;
		return -1;
	}

	/** Sweet berries in taiga, cornflowers in plains and forests, lilies of the valley in forests. */
	public void decorate(World world, EaglercraftRandom rand, Biome biome, BlockPos corner) {
		String n = biome.getBiomeName().toLowerCase();
		if (n.contains("taiga") && rand.nextInt(4) == 0) patch(world, rand, corner, SWEET_BERRY_BUSH.getDefaultState().withProperty(BlockSweetBerryBush.AGE, Integer.valueOf(3)), 6);
		if ((n.contains("plains") || n.contains("forest") || n.contains("meadow")) && rand.nextInt(3) == 0) patch(world, rand, corner, CORNFLOWER.getDefaultState(), 8);
		if (n.contains("forest") && !n.contains("birch") && rand.nextInt(4) == 0) patch(world, rand, corner, LILY_OF_THE_VALLEY.getDefaultState(), 8);
		if (biome == net.minecraft.world.biome.BiomeModern.BAMBOO_JUNGLE) for (int i = 0; i < 3; i++) bambooPatch(world, rand, corner); // a real bamboo jungle
		else if (biome instanceof net.minecraft.world.biome.BiomeJungle && rand.nextInt(3) == 0) bambooPatch(world, rand, corner);
		if (n.contains("flower") && rand.nextInt(2) == 0) {
			patch(world, rand, corner, CORNFLOWER.getDefaultState(), 10);
			patch(world, rand, corner, LILY_OF_THE_VALLEY.getDefaultState(), 10);
		}
	}

	/**
	 * 1.14 jungle bamboo: a grove of grown stalks (5-16 tall, leaves at the top) on a
	 * patch of podzol, like the bamboo feature of 1.14's jungles.
	 */
	static void bambooPatch(World world, EaglercraftRandom rand, BlockPos corner) {
		BlockPos centre = world.getTopSolidOrLiquidBlock(corner.add(rand.nextInt(16) + 8, 0, rand.nextInt(16) + 8));
		if (world.getBlockState(centre.down()).getBlock() != Blocks.GRASS) return;
		int r = 2 + rand.nextInt(3);
		IBlockState podzol = Blocks.DIRT.getStateFromMeta(2);
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				if (dx * dx + dz * dz > r * r) continue;
				BlockPos g = world.getTopSolidOrLiquidBlock(centre.add(dx, 0, dz)).down();
				if (world.getBlockState(g).getBlock() == Blocks.GRASS && Math.abs(g.getY() - centre.getY() + 1) <= 2) world.setBlockState(g, podzol, 2);
			}
		}
		int stalks = 10 + rand.nextInt(16);
		for (int i = 0; i < stalks; i++) {
			BlockPos p = world.getTopSolidOrLiquidBlock(centre.add(rand.nextInt(r * 2 + 3) - r - 1, 0, rand.nextInt(r * 2 + 3) - r - 1));
			if (!clear(world, p) || !BlockBamboo.isSoil(world.getBlockState(p.down()))) continue;
			int h = 5 + rand.nextInt(12);
			int room = 0;
			while (room < h && clear(world, p.up(room))) room++;
			if (room < 4) continue;
			IBlockState base = BAMBOO.getDefaultState().withProperty(BlockBamboo.AGE, Integer.valueOf(1));
			for (int y = 0; y < room; y++) {
				BlockBamboo.Leaves l = y == room - 1 || y == room - 2 ? BlockBamboo.Leaves.LARGE : y == room - 3 ? BlockBamboo.Leaves.SMALL : BlockBamboo.Leaves.NONE;
				world.setBlockState(p.up(y), base.withProperty(BlockBamboo.LEAVES, l).withProperty(BlockBamboo.STAGE, Integer.valueOf(y == room - 1 ? 1 : 0)), 2);
			}
		}
	}

	/** Air, or grass and ferns that bamboo can push aside. */
	private static boolean clear(World world, BlockPos p) {
		IBlockState s = world.getBlockState(p);
		return world.isAirBlock(p) || (s.getMaterial() == Material.VINE && s.getBlock().isReplaceable(world, p)) || s.getBlock() == Blocks.TALLGRASS
				|| s.getBlock() == Blocks.DOUBLE_PLANT;
	}

	/** A small cluster of a plant on grass around a random spot. */
	private static void patch(World world, EaglercraftRandom rand, BlockPos corner, IBlockState plant, int tries) {
		BlockPos centre = world.getHeight(corner.add(rand.nextInt(16) + 8, 0, rand.nextInt(16) + 8));
		for (int i = 0; i < tries; i++) {
			BlockPos p = centre.add(rand.nextInt(7) - 3, rand.nextInt(3) - 1, rand.nextInt(7) - 3);
			if (world.isAirBlock(p) && world.getBlockState(p.down()).getBlock() == Blocks.GRASS && plant.getBlock().canPlaceBlockAt(world, p)) {
				world.setBlockState(p, plant, 2);
			}
		}
	}
}
