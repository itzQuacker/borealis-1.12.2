package net.minecraft.backport.v1_17;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.backport.BackportRegistry;
import net.minecraft.backport.core.BP;
import net.minecraft.backport.core.BackportEra;
import net.minecraft.backport.core.BackportIds;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;

/**
 * 1.17 Caves & Cliffs part I.
 * Block ids (BackportIds.BLOCKS_1_17_1_18, 1550-1849):
 *  1550-1569 deepslate family, 1570-1578 deepslate ores + copper ore, 1579-1581 raw ore blocks,
 *  1582-1593 tuff, calcite, smooth basalt, dripstone, amethyst, tinted glass,
 *  1594-1625 copper (4 stages x block/cut/stairs/slab, then the waxed set), 1626 lightning rod,
 *  1627-1645 lush caves, glow lichen (4 blocks), powder snow, 1646-1679 candles and candle cakes,
 *  1680 sculk sensor, 1681 light, 1682 infested deepslate.
 * Item ids (5700-5899): 5700-5708 copper ingot, raw ores, amethyst shard, spyglass, glow ink sac,
 *  glow berries, powder snow bucket.
 */
public class Backport117 implements BackportEra {

	static final BackportIds.Range R = BackportIds.BLOCKS_1_17_1_18;
	public static Block DEEPSLATE, COBBLED_DEEPSLATE, TUFF, CALCITE, COPPER_ORE, DEEPSLATE_COPPER_ORE, AMETHYST_BLOCK, BUDDING_AMETHYST, SMOOTH_BASALT;
	public static Block MOSS_BLOCK, MOSS_CARPET, AZALEA, FLOWERING_AZALEA, AZALEA_LEAVES, FLOWERING_AZALEA_LEAVES, ROOTED_DIRT, HANGING_ROOTS, SPORE_BLOSSOM;
	public static Block BIG_DRIPLEAF, BIG_DRIPLEAF_STEM, SMALL_DRIPLEAF, POWDER_SNOW, LIGHTNING_ROD, SCULK_SENSOR, LIGHT, DRIPSTONE_BLOCK;
	public static Dripstone POINTED_DRIPSTONE;
	public static Lush.CaveVines CAVE_VINES, CAVE_VINES_PLANT;
	public static Block[] AMETHYST_BUDS = new Block[4], GLOW_LICHEN = new Block[4], CANDLES = new Block[17], CANDLE_CAKES = new Block[17];
	public static Block[] DEEPSLATE_ORES = new Block[8];
	public static Block[][] COPPER = new Block[2][16]; // [waxed][stage * 4 + {block, cut, stairs, slab}]
	public static Item AXOLOTL_BUCKET, GLOW_ITEM_FRAME, GOAT_HORN, COPPER_INGOT, RAW_COPPER, RAW_IRON, RAW_GOLD, AMETHYST_SHARD, SPYGLASS, GLOW_INK_SAC, GLOW_BERRIES, POWDER_SNOW_BUCKET;

	public String name() {
		return "1.17";
	}

	static Block simple(int id, String name, Material m, MapColor c, float h, float r, SoundType s) {
		return BP.simple(R, id, name, m, c, h, r, s);
	}

