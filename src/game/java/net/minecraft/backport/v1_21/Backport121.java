package net.minecraft.backport.v1_21;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.backport.BackportRegistry;
import net.minecraft.backport.core.BP;
import net.minecraft.backport.core.BackportEra;
import net.minecraft.backport.core.BackportIds;
import net.minecraft.backport.v1_17.Backport117;
import net.minecraft.backport.v1_17.Copper;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;

/**
 * 1.21 Tricky Trials.
 * Block ids (BackportIds.BLOCKS_1_21, 2300-2599): 2300-2312 tuff family; 2320-2359 copper additions
 * (2320 + waxed * 20 + stage * 5 + {chiseled, grate, bulb, door, trapdoor}); 2360 crafter,
 * 2361 trial spawner, 2362 vault, 2363 ominous vault, 2364 heavy core.
 * Item ids (6300-6599): 6300 mace, 6301 wind charge, 6302 breeze rod, 6303 trial key, 6304 ominous trial key,
 *  6305 ominous bottle, 6306-6308 music discs creator, creator (music box), precipice.
 * Entities (1170-1209): 1170 breeze, 1171 bogged, 1172 wind charge.
 */
public class Backport121 implements BackportEra {

	static final BackportIds.Range R = BackportIds.BLOCKS_1_21;
	public static Block TRIAL_SPAWNER, VAULT, OMINOUS_VAULT, HEAVY_CORE, CRAFTER;
	public static final Block[][][] COPPER = new Block[2][4][5]; // [waxed][stage][chiseled, grate, bulb, door, trapdoor]
	// 1.21.2 - 1.21.4 (The Garden Awakens)
	public static net.minecraft.backport.core.WoodSet PALE_OAK;
	public static Block PALE_MOSS_BLOCK, PALE_MOSS_CARPET, PALE_HANGING_MOSS, CREAKING_HEART, RESIN_BLOCK, RESIN_BRICKS, CHISELED_RESIN_BRICKS,
			OPEN_EYEBLOSSOM, CLOSED_EYEBLOSSOM;
	public static final Block[] RESIN_CLUMP = new Block[4];
	public static final Block[] PALE_SIGNS = new Block[4]; // sign, wall sign, hanging sign, wall hanging sign
	public static Block LEAF_LITTER, BUSH, FIREFLY_BUSH, WILDFLOWERS, CACTUS_FLOWER, SHORT_DRY_GRASS, TALL_DRY_GRASS;
	public static Item BLUE_EGG, BROWN_EGG;
	public static Item RESIN_BRICK, PALE_OAK_BOAT, PALE_OAK_CHEST_BOAT, PALE_OAK_SIGN, CREAKING_SPAWN_EGG;
	public static Item MACE, WIND_CHARGE, BREEZE_ROD, TRIAL_KEY, OMINOUS_TRIAL_KEY, OMINOUS_BOTTLE, MUSIC_DISC_CREATOR, MUSIC_DISC_CREATOR_MUSIC_BOX,
			MUSIC_DISC_PRECIPICE;

	public String name() {
		return "1.21";
	}

	static Block simple(int id, String name) {
		return BP.simple(R, id, name, Material.ROCK, MapColor.GRAY, 1.5F, 6.0F, SoundType.STONE);
	}

