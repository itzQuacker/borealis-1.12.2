package net.minecraft.backport.v1_20;

import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.minecraft.backport.BackportRegistry;
import net.minecraft.backport.core.BP;
import net.minecraft.backport.core.BackportEra;
import net.minecraft.backport.core.BackportIds;
import net.minecraft.backport.core.WoodSet;
import net.minecraft.backport.v1_20.mob.EntityCamel;
import net.minecraft.backport.v1_20.mob.EntitySniffer;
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
import net.minecraft.item.ItemSeeds;
import net.minecraft.item.ItemSign;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;

/**
 * 1.20 Trails & Tales (and 1.20.5).
 * Block ids (BackportIds.BLOCKS_1_20, 2000-2199):
 *  2000-2014 cherry wood set; 2015 bamboo block, 2016 stripped bamboo block, 2017 bamboo mosaic, 2018 mosaic stairs,
 *  2019-2027 bamboo planks ... pressure plate (the bamboo wood set without logs), 2028 mosaic slab, 2029 pink petals,
 *  2030 torchflower, 2031 torchflower crop, 2032 pitcher crop, 2033 pitcher plant, 2034 sniffer egg,
 *  2035/2036 suspicious sand/gravel, 2037 decorated pot, 2038 chiseled bookshelf, 2039 calibrated sculk sensor,
 *  2040-2049 standing/wall signs (crimson, warped, mangrove, cherry, bamboo), 2050-2071 hanging/wall hanging signs
 *  (oak, spruce, birch, jungle, acacia, dark oak, crimson, warped, mangrove, cherry, bamboo).
 * Item ids (6050-6299): 6050 brush, 6051-6073 pottery sherds, 6074 torchflower seeds, 6075 pitcher pod, 6076 disc relic,
 *  6077 cherry boat, 6078 cherry chest boat, 6079 bamboo raft, 6080 bamboo chest raft, 6081-6085 signs,
 *  6100-6118 smithing templates (netherite upgrade, then the 18 armour trims).
 * Entities (1150-1169): 1150 sniffer, 1151 camel.
 */
public class Backport120 implements BackportEra {