	public void registerBlocks() {
		DEEPSLATE = BP.pillar(R, 1550, "deepslate", Material.ROCK, MapColor.BLACK, 3.0F, 6.0F, SoundType.STONE);
		COBBLED_DEEPSLATE = simple(1551, "cobbled_deepslate", Material.ROCK, MapColor.BLACK, 3.5F, 6.0F, SoundType.STONE);
		BP.set(R, 1552, "cobbled_deepslate", COBBLED_DEEPSLATE, true);
		Block polished = simple(1555, "polished_deepslate", Material.ROCK, MapColor.BLACK, 3.5F, 6.0F, SoundType.STONE);
		BP.set(R, 1556, "polished_deepslate", polished, true);
		Block bricks = simple(1559, "deepslate_bricks", Material.ROCK, MapColor.BLACK, 3.5F, 6.0F, SoundType.STONE);
		BP.set(R, 1560, "deepslate_brick", bricks, true);
		simple(1563, "cracked_deepslate_bricks", Material.ROCK, MapColor.BLACK, 3.5F, 6.0F, SoundType.STONE);
		Block tiles = simple(1564, "deepslate_tiles", Material.ROCK, MapColor.BLACK, 3.5F, 6.0F, SoundType.STONE);
		BP.set(R, 1565, "deepslate_tile", tiles, true);
		simple(1568, "cracked_deepslate_tiles", Material.ROCK, MapColor.BLACK, 3.5F, 6.0F, SoundType.STONE);
		simple(1569, "chiseled_deepslate", Material.ROCK, MapColor.BLACK, 3.5F, 6.0F, SoundType.STONE);
		// deepslate ores: coal, iron, copper, gold, redstone, emerald, lapis, diamond
		DEEPSLATE_ORES[0] = BP.reg(R, 1570, "deepslate_coal_ore", new Ores117.Ore(MapColor.BLACK, 4.5F, () -> Items.COAL, 0, 1, 1, 0, 2));
		DEEPSLATE_ORES[1] = BP.reg(R, 1571, "deepslate_iron_ore", new Ores117.Ore(MapColor.BLACK, 4.5F, () -> RAW_IRON, 0, 1, 1, 0, 0));
		DEEPSLATE_ORES[2] = DEEPSLATE_COPPER_ORE = BP.reg(R, 1572, "deepslate_copper_ore", new Ores117.Ore(MapColor.BLACK, 4.5F, () -> RAW_COPPER, 0, 2, 5, 0, 0));
		DEEPSLATE_ORES[3] = BP.reg(R, 1573, "deepslate_gold_ore", new Ores117.Ore(MapColor.BLACK, 4.5F, () -> RAW_GOLD, 0, 1, 1, 0, 0));
		DEEPSLATE_ORES[4] = BP.reg(R, 1574, "deepslate_redstone_ore", new Ores117.RedstoneOre(() -> Items.REDSTONE));
		DEEPSLATE_ORES[5] = BP.reg(R, 1575, "deepslate_emerald_ore", new Ores117.Ore(MapColor.BLACK, 4.5F, () -> Items.EMERALD, 0, 1, 1, 3, 7));
		DEEPSLATE_ORES[6] = BP.reg(R, 1576, "deepslate_lapis_ore", new Ores117.Ore(MapColor.BLACK, 4.5F, () -> Items.DYE, EnumDyeColor.BLUE.getDyeDamage(), 4, 9, 2, 5));
		DEEPSLATE_ORES[7] = BP.reg(R, 1577, "deepslate_diamond_ore", new Ores117.Ore(MapColor.BLACK, 4.5F, () -> Items.DIAMOND, 0, 1, 1, 3, 7));
		COPPER_ORE = BP.reg(R, 1578, "copper_ore", new Ores117.Ore(MapColor.STONE, 3.0F, () -> RAW_COPPER, 0, 2, 5, 0, 0));
		simple(1579, "raw_iron_block", Material.ROCK, MapColor.SAND, 5.0F, 6.0F, SoundType.STONE);
		simple(1580, "raw_copper_block", Material.ROCK, MapColor.ADOBE, 5.0F, 6.0F, SoundType.STONE);
		simple(1581, "raw_gold_block", Material.ROCK, MapColor.GOLD, 5.0F, 6.0F, SoundType.STONE);
		TUFF = simple(1582, "tuff", Material.ROCK, MapColor.GRAY, 1.5F, 6.0F, SoundType.STONE);
		CALCITE = simple(1583, "calcite", Material.ROCK, MapColor.SNOW, 0.75F, 0.75F, SoundType.STONE);
		SMOOTH_BASALT = simple(1584, "smooth_basalt", Material.ROCK, MapColor.BLACK, 1.25F, 4.2F, SoundType.STONE);
		DRIPSTONE_BLOCK = simple(1585, "dripstone_block", Material.ROCK, MapColor.BROWN, 1.5F, 1.0F, SoundType.STONE);
		POINTED_DRIPSTONE = BP.reg(R, 1586, "pointed_dripstone", new Dripstone());
		AMETHYST_BLOCK = BP.reg(R, 1587, "amethyst_block", new Amethyst.Block_(1.5F));
		BUDDING_AMETHYST = BP.reg(R, 1588, "budding_amethyst", new Amethyst.Budding());
		String[] buds = { "small_amethyst_bud", "medium_amethyst_bud", "large_amethyst_bud", "amethyst_cluster" };
		for (int i = 0; i < 4; i++) AMETHYST_BUDS[i] = BP.reg(R, 1589 + i, buds[i], new Amethyst.Bud(i));
		BP.reg(R, 1593, "tinted_glass", new Amethyst.Tinted());
		// copper: block, cut, cut stairs, cut slab for each stage; the waxed set doesn't age
		String[] stage = { "", "exposed_", "weathered_", "oxidized_" };
		for (int w = 0; w < 2; w++) {
			String wx = w == 1 ? "waxed_" : "";
			for (int s = 0; s < 4; s++) {
				int id = 1594 + w * 16 + s * 4;
				String full = s == 0 ? "copper_block" : stage[s] + "copper";
				Block b = BP.reg(R, id, wx + full, w == 0 ? new Copper.Full(s)
						: new net.minecraft.backport.v1_13.BlockSimple(Material.IRON, Copper.COLORS[s], 3.0F, 6.0F, SoundType.METAL, CreativeTabs.BUILDING_BLOCKS));
				Block cut = BP.reg(R, id + 1, wx + stage[s] + "cut_copper", w == 0 ? new Copper.Full(s)
						: new net.minecraft.backport.v1_13.BlockSimple(Material.IRON, Copper.COLORS[s], 3.0F, 6.0F, SoundType.METAL, CreativeTabs.BUILDING_BLOCKS));
				Block st = BP.reg(R, id + 2, wx + stage[s] + "cut_copper_stairs", w == 0 ? new Copper.Stairs(cut) : new net.minecraft.backport.v1_13.BlockBPStairs(cut.getDefaultState()));
				Block sl = BP.reg(R, id + 3, wx + stage[s] + "cut_copper_slab", w == 0 ? new Copper.Slab(cut) : new net.minecraft.backport.core.BlockBPSlab(cut));
				COPPER[w][s * 4] = b;
				COPPER[w][s * 4 + 1] = cut;
				COPPER[w][s * 4 + 2] = st;
				COPPER[w][s * 4 + 3] = sl;
			}
		}
		LIGHTNING_ROD = BP.reg(R, 1626, "lightning_rod", new Misc117.LightningRod());
		MOSS_BLOCK = BP.reg(R, 1627, "moss_block", new Lush.Moss());
		MOSS_CARPET = BP.reg(R, 1628, "moss_carpet", new Lush.MossCarpet());
		AZALEA = BP.reg(R, 1629, "azalea", new Lush.Azalea(false));
		FLOWERING_AZALEA = BP.reg(R, 1630, "flowering_azalea", new Lush.Azalea(true));
		AZALEA_LEAVES = BP.reg(R, 1631, "azalea_leaves", new Lush.Leaves(false));
		FLOWERING_AZALEA_LEAVES = BP.reg(R, 1632, "flowering_azalea_leaves", new Lush.Leaves(true));
		ROOTED_DIRT = BP.reg(R, 1633, "rooted_dirt", new Lush.RootedDirt());
		HANGING_ROOTS = BP.reg(R, 1634, "hanging_roots", new Lush.Hanging(false));
		SPORE_BLOSSOM = BP.reg(R, 1635, "spore_blossom", new Lush.Hanging(true));
		CAVE_VINES = BP.noItem(BP.reg(R, 1636, "cave_vines", new Lush.CaveVines(true)));
		CAVE_VINES_PLANT = BP.noItem(BP.reg(R, 1637, "cave_vines_plant", new Lush.CaveVines(false)));
		BIG_DRIPLEAF = BP.reg(R, 1638, "big_dripleaf", new Lush.BigDripleaf());
		BIG_DRIPLEAF_STEM = BP.noItem(BP.reg(R, 1639, "big_dripleaf_stem", new Lush.Stem()));
		SMALL_DRIPLEAF = BP.reg(R, 1640, "small_dripleaf", new Lush.SmallDripleaf());
		String[] lichen = { "glow_lichen", "glow_lichen_up", "glow_lichen_down", "glow_lichen_up_down" };
		for (int i = 0; i < 4; i++) GLOW_LICHEN[i] = BP.noItem(BP.reg(R, 1641 + i, lichen[i], new Lush.GlowLichen((i & 1) != 0, (i & 2) != 0)));
		for (int i = 1; i < 4; i++) GLOW_LICHEN[i].setUnlocalizedName("glow_lichen");
		POWDER_SNOW = BP.noItem(BP.reg(R, 1645, "powder_snow", new Misc117.PowderSnow()));
		for (int c = -1; c < 16; c++) {
			String colour = c < 0 ? "" : EnumDyeColor.byMetadata(c).getName() + "_";
			if (colour.equals("silver_")) colour = "light_gray_";
			CANDLES[c + 1] = BP.noItem(BP.reg(R, 1646 + c + 1, colour + "candle", new Misc117.Candle(c)));
			CANDLE_CAKES[c + 1] = BP.noItem(BP.reg(R, 1663 + c + 1, colour + "candle_cake", new Misc117.CandleCake((Misc117.Candle) CANDLES[c + 1])));
		}
		SCULK_SENSOR = BP.reg(R, 1680, "sculk_sensor", new Misc117.SculkSensor());
		LIGHT = BP.reg(R, 1681, "light", new Misc117.Light());
		BP.reg(R, 1682, "infested_deepslate", new Ores117.Infested());
	}

