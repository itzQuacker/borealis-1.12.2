package net.minecraft.backport.v1_19;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.backport.BackportRegistry;
import net.minecraft.backport.core.BP;
import net.minecraft.backport.core.BackportEra;
import net.minecraft.backport.core.BackportIds;
import net.minecraft.backport.core.ItemMobBucket;
import net.minecraft.backport.core.WoodSet;
import net.minecraft.backport.v1_13.BlockSimple;
import net.minecraft.backport.v1_16.BlockPillar;
import net.minecraft.backport.v1_17.Backport117;
import net.minecraft.backport.v1_17.Lush;
import net.minecraft.backport.v1_19.mob.EntityAllay;
import net.minecraft.backport.v1_19.mob.EntityFrog;
import net.minecraft.backport.v1_19.mob.EntityTadpole;
import net.minecraft.backport.v1_19.mob.EntityWarden;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBoat;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;

/**
 * 1.19 The Wild Update (and what 1.18 left: the deep dark).
 * Block ids (BackportIds.BLOCKS_1_19, 1850-1999):
 *  1850-1864 mangrove wood set (log ... leaves, propagule), 1865 mangrove roots, 1866 muddy mangrove roots,
 *  1867 mud, 1868 packed mud, 1869 mud bricks, 1870-1872 mud brick stairs/slab/wall,
 *  1873 sculk, 1874-1877 sculk vein (4 blocks, like glow lichen), 1878 sculk catalyst, 1879 sculk shrieker,
 *  1880 reinforced deepslate, 1881 frogspawn, 1882-1884 ochre/verdant/pearlescent froglight.
 * Item ids (5900-6049): 5900 echo shard, 5901 recovery compass, 5902 music disc 5, 5903 disc fragment,
 *  5904 goat horn, 5905 tadpole bucket, 5906 mangrove boat, 5907-5913 boats with chests (oak ... dark oak, mangrove).
 * Entities (1120-1149): 1120 frog, 1121 tadpole, 1122 allay, 1123 warden, 1124 boat with chest.
 */
public class Backport119 implements BackportEra {

	static final BackportIds.Range R = BackportIds.BLOCKS_1_19;
	public static WoodSet MANGROVE;
	public static Block MANGROVE_PROPAGULE, MANGROVE_ROOTS, MUDDY_MANGROVE_ROOTS, MUD, PACKED_MUD, MUD_BRICKS, SCULK, SCULK_CATALYST, SCULK_SHRIEKER,
			REINFORCED_DEEPSLATE, FROGSPAWN;
	public static Block[] SCULK_VEIN = new Block[4];
	/** Froglight made by each frog variant: temperate - ochre, warm - pearlescent, cold - verdant. */
	public static Block[] FROGLIGHTS = new Block[3];
	public static Item ECHO_SHARD, RECOVERY_COMPASS, MUSIC_DISC_5, DISC_FRAGMENT_5, GOAT_HORN, TADPOLE_BUCKET, MANGROVE_BOAT;
	public static Potion DARKNESS;

	public String name() {
		return "1.19";
	}

	public void registerBlocks() {
		MANGROVE = new WoodSet(R, 1850, "mangrove", MapColor.RED, MapColor.BROWN, false, "log", "wood", "mangrove_leaves", "mangrove_propagule");
		MANGROVE_PROPAGULE = MANGROVE.sapling;
		MANGROVE.tree = (world, rand, pos) -> {
			world.setBlockToAir(pos);
			Gen119.mangroveTree(world, rand, pos);
		};
		MANGROVE_ROOTS = BP.reg(R, 1865, "mangrove_roots", new Blocks119.Roots());
		MUDDY_MANGROVE_ROOTS = BP.pillar(R, 1866, "muddy_mangrove_roots", Material.GROUND, MapColor.GRAY, 0.7F, 0.7F, SoundType.GROUND);
		MUD = BP.reg(R, 1867, "mud", new Blocks119.Mud());
		PACKED_MUD = BP.simple(R, 1868, "packed_mud", Material.GROUND, MapColor.DIRT, 1.0F, 3.0F, SoundType.GROUND);
		MUD_BRICKS = BP.simple(R, 1869, "mud_bricks", Material.ROCK, MapColor.BROWN, 1.5F, 3.0F, SoundType.STONE);
		BP.set(R, 1870, "mud_brick", MUD_BRICKS, true);
		SCULK = BP.reg(R, 1873, "sculk", new Blocks119.XpBlock(Material.CLAY, MapColor.BLACK, 0.2F, SoundType.SLIME, 1));
		String[] vein = { "sculk_vein", "sculk_vein_up", "sculk_vein_down", "sculk_vein_up_down" };
		for (int i = 0; i < 4; i++) SCULK_VEIN[i] = BP.noItem(BP.reg(R, 1874 + i, vein[i], new Blocks119.Vein((i & 1) != 0, (i & 2) != 0)));
		for (int i = 1; i < 4; i++) {
			SCULK_VEIN[i].setUnlocalizedName("sculk_vein");
			SCULK_VEIN[i].setCreativeTab(null);
		}
		SCULK_CATALYST = BP.reg(R, 1878, "sculk_catalyst", new Blocks119.Catalyst());
		SCULK_SHRIEKER = BP.reg(R, 1879, "sculk_shrieker", new Blocks119.Shrieker());
		REINFORCED_DEEPSLATE = BP.reg(R, 1880, "reinforced_deepslate", new Blocks119.Reinforced());
		FROGSPAWN = BP.noItem(BP.reg(R, 1881, "frogspawn", new Blocks119.Frogspawn()));
		FROGLIGHTS[0] = BP.reg(R, 1882, "ochre_froglight", new Blocks119.Froglight(MapColor.SAND));
		FROGLIGHTS[2] = BP.reg(R, 1883, "verdant_froglight", new Blocks119.Froglight(MapColor.GREEN));
		FROGLIGHTS[1] = BP.reg(R, 1884, "pearlescent_froglight", new Blocks119.Froglight(MapColor.PINK));
		Gen119.WoodSetRef.MANGROVE.log = MANGROVE.log;
		Gen119.WoodSetRef.MANGROVE.leaves = MANGROVE.leaves;
	}