	public void registerBlocks() {
		BP.set(R, 2300, "tuff", Backport117.TUFF, true);
		Block polished = simple(2303, "polished_tuff");
		BP.set(R, 2304, "polished_tuff", polished, true);
		Block bricks = simple(2307, "tuff_bricks");
		BP.set(R, 2308, "tuff_brick", bricks, true);
		simple(2311, "chiseled_tuff");
		simple(2312, "chiseled_tuff_bricks");
		String[] stage = { "", "exposed_", "weathered_", "oxidized_" };
		for (int w = 0; w < 2; w++) {
			String wx = w == 1 ? "waxed_" : "";
			for (int s = 0; s < 4; s++) {
				int id = 2320 + w * 20 + s * 5;
				boolean waxed = w == 1;
				COPPER[w][s][0] = BP.reg(R, id, wx + stage[s] + "chiseled_copper", new Blocks121.Chiseled(s, waxed));
				COPPER[w][s][1] = BP.reg(R, id + 1, wx + stage[s] + "copper_grate", new Blocks121.Grate(s, waxed));
				COPPER[w][s][2] = BP.reg(R, id + 2, wx + stage[s] + "copper_bulb", new Blocks121.Bulb(s, waxed));
				COPPER[w][s][3] = BP.reg(R, id + 3, wx + stage[s] + "copper_door", new Blocks121.Door(waxed));
				COPPER[w][s][4] = BP.reg(R, id + 4, wx + stage[s] + "copper_trapdoor", new Blocks121.Trapdoor(waxed));
			}
		}
		CRAFTER = BP.reg(R, 2360, "crafter", new Blocks121.Crafter());
		TRIAL_SPAWNER = BP.reg(R, 2361, "trial_spawner", new Blocks121.TrialSpawner());
		VAULT = BP.reg(R, 2362, "vault", new Blocks121.Vault(false));
		OMINOUS_VAULT = BP.reg(R, 2363, "ominous_vault", new Blocks121.Vault(true));
		OMINOUS_VAULT.setUnlocalizedName("vault");
		HEAVY_CORE = BP.reg(R, 2364, "heavy_core", new Blocks121.HeavyCore());
		// ---- 1.21.4 pale garden
		PALE_OAK = new net.minecraft.backport.core.WoodSet(R, 2365, "pale_oak", MapColor.QUARTZ, MapColor.SILVER, false, "log", "wood", "pale_oak_leaves", "pale_oak_sapling");
		PALE_OAK.tree = (world, rand, pos) -> {
			world.setBlockToAir(pos);
			if (!GenPale.tree(world, rand, pos, false)) world.setBlockState(pos, PALE_OAK.sapling.getDefaultState(), 3);
		};
		PALE_MOSS_BLOCK = BP.reg(R, 2380, "pale_moss_block", new Pale.MossBlock());
		PALE_MOSS_CARPET = BP.reg(R, 2381, "pale_moss_carpet", new net.minecraft.backport.v1_17.Lush.MossCarpet());
		PALE_HANGING_MOSS = BP.reg(R, 2382, "pale_hanging_moss", new Pale.HangingMoss());
		CREAKING_HEART = BP.reg(R, 2383, "creaking_heart", new Pale.CreakingHeart());
		String[] clump = { "resin_clump", "resin_clump_up", "resin_clump_down", "resin_clump_up_down" };
		for (int i = 0; i < 4; i++) RESIN_CLUMP[i] = BP.noItem(BP.reg(R, 2384 + i, clump[i], new Pale.ResinClump((i & 1) != 0, (i & 2) != 0)));
		for (int i = 1; i < 4; i++) RESIN_CLUMP[i].setUnlocalizedName("resin_clump");
		RESIN_BLOCK = BP.reg(R, 2388, "resin_block", new net.minecraft.backport.v1_13.BlockSimple(Material.CLAY, MapColor.ADOBE, 0.0F, 0.0F, SoundType.SLIME, CreativeTabs.BUILDING_BLOCKS));
		RESIN_BRICKS = BP.simple(R, 2389, "resin_bricks", Material.ROCK, MapColor.ADOBE, 1.5F, 6.0F, SoundType.STONE);
		BP.set(R, 2390, "resin_brick", RESIN_BRICKS, true);
		CHISELED_RESIN_BRICKS = BP.simple(R, 2393, "chiseled_resin_bricks", Material.ROCK, MapColor.ADOBE, 1.5F, 6.0F, SoundType.STONE);
		OPEN_EYEBLOSSOM = BP.reg(R, 2394, "open_eyeblossom", new Pale.Eyeblossom(true));
		CLOSED_EYEBLOSSOM = BP.reg(R, 2395, "closed_eyeblossom", new Pale.Eyeblossom(false));
		PALE_SIGNS[0] = BP.noItem(BP.reg(R, 2396, "pale_oak_sign", new net.minecraft.backport.v1_20.Signs120.Standing()));
		PALE_SIGNS[1] = BP.noItem(BP.reg(R, 2397, "pale_oak_wall_sign", new net.minecraft.backport.v1_20.Signs120.Wall()));
		PALE_SIGNS[2] = BP.noItem(BP.reg(R, 2398, "pale_oak_hanging_sign", new net.minecraft.backport.v1_20.Signs120.Hanging()));
		PALE_SIGNS[3] = BP.noItem(BP.reg(R, 2399, "pale_oak_wall_hanging_sign", new net.minecraft.backport.v1_20.Signs120.WallHanging()));
		PALE_SIGNS[3].setUnlocalizedName("pale_oak_hanging_sign");
		net.minecraft.backport.v1_20.Signs120.texture(PALE_SIGNS[0], "textures/entity/signs/pale_oak.png");
		net.minecraft.backport.v1_20.Signs120.texture(PALE_SIGNS[1], "textures/entity/signs/pale_oak.png");
		net.minecraft.backport.v1_20.Signs120.texture(PALE_SIGNS[2], "textures/entity/signs/hanging/pale_oak.png");
		net.minecraft.backport.v1_20.Signs120.texture(PALE_SIGNS[3], "textures/entity/signs/hanging/pale_oak.png");
		// ---- 1.21.5
		LEAF_LITTER = BP.noItem(BP.reg(R, 2400, "leaf_litter", new Spring.Litter(true)));
		BUSH = BP.reg(R, 2401, "bush", new Spring.Plant(0));
		FIREFLY_BUSH = BP.reg(R, 2402, "firefly_bush", new Spring.Plant(1));
		WILDFLOWERS = BP.noItem(BP.reg(R, 2403, "wildflowers", new Spring.Litter(false)));
		CACTUS_FLOWER = BP.reg(R, 2404, "cactus_flower", new Spring.CactusFlower());
		SHORT_DRY_GRASS = BP.reg(R, 2405, "short_dry_grass", new Spring.Plant(2));
		TALL_DRY_GRASS = BP.reg(R, 2406, "tall_dry_grass", new Spring.Plant(3));
		net.minecraft.backport.BackportClientHooks.FOLIAGE_TINTED.add(BUSH);
		net.minecraft.backport.BackportClientHooks.FOLIAGE_TINTED.add(FIREFLY_BUSH);
		net.minecraft.backport.BackportClientHooks.FOLIAGE_TINTED.add(WILDFLOWERS);
		net.minecraft.backport.BackportClientHooks.DRY_FOLIAGE_TINTED.add(LEAF_LITTER);
	}