	public void registerItems() {
		BackportRegistry.itemBlock(GLOW_LICHEN[0], new Lush.LichenItem(GLOW_LICHEN[0]));
		for (Block c : CANDLES) BackportRegistry.itemBlock(c, new Items117.CandleItem(c));
		BackportIds.Range r = BackportIds.ITEMS_1_17_1_18;
		COPPER_INGOT = item(r, 5700, "copper_ingot", new Item().setCreativeTab(CreativeTabs.MATERIALS));
		RAW_COPPER = item(r, 5701, "raw_copper", new Item().setCreativeTab(CreativeTabs.MATERIALS));
		RAW_IRON = item(r, 5702, "raw_iron", new Item().setCreativeTab(CreativeTabs.MATERIALS));
		RAW_GOLD = item(r, 5703, "raw_gold", new Item().setCreativeTab(CreativeTabs.MATERIALS));
		AMETHYST_SHARD = item(r, 5704, "amethyst_shard", new Item().setCreativeTab(CreativeTabs.MATERIALS));
		SPYGLASS = item(r, 5705, "spyglass", new Items117.Spyglass());
		GLOW_INK_SAC = item(r, 5706, "glow_ink_sac", new Item().setCreativeTab(CreativeTabs.MATERIALS));
		GLOW_BERRIES = item(r, 5707, "glow_berries", new Items117.GlowBerries());
		POWDER_SNOW_BUCKET = item(r, 5708, "powder_snow_bucket", new Items117.PowderSnowBucket());
		AXOLOTL_BUCKET = item(r, 5709, "axolotl_bucket", new net.minecraft.backport.core.ItemMobBucket("axolotl"));
		GLOW_ITEM_FRAME = item(r, 5710, "glow_item_frame", new net.minecraft.item.ItemHangingEntity(EntityGlowItemFrame.class) {
			{
				this.setCreativeTab(CreativeTabs.DECORATIONS);
			}
		});
	}