	public void registerItems() {
		BackportRegistry.itemBlock(SCULK_VEIN[0], new Lush.LichenItem(SCULK_VEIN[0]));
		BackportRegistry.itemBlock(FROGSPAWN, new net.minecraft.item.ItemLilyPad(FROGSPAWN));
		BackportIds.Range r = BackportIds.ITEMS_1_19;
		ECHO_SHARD = item(r, 5900, "echo_shard", new Item().setCreativeTab(CreativeTabs.MATERIALS));
		RECOVERY_COMPASS = item(r, 5901, "recovery_compass", new Items119.RecoveryCompass());
		MUSIC_DISC_5 = item(r, 5902, "music_disc_5", new Items119.Disc5());
		MUSIC_DISC_5.setUnlocalizedName("record");
		DISC_FRAGMENT_5 = item(r, 5903, "disc_fragment_5", new Item().setCreativeTab(CreativeTabs.MISC));
		GOAT_HORN = Backport117.GOAT_HORN = item(r, 5904, "goat_horn", new Items119.GoatHorn());
		TADPOLE_BUCKET = item(r, 5905, "tadpole_bucket", new ItemMobBucket("tadpole"));
		MANGROVE_BOAT = item(r, 5906, "mangrove_boat", new ItemBoat(EntityBoat.Type.MANGROVE));
		EntityBoat.BP_BOATS[EntityBoat.Type.MANGROVE.ordinal()] = MANGROVE_BOAT;
		EntityBoat.BP_PLANKS[EntityBoat.Type.MANGROVE.ordinal()] = MANGROVE.planks;
		EntityBoat.Type[] types = { EntityBoat.Type.OAK, EntityBoat.Type.SPRUCE, EntityBoat.Type.BIRCH, EntityBoat.Type.JUNGLE, EntityBoat.Type.ACACIA,
				EntityBoat.Type.DARK_OAK, EntityBoat.Type.MANGROVE };
		for (int i = 0; i < types.length; i++) {
			ItemBoat b = new ItemBoat(types[i]);
			b.bpChest = true;
			EntityChestBoat.ITEMS[types[i].ordinal()] = item(r, 5907 + i, types[i].getName() + "_chest_boat", b);
		}
	}

	static Item item(BackportIds.Range r, int id, String name, Item i) {
		return BackportRegistry.item(r, id, name, i).setUnlocalizedName(name);
	}

	public void registerEntities() {
		BackportIds.Range r = BackportIds.ENTITIES_1_19;
		BackportRegistry.mob(r, 1120, "frog", EntityFrog.class, EntityFrog::new, 13661252, 16762748);
		BackportRegistry.mob(r, 1121, "tadpole", EntityTadpole.class, EntityTadpole::new, 7164733, 1444352);
		BackportRegistry.mob(r, 1122, "allay", EntityAllay.class, EntityAllay::new, 56063, 44543);
		BackportRegistry.mob(r, 1123, "warden", EntityWarden.class, EntityWarden::new, 1001033, 3790560);
		BackportRegistry.entity(r, 1124, "chest_boat", EntityChestBoat.class, EntityChestBoat::new, "chest_boat");
	}

	public void registerRenders(net.minecraft.client.renderer.entity.RenderManager rm) {
		net.minecraft.backport.v1_19.mob.Renders119.register(rm);
	}

	public void postInit() {
		MANGROVE.postInit();
		Blocks.FIRE.setFireInfo(MANGROVE_ROOTS, 5, 20);
		net.minecraft.backport.BackportClientHooks.FOLIAGE_TINTED.add(MANGROVE.leaves);
		net.minecraft.entity.EntitySpawnPlacementRegistry.bpSetPlacement(EntityTadpole.class, net.minecraft.entity.EntityLiving.SpawnPlacementType.IN_WATER);
		BackportRegistry.addSpawn(EntityFrog.class, EnumCreatureType.CREATURE, 10, 2, 5, b -> b instanceof net.minecraft.world.biome.BiomeSwamp);
	}

	public int burnTime(ItemStack stack) {
		int t = MANGROVE.burnTime(stack);
		if (t >= 0) return t;
		Item i = stack.getItem();
		if (i == Item.getItemFromBlock(MANGROVE_ROOTS)) return 300;
		if (i == MANGROVE_BOAT) return 1200;
		return -1;
	}

	public void decorate(World world, EaglercraftRandom rand, Biome biome, BlockPos corner) {
		Gen119.decorate(world, rand, biome, corner);
	}

	static Block simpleRef(Block b) {
		return b instanceof BlockSimple || b instanceof BlockPillar ? b : null;
	}
}