	static final BackportIds.Range R = BackportIds.BLOCKS_1_20;
	public static WoodSet CHERRY, BAMBOO;
	public static Block PINK_PETALS, TORCHFLOWER, TORCHFLOWER_CROP, PITCHER_CROP, PITCHER_PLANT, SNIFFER_EGG, SUSPICIOUS_SAND, SUSPICIOUS_GRAVEL, DECORATED_POT,
			CHISELED_BOOKSHELF, CALIBRATED_SCULK_SENSOR, BAMBOO_BLOCK, STRIPPED_BAMBOO_BLOCK, BAMBOO_MOSAIC;
	public static Item BRUSH, TORCHFLOWER_SEEDS, PITCHER_POD, MUSIC_DISC_RELIC, SNIFFER_EGG_ITEM, NETHERITE_UPGRADE;
	public static final String[] TRIMS = { "sentry", "vex", "wild", "coast", "dune", "wayfinder", "raiser", "shaper", "host", "ward", "silence", "tide", "snout",
			"rib", "eye", "spire", "flow", "bolt" };
	public static final Item[] TRIM_TEMPLATES = new Item[TRIMS.length];
	/** Woods that get new standing signs here, and woods that get hanging signs. */
	static final String[] SIGN_WOODS = { "crimson", "warped", "mangrove", "cherry", "bamboo" };
	static final String[] HANGING_WOODS = { "oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "crimson", "warped", "mangrove", "cherry", "bamboo" };
	static final Block[][] SIGNS = new Block[SIGN_WOODS.length][2];
	static final Block[][] HANGING = new Block[HANGING_WOODS.length][2];

	public String name() {
		return "1.20";
	}

	public static Item trim(String name) {
		for (int i = 0; i < TRIMS.length; i++) if (TRIMS[i].equals(name)) return TRIM_TEMPLATES[i];
		return null;
	}

	public void registerBlocks() {
		CHERRY = new WoodSet(R, 2000, "cherry", MapColor.SNOW, MapColor.GRAY, false, "log", "wood", "cherry_leaves", "cherry_sapling");
		CHERRY.tree = (world, rand, pos) -> {
			world.setBlockToAir(pos);
			Gen120.cherryTree(world, rand, pos);
		};
		BAMBOO_BLOCK = BP.pillar(R, 2015, "bamboo_block", Material.WOOD, MapColor.YELLOW, 2.0F, 3.0F, SoundType.WOOD);
		STRIPPED_BAMBOO_BLOCK = BP.pillar(R, 2016, "stripped_bamboo_block", Material.WOOD, MapColor.YELLOW, 2.0F, 3.0F, SoundType.WOOD);
		net.minecraft.backport.v1_13.Stripping.EXTRA.put(BAMBOO_BLOCK, STRIPPED_BAMBOO_BLOCK);
		BAMBOO = new WoodSet(R, 2015, "bamboo", MapColor.YELLOW, MapColor.YELLOW, false, null, null, null, null);
		BAMBOO_MOSAIC = BP.simple(R, 2017, "bamboo_mosaic", Material.WOOD, MapColor.YELLOW, 2.0F, 3.0F, SoundType.WOOD);
		BP.stairs(R, 2018, "bamboo_mosaic_stairs", BAMBOO_MOSAIC);
		BP.slab(R, 2028, "bamboo_mosaic_slab", BAMBOO_MOSAIC);
		PINK_PETALS = BP.noItem(BP.reg(R, 2029, "pink_petals", new Blocks120.PinkPetals()));
		TORCHFLOWER = BP.reg(R, 2030, "torchflower", new net.minecraft.block.BlockBush() {
			{
				this.setSoundType(SoundType.PLANT);
				this.setCreativeTab(CreativeTabs.DECORATIONS);
			}
		});
		TORCHFLOWER_CROP = BP.noItem(BP.reg(R, 2031, "torchflower_crop", new Blocks120.TorchflowerCrop(() -> TORCHFLOWER, () -> TORCHFLOWER_SEEDS)));
		PITCHER_PLANT = BP.reg(R, 2033, "pitcher_plant", new Blocks120.DoublePlant());
		PITCHER_CROP = BP.noItem(BP.reg(R, 2032, "pitcher_crop", new Blocks120.PitcherCrop(() -> PITCHER_PLANT, () -> PITCHER_POD)));
		SNIFFER_EGG = BP.reg(R, 2034, "sniffer_egg", new Blocks120.SnifferEgg());
		SUSPICIOUS_SAND = BP.reg(R, 2035, "suspicious_sand", new Blocks120.Suspicious(Blocks.SAND, SoundType.SAND));
		SUSPICIOUS_GRAVEL = BP.reg(R, 2036, "suspicious_gravel", new Blocks120.Suspicious(Blocks.GRAVEL, SoundType.GROUND));
		DECORATED_POT = BP.reg(R, 2037, "decorated_pot", new Blocks120.DecoratedPot());
		CHISELED_BOOKSHELF = BP.reg(R, 2038, "chiseled_bookshelf", new Blocks120.ChiseledBookshelf());
		CALIBRATED_SCULK_SENSOR = BP.reg(R, 2039, "calibrated_sculk_sensor", new Blocks120.CalibratedSensor());
		for (int i = 0; i < SIGN_WOODS.length; i++) {
			String w = SIGN_WOODS[i];
			SIGNS[i][0] = BP.noItem(BP.reg(R, 2040 + i * 2, w + "_sign", new Signs120.Standing()));
			SIGNS[i][1] = BP.noItem(BP.reg(R, 2041 + i * 2, w + "_wall_sign", new Signs120.Wall()));
			Signs120.texture(SIGNS[i][0], "textures/entity/signs/" + w + ".png");
			Signs120.texture(SIGNS[i][1], "textures/entity/signs/" + w + ".png");
		}
		for (int i = 0; i < HANGING_WOODS.length; i++) {
			String w = HANGING_WOODS[i];
			HANGING[i][0] = BP.noItem(BP.reg(R, 2050 + i * 2, w + "_hanging_sign", new Signs120.Hanging()));
			HANGING[i][1] = BP.noItem(BP.reg(R, 2051 + i * 2, w + "_wall_hanging_sign", new Signs120.WallHanging()));
			HANGING[i][1].setUnlocalizedName(w + "_hanging_sign");
			Signs120.texture(HANGING[i][0], "textures/entity/signs/hanging/" + w + ".png");
			Signs120.texture(HANGING[i][1], "textures/entity/signs/hanging/" + w + ".png");
		}
	}

	public void registerItems() {
		BackportRegistry.itemBlock(PINK_PETALS, new Blocks120.PetalsItem(PINK_PETALS));
		for (Block[] h : HANGING) {
			Item it = BackportRegistry.itemBlock(h[0], new Signs120.HangingItem((Signs120.Hanging) h[0], (Signs120.WallHanging) h[1]));
			Signs120.ITEMS.put(h[0], it);
			Signs120.ITEMS.put(h[1], it);
		}
		BackportIds.Range r = BackportIds.ITEMS_1_20;
		BRUSH = item(r, 6050, "brush", new Archaeology.Brush());
		for (int i = 0; i < Archaeology.SHERDS.length; i++)
			Archaeology.SHERD_ITEMS[i] = item(r, 6051 + i, Archaeology.SHERDS[i] + "_pottery_sherd", new Item().setCreativeTab(CreativeTabs.MATERIALS));
		TORCHFLOWER_SEEDS = item(r, 6074, "torchflower_seeds", new ItemSeeds(TORCHFLOWER_CROP, Blocks.FARMLAND));
		PITCHER_POD = item(r, 6075, "pitcher_pod", new ItemSeeds(PITCHER_CROP, Blocks.FARMLAND));
		MUSIC_DISC_RELIC = item(r, 6076, "music_disc_relic", new net.minecraft.item.ItemRecord("relic", net.minecraft.backport.core.BPSounds.get("music_disc.relic")) {
		});
		MUSIC_DISC_RELIC.setUnlocalizedName("record");
		EntityBoat.Type[] types = { EntityBoat.Type.CHERRY, EntityBoat.Type.BAMBOO };
		WoodSet[] sets = { CHERRY, BAMBOO };
		for (int i = 0; i < 2; i++) {
			String n = i == 0 ? "cherry_boat" : "bamboo_raft";
			Item boat = item(r, 6077 + i * 2, n, new ItemBoat(types[i]));
			ItemBoat chest = new ItemBoat(types[i]);
			chest.bpChest = true;
			Item cb = item(r, 6078 + i * 2, i == 0 ? "cherry_chest_boat" : "bamboo_chest_raft", chest);
			EntityBoat.BP_BOATS[types[i].ordinal()] = boat;
			EntityBoat.BP_PLANKS[types[i].ordinal()] = sets[i].planks;
			net.minecraft.backport.v1_19.EntityChestBoat.ITEMS[types[i].ordinal()] = cb;
		}
		for (int i = 0; i < SIGN_WOODS.length; i++) {
			ItemSign s = new ItemSign();
			s.bpStanding = SIGNS[i][0];
			s.bpWall = SIGNS[i][1];
			Item it = item(r, 6081 + i, SIGN_WOODS[i] + "_sign", s);
			Signs120.ITEMS.put(SIGNS[i][0], it);
			Signs120.ITEMS.put(SIGNS[i][1], it);
		}
		NETHERITE_UPGRADE = item(r, 6100, "netherite_upgrade_smithing_template", new Item().setCreativeTab(CreativeTabs.MATERIALS));
		for (int i = 0; i < TRIMS.length; i++)
			TRIM_TEMPLATES[i] = item(r, 6101 + i, TRIMS[i] + "_armor_trim_smithing_template", new Item().setCreativeTab(CreativeTabs.MATERIALS));
		SNIFFER_EGG_ITEM = Item.getItemFromBlock(SNIFFER_EGG);
		Mobs1205.ARMADILLO_SCUTE = item(r, 6120, "armadillo_scute", new Item().setCreativeTab(CreativeTabs.MATERIALS));
		Mobs1205.WOLF_ARMOR = item(r, 6121, "wolf_armor", new Mobs1205.WolfArmor());
	}

	static Item item(BackportIds.Range r, int id, String name, Item i) {
		return BackportRegistry.item(r, id, name, i).setUnlocalizedName(name);
	}

	public void registerEntities() {
		BackportIds.Range r = BackportIds.ENTITIES_1_20;
		BackportRegistry.mob(r, 1150, "sniffer", EntitySniffer.class, EntitySniffer::new, 8855049, 2468720);
		BackportRegistry.mob(r, 1151, "camel", EntityCamel.class, EntityCamel::new, 16565097, 13341495);
		BackportRegistry.mob(r, 1152, "armadillo", Mobs1205.EntityArmadillo.class, Mobs1205.EntityArmadillo::new, 11366765, 8538184);
	}

	public void registerTileEntities() {
		BackportRegistry.tileEntity("hanging_sign", Signs120.HangingSignTE.class, Signs120.HangingSignTE::new);
		BackportRegistry.tileEntity("brushable_block", Blocks120.ArchaeologyTE.class, Blocks120.ArchaeologyTE::new);
		BackportRegistry.tileEntity("decorated_pot", Blocks120.PotTE.class, Blocks120.PotTE::new);
		BackportRegistry.tileEntity("chiseled_bookshelf", Blocks120.BookshelfTE.class, Blocks120.BookshelfTE::new);
	}

	public void registerRenders(net.minecraft.client.renderer.entity.RenderManager rm) {
		net.minecraft.backport.v1_20.mob.Renders120.register(rm);
		Mobs1205.registerRenders(rm);
	}

	public void postInit() {
		CHERRY.postInit();
		BAMBOO.postInit();
		for (Block b : new Block[] { BAMBOO_BLOCK, STRIPPED_BAMBOO_BLOCK }) Blocks.FIRE.setFireInfo(b, 5, 5);
		Blocks.FIRE.setFireInfo(BAMBOO_MOSAIC, 5, 20);
		Blocks.FIRE.setFireInfo(PINK_PETALS, 60, 100);
		Blocks.FIRE.setFireInfo(CHISELED_BOOKSHELF, 30, 20);
		((WoodSet.Leaves) CHERRY.leaves).petals = true;
		net.minecraft.item.crafting.CraftingManager.func_193372_a(new net.minecraft.util.ResourceLocation("decorated_pot"), new Recipes120.Pot());
		net.minecraft.item.crafting.CraftingManager.func_193372_a(new net.minecraft.util.ResourceLocation("template_copy"), new Recipes120.TemplateCopy());
		net.minecraft.item.crafting.CraftingManager.func_193372_a(new net.minecraft.util.ResourceLocation("wolf_armor_dye"), new Mobs1205.DyeRecipe());
		BackportRegistry.addSpawn(Mobs1205.EntityArmadillo.class, EnumCreatureType.CREATURE, 6, 1, 2,
				b -> b instanceof net.minecraft.world.biome.BiomeSavanna || b instanceof net.minecraft.world.biome.BiomeMesa);
		// 1.20.5: wolves (in their biome's variant) also live in savannas, badlands, jungles and snowy places
		BackportRegistry.addSpawn(net.minecraft.entity.passive.EntityWolf.class, EnumCreatureType.CREATURE, 2, 2, 4,
				b -> b instanceof net.minecraft.world.biome.BiomeSavanna || b instanceof net.minecraft.world.biome.BiomeMesa || b instanceof net.minecraft.world.biome.BiomeJungle
						|| (b.isSnowyBiome() && !(b instanceof net.minecraft.world.biome.BiomeTaiga)));
		BackportRegistry.addSpawn(EntityCamel.class, EnumCreatureType.CREATURE, 1, 1, 1, b -> b instanceof net.minecraft.world.biome.BiomeDesert);
	}

	public int burnTime(ItemStack stack) {
		int t = CHERRY.burnTime(stack);
		if (t < 0) t = BAMBOO.burnTime(stack);
		if (t >= 0) return t;
		Item i = stack.getItem();
		if (i == Item.getItemFromBlock(BAMBOO_BLOCK) || i == Item.getItemFromBlock(STRIPPED_BAMBOO_BLOCK) || i == Item.getItemFromBlock(BAMBOO_MOSAIC)) return 300;
		if (i == Item.getItemFromBlock(CHISELED_BOOKSHELF)) return 300;
		return -1;
	}

	public void decorate(World world, EaglercraftRandom rand, Biome biome, BlockPos corner) {
		Gen120.decorate(world, rand, biome, corner);
	}
}