	static Item item(BackportIds.Range r, int id, String name, Item i) {
		return BackportRegistry.item(r, id, name, i).setUnlocalizedName(name);
	}

	public void registerEntities() {
		BackportIds.Range r = BackportIds.ENTITIES_1_17_1_18;
		BackportRegistry.mob(r, 1090, "axolotl", net.minecraft.backport.v1_17.mob.EntityAxolotl.class, net.minecraft.backport.v1_17.mob.EntityAxolotl::new, 16499171, 10890612);
		BackportRegistry.mob(r, 1091, "glow_squid", net.minecraft.backport.v1_17.mob.EntityGlowSquid.class, net.minecraft.backport.v1_17.mob.EntityGlowSquid::new, 611926, 8778172);
		BackportRegistry.mob(r, 1092, "goat", net.minecraft.backport.v1_17.mob.EntityGoat.class, net.minecraft.backport.v1_17.mob.EntityGoat::new, 10851452, 5589310);
		BackportRegistry.entity(r, 1093, "glow_item_frame", EntityGlowItemFrame.class, EntityGlowItemFrame::new, "glow_item_frame");
	}

	public void registerRenders(net.minecraft.client.renderer.entity.RenderManager rm) {
		net.minecraft.backport.v1_17.mob.Renders117.register(rm);
	}