	public void registerItems() {
		BackportIds.Range r = BackportIds.ITEMS_1_21;
		MACE = item(r, 6300, "mace", new Items121.Mace());
		WIND_CHARGE = item(r, 6301, "wind_charge", new Items121.WindCharge());
		BREEZE_ROD = item(r, 6302, "breeze_rod", new Item().setCreativeTab(CreativeTabs.MATERIALS));
		TRIAL_KEY = item(r, 6303, "trial_key", new Item().setCreativeTab(CreativeTabs.MISC));
		OMINOUS_TRIAL_KEY = item(r, 6304, "ominous_trial_key", new Item().setCreativeTab(CreativeTabs.MISC));
		OMINOUS_BOTTLE = item(r, 6305, "ominous_bottle", new Items121.OminousBottle());
		MUSIC_DISC_CREATOR = disc(r, 6306, "creator");
		MUSIC_DISC_CREATOR_MUSIC_BOX = disc(r, 6307, "creator_music_box");
		MUSIC_DISC_PRECIPICE = disc(r, 6308, "precipice");
		// ---- 1.21.4
		BackportRegistry.itemBlock(RESIN_CLUMP[0], new net.minecraft.backport.v1_17.Lush.LichenItem(RESIN_CLUMP[0]));
		Item hanging = BackportRegistry.itemBlock(PALE_SIGNS[2], new net.minecraft.backport.v1_20.Signs120.HangingItem(
				(net.minecraft.backport.v1_20.Signs120.Hanging) PALE_SIGNS[2], (net.minecraft.backport.v1_20.Signs120.WallHanging) PALE_SIGNS[3]));
		net.minecraft.backport.v1_20.Signs120.ITEMS.put(PALE_SIGNS[2], hanging);
		net.minecraft.backport.v1_20.Signs120.ITEMS.put(PALE_SIGNS[3], hanging);
		BackportRegistry.itemBlock(LEAF_LITTER, new net.minecraft.backport.v1_20.Blocks120.PetalsItem(LEAF_LITTER));
		BackportRegistry.itemBlock(WILDFLOWERS, new net.minecraft.backport.v1_20.Blocks120.PetalsItem(WILDFLOWERS));
		BLUE_EGG = item(r, 6330, "blue_egg", new Spring.ColoredEgg(Spring.COLD));
		BROWN_EGG = item(r, 6331, "brown_egg", new Spring.ColoredEgg(Spring.WARM));
		String[] dye = { "white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black" };
		Bundles.BUNDLES[0] = item(r, 6313, "bundle", new Bundles.Bundle());
		for (int i = 0; i < 16; i++) Bundles.BUNDLES[i + 1] = item(r, 6314 + i, dye[i] + "_bundle", new Bundles.Bundle());
		RESIN_BRICK = item(r, 6309, "resin_brick", new Item().setCreativeTab(CreativeTabs.MATERIALS));
		net.minecraft.entity.item.EntityBoat.Type pale = net.minecraft.entity.item.EntityBoat.Type.PALE_OAK;
		PALE_OAK_BOAT = item(r, 6310, "pale_oak_boat", new net.minecraft.item.ItemBoat(pale));
		net.minecraft.item.ItemBoat chest = new net.minecraft.item.ItemBoat(pale);
		chest.bpChest = true;
		PALE_OAK_CHEST_BOAT = item(r, 6311, "pale_oak_chest_boat", chest);
		net.minecraft.entity.item.EntityBoat.BP_BOATS[pale.ordinal()] = PALE_OAK_BOAT;
		net.minecraft.entity.item.EntityBoat.BP_PLANKS[pale.ordinal()] = PALE_OAK.planks;
		net.minecraft.backport.v1_19.EntityChestBoat.ITEMS[pale.ordinal()] = PALE_OAK_CHEST_BOAT;
		net.minecraft.item.ItemSign sign = new net.minecraft.item.ItemSign();
		sign.bpStanding = PALE_SIGNS[0];
		sign.bpWall = PALE_SIGNS[1];
		PALE_OAK_SIGN = item(r, 6312, "pale_oak_sign", sign);
		net.minecraft.backport.v1_20.Signs120.ITEMS.put(PALE_SIGNS[0], PALE_OAK_SIGN);
		net.minecraft.backport.v1_20.Signs120.ITEMS.put(PALE_SIGNS[1], PALE_OAK_SIGN);
	}

	static Item disc(BackportIds.Range r, int id, String n) {
		Item d = BackportRegistry.item(r, id, "music_disc_" + n, new net.minecraft.item.ItemRecord(n, net.minecraft.backport.core.BPSounds.get("music_disc." + n)) {
		});
		d.setUnlocalizedName("record");
		return d;
	}

	static Item item(BackportIds.Range r, int id, String name, Item i) {
		return BackportRegistry.item(r, id, name, i).setUnlocalizedName(name);
	}

	public void registerEntities() {
		BackportIds.Range r = BackportIds.ENTITIES_1_21;
		BackportRegistry.mob(r, 1170, "breeze", EntityBreeze.class, EntityBreeze::new, 11506911, 9529055);
		BackportRegistry.mob(r, 1171, "bogged", EntityBogged.class, EntityBogged::new, 9084018, 3231003);
		BackportRegistry.entity(r, 1172, "wind_charge", EntityWindCharge.class, EntityWindCharge::new, "wind_charge");
		BackportRegistry.mob(r, 1173, "creaking", EntityCreaking.class, EntityCreaking::new, 6250335, 16545810);
	}

	public void registerTileEntities() {
		BackportRegistry.tileEntity("crafter", Blocks121.CrafterTE.class, Blocks121.CrafterTE::new);
		BackportRegistry.tileEntity("trial_spawner", Blocks121.TrialSpawnerTE.class, Blocks121.TrialSpawnerTE::new);
		BackportRegistry.tileEntity("vault", Blocks121.VaultTE.class, Blocks121.VaultTE::new);
		BackportRegistry.tileEntity("creaking_heart", Pale.HeartTE.class, Pale.HeartTE::new);
	}

	public void registerRenders(net.minecraft.client.renderer.entity.RenderManager rm) {
		Renders121.register(rm);
	}

	public void postInit() {
		for (int k = 0; k < 5; k++) {
			Block[] stages = new Block[4], waxed = new Block[4];
			for (int s = 0; s < 4; s++) {
				stages[s] = COPPER[0][s][k];
				waxed[s] = COPPER[1][s][k];
			}
			Copper.link(stages, waxed);
		}
		PALE_OAK.postInit();
		net.minecraft.init.Blocks.FIRE.setFireInfo(PALE_MOSS_BLOCK, 5, 100);
		net.minecraft.init.Blocks.FIRE.setFireInfo(PALE_MOSS_CARPET, 5, 100);
		net.minecraft.init.Blocks.FIRE.setFireInfo(PALE_HANGING_MOSS, 5, 100);
		net.minecraft.item.crafting.FurnaceRecipes.instance().addSmelting(Item.getItemFromBlock(RESIN_CLUMP[0]), new ItemStack(RESIN_BRICK), 0.1F);
		BackportRegistry.addSpawn(EntityBogged.class, EnumCreatureType.MONSTER, 40, 1, 2, b -> b instanceof net.minecraft.world.biome.BiomeSwamp);
	}

	public int burnTime(ItemStack stack) {
		if (PALE_OAK != null) return PALE_OAK.burnTime(stack);
		return -1;
	}

	public void decorate(World world, EaglercraftRandom rand, Biome biome, BlockPos corner) {
		Gen121.decorate(world, rand, biome, corner);
		Spring.decorate(world, rand, biome, corner);
	}
}