	public void postInit() {
		FurnaceRecipes f = FurnaceRecipes.instance();
		f.addSmeltingRecipe(new ItemStack(RAW_IRON), new ItemStack(Items.IRON_INGOT), 0.7F);
		f.addSmeltingRecipe(new ItemStack(RAW_GOLD), new ItemStack(Items.GOLD_INGOT), 1.0F);
		f.addSmeltingRecipe(new ItemStack(RAW_COPPER), new ItemStack(COPPER_INGOT), 0.7F);
		f.addSmeltingRecipe(new ItemStack(COPPER_ORE), new ItemStack(COPPER_INGOT), 0.7F);
		Item[] outs = { Items.COAL, Items.IRON_INGOT, COPPER_INGOT, Items.GOLD_INGOT, Items.REDSTONE, Items.EMERALD, Items.DYE, Items.DIAMOND };
		for (int i = 0; i < 8; i++)
			f.addSmeltingRecipe(new ItemStack(DEEPSLATE_ORES[i]), new ItemStack(outs[i], 1, i == 6 ? EnumDyeColor.BLUE.getDyeDamage() : 0), 0.7F);
		f.addSmeltingRecipe(new ItemStack(COBBLED_DEEPSLATE), new ItemStack(DEEPSLATE), 0.1F);
		f.addSmeltingRecipe(new ItemStack(Block.getBlockFromName("deepslate_bricks")), new ItemStack(Block.getBlockFromName("cracked_deepslate_bricks")), 0.1F);
		f.addSmeltingRecipe(new ItemStack(Block.getBlockFromName("deepslate_tiles")), new ItemStack(Block.getBlockFromName("cracked_deepslate_tiles")), 0.1F);
		for (int w = 0; w < 2; w++) {
			for (int k = 0; k < 4; k++) {
				Block[] stages = new Block[4];
				for (int s = 0; s < 4; s++) stages[s] = COPPER[w][s * 4 + k];
				if (w == 0) {
					Block[] waxed = new Block[4];
					for (int s = 0; s < 4; s++) waxed[s] = COPPER[1][s * 4 + k];
					Copper.link(stages, waxed);
				}
			}
		}
		Blocks.FIRE.setFireInfo(AZALEA_LEAVES, 30, 60);
		Blocks.FIRE.setFireInfo(FLOWERING_AZALEA_LEAVES, 30, 60);
		Blocks.FIRE.setFireInfo(MOSS_BLOCK, 5, 100);
		Blocks.FIRE.setFireInfo(MOSS_CARPET, 5, 100);
		Blocks.FIRE.setFireInfo(HANGING_ROOTS, 30, 60);
		Blocks.FIRE.setFireInfo(SPORE_BLOSSOM, 60, 100);
		net.minecraft.entity.EntitySpawnPlacementRegistry.bpSetPlacement(net.minecraft.backport.v1_17.mob.EntityAxolotl.class, net.minecraft.entity.EntityLiving.SpawnPlacementType.IN_WATER);
		net.minecraft.entity.EntitySpawnPlacementRegistry.bpSetPlacement(net.minecraft.backport.v1_17.mob.EntityGlowSquid.class, net.minecraft.entity.EntityLiving.SpawnPlacementType.IN_WATER);
		BackportRegistry.addSpawn(net.minecraft.backport.v1_17.mob.EntityAxolotl.class, net.minecraft.entity.EnumCreatureType.WATER_CREATURE, 2, 1, 3,
				b -> !(b instanceof net.minecraft.world.biome.BiomeHell) && !(b instanceof net.minecraft.world.biome.BiomeEnd));
		BackportRegistry.addSpawn(net.minecraft.backport.v1_17.mob.EntityGlowSquid.class, net.minecraft.entity.EnumCreatureType.WATER_CREATURE, 6, 2, 4,
				b -> !(b instanceof net.minecraft.world.biome.BiomeHell) && !(b instanceof net.minecraft.world.biome.BiomeEnd));
		BackportRegistry.addSpawn(net.minecraft.backport.v1_17.mob.EntityGoat.class, net.minecraft.entity.EnumCreatureType.CREATURE, 5, 1, 3,
				b -> b instanceof net.minecraft.world.biome.BiomeHills || b instanceof net.minecraft.world.biome.BiomeModern.Mountain || b.getBiomeName().toLowerCase().contains("mountain"));
	}

	public int burnTime(ItemStack stack) {
		return -1;
	}

	public void decorate(World world, EaglercraftRandom rand, Biome biome, BlockPos corner) {
		Gen117.decorate(world, rand, biome, corner);
	}
}
